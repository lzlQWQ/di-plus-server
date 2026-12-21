package com.diluxue.diplus.base.module.support.redis;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.spring.data.connection.RedissonConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * setIfAbsentBatch 批量占位契约的集成回归测试，同时覆盖 Lettuce 与 Redisson 两种连接工厂。
 *
 * 回归背景：应用运行时的 RedisConnectionFactory 由 Redisson 提供，其管道模式会真实执行
 * 命令但不回传结果（executePipelined 恒返回空列表），曾导致 BizNoUtil.generateOrderNos
 * 下标越界；setIfAbsentBatch 因此以 Lua 脚本实现，本测试锁定其在两种连接工厂下的
 * 结果对齐与 NX 占位语义，防止回退为 pipeline 实现后缺陷复活。
 *
 * 测试依赖开发环境 Redis，连接信息在运行时读取 di-plus-boot 的 application.yaml；
 * 显式选择 integration 标签后，Redis 不可达或逻辑库不匹配时明确失败。
 *
 * @author lzl
 * @since 2026/09/18
 */
@Tag("integration")
class RedisServiceSetIfAbsentBatchTest {

    /** 占位写入的占位值，与生产调用保持一致无语义。 */
    private static final String RESERVE_VALUE = "1";

    /** 测试占位键过期时间（秒），与生产调用保持一致。 */
    private static final long RESERVE_TTL_SECONDS = 60L;

    /** 测试专用 key 前缀，避免与真实业务单号占位键混淆。 */
    private static final String TEST_KEY_PREFIX = "di-plus:test:acceptance:" + UUID.randomUUID() + ":batch-reserve:";

    /** 应用配置文件相对本模块工作目录的路径，测试连接信息的唯一来源。 */
    private static final Path APPLICATION_YAML =
            Paths.get("..", "di-plus-boot", "src", "main", "resources", "application.yaml");

    /** Redis 可达性探测的超时时间（毫秒）。 */
    private static final int REACHABILITY_TIMEOUT_MS = 2_000;

    /**
     * 执行前校验：仅允许模板 Redis 逻辑库 2，依赖不可达时明确失败。
     */
    @BeforeAll
    static void requireRedisReachable() {
        // 读取应用配置中的 Redis 地址，作为可达性探测目标。
        Map<String, Object> redis = redisConnectionInfo();
        assertEquals(2, ((Number) redis.get("database")).intValue(), "集成验收仅允许 Redis 逻辑库 2");
        // 仅在显式集成轮次探测依赖。
        boolean reachable;
        try (Socket socket = new Socket()) {
            // 尝试建立 TCP 连接，仅判断目标是否可建立连接。
            socket.connect(new InetSocketAddress(String.valueOf(redis.get("host")),
                    ((Number) redis.get("port")).intValue()), REACHABILITY_TIMEOUT_MS);
            reachable = true;
        } catch (IOException e) {
            reachable = false;
        }
        assertTrue(reachable, "Redis 集成验收依赖不可达，请恢复已批准的 Redis 后重新登记轮次");
    }

    /**
     * 验证 Lettuce 连接工厂下批量占位的结果对齐与 NX 语义。
     *
     * 执行流程：构造 Lettuce 连接工厂并初始化 -> 执行契约断言 -> 销毁工厂释放连接。
     *
     * @throws Exception 连接工厂销毁失败时抛出
     */
    @Test
    void lettuceFactoryShouldReserveAndAlignResults() throws Exception {
        // 单机 Redis 连接配置，与开发环境部署形态一致。
        LettuceConnectionFactory factory = new LettuceConnectionFactory(standaloneConfiguration());
        // 初始化连接工厂，使其可用于模板操作。
        factory.afterPropertiesSet();
        try {
            // 用 Lettuce 模板执行批量占位契约断言。
            assertBatchReserveContract(new StringRedisTemplate(factory));
        } finally {
            // 销毁工厂，避免测试泄漏连接。
            factory.destroy();
        }
    }

    /**
     * 验证 Redisson 连接工厂下批量占位的结果对齐与 NX 语义，覆盖应用真实运行时形态。
     *
     * 执行流程：构造 Redisson 客户端与连接工厂 -> 执行契约断言 -> 销毁工厂释放连接。
     *
     * @throws Exception 连接工厂销毁失败时抛出
     */
    @Test
    void redissonFactoryShouldReserveAndAlignResults() throws Exception {
        // 以 Redisson 连接工厂复刻应用运行时 StringRedisTemplate 的连接来源。
        RedissonConnectionFactory factory = new RedissonConnectionFactory(newRedissonClient());
        try {
            // 用 Redisson 模板执行批量占位契约断言；该组曾复现空结果缺陷，是核心回归防线。
            assertBatchReserveContract(new StringRedisTemplate(factory));
        } finally {
            // 销毁工厂，同时关闭底层 Redisson 客户端。
            factory.destroy();
        }
    }

