package com.diluxue.diplus.base.config;

import com.diluxue.diplus.base.module.support.file.service.FileStorageLocalServiceImpl;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 本地文件存储配置，仅在 local 模式下加载目录、存储服务和静态资源映射。
 * @author lzl
 * @since 2026/09/15
 */
@Data
@Configuration
@Validated
@ConfigurationProperties(prefix = "file.storage.local")
@ConditionalOnProperty(prefix = "file.storage", name = "mode", havingValue = "local")
public class LocalFileConfig implements WebMvcConfigurer {

    /** 本地文件根目录，仅在本地模式启用时解析，缺失时阻止该模式启动。 */
    @NotNull
    private String uploadPath;

    /** 本地文件访问前缀，空字符串表示根据服务器配置自动生成。 */
    @NotNull
    private String urlPrefix;

    /**
     * 注册当前启用的本地存储实现。
     * 执行流程：类级条件选中 local 模式 -> 传入已绑定的文件与服务器配置 -> 创建本地存储服务。
     * @param serverProperties Spring Boot 已绑定的服务器配置
     * @return 本地存储服务；本地必需配置缺失时由容器报告启动错误
     */
    @Bean
    public IFileStorageService initLocalFileService(ServerProperties serverProperties) {
        // 仅在本地模式注册，云模式不创建实例或解析其属性。
        return new FileStorageLocalServiceImpl(uploadPath, urlPrefix, serverProperties);
    }

    /**
     * 注册本地文件访问映射。
     * 执行流程：补齐上传目录末尾分隔符 -> 将上传 URL 映射到本地文件目录。
     * @param registry Spring MVC 静态资源注册器
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 文件资源根目录必须以斜杠结束，避免相对文件解析到错误位置。
        String path = uploadPath.endsWith("/") ? uploadPath : uploadPath + "/";
        // 保留原有上传路径映射，仅由启用的本地配置注册。
        registry.addResourceHandler(FileStorageLocalServiceImpl.UPLOAD_MAPPING + "/**")
                .addResourceLocations("file:" + path, "classpath:/demo-files/");
    }
}
