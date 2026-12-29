package com.diluxue.diplus.base.module.support.file.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.config.FileConfig;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 验证 Silo 上传协议与私有链接边界，不连接数据库、Redis 或远程存储。
 * @author lzl
 * @since 2026/09/15
 */
class SiloFileStorageTest {

    /** 测试专用配置，凭据仅用于本地签名。 */
    private FileConfig config;

    /** 模拟对象客户端，用于检查实际传入的上传请求。 */
    private S3Client client;

    /** 真实签名器，用于验证桶路径、有效期及签名参数。 */
    private S3Presigner presigner;

    /** 模拟文件记录访问，验证首次上传不依赖尚未保存的记录。 */
    private FileDao fileDao;

    /** 模拟链接缓存，避免测试访问外部 Redis。 */
    private RedisService redis;

    /** 被测对象存储实现。 */
    private FileStorageCloudServiceImpl storage;

    /**
     * 初始化隔离的对象存储测试环境。
     * 执行流程：构造配置 -> 创建真实签名器和模拟依赖 -> 注入被测服务。
     */
    @BeforeEach
    void setUp() {
        // 构造测试配置，不读取部署环境中的真实凭据。
        config = new FileConfig();
        // 使用测试区域生成确定格式的签名作用域。
        config.setRegion("us-east-1");
        // 普通域名端点可识别是否错误地将桶名放入主机名。
        config.setEndpoint("http://silo.example.test:9001");
        // 桶名用于断言签名 URL 的路径。
        config.setBucketName("diplus-storage");
        // 设置无真实权限的测试访问标识。
        config.setAccessKey("test-access-key");
        // 设置仅用于本地签名的测试秘密。
        config.setSecretKey("test-secret-key");
        // 显式开启 Silo 使用的路径式访问。
        config.setPathStyleAccessEnabled(true);
        // Silo 不通过对象 ACL 控制访问。
        config.setAclEnabled(false);
        // 签名有效期用于验证 URL 参数。
        config.setPrivateUrlExpireSeconds(3600L);
        // 公共地址保留桶路径和尾部斜杠。
        config.setPublicUrlPrefix("http://silo.example.test:9001/diplus-storage/");
        // 使用生产配置创建真实签名器，全程不会发起网络请求。
        presigner = config.initS3Presigner();
        // 上传通过模拟客户端执行，测试不会写入真实对象。
        client = mock(S3Client.class);
        // 文件记录查询由测试控制返回结果。
        fileDao = mock(FileDao.class);
        // 缓存查询默认未命中，以验证持久化前后的边界。
        redis = mock(RedisService.class);
        // 构造生产存储实现并注入隔离依赖。
        storage = new FileStorageCloudServiceImpl();
        // 注入真实配置以测试开关对请求的影响。
        ReflectionTestUtils.setField(storage, "cloudConfig", config);
        // 注入模拟上传客户端。
        ReflectionTestUtils.setField(storage, "s3Client", client);
        // 注入真实签名器以检查输出协议。
        ReflectionTestUtils.setField(storage, "s3Presigner", presigner);
        // 注入记录查询替身，检查上传阶段不会访问它。
        ReflectionTestUtils.setField(storage, "fileDao", fileDao);
        // 注入缓存替身，检查首次上传不依赖缓存。
        ReflectionTestUtils.setField(storage, "redisService", redis);
    }

    /**
     * 释放签名器资源。
     * 执行流程：关闭本次测试创建的签名器。
     */
    @AfterEach
    void tearDown() {
        // 关闭真实签名器，避免测试间资源残留。
        presigner.close();
    }

