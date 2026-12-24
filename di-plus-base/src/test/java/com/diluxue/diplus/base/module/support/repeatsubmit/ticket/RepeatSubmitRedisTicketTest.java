package com.diluxue.diplus.base.module.support.repeatsubmit.ticket;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.RepeatSubmitConfig;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * RepeatSubmitRedisTicket 防重提交票据加解锁与兜底过期时间离线单元测试。
 *
 * @author lzl
 * @since 2026/11/28
 */
class RepeatSubmitRedisTicketTest {

    /** 网页自带请求头不改变防连点规则，只有已绑定的应用才按请求号隔离。 */
    @Test
    void distinguishConcurrentApiWritesWithoutChangingWebTickets() {
        var config = new RepeatSubmitConfig();
        var redis = mock(RedisService.class);
        ReflectionTestUtils.setField(config, "redisService", redis);
        var request = mock(HttpServletRequest.class);
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(101L);
        when(request.getServletPath()).thenReturn("/admin/order");
        when(request.getHeader("X-Request-Id")).thenReturn("order-A", "order-B");
        try {
            RequestUtil.setRequestUser(user);
            ReflectionTestUtils.invokeMethod(config, "ticket", request);
            verify(redis).generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, "101:/admin/order");
            RequestUtil.setOpenAccount(205L);
            ReflectionTestUtils.invokeMethod(config, "ticket", request);
            ReflectionTestUtils.invokeMethod(config, "ticket", request);
            verify(redis).generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, "api:205:order-A");
            verify(redis).generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, "api:205:order-B");
        } finally {
            RequestUtil.remove();
        }
    }

    /** 示例防重凭证键，保持项目统一冒号分层风格。 */
    private static final String SAMPLE_TICKET = "di-plus-boot:dev:repeat-submit:1001:/admin/department";

    /** 示例请求时间戳（毫秒），用于核对写入 Redis 的标记值。 */
    private static final long SAMPLE_TIMESTAMP = 1795852800000L;

    /** 间隔为 0 时预期的兜底过期秒数。 */
    private static final long EXPECTED_IN_FLIGHT_TTL_SECONDS = 60L;

    /** 模拟 Redis 模板依赖，离线验证键过期与删除行为。 */
    private RedisTemplate<String, Object> redisTemplate;

    /** 模拟 Redis 字符串值操作对象，离线验证 setIfAbsent 参数。 */
    private ValueOperations<String, Object> valueOperations;

    /** 被测 Redis 防重提交票据实现。 */
    private RepeatSubmitRedisTicket repeatSubmitRedisTicket;

    /**
     * 初始化 Redis 模板替身及被测票据实例。
     *
     * 执行流程：步骤一 -> 创建 RedisTemplate 与 ValueOperations 替身并绑定返回关系 ->
     * 步骤二 -> 构造 RepeatSubmitRedisTicket 实例供各用例复用。
     */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        // 创建离线 Redis 模板与值操作替身，避免单元测试依赖外部 Redis 服务
        redisTemplate = mock(RedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        // 绑定 opsForValue 返回值操作替身，使 tryLock 调用可被精确验证
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        // 构造被测防重提交票据实例，测试请求路径直接映射为固定示例凭证
        repeatSubmitRedisTicket = new RepeatSubmitRedisTicket(redisTemplate, (HttpServletRequest request) -> SAMPLE_TICKET);
    }

    /**
     * 验证防重间隔为 0 时，tryLock 使用 60 秒兜底过期时间，且在请求结束后由 unLock 主动删除标记。
     *
     * 执行流程：步骤一 -> 桩定 setIfAbsent 首次返回 true、二次返回 false ->
     * 步骤二 -> 连续两次以间隔 0 调用 tryLock 并校验返回结果与 60 秒 TTL 参数 ->
     * 步骤三 -> 调用 unLock 并验证主动删除该凭证键。
     */
    @Test
    void zeroIntervalShouldSetSixtySecondsFallbackTtlAndDeleteOnUnlock() {
        // 模拟同一在途请求首次占位成功、并发重入占位失败
        when(valueOperations.setIfAbsent(
                SAMPLE_TICKET,
                String.valueOf(SAMPLE_TIMESTAMP),
                EXPECTED_IN_FLIGHT_TTL_SECONDS,
                TimeUnit.SECONDS))
                .thenReturn(Boolean.TRUE, Boolean.FALSE);

        // 首次进入应占位成功，并验证传入 60 秒兜底 TTL
        assertTrue(repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, 0L));
        // 在途期间重复进入应命中拦截返回 false
        assertFalse(repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, 0L));

        // 校验两次加锁均使用带 60 秒过期的 setIfAbsent，而非无过期的永久键写入
        verify(valueOperations, times(2)).setIfAbsent(
                SAMPLE_TICKET,
                String.valueOf(SAMPLE_TIMESTAMP),
                EXPECTED_IN_FLIGHT_TTL_SECONDS,
                TimeUnit.SECONDS);
        verify(valueOperations, never()).setIfAbsent(SAMPLE_TICKET, String.valueOf(SAMPLE_TIMESTAMP));

        // 请求正常结束后释放凭证，应立即删除 Redis 中的在途防重标记
        repeatSubmitRedisTicket.unLock(SAMPLE_TICKET, 0L);
        verify(redisTemplate).delete(SAMPLE_TICKET);
    }

    /**
     * 验证防重间隔大于 0 时，tryLock 沿用毫秒级冷却过期时间，且 unLock 不主动删除标记。
     *
     * 执行流程：步骤一 -> 桩定毫秒级 setIfAbsent 返回 true ->
     * 步骤二 -> 以正数毫秒间隔调用 tryLock 并断言返回 true ->
     * 步骤三 -> 调用 unLock 并验证未主动删除 Redis 键。
     */
    @Test
    void positiveIntervalShouldUseMillisecondTtlAndSkipDeleteOnUnlock() {
        // 正数冷却间隔示例（毫秒），用于验证固定窗口防重分支
        final long intervalMs = 3000L;
        // 模拟固定窗口占位成功
        when(valueOperations.setIfAbsent(
                SAMPLE_TICKET,
                String.valueOf(SAMPLE_TIMESTAMP),
                intervalMs,
                TimeUnit.MILLISECONDS))
                .thenReturn(Boolean.TRUE);

        // 调用正数间隔加锁并验证使用毫秒级 TTL
        assertTrue(repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, intervalMs));
        verify(valueOperations).setIfAbsent(
                SAMPLE_TICKET,
                String.valueOf(SAMPLE_TIMESTAMP),
                intervalMs,
                TimeUnit.MILLISECONDS);

        // 正数冷却窗口应依赖自动过期，unLock 不应提前删除防重键
        repeatSubmitRedisTicket.unLock(SAMPLE_TICKET, intervalMs);
        verify(redisTemplate, never()).delete(SAMPLE_TICKET);
    }
}
