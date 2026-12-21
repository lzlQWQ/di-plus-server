package com.diluxue.diplus.boot.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * XXL-JOB 执行器配置测试。
 *
 * @author lzl
 * @since 2026/09/08
 */
class XxlJobConfigurationTest {

    /**
     * 验证 XXL-JOB 默认关闭且不会创建执行器。
     *
     * <p>执行流程：启动最小配置上下文 -> 读取类型化配置 ->
     * 校验默认开关关闭且执行器 Bean 不存在。</p>
     */
    @Test
    void disablesExecutorByDefault() {
        // 启动仅包含 XXL-JOB 配置的最小上下文，避免加载业务和外部基础设施。
        new ApplicationContextRunner()
                .withUserConfiguration(XxlJobConfiguration.class)
                .run(context -> {
                    // 读取绑定结果，确认默认值能够安全阻止外部调度连接。
                    XxlJobProperties properties = context.getBean(XxlJobProperties.class);
                    assertFalse(properties.getExecutor().isEnabled());
                    assertFalse(context.containsBean("xxlJobExecutor"));
                });
    }

    /**
     * 验证启用执行器但缺少调度中心地址时启动失败。
     *
     * <p>执行流程：启用执行器并仅提供令牌 -> 启动最小上下文 ->
     * 校验上下文失败且根因指向调度中心地址。</p>
     */
    @Test
    void failsFastWhenAdminAddressesMissing() {
        // 提供非敏感测试令牌并故意省略调度中心地址，触发首个必要参数校验。
        new ApplicationContextRunner()
                .withUserConfiguration(XxlJobConfiguration.class)
                .withPropertyValues(
                        "xxl.job.executor.enabled=true",
                        "xxl.job.access-token=test-token")
                .run(context -> {
                    // 读取启动失败根因，确认错误在执行器连接前暴露且定位到明确配置键。
                    assertTrue(context.getStartupFailure().getMessage()
                            .contains("xxl.job.admin.addresses"));
                });
    }

    /**
     * 验证启用执行器但缺少访问令牌时启动失败。
     *
     * <p>执行流程：启用执行器并仅提供调度中心地址 -> 启动最小上下文 ->
     * 校验上下文失败且根因指向访问令牌。</p>
     */
    @Test
    void failsFastWhenAccessTokenMissing() {
        // 提供测试调度中心地址并故意省略令牌，验证敏感参数的启动校验。
        new ApplicationContextRunner()
                .withUserConfiguration(XxlJobConfiguration.class)
                .withPropertyValues(
                        "xxl.job.executor.enabled=true",
                        "xxl.job.admin.addresses=http://127.0.0.1:8080")
                .run(context -> {
                    // 读取启动失败根因，确认错误只暴露配置键而不会泄露令牌值。
                    assertTrue(context.getStartupFailure().getMessage()
                            .contains("xxl.job.access-token"));
                });
    }

    /**
     * 验证启用执行器但应用名称为空时启动失败。
     *
     * <p>执行流程：提供调度中心地址和访问令牌但清空应用名称 -> 启动最小上下文 ->
     * 校验上下文失败且根因指向执行器应用名称。</p>
     */
    @Test
    void failsFastWhenAppNameMissing() {
        // 提供连接参数并显式清空应用名称，避免执行器启动后只能监听而无法注册。
        new ApplicationContextRunner()
                .withUserConfiguration(XxlJobConfiguration.class)
                .withPropertyValues(
                        "xxl.job.executor.enabled=true",
                        "xxl.job.admin.addresses=http://127.0.0.1:8080",
                        "xxl.job.access-token=test-token",
                        "xxl.job.executor.app-name= ")
                .run(context -> {
                    // 读取启动失败根因，确认错误在端口监听和调度中心注册前暴露。
                    assertTrue(context.getStartupFailure().getMessage()
                            .contains("xxl.job.executor.app-name"));
                });
    }