    /** 执行流程：模拟缺键、拒绝及缺桶 -> 只将对象缺失转为无数据的业务拒绝。 */
    @Test
    void distinguishesMissingObjectFromAccessAndBucketFailures() {
        // 使用合成对象键，SDK 客户端不发起网络请求。
        String key = "private/common/sample_legacy.png";
        // 拒绝和缺桶的异常仍应交给统一异常处理。
        when(client.getObject(any(GetObjectRequest.class),
                ArgumentMatchers.<ResponseTransformer<GetObjectResponse, ResponseBytes<GetObjectResponse>>>any()))
                .thenThrow(NoSuchKeyException.builder().statusCode(404).message("sensitive").build())
                .thenThrow(S3Exception.builder().statusCode(403).build())
                .thenThrow(NoSuchBucketException.builder().statusCode(404).build());
        // 确认业务键缺失不泄漏 SDK 消息，不返回假图片或读签名缓存。
        var missing = storage.download(key);
        assertFalse(missing.getOk());
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), missing.getCode());
        assertEquals("文件不存在", missing.getMsg());
        assertNull(missing.getData());
        assertEquals(403, assertThrows(S3Exception.class, () -> storage.download(key)).statusCode());
        assertThrows(NoSuchBucketException.class, () -> storage.download(key));
        verifyNoInteractions(fileDao, redis);
    }

    /** 执行流程：读取无自定义元数据的对象 -> 按实收字节恢复大小并核验只调用一次 GET。 */
    @Test
    void historicObjectWithoutUploadMetadataRemainsDownloadable() {
        // 使用固定字节构造模拟 SDK 响应。
        byte[] payload = {1, 2, 3};
        // 下载时必须复用传入的同一对象键和已配置的桶。
        String key = "private/common/sample_legacy.jpg";
        // 历史对象没有附加上传字段。
        GetObjectRequest request = GetObjectRequest.builder().bucket(config.getBucketName()).key(key).build();
        when(client.getObject(eq(request),
                ArgumentMatchers.<ResponseTransformer<GetObjectResponse, ResponseBytes<GetObjectResponse>>>any()))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), payload));
        // 元信息允许文件服务继续回填记录名，下载内容必须原样返回。
        var result = storage.download(key);
        assertTrue(result.getOk());
        assertArrayEquals(payload, result.getData().getData());
        assertEquals(3L, result.getData().getMetadata().getFileSize());
        verify(client).getObject(eq(request),
                ArgumentMatchers.<ResponseTransformer<GetObjectResponse, ResponseBytes<GetObjectResponse>>>any());
        verifyNoMoreInteractions(client);
    }

    /** 执行流程：模拟业务已授权附件缺失 -> 仅转为不含底层路径的明确业务异常。 */
    @Test
    void controlledStreamRejectsMissingObjectBeforeWritingHeaders() {
        // 客户端仅返回模拟的对象缺失，不触发真实连接。
        when(client.getObject(any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().statusCode(404).message("sensitive").build());
        // 已授权入口不得生成普通链接或返回空流。
        var missing = assertThrows(BusinessException.class, () -> storage.openStream("private/product/tech-archive/sample.jpg"));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, missing.getErrorCode());
        assertEquals("文件不存在", missing.getMessage());
        verifyNoInteractions(fileDao, redis);
    }

    /**
     * 首次私有上传应立即返回签名链接，不能依赖尚未入库的文件记录。
     * 执行流程：上传文件 -> 检查签名路径与参数 -> 验证未查询数据库或缓存。
     */
    @Test
    void privateUploadReturnsSignedUrlBeforeRecordIsSaved() {
        // 创建小型文本文件以验证上传响应，不依赖磁盘文件。
        var file = new MockMultipartFile("file", "护理材料.txt", "text/plain",
                "测试内容".getBytes(StandardCharsets.UTF_8));
        // 直接调用底层上传，模拟上层尚未保存文件记录的阶段。
        var response = storage.upload(file, "private/common/");
        // 上传应正常完成并返回临时链接。
        assertTrue(response.getOk());
        // 将实际 URL 解析后验证端点和桶路径。
        var url = URI.create(response.getData().getFileUrl());
        // 路径式访问不能将桶名拼到域名前面。
        assertEquals("silo.example.test", url.getHost());
        // 签名端口应保留配置中的 S3 API 端口。
        assertEquals(9001, url.getPort());
        // 签名路径必须指向刚上传的同一对象。
        assertEquals("/diplus-storage/" + response.getData().getFileKey(), url.getPath());
        // 私有链接必须携带签名。
        assertTrue(url.getQuery().contains("X-Amz-Signature="));
        // 私有链接有效期遵守配置。
        assertTrue(url.getQuery().contains("X-Amz-Expires=3600"));
        // 首次上传不能依赖不存在的文件记录或缓存。
        verifyNoInteractions(fileDao, redis);
    }

    /**
     * 验证 Silo 默认省略 ACL，同时保留已有 S3 服务显式启用 ACL 的能力。
     * 执行流程：设置 ACL 开关 -> 上传公共文件 -> 检查请求头语义、内容和公开链接。
     * @param aclEnabled 是否模拟支持对象 ACL 的服务
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void publicUploadHonorsAclSwitch(boolean aclEnabled) {
        // 切换服务能力，验证同一实现可用于 Silo 和对象 ACL 服务。
        config.setAclEnabled(aclEnabled);
        // 文件字节保持原样，不能标记为经过 UTF-8 内容编码。
        var content = new byte[]{0, 1, 2, -1};
        // 构造二进制上传样本。
        var file = new MockMultipartFile("file", "image.png", "image/png", content);
        // 上传公开目录文件，应该返回固定访问地址。
        var response = storage.upload(file, "public/images/");
        // 捕获实际传给 SDK 的对象请求。
        var request = ArgumentCaptor.forClass(PutObjectRequest.class);
        // 捕获上传体以验证存储字节未改变。
        var body = ArgumentCaptor.forClass(RequestBody.class);
        // 验证本次只执行一次对象上传。
        verify(client).putObject(request.capture(), body.capture());
        // 关闭开关时必须省略 ACL，开启时沿用公开读取 ACL。
        assertEquals(aclEnabled ? ObjectCannedACL.PUBLIC_READ : null, request.getValue().acl());
        // 原始文件内容没有应用内容编码，不应发送 Content-Encoding。
        assertNull(request.getValue().contentEncoding());
        // 上传内容长度必须保持原值。
        assertEquals((long) content.length, body.getValue().optionalContentLength().orElseThrow().longValue());
        // 元数据继续记录文件类型，供下载使用。
        assertEquals("png", request.getValue().metadata().get("file-format"));
        // 公共链接不受 ACL 开关影响，桶策略负责实际访问权限。
        assertEquals(config.getPublicUrlPrefix() + request.getValue().key(), response.getData().getFileUrl());
    }

    /**
     * 后续私有文件查询仍要求文件记录存在。
     * 执行流程：查询不存在的私有文件 -> 检查错误结果 -> 确认查过记录且未上传对象。
     */
    @Test
    void privateLookupStillRejectsMissingRecord() {
        // 缓存和数据库默认返回空，模拟不存在的文件记录。
        var response = storage.getFileUrl("private/common/missing.txt");
        // 不存在的记录不能生成可访问链接。
        assertFalse(response.getOk());
        // 保留已有的文件记录存在性检查。
        verify(fileDao).getByFileKey("private/common/missing.txt");
        // 查询不能产生对象上传行为。
        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }
}
