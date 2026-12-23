package com.diluxue.diplus.base.config;

import com.diluxue.diplus.base.module.support.file.service.FileStorageLocalServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistration;
import static org.mockito.Mockito.*;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ByteArrayResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 验证文件 YAML 配置的字段映射、默认开关及本地地址配置，无需连接外部服务。
 * @author Codex
 * @since 2026/09/15
 */
class FileConfigurationPropertiesTest {

    /** 静态资源只映射原公开根目录，不注册健康方案同级私目录。 */
    @Test
    void staticMappingDoesNotIncludeMemberPlanSibling() {
        var config = new LocalFileConfig(); config.setUploadPath("./uploads");
        var registry = mock(ResourceHandlerRegistry.class);
        var registration = mock(ResourceHandlerRegistration.class);
        when(registry.addResourceHandler("/upload/**")).thenReturn(registration);
        config.addResourceHandlers(registry);
        verify(registry).addResourceHandler("/upload/**");
        verify(registration).addResourceLocations("file:./uploads/", "classpath:/demo-files/");
        verifyNoMoreInteractions(registry, registration);
    }

    /**
     * 验证原有云端配置键完整绑定，且缺省开关保持原行为。
     * 执行流程：加载隔离 YAML -> 按配置类注解绑定 -> 检查全部字段和默认开关。
     * @throws IOException 测试 YAML 无法读取时终止测试
     */
    @Test
    void bindsCloudYamlAndPreservesDefaults() throws IOException {
        // 使用无真实权限的测试值验证原有 YAML 层级和占位符解析。
        var binder = yamlBinder("""
                file:
                  storage:
                    cloud:
                      region: us-east-1
                      endpoint: http://storage.example.test
                      bucket-name: test-bucket
                      access-key: test-access
                      secret-key: test-secret
                      private-url-expire-seconds: 120
                      public-url-prefix: ${file.storage.cloud.endpoint}/${file.storage.cloud.bucket-name}/
                """);
        // 使用类上声明的真实前缀，避免测试与生产注解脱节。
        var config = binder.bind(FileConfig.class.getAnnotation(
                org.springframework.boot.context.properties.ConfigurationProperties.class).prefix(),
                Bindable.of(FileConfig.class)).orElseThrow(IllegalStateException::new);
        // 核对字符串、连字符字段与秒数类型，确保所有原有配置键均生效。
        assertAll(() -> assertEquals("us-east-1", config.getRegion()),
                () -> assertEquals("http://storage.example.test", config.getEndpoint()),
                () -> assertEquals("test-bucket", config.getBucketName()),
                () -> assertEquals("test-access", config.getAccessKey()),
                () -> assertEquals("test-secret", config.getSecretKey()),
                () -> assertEquals(120L, config.getPrivateUrlExpireSeconds()),
                () -> assertEquals("http://storage.example.test/test-bucket/", config.getPublicUrlPrefix()),
                () -> assertTrue(config.isPathStyleAccessEnabled()),
                () -> assertFalse(config.isAclEnabled()));
    }

    /**
     * 验证部署可以覆盖两个云端默认开关。
     * 执行流程：加载反向开关配置 -> 绑定云端配置 -> 检查显式值优先于默认值。
     * @throws IOException 测试 YAML 无法读取时终止测试
     */
    @Test
    void overridesCloudSwitchDefaults() throws IOException {
        // 显式反转默认开关，验证布尔属性的宽松绑定。
        var binder = yamlBinder("""
                file.storage.cloud:
                  path-style-access-enabled: false
                  acl-enabled: true
                """);
        // 绑定实际配置类，沿用生产属性的默认值初始化。
        var config = binder.bind("file.storage.cloud", Bindable.of(FileConfig.class)).orElseThrow(IllegalStateException::new);
        // 两个开关必须都采用 YAML 中的显式值。
        assertAll(() -> assertFalse(config.isPathStyleAccessEnabled()), () -> assertTrue(config.isAclEnabled()));
    }

    /**
     * 验证本地存储使用已绑定的文件前缀与服务器配置。
     * 执行流程：加载本地 YAML -> 绑定配置 -> 创建本地服务并初始化 -> 检查自动和显式前缀。
     * @throws IOException 测试 YAML 无法读取时终止测试
     */
    @Test
    void bindsLocalYamlAndServerProperties() throws IOException {
        // 使用空前缀触发已有的本地地址生成逻辑。
        var binder = yamlBinder("""
                file.storage.local:
                  upload-path: ./uploads/
                  url-prefix: ''
                server:
                  port: 18080
                  servlet.context-path: /diplus
                """);
        // 从实际注解读取本地配置前缀。
        var config = binder.bind(LocalFileConfig.class.getAnnotation(
                org.springframework.boot.context.properties.ConfigurationProperties.class).prefix(),
                Bindable.of(LocalFileConfig.class)).orElseThrow(IllegalStateException::new);
        // 服务器配置由 Spring Boot 原有属性类型承载。
        var server = binder.bind("server", Bindable.of(ServerProperties.class)).orElseThrow(IllegalStateException::new);
        // 校验本地目录的连字符键已绑定。
        assertEquals("./uploads/", config.getUploadPath());
        // 使用生产工厂方法确认属性确实传入本地存储服务。
        var storage = (FileStorageLocalServiceImpl) config.initLocalFileService(server);
        // 模拟容器的初始化回调，生成自动访问地址。
        storage.initUrlPrefix();
        // 本机 IP 可变化，端口、上下文与上传映射必须来自配置。
        assertTrue(storage.generateFileUrl("sample.txt").endsWith(":18080/diplus/upload/sample.txt"));
        // 显式前缀必须完整保留，不能被服务器配置覆盖。
        config.setUrlPrefix("https://files.example.test/");
        // 再次通过生产工厂创建采用显式前缀的服务。
        var explicitStorage = (FileStorageLocalServiceImpl) config.initLocalFileService(server);
        // 初始化应识别并保留显式前缀。
        explicitStorage.initUrlPrefix();
        // 检查最终文件地址仍使用显式前缀。
        assertEquals("https://files.example.test/sample.txt", explicitStorage.generateFileUrl("sample.txt"));
    }

    /**
     * 为隔离的 YAML 文本创建配置绑定器。
     * 执行流程：编码 YAML -> 加载 Spring 属性源 -> 创建支持占位符解析的绑定器。
     * @param yaml 测试专用 YAML，不包含实际部署凭据
     * @return 使用 Spring Boot YAML 加载与属性绑定机制的绑定器
     * @throws IOException YAML 解析失败时直接交由测试报告
     */
    private Binder yamlBinder(String yaml) throws IOException {
        // 构造内存资源，避免测试读取实际部署配置。
        var resource = new ByteArrayResource(yaml.getBytes(StandardCharsets.UTF_8));
        // 使用与应用配置相同的 YAML 加载器。
        var sources = new YamlPropertySourceLoader().load("file-test", resource);
        // 属性源放入环境后可解析配置值中的占位符。
        var environment = new org.springframework.core.env.StandardEnvironment();
        // 将测试 YAML 设为最高优先级。
        sources.forEach(source -> environment.getPropertySources().addFirst(source));
        // 基于当前环境创建支持宽松绑定及占位符解析的绑定器。
        return Binder.get(environment);
    }
}
