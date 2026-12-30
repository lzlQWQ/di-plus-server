package com.diluxue.diplus.base.module.support.repeatsubmit.ticket;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.RepeatSubmitConfig;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.base.module.support.repeatsubmit.ticket.AbstractRepeatSubmitTicket.Attempt;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * RepeatSubmitRedisTicket 防重提交票据加解锁与兜底过期时间离线单元测试。
 *
 * @author lzl
 * @since 2026/11/28
 */
class RepeatSubmitRedisTicketTest {

    /** 绑定网页身份 -> 验证目标缺失时仍按路径互斥 -> 仅已认证的应用按请求号隔离。 */
    @Test
    void distinguishConcurrentApiWritesWithoutChangingWebTickets() {
        // 使用实际配置决定网页与开放平台的凭证范围。
        var config = new RepeatSubmitConfig();
        // 拦截交给统一 Redis 服务的业务后缀。
        var redis = mock(RedisService.class);
        ReflectionTestUtils.setField(config, "redisService", redis);
        // 客户端填写请求头不能自行切换为开放应用身份。
        var request = mock(HttpServletRequest.class);
        // 同一操作者先通过网页提交，再模拟经网关授权的应用。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(101L);
        when(request.getMethod()).thenReturn("PUT");
        when(request.getServletPath()).thenReturn("/admin/order");
        when(request.getHeader("X-Request-Id")).thenReturn("order-A", "order-B");
        try {
            // 普通网页请求只绑定用户。
            RequestUtil.setRequestUser(user);
            // 空目标、无效主键及非修改请求均保留原来的路径占位。
            ReflectionTestUtils.invokeMethod(config, "ticket", request, (Long) null);
            ReflectionTestUtils.invokeMethod(config, "ticket", request, 0L);
            ReflectionTestUtils.invokeMethod(config, "ticket", request, -1L);
            when(request.getMethod()).thenReturn("POST");
            ReflectionTestUtils.invokeMethod(config, "ticket", request, 12L);
            verify(redis, times(4)).generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, "101:/admin/order");
            // 应用使用已认证账号和已占号的请求号，即使存在单条修改目标也不按网页划分。
            when(request.getMethod()).thenReturn("PUT");
            RequestUtil.setOpenAccount(205L);
            ReflectionTestUtils.invokeMethod(config, "ticket", request, 12L);
            ReflectionTestUtils.invokeMethod(config, "ticket", request, 12L);
            verify(redis).generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, "api:205:order-A");
            verify(redis).generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, "api:205:order-B");
        } finally {
            // 用例结束后清理网页和开放应用身份。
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
        repeatSubmitRedisTicket = new RepeatSubmitRedisTicket(redisTemplate, (request, targetId) -> SAMPLE_TICKET);
    }

    /** 首次占位 -> 拒绝重入 -> 模拟 Redis 到期和重占 -> 旧请求不得释放新锁 -> 新请求可正常释放。 */
    @Test
    @SuppressWarnings("unchecked")
    void expiredOwnerCannotReleaseReacquiredTicket() {
        // 只接受带兜底过期时间的原子占位，模拟 Redis 在途键值。
        Map<String, String> stored = new HashMap<>();
        when(valueOperations.setIfAbsent(eq(SAMPLE_TICKET), anyString(),
                eq(EXPECTED_IN_FLIGHT_TTL_SECONDS), eq(TimeUnit.SECONDS)))
                .thenAnswer(call -> stored.putIfAbsent(SAMPLE_TICKET, call.getArgument(1, String.class)) == null);
        // 核对 Lua 使用同一个键和绑定值进行条件删除，离线模拟 Redis 的原子返回值。
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of(SAMPLE_TICKET)), anyString()))
                .thenAnswer(call -> {
                    // 只允许持有者一致时执行删除，不能读出后再由客户端单独删除。
                    String script = call.getArgument(0, RedisScript.class).getScriptAsString();
                    assertTrue(script.contains("if redis.call('GET', KEYS[1]) == ARGV[1] then"));
                    assertTrue(script.contains("return redis.call('DEL', KEYS[1])"));
                    return stored.remove(SAMPLE_TICKET, call.getArgument(2, String.class)) ? 1L : 0L;
                });

        // 首个请求取得持有凭证，未释放时同一目标拒绝重入。
        Attempt first = repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, 0L);
        assertNotNull(first);
        assertEquals(first.value(), stored.get(SAMPLE_TICKET));
        assertNull(repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, 0L));
        // 模拟 Redis 键先过期，再刻意沿用相同客户端时间戳，排除单纯用毫秒时间判定持有者。
        stored.remove(SAMPLE_TICKET);
        Attempt second = repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, 0L);
        assertNotNull(second);
        assertNotEquals(first.value(), second.value());
        // 首次请求延迟返回时，新请求的占位仍然有效。
        repeatSubmitRedisTicket.unLock(first);
        assertEquals(second.value(), stored.get(SAMPLE_TICKET));
        assertNull(repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, 0L));
        // 新持有者可立即释放，重复释放和已过期的旧释放均无副作用。
        repeatSubmitRedisTicket.unLock(second);
        repeatSubmitRedisTicket.unLock(second);
        assertTrue(stored.isEmpty());
        assertNotNull(repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, 0L));
        // 校验全部占位使用 60 秒兜底，不存在无条件删除或永久写入。
        verify(valueOperations, times(5)).setIfAbsent(eq(SAMPLE_TICKET), anyString(),
                eq(EXPECTED_IN_FLIGHT_TTL_SECONDS), eq(TimeUnit.SECONDS));
        verify(valueOperations, never()).setIfAbsent(eq(SAMPLE_TICKET), anyString());
        verify(redisTemplate, never()).delete(SAMPLE_TICKET);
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
        Attempt attempt = repeatSubmitRedisTicket.tryLock(SAMPLE_TICKET, SAMPLE_TIMESTAMP, intervalMs);
        assertNotNull(attempt);
        verify(valueOperations).setIfAbsent(
                SAMPLE_TICKET,
                String.valueOf(SAMPLE_TIMESTAMP),
                intervalMs,
                TimeUnit.MILLISECONDS);

        // 正数冷却窗口应依赖自动过期，unLock 不应提前删除防重键
        repeatSubmitRedisTicket.unLock(attempt);
        verify(redisTemplate).opsForValue();
        verifyNoMoreInteractions(redisTemplate);
    }
}
