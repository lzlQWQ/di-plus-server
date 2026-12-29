package com.diluxue.diplus.base.module.support.file.service;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.IdUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.config.FileConfig;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileMetadataVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.http.ContentStreamProvider;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 云计算 实现
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class FileStorageCloudServiceImpl implements IFileStorageService {

    /**
     * 自定义元数据 文件名称
     */
    private static final String USER_METADATA_FILE_NAME = "file-name";

    /**
     * 自定义元数据 文件格式
     */
    private static final String USER_METADATA_FILE_FORMAT = "file-format";

    /**
     * 自定义元数据 文件大小
     */
    private static final String USER_METADATA_FILE_SIZE = "file-size";

    @Resource
    private S3Client s3Client;

    @Resource
    private S3Presigner s3Presigner;

    @Resource
    private FileConfig cloudConfig;

    @Resource
    private RedisService redisService;

    @Resource
    private FileDao fileDao;

    /**
     * 上传文件并返回可立即访问的链接。
     * 执行流程：读取文件信息 -> 按配置决定是否发送 ACL -> 上传对象 ->
     * 私有文件直接签名、公共文件拼接地址 -> 返回结果，等待上层保存业务记录。
     * @param file 已由上层校验的上传文件
     * @param path 由文件分类生成的对象目录
     * @return 上传结果；读取文件失败返回错误，存储服务异常继续交由上层处理
     */
    @Override
    public ResponseDTO<FileUploadVO> upload(MultipartFile file, String path) {
        // 设置文件 key
        String originalFileName = file.getOriginalFilename();
        if (StringUtil.isEmpty(originalFileName)) {
            // 文件名缺失时直接返回，避免写入不可识别的对象。
            return ResponseDTO.userErrorParam("上传文件名为空");
        }

        // 保留文件扩展名，用于对象类型与下载元数据。
        String fileType = FilenameUtils.getExtension(originalFileName);
        // 随机标识用于避免同名文件覆盖。
        String uuid = IdUtil.fastSimpleUUID();
        // 时间后缀沿用现有对象命名格式。
        String time = LocalDateTimeUtil.format(LocalDateTime.now(), DatePattern.PURE_DATETIME_FORMATTER);
        // 对象键保持文件分类前缀，供私有链接和桶策略判断使用。
        String fileKey = path + uuid + "_" + time + "." + fileType;

        // 文件名称 URL 编码
        String urlEncoderFilename;
        // 编码原文件名，使其可安全写入对象元数据和下载响应头。
        urlEncoderFilename = URLEncoder.encode(originalFileName, StandardCharsets.UTF_8);
        // 自定义元数据用于下载时恢复名称、格式和大小。
        Map<String, String> userMetadata = new HashMap<>(10);
        // 写入原文件名称，保留用户上传时的命名。
        userMetadata.put(USER_METADATA_FILE_NAME, urlEncoderFilename);
        // 写入原文件扩展名，供下载响应使用。
        userMetadata.put(USER_METADATA_FILE_FORMAT, fileType);
        // 记录文件字节数，供下载元数据使用。
        userMetadata.put(USER_METADATA_FILE_SIZE, String.valueOf(file.getSize()));

        // 根据文件路径获取并设置访问权限
        ObjectCannedACL acl = this.getACL(path);
        // 先构造对象内容与元数据，再按服务能力决定是否发送 ACL 请求头。
        PutObjectRequest.Builder requestBuilder = PutObjectRequest.builder()
                .bucket(cloudConfig.getBucketName())
                .key(fileKey)
                .metadata(userMetadata)
                .contentLength(file.getSize())
                .contentType(this.getContentType(fileType))
                .contentDisposition("attachment;filename=" + urlEncoderFilename);
        // Silo 由桶策略控制访问；关闭 ACL 时不发送该请求头。
        if (cloudConfig.isAclEnabled()) {
            // 兼容仍使用对象 ACL 控制公开或私有读取的 S3 服务。
            requestBuilder.acl(acl);
        }
        // 固化请求后再上传，确保 ACL 开关不会改变文件分类语义。
        PutObjectRequest putObjectRequest = requestBuilder.build();
        try {
            // 签名、发送和重试均可能重新读取内容；每次打开新流，由 SDK 关闭前一个及最终流。
            ContentStreamProvider streams = ContentStreamProvider.fromInputStreamSupplier(() -> {
                try {
                    return file.getInputStream();
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            });
            // 显式提供长度，避免 SDK 将大文件整体缓存到内存。
            s3Client.putObject(putObjectRequest, RequestBody.fromContentProvider(streams, file.getSize(), this.getContentType(fileType)));
        } catch (UncheckedIOException e) {
            // 仅记录对象键，避免泄露凭据和签名链接。
            log.error("文件上传 - 读取上传内容失败, fileKey: {}", fileKey, e);
            // 明确返回失败，防止上层保存不存在的对象记录。
            return ResponseDTO.error(SystemErrorCode.SYSTEM_ERROR, "上传失败");
        }
        // 返回上传结果
        FileUploadVO uploadVO = new FileUploadVO();
        // 回传原始文件名供上层保存文件记录。
        uploadVO.setFileName(originalFileName);
        // 回传扩展名供文件列表展示。
        uploadVO.setFileType(fileType);
        // 根据 访问权限 返回不同的 URL
        String url = cloudConfig.getPublicUrlPrefix() + fileKey;
        if (ObjectCannedACL.PRIVATE.equals(acl) && !FileFolderTypeEnum.isProtectedKey(fileKey)) {
            // 此时数据库记录尚未保存，直接为本次成功上传的对象签名。
            url = this.presignFileUrl(fileKey);
        }
        // 返回客户端可以立即使用的公开或私有链接。
        uploadVO.setFileUrl(FileFolderTypeEnum.isProtectedKey(fileKey) ? null : url);
        // 对象键用于上层关联业务记录。
        uploadVO.setFileKey(fileKey);
        // 返回实际上传字节数。
        uploadVO.setFileSize(file.getSize());
        // 仅记录对象标识，不记录带凭据参数的链接。
        log.info("文件上传 - 对象存储上传成功, fileKey: {}", fileKey);
        // 上传完成后由上层负责保存文件业务记录。
        return ResponseDTO.ok(uploadVO);
    }

    /**
     * 为可信对象键生成私有读取链接，不依赖数据库中是否已有文件记录。
     * 执行流程：构造桶与对象读取请求 -> 设置签名有效期 -> 生成并返回链接。
     * @param fileKey 本次成功上传或经过文件记录校验的对象键
     * @return 临时读取链接；无效签名配置由 SDK 抛出异常
     */
    private String presignFileUrl(String fileKey) {
        // 将对象键绑定到配置中的业务桶，防止签名指向其他存储位置；
        // 对象存储时按 attachment 保存以支持下载，签名链接覆盖为 inline 供浏览器直接预览。
        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(cloudConfig.getBucketName())
                .key(fileKey)
                .responseContentDisposition("inline")
                .build();
        // 使用统一有效期，使新上传链接与后续查询生成的链接一致。
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofSeconds(cloudConfig.getPrivateUrlExpireSeconds()))
                .getObjectRequest(request)
                .build();
        // 签名过程不访问存储服务，也不将包含凭据参数的链接写入日志。
        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    /**
     * 获取文件访问链接，保留私有文件的记录存在性校验与链接缓存。
     * 执行流程：校验对象键 -> 公共文件返回固定地址；私有文件读取缓存 ->
     * 缓存未命中时查询记录，不存在则返回错误，存在则签名并缓存 -> 返回链接。
     *
     * @param fileKey 文件key
     * @return 文件链接或对象键、记录不存在错误；签名及依赖服务异常继续上报
     */
    @Override
    public ResponseDTO<String> getFileUrl(String fileKey) {
        // 受保护私有目录永不经通用签名入口外发，避免链接在权限收回后仍可访问
        if (FileFolderTypeEnum.isProtectedKey(fileKey)) {
            return ResponseDTO.userErrorParam("请从对应业务入口读取受保护附件");
        }
        if (StringUtils.isBlank(fileKey)) {
            // 拒绝空对象键，避免生成桶根目录链接。
            return ResponseDTO.userErrorParam("文件不存在，key为空");
        }

        if (!fileKey.startsWith(FileFolderTypeEnum.FOLDER_PRIVATE)) {
            // 不是私有的 都公共读
            return ResponseDTO.ok(cloudConfig.getPublicUrlPrefix() + fileKey);
        }

        // 如果是私有的，则规定时间内可以访问，超过规定时间，则连接失效
        // 经统一入口拼接带项目名与环境前缀的私有文件链接缓存 key
        String fileRedisKey = redisService.generateRedisKey(RedisKeyConst.Support.FILE_PRIVATE_VO, fileKey);
        // 复用有效期内的链接，避免同一文件重复签名。
        FileVO fileVO = redisService.getObject(fileRedisKey, FileVO.class);
        if (fileVO == null) {
            // 后续查询必须存在文件记录，上传过程则使用独立的可信对象签名入口。
            fileVO = fileDao.getByFileKey(fileKey);
            if (fileVO == null) {
                // 无文件记录时不签名，保持既有查询边界。
                return ResponseDTO.userErrorParam("文件不存在");
            }
            // 为已验证的对象生成与上传阶段一致的临时链接。
            String url = this.presignFileUrl(fileKey);
            // 将临时链接加入文件信息，供本次响应和缓存复用。
            fileVO.setFileUrl(url);
            // 缓存比签名提前失效，沿用既有的五秒过期余量。
            redisService.set(fileRedisKey, fileVO, cloudConfig.getPrivateUrlExpireSeconds() - 5);
        }

        // 返回有效的缓存链接或本次新生成的签名链接。
        return ResponseDTO.ok(fileVO.getFileUrl());
    }


    /**
     * 下载文件并恢复原文件元数据。
     * 执行流程：按配置桶一次读取对象和元数据 -> 区分缺键与存储故障 -> 按实收字节还原下载信息。
     * @param key 待下载对象键
     * @return 文件内容及元数据，明确缺键时返回业务错误，其余存储异常交由上层处理
     */
    @Override
    public ResponseDTO<FileDownloadVO> download(String key) {
        // 受保护私有目录仅开放业务鉴权后的流式读取入口
        if (FileFolderTypeEnum.isProtectedKey(key)) {
            return ResponseDTO.userErrorParam("请从对应业务入口读取受保护附件");
        }

        // GET 同时携带对象元数据和内容，避免 HEAD 模糊的 404 以及两次请求间对象变更。
        GetObjectRequest getObjectRequest = GetObjectRequest.builder().bucket(cloudConfig.getBucketName()).key(key).build();
        // 仅读取配置中的存储，缺键时不切换数据源，也不将拒绝、桶不存在或网络异常解释为缺图。
        ResponseBytes<GetObjectResponse> s3ClientObject;
        try {
            s3ClientObject = s3Client.getObject(getObjectRequest, ResponseTransformer.toBytes());
        } catch (NoSuchKeyException missing) {
            // 稳定业务码由下载入口登记失败摘要，不回传 SDK 消息、桶名或对象键。
            return ResponseDTO.error(UserErrorCode.DATA_NOT_EXIST, "文件不存在");
        }

        // 迁移对象可能没有自定义元数据，下载名称由上层使用已鉴权的文件记录覆盖。
        byte[] buffer = s3ClientObject.asByteArray();
        // 不依赖历史自定义文件大小，避免损坏的元数据截断响应。
        Map<String, String> userMetadata = s3ClientObject.response().metadata();
        // 始终构建下载元数据，兼容仅有文件记录和原始字节的对象。
        FileMetadataVO metadataDTO = new FileMetadataVO();
        metadataDTO.setFileFormat(userMetadata.get(USER_METADATA_FILE_FORMAT));
        metadataDTO.setFileName(userMetadata.get(USER_METADATA_FILE_NAME));
        metadataDTO.setFileSize((long) buffer.length);
        // 在写下载头之前将数据和元信息一起返回。
        FileDownloadVO fileDownloadVO = new FileDownloadVO();
        fileDownloadVO.setData(buffer);
        fileDownloadVO.setMetadata(metadataDTO);
        return ResponseDTO.ok(fileDownloadVO);
    }

    /**
     * 根据文件夹路径 返回对应的访问权限
     *
     * @param fileKey 文件key
     * @return 权限
     */
    private ObjectCannedACL getACL(String fileKey) {
        // 公用读
        if (fileKey.contains(FileFolderTypeEnum.FOLDER_PUBLIC)) {
            return ObjectCannedACL.PUBLIC_READ;
        }
        // 其他默认私有读写
        return ObjectCannedACL.PRIVATE;
    }

    /**
     * 单个删除文件
     * 根据 file key 删除文件
     * ps：不能删除fileKey不为空的文件夹
     * 执行流程：使用配置桶与对象键构造删除请求 -> 删除对象 -> 返回成功结果。
     *
     * @param fileKey 文件or文件夹
     * @return 删除成功结果；对象存储异常交由上层处理
     */
    @Override
    public ResponseDTO<String> delete(String fileKey) {
        // 产品技术档案允许在上传入库失败时由 FileService 清理孤儿对象，其他受保护类型仍禁止直接删除
        if (FileFolderTypeEnum.isProtectedKey(fileKey) && !FileFolderTypeEnum.isProductTechArchiveKey(fileKey)) {
            return ResponseDTO.userErrorParam("受保护附件不允许直接删除");
        }
        // 使用已绑定的业务桶删除指定对象，避免操作其他桶。
        DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder().bucket(cloudConfig.getBucketName()).key(fileKey).build();
        s3Client.deleteObject(deleteObjectRequest);
        return ResponseDTO.ok();
    }

    /** 打开业务已授权对象，不产生可传播的签名地址。
     * 执行流程：固定配置桶 -> SDK 读取流，明确缺键时交由统一异常处理 -> 成功则交给调用方关闭。
     * @param fileKey 可信对象键
     * @return 对象内容流
     * @throws BusinessException 授权后发现对象不存在
     */
    @Override
    public InputStream openStream(String fileKey) {
        try {
            // 业务层在成功打开流后才设置响应头，浏览器不接触存储地址。
            return s3Client.getObject(GetObjectRequest.builder().bucket(cloudConfig.getBucketName()).key(fileKey).build());
        } catch (NoSuchKeyException missing) {
            // 原始异常可能携带桶名与存储路径，仅记录业务拒绝。
            BusinessException rejected = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "文件不存在");
            log.error("云存储读取附件失败，已授权对象不存在", rejected);
            throw rejected;
        }
    }
}
