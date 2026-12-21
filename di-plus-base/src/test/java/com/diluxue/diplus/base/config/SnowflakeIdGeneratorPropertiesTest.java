package com.diluxue.diplus.base.config;

import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.baomidou.mybatisplus.core.toolkit.Sequence;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Snowflake 节点配置与主键生成器测试。
 *
 * @author lzl
 * @since 2026/08/28
 */
class SnowflakeIdGeneratorPropertiesTest {

    /**
     * 验证缺失 Snowflake 节点配置时应用上下文启动失败。
     *
     * <p>执行流程：创建未提供节点配置的上下文 -> 触发配置绑定校验 -> 断言启动失败。</p>
     */
    @Test
    void failsWhenSnowflakeNodeConfigurationIsMissing() {
        // 创建不提供任何节点参数的上下文，以验证预发和生产环境的快速失败行为。
        new ApplicationContextRunner()
                // 注册 Snowflake 配置绑定与生成器 Bean，使上下文启动时执行参数校验。
                .withUserConfiguration(SnowflakeTestConfiguration.class)
                // 断言缺少工作节点和数据中心节点时上下文无法启动。
                .run(context -> assertNotNull(context.getStartupFailure()));
    }

    /**
     * 验证超出 MyBatis-Plus Snowflake 节点上限的配置会导致应用启动失败。
     *
     * <p>执行流程：提供越界工作节点配置 -> 触发配置绑定校验 -> 断言启动失败。</p>
     */
    @Test
    void failsWhenSnowflakeNodeConfigurationExceedsRange() {
        // 提供超过 MyBatis-Plus 上限的工作节点，验证范围校验不会被绕过。
        new ApplicationContextRunner()
                // 注册 Snowflake 配置绑定与生成器 Bean，使上下文启动时执行参数校验。
                .withUserConfiguration(SnowflakeTestConfiguration.class)
                // 覆盖工作节点为 32，数据中心节点保持合法值。
                .withPropertyValues(
                        "id-generator.snowflake.worker-id=32",
                        "id-generator.snowflake.datacenter-id=0")
                // 断言越界节点配置会阻止上下文启动。
                .run(context -> assertNotNull(context.getStartupFailure()));
    }

    /**
     * 验证合法节点配置可以生成互不相同的 Long 主键。
     *
     * <p>执行流程：提供合法节点配置 -> 启动生成器 -> 连续生成两个主键 ->
     * 断言主键为正数且彼此不同。</p>
     */
    @Test
    void generatesDistinctLongIdsForValidNodeConfiguration() {
        // 提供 MyBatis-Plus Snowflake 支持范围内的最大节点配置。
        new ApplicationContextRunner()
                // 注册 Snowflake 配置绑定与生成器 Bean，使测试覆盖实际装配链路。
                .withUserConfiguration(SnowflakeTestConfiguration.class)
                // 设置合法的工作节点与数据中心节点。
                .withPropertyValues(
                        "id-generator.snowflake.worker-id=31",
                        "id-generator.snowflake.datacenter-id=31")
                .run(context -> {
                    // 获取 Spring 管理的主键生成器，验证手写 XML 使用的生成入口。
                    SnowflakeIdGenerator generator = context.getBean(SnowflakeIdGenerator.class);
                    // 连续生成两个 Snowflake Long 主键，用于验证唯一性和正数范围。
                    Long firstId = generator.nextLongId();
                    Long secondId = generator.nextLongId();
                    assertTrue(firstId > 0L);
                    assertTrue(secondId > 0L);
                    assertNotEquals(firstId, secondId);
                });
    }

    /**
     * 验证明显时钟回拨时 MyBatis-Plus 默认 Snowflake 序列会快速拒绝生成主键。
     *
     * <p>执行流程：创建合法生成器 -> 通过反射模拟远大于五毫秒的上次时间戳 ->
     * 请求新主键 -> 断言 MyBatis-Plus 抛出时钟回拨异常。MyBatis-Plus 对五毫秒及以内
     * 的短暂回拨会先等待两倍差值后重试；本测试只覆盖明显回拨的无等待快速失败路径。</p>
     *
     * @throws ReflectiveOperationException 访问 MyBatis-Plus 内部序列状态失败时向上抛出
     */
    @Test
    void failsFastWhenClockMovesBackwardsByMoreThanTolerance() throws ReflectiveOperationException {
        // 构造合法节点配置，确保测试只验证 MyBatis-Plus 时钟回拨保护行为。
        SnowflakeIdGeneratorProperties properties = new SnowflakeIdGeneratorProperties();
        // 设置工作节点为合法值，满足 MyBatis-Plus 5 位节点范围。
        properties.setWorkerId(0L);
        // 设置数据中心节点为合法值，满足 MyBatis-Plus 5 位节点范围。
        properties.setDatacenterId(0L);
        // 使用生产生成器封装，验证手写 XML 和 ASSIGN_ID 共用的实际实现。
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(properties);
        // 读取封装的 MyBatis-Plus 默认生成器，定位其时钟状态。
        Field delegateField = SnowflakeIdGenerator.class.getDeclaredField("delegate");
        // 允许测试访问封装生成器的私有委托字段，不改变生产可见性。
        delegateField.setAccessible(true);
        // 获取生产生成器实际复用的 DefaultIdentifierGenerator 实例。
        DefaultIdentifierGenerator delegate = (DefaultIdentifierGenerator) delegateField.get(generator);
        // 读取默认生成器内部维护的 Sequence，准备模拟已记录的未来时间戳。
        Field sequenceField = DefaultIdentifierGenerator.class.getDeclaredField("sequence");
        // 允许测试访问 MyBatis-Plus 私有序列字段，以构造稳定的回拨场景。
        sequenceField.setAccessible(true);
        // 获取 MyBatis-Plus 实际负责时钟回拨检测的 Sequence 实例。
        Sequence sequence = (Sequence) sequenceField.get(delegate);
        // 读取 Sequence 最后生成时间字段，模拟系统时钟大幅回拨后的历史状态。
        Field lastTimestampField = Sequence.class.getDeclaredField("lastTimestamp");
        // 允许测试设置私有时间戳，不修改生产环境的时钟读取方式。
        lastTimestampField.setAccessible(true);
        // 设为当前时间一分钟后，确保回拨幅度远大于 MyBatis-Plus 的五毫秒容忍阈值。
        lastTimestampField.setLong(sequence, System.currentTimeMillis() + 60_000L);

        // 请求新的 Snowflake 主键，验证明显时钟回拨不会产生可能重复的标识。
        RuntimeException exception = assertThrows(RuntimeException.class, generator::nextLongId);

        assertTrue(exception.getMessage().contains("Clock moved backwards"));
    }

    /**
     * Snowflake 测试配置，显式启用属性绑定并注册主键生成器。
     */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(SnowflakeIdGeneratorProperties.class)
    static class SnowflakeTestConfiguration {

        /**
         * 注册依赖配置绑定结果的 Snowflake 主键生成器。
         *
         * <p>执行流程：接收已绑定配置 -> 创建生成器 Bean -> 供测试上下文获取。</p>
         *
         * @param properties 经过 Bean Validation 校验的节点配置
         * @return Spring 管理的 Snowflake 主键生成器
         */
        @Bean
        SnowflakeIdGenerator snowflakeIdGenerator(SnowflakeIdGeneratorProperties properties) {
            // 使用经过配置绑定校验的节点参数创建主键生成器。
            return new SnowflakeIdGenerator(properties);
        }
    }
}
