package com.diluxue.diplus.base.config;

import lombok.Data;
import com.diluxue.diplus.base.module.support.file.service.FileStorageCloudServiceImpl;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/**
 * 云端文件存储配置，通过 YAML 属性绑定读取配置，仅在 cloud 模式下创建客户端和存储服务。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@Configuration
@Validated
@ConfigurationProperties(prefix = "file.storage.cloud")
@ConditionalOnProperty(prefix = "file.storage", name = "mode", havingValue = "cloud")
public class FileConfig {

    /** 对象存储签名区域。 */
    @NotNull
    private String region;

    /** 对象存储 S3 API 端点。 */
    @NotNull
    private String endpoint;

    /** 文件所属的对象存储桶名称。 */
    @NotNull
    private String bucketName;

    /** 对象存储访问密钥标识。 */
    @NotNull
    private String accessKey;

    /** 对象存储秘密密钥，仅用于请求签名。 */
    @NotNull
    private String secretKey;

    /** 私有文件签名链接有效期，单位秒。 */
    @NotNull
    private Long privateUrlExpireSeconds;

    /** 公共文件访问前缀，包含桶路径和末尾斜杠。 */
    @NotNull
    private String publicUrlPrefix;

    /** 是否强制将桶名放入 URL 路径，用于 Silo 的 IP 或普通域名端点。 */
    private boolean pathStyleAccessEnabled = true;

    /** 是否发送对象 ACL；Silo 通过桶策略控制访问，应关闭此项。 */
    private boolean aclEnabled;


    /**
     * 初始化对象存储客户端。
     * 执行流程：读取区域、端点和凭据 -> 应用路径式访问配置 -> 创建客户端。
     * @return S3 客户端；无效端点或凭据由 SDK 拒绝，连接错误在请求时上报
     */
    @Bean
    public S3Client initS3Client() {
        // 使用配置中的端点、凭据和寻址方式创建客户端，与签名器保持一致。
        return S3Client.builder()
                .region(Region.of(region))
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(pathStyleAccessEnabled)
                        .chunkedEncodingEnabled(false)
                        .build())
                .build();
    }

    /**
     * 初始化私有文件链接签名器。
     * 执行流程：读取区域、端点和凭据 -> 应用与客户端相同的寻址方式 -> 创建签名器。
     * @return S3 签名器；无效端点或凭据由 SDK 拒绝
     */
    @Bean
    public S3Presigner initS3Presigner() {
        // 签名时保持端点和桶路径不变，客户端可以直接使用生成的链接。
        return S3Presigner
                .builder()
                .region(Region.of(region))
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(pathStyleAccessEnabled)
                        .chunkedEncodingEnabled(false)
                        .build())
                .build();
    }

    /**
     * 注册当前启用的云端存储实现。
     * 执行流程：类级条件选中 cloud 模式 -> 创建云端存储服务 -> 由容器注入依赖。
     * @return 云端存储服务；依赖缺失时由容器报告启动错误
     */
    @Bean
    public IFileStorageService initCloudFileService() {
        // 仅在云模式注册，避免同时存在多种存储实现。
        return new FileStorageCloudServiceImpl();
    }

}