    /**
     * 验证有效类型化配置会完整写入执行器。
     *
     * <p>执行流程：构造有效配置 -> 直接创建未启动的执行器 ->
     * 读取关键字段并校验绑定结果。</p>
     */
    @Test
    void mapsTypedPropertiesToExecutor() {
        // 构造完整且不含真实凭据的测试配置，避免启动执行器产生网络或端口副作用。
        XxlJobProperties properties = new XxlJobProperties();
        properties.getAdmin().setAddresses("http://127.0.0.1:8080");
        properties.getExecutor().setEnabled(true);
        properties.setAccessToken("test-token");
        properties.getExecutor().setAppName("diplus-test-executor");

        // 直接调用配置方法，仅验证对象映射，不触发 Spring 生命周期和外部注册。
        XxlJobSpringExecutor executor = new XxlJobConfiguration().xxlJobExecutor(properties);

        // 读取执行器内部关键参数，确认类型化配置传递到 XXL-JOB 原生组件。
        assertEquals("http://127.0.0.1:8080",
                ReflectionTestUtils.getField(executor, "adminAddresses"));
        assertEquals("diplus-test-executor", executor.getAppname());
        assertEquals("test-token", executor.getAccessToken());
        assertEquals(9999, executor.getPort());
    }

    /**
     * 验证显式部署属性覆盖公共 YAML 并完整绑定类型化配置。
     *
     * <p>执行流程：加载公共 YAML -> 注入独立合成部署属性 ->
     * 绑定类型化配置 -> 校验管理端与执行器参数。</p>
     *
     * @throws Exception YAML 配置加载或绑定失败时向上抛出
     */
    @Test
    void mapsExplicitDeploymentProperties() throws Exception {
        // 创建标准环境，用于验证部署属性源覆盖公共 YAML 默认值。
        StandardEnvironment environment = new StandardEnvironment();
        // 注入独立合成属性，不要求正式 YAML 使用占位符。
        environment.getPropertySources().addFirst(new MapPropertySource("xxlJobEnvironment", Map.of(
                "xxl.job.executor.enabled", "true",
                "xxl.job.admin.addresses", "http://127.0.0.1:18080",
                "xxl.job.admin.timeout", "8",
                "xxl.job.access-token", "test-token",
                "xxl.job.executor.app-name", "diplus-test-executor",
                "xxl.job.executor.address", "http://127.0.0.1:19999",
                "xxl.job.executor.ip", "127.0.0.1",
                "xxl.job.executor.port", "19999",
                "xxl.job.executor.log-path", "./target/xxl-job-logs",
                "xxl.job.executor.log-retention-days", "14")));
        // 加载公共 YAML，模拟应用启动时的基础配置来源。
        environment.getPropertySources().addLast(new YamlPropertySourceLoader().load(
                "application", new ClassPathResource("application.yaml")).get(0));

        // 将环境属性源附加到配置绑定器，使合成属性按真实 Spring Boot 绑定规则覆盖基础配置。
        ConfigurationPropertySources.attach(environment);
        // 绑定 xxl.job 配置树，验证显式部署属性已解析为强类型属性。
        XxlJobProperties properties = Binder.get(environment)
                .bind(XxlJobProperties.CONFIG_PREFIX, XxlJobProperties.class)
                .orElseThrow(AssertionError::new);

        // 逐项校验管理端与执行器参数，确保每个部署属性都进入约定的类型化字段。
        assertTrue(properties.getExecutor().isEnabled());
        assertEquals("http://127.0.0.1:18080", properties.getAdmin().getAddresses());
        assertEquals(8, properties.getAdmin().getTimeout());
        assertEquals("test-token", properties.getAccessToken());
        assertEquals("diplus-test-executor", properties.getExecutor().getAppName());
        assertEquals("http://127.0.0.1:19999", properties.getExecutor().getAddress());
        assertEquals("127.0.0.1", properties.getExecutor().getIp());
        assertEquals(19999, properties.getExecutor().getPort());
        assertEquals("./target/xxl-job-logs", properties.getExecutor().getLogPath());
        assertEquals(14, properties.getExecutor().getLogRetentionDays());
    }

    /**
     * 验证测试域任务处理器使用 XXL-JOB Bean 模式注解。
     *
     * <p>执行流程：读取测试处理方法 -> 获取 XXL-JOB 注解 -> 校验任务名称。</p>
     *
     * @throws NoSuchMethodException 测试处理方法不存在时抛出
     */
    @Test
    void declaresHandlerOnlyInTestDomain() throws NoSuchMethodException {
        // 读取测试域处理方法，验证迁移后无需在生产代码中保留示例任务。
        Method executeMethod = XxlJobTestHandler.class.getDeclaredMethod("execute");
        // 获取 Bean 模式任务注解，并校验调度中心使用的任务标识。
        XxlJob annotation = executeMethod.getAnnotation(XxlJob.class);
        assertNotNull(annotation);
        assertEquals("xxlJobConfigurationTestHandler", annotation.value());
    }
}
