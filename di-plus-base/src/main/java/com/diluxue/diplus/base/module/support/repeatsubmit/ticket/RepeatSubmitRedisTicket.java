package com.diluxue.diplus.base.module.support.repeatsubmit.ticket;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

/**
 * 凭证（redis实现）
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class RepeatSubmitRedisTicket extends AbstractRepeatSubmitTicket {

    /**
     * 由 Redis 单次原子执行持有标识检查和删除，防止旧请求超时后误删新持有者。
     * 键已过期或持有者不一致时不写入，也不刷新当前过期时间。
     */
    private static final DefaultRedisScript<Long> RELEASE_IF_OWNER = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 绑定统一凭证规则 -> 使用原 Redis 模板执行占位和释放。
     *
     * @param redisTemplate 存放在途请求标记的模板
     * @param ticketFunction 按身份和可选目标生成凭证的统一规则
     */
    public RepeatSubmitRedisTicket(RedisTemplate<String, Object> redisTemplate,
                                   BiFunction<HttpServletRequest, Long, String> ticketFunction) {
        // 交给父类生成键，保留原有过期和删除策略。
        super(ticketFunction);
        this.redisTemplate = redisTemplate;
    }

    /**
     * 尝试为当前请求凭证加锁，防止同一用户在防重窗口或请求处理期间重复提交。
     *
     * 执行流程：步骤一 -> 判断间隔时间是否大于 0 ->
     * 若间隔大于 0，则按毫秒级冷却窗口写入 Redis 防重标记；
     * 若间隔为 0，则写入带 60 秒兜底过期时间的在途请求标记（正常结束由 unLock 主动删除）->
     * 步骤二 -> 返回是否成功占位。
     *
     * @param attempt 包含本次独立持有标识或冷却时间戳的凭证
     * @return true 表示加锁成功允许继续执行，false 表示命中重复提交
     */
    @Override
    protected boolean occupy(Attempt attempt) {
        // 正间隔继续使用原毫秒窗口，写入值仍为时间戳。
        if (attempt.intervalMilliSecond() > 0) {
            // 按注解指定的毫秒级冷却窗口占位，窗口内拦截同一用户的重复请求
            return Boolean.TRUE.equals(redisTemplate.opsForValue()
                    .setIfAbsent(attempt.ticket(), attempt.value(), attempt.intervalMilliSecond(), TimeUnit.MILLISECONDS));
        }
        // 在途请求持有独立标识，进程崩溃时仍由 60 秒 TTL 兜底。
        return Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(attempt.ticket(), attempt.value(), REQUEST_IN_FLIGHT_TTL_SECONDS, TimeUnit.SECONDS));
    }

    /**
     * 请求结束后按间隔策略释放防重凭证。
     *
     * 执行流程：步骤一 -> 判断间隔时间是否大于 0 ->
     * 若间隔大于 0，则等待冷却窗口自然过期，不主动删除；
     * 若间隔为 0，则原子比较并删除自己的占位，旧请求过期或被替换时不操作。
     * 仅释放阶段的 Redis 访问异常交由原过期时间兜底，保留已完成的业务返回值或原异常。
     *
     * @param attempt 成功占位时的凭证，包括当时的键和持有标识
     */
    @Override
    public void unLock(Attempt attempt) {
        // 冷却窗口由 Redis 自然到期，禁止提前删除。
        if (attempt.intervalMilliSecond() > 0) {
            return;
        }
        try {
            // 使用占位时同一模板及值序列化器传递脚本参数，保证逐字节比较一致。
            redisTemplate.execute(RELEASE_IF_OWNER, List.of(attempt.ticket()), attempt.value());
        } catch (DataAccessException ignored) {
            // 不记录键、持有标识或连接异常原文，不重试删除，避免覆盖已完成的业务结果。
            log.warn("防重标记释放时 Redis 访问失败，未释放的标记将按原过期时间清除。");
        }
    }

}