    /**
     * 用指定模板断言批量占位契约：首次占位等长全成功，同 key 二次占位等长全失败。
     *
     * 执行流程：实例化被测服务并注入模板 -> 生成全新测试 key -> 首次调用断言
     * 结果等长且全部为 true -> 同 key 二次调用断言结果等长且全部为 false ->
     * 删除测试 key 还原环境。
     *
     * @param template 当前连接工厂组使用的 Redis 模板
     */
    private void assertBatchReserveContract(StringRedisTemplate template) {
        // 直接实例化被测服务并以反射注入模板，避免启动 Spring 容器拖慢测试。
        RedisService redisService = new RedisService();
        // 注入当前组的模板，使被测方法走对应连接工厂。
        ReflectionTestUtils.setField(redisService, "stringRedisTemplate", template);
        // 每次运行生成全新测试 key，保证 NX 语义下首次占位必成功且不受历史残留影响。
        List<String> keys = List.of(TEST_KEY_PREFIX + UUID.randomUUID(), TEST_KEY_PREFIX + UUID.randomUUID());
        try {
            // 首次批量占位，验证结果列表与入参等长且全新 key 全部占位成功。
            List<Boolean> firstResults = redisService.setIfAbsentBatch(keys, RESERVE_VALUE, RESERVE_TTL_SECONDS);
            assertEquals(List.of(Boolean.TRUE, Boolean.TRUE), firstResults,
                    "全新 key 的批量占位必须返回等长结果且全部成功");
            // 同 key 二次批量占位，验证 NX 语义下结果等长且全部占位失败。
            List<Boolean> secondResults = redisService.setIfAbsentBatch(keys, RESERVE_VALUE, RESERVE_TTL_SECONDS);
            assertEquals(List.of(Boolean.FALSE, Boolean.FALSE), secondResults,
                    "已占位 key 的重复占位必须返回等长结果且全部失败");
        } finally {
            // 删除测试 key，还原共享开发库环境。
            template.delete(keys);
        }
    }

    /**
     * 构造与应用运行时一致的 Redisson 客户端。
     *
     * @return 以应用配置初始化的 Redisson 客户端
     */
    private RedissonClient newRedissonClient() {
        // 应用配置文件中的 Redis 连接信息，作为 Redisson 客户端的构造依据。
        Map<String, Object> redis = redisConnectionInfo();
        // Redisson 单机客户端配置，连接参数与应用运行时对齐。
        Config config = new Config();
        // 配置单机地址、凭据与目标数据库，复刻应用运行时 Redisson 形态。
        config.useSingleServer()
                .setAddress("redis://" + redis.get("host") + ":" + redis.get("port"))
                .setPassword(String.valueOf(redis.get("password")))
                .setDatabase(((Number) redis.get("database")).intValue());
        // 创建 Redisson 客户端并交由调用方管理生命周期。
        return Redisson.create(config);
    }

    /**
     * 构造与开发环境一致的单机 Redis 连接配置。
     *
     * @return 含地址、凭据与数据库编号的单机连接配置
     */
    private RedisStandaloneConfiguration standaloneConfiguration() {
        // 应用配置文件中的 Redis 连接信息，作为单机配置的构造依据。
        Map<String, Object> redis = redisConnectionInfo();
        // 单机连接配置，承载地址与端口。
        RedisStandaloneConfiguration configuration = new RedisStandaloneConfiguration(
                String.valueOf(redis.get("host")), ((Number) redis.get("port")).intValue());
        // 设置访问凭据，与开发环境一致。
        configuration.setPassword(String.valueOf(redis.get("password")));
        // 设置目标数据库编号，与应用运行时一致。
        configuration.setDatabase(((Number) redis.get("database")).intValue());
        return configuration;
    }

    /**
     * 从 di-plus-boot 的 application.yaml 读取 spring.data.redis 连接信息。
     *
     * 执行流程：逐文档解析多环境配置文件 -> 定位首个含 spring.data.redis 的文档 ->
     * 返回该节点映射；解析失败或节点缺失时快速失败。
     *
     * @return spring.data.redis 节点的键值映射
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> redisConnectionInfo() {
        // 逐文档解析配置文件，兼容 Spring Boot 多环境文档结构。
        try (InputStream input = Files.newInputStream(APPLICATION_YAML)) {
            // 逐个 YAML 文档检查，定位包含 Redis 连接配置的环境文档。
            for (Object document : new Yaml().loadAll(input)) {
                // 跳过非映射结构的文档，只处理键值配置文档。
                if (!(document instanceof Map)) {
                    continue;
                }
                // 读取文档的 spring 根节点，缺失时跳到下一文档。
                Object spring = ((Map<String, Object>) document).get("spring");
                if (!(spring instanceof Map)) {
                    continue;
                }
                // 读取 spring 下的 data 节点，缺失时跳到下一文档。
                Object data = ((Map<String, Object>) spring).get("data");
                if (!(data instanceof Map)) {
                    continue;
                }
                // 读取 data 下的 redis 节点，命中的首个文档即为当前生效环境。
                Object redis = ((Map<String, Object>) data).get("redis");
                if (redis instanceof Map) {
                    return (Map<String, Object>) redis;
                }
            }
            // 全部文档均无 Redis 配置时快速失败，明确提示配置缺失位置。
            throw new IllegalStateException("application.yaml 中未找到 spring.data.redis 配置");
        } catch (IOException e) {
            // 配置文件不可读时快速失败，附带定位所需的路径信息。
            throw new IllegalStateException("测试无法读取配置文件: " + APPLICATION_YAML.toAbsolutePath(), e);
        }
    }
}
