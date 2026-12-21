package com.diluxue.diplus.base.module.support.file.service;

import com.diluxue.diplus.base.config.FileConfig;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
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
