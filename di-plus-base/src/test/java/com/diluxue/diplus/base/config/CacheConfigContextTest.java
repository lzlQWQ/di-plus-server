package com.diluxue.diplus.base.config;

import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.module.support.cache.CacheService;
import com.diluxue.diplus.base.module.support.cache.RedisCacheServiceImpl;
import com.diluxue.diplus.base.module.support.redis.CustomRedisCacheManager;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 验证 Redis 缓存管理器的类型预测及缓存服务装配。
 *
 * @author Codex
 * @since 2026/10/27
 */
class CacheConfigContextTest {

    /**
     * 验证管理器实例创建前可按 Redis 类型发现，且缓存服务注入同一管理器。
     * 执行流程：准备隔离环境及模拟连接工厂 -> 注册生产配置 ->
     * 实例化前核对类型预测 -> 启动容器并检查注入关系 -> 确认未访问 Redis。
     */
    @Test
    void exposesRedisManagerTypeBeforeInstantiationAndWiresCacheService() {
        // 模拟连接工厂仅用于容器装配，测试不建立真实 Redis 连接。
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        // 使用生产配置及开发环境，验证真实条件装配和字段注入。
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(CacheConfig.class)
                .withPropertyValues("spring.cache.type=redis")
                .withBean(RedisConnectionFactory.class, () -> connectionFactory)
                .withBean(SystemEnvironment.class,
                        () -> new SystemEnvironment(false, "di-plus-server", SystemEnvironmentEnum.DEV))
                .withInitializer(context -> {
                    // 在单例实例化前检查类型元数据，确保注入不依赖初始化顺序。
                    context.addBeanFactoryPostProcessor(beanFactory -> {
                        // 管理器尚未创建时也必须能作为 RedisCacheManager 候选。
                        assertThat(beanFactory.getBeanNamesForType(RedisCacheManager.class, false, false))
                                .containsExactly("cacheManager");
                        // 类型检查不得提前创建管理器掩盖声明类型问题。
                        assertThat(beanFactory.containsSingleton("cacheManager")).isFalse();
                    });
                });
        // 启动隔离容器，核对生产缓存服务及管理器的实际注入关系。
        runner.run(context -> {
            // 容器须成功装配，避免仅校验返回签名而遗漏字段注入失败。
            assertThat(context).hasNotFailed();
            // 管理器须保留自定义实现和唯一实例。
            assertThat(context).hasSingleBean(CustomRedisCacheManager.class);
            // 通用接口和 Redis 具体类型必须解析到同一个管理器。
            assertThat(context.getBean(CacheManager.class)).isSameAs(context.getBean(RedisCacheManager.class));
            // Redis 模式须选择原有缓存服务实现。
            assertThat(context.getBean(CacheService.class)).isInstanceOf(RedisCacheServiceImpl.class);
            // 核对 Resource 字段实际注入了生产管理器。
            assertThat(ReflectionTestUtils.getField(context.getBean(CacheService.class), "redisCacheManager"))
                    .isSameAs(context.getBean(RedisCacheManager.class));
            // 装配和类型预测不应向外部 Redis 发起调用。
            verifyNoInteractions(connectionFactory);
        });
    }
}
