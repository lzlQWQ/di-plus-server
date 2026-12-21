package com.diluxue.diplus.boot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证完整主配置与开发环境差异配置的职责。 */
class DataSourceProfileConfigurationTest {

    // Druid 监控页面开关的属性路径。
    private static final String STAT_VIEW_ENABLED =
            "spring.datasource.druid.stat-view-servlet.enabled";
    // Druid 请求统计开关的属性路径。
    private static final String WEB_STAT_ENABLED =
            "spring.datasource.druid.web-stat-filter.enabled";

    /**
     * 验证主配置包含开发环境连接池及监控配置。
     * 执行流程：加载主配置 -> 校验监控属性 -> 校验连接池属性及旧属性缺失。
     * @throws IOException 配置读取失败时抛出
     */
    @Test
    void providesDevelopmentDataSourceInMainConfiguration() throws IOException {
        // 仅加载主文件，确保必要属性无需环境文件补充。
        PropertySource<?> source = load("application.yaml");
        // 校验开发监控配置在主文件中生效。
        assertMonitoringProfile(source);
        // 校验开发环境及连接池参数，防止合并后属性层级错位。
        assertEquals("dev", source.getProperty("spring.profiles.active"));
        assertEquals(2, source.getProperty("spring.datasource.druid.initial-size"));
        assertEquals("SELECT 1", source.getProperty("spring.datasource.druid.validation-query"));
        assertNull(source.getProperty("spring.datasource.initial-size"));
        assertNull(source.getProperty("spring.datasource.druid.username"));
        assertNull(source.getProperty("spring.datasource.druid.password"));
        assertNull(source.getProperty("spring.datasource.druid.login.enabled"));
        assertNull(source.getProperty("spring.datasource.druid.method.pointcut"));
    }

    /**
     * 验证测试环境保留显式连接配置与模板资源归属。
     * 执行流程：读取测试配置 -> 核对数据源键存在 -> 校验模板库和 Redis 逻辑库，不建立连接。
     * @throws IOException 配置读取失败时抛出
     */
    @Test
    void preservesExplicitTestResourceConfiguration() throws IOException {
        // 使用 Spring 实际解析器读取配置，仅核对结构，不输出或修改连接凭据。
        PropertySource<?> source = load("application-test.yaml");
        // 库名和逻辑库是工程模板资源契约，地址与凭据继续由用户配置决定。
        assertTrue(String.valueOf(source.getProperty("spring.datasource.url"))
                .matches(".*mysql://[^/]+/di_plus(?:\\?.*)?"));
        // 保留完整数据源身份与驱动配置，不要求环境覆盖文件为空。
        assertTrue(source.containsProperty("spring.datasource.username"));
        // 只核对密码键存在，断言和日志均不输出其内容。
        assertTrue(source.containsProperty("spring.datasource.password"));
        // 测试环境使用已确认的统一 Redis 逻辑库。
        assertEquals(2, source.getProperty("spring.data.redis.database"));
    }
    /**
     * 校验开发环境监控设置。
     * 执行流程：检查监控开关 -> 检查登录与地址限制 -> 检查统计排除路径。
     * @param source 主配置属性源
     */
    private void assertMonitoringProfile(PropertySource<?> source) {
        // 核对监控开启状态及开发环境的访问配置。
        assertEquals(true, source.getProperty(STAT_VIEW_ENABLED));
        assertEquals(true, source.getProperty(WEB_STAT_ENABLED));
        assertEquals("admin", source.getProperty(
                "spring.datasource.druid.stat-view-servlet.login-username"));
        assertEquals("admin", source.getProperty(
                "spring.datasource.druid.stat-view-servlet.login-password"));
        assertEquals("127.0.0.1", source.getProperty(
                "spring.datasource.druid.stat-view-servlet.allow"));
        assertEquals("*.js,*.gif,*.jpg,*.png,*.css,*.ico,/druid/*", source.getProperty(
                "spring.datasource.druid.web-stat-filter.exclusions"));
    }

    /**
     * 读取待校验的 YAML 配置。
     * 执行流程：定位类路径资源 -> 解析 YAML -> 返回首个属性源。
     * @param resource 配置资源名称
     * @return 配置属性源
     * @throws IOException 资源读取失败时抛出
     */
    private PropertySource<?> load(String resource) throws IOException {
        // 使用 Spring Boot 的实际解析器验证资源结构。
        return new YamlPropertySourceLoader()
                .load(resource, new ClassPathResource(resource))
                .get(0);
    }
}
