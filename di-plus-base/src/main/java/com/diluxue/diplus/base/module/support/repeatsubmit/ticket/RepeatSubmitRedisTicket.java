package com.diluxue.diplus.base.module.support.repeatsubmit.ticket;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * 凭证（redis实现）
 *
 * @author lzl
 * @date 2026-08-19
 */
public class RepeatSubmitRedisTicket extends AbstractRepeatSubmitTicket {

    /**
     * 间隔为 0 的在途请求防重标记兜底过期时间（秒），防止进程异常崩溃导致标记永久残留。
     */
    private static final long REQUEST_IN_FLIGHT_TTL_SECONDS = 60L;

    private final RedisTemplate<String, Object> redisTemplate;

    public RepeatSubmitRedisTicket(RedisTemplate<String, Object> redisTemplate,
                                   Function<HttpServletRequest, String> ticketFunction) {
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
     * @param ticket              统一规范的防重提交 Redis 凭证键
     * @param currentTimestamp    当前请求时间戳（毫秒）
     * @param intervalMilliSecond 注解配置的防重间隔时间（毫秒），0 表示请求处理期间互斥
     * @return true 表示加锁成功允许继续执行，false 表示命中重复提交
     */
    @Override
    public boolean tryLock(String ticket, Long currentTimestamp, Long intervalMilliSecond) {
        if (intervalMilliSecond > 0) {
            // 按注解指定的毫秒级冷却窗口占位，窗口内拦截同一用户的重复请求
            return Boolean.TRUE.equals(redisTemplate.opsForValue()
                    .setIfAbsent(ticket, String.valueOf(currentTimestamp), intervalMilliSecond, TimeUnit.MILLISECONDS));
        } else {
            // 间隔为 0 时设置 60 秒兜底过期，正常结束由 unLock 释放，避免进程崩溃遗留永久防重标记
            return Boolean.TRUE.equals(redisTemplate.opsForValue()
                    .setIfAbsent(ticket, String.valueOf(currentTimestamp), REQUEST_IN_FLIGHT_TTL_SECONDS, TimeUnit.SECONDS));
        }
    }

    /**
     * 请求结束后按间隔策略释放防重凭证。
     *
     * 执行流程：步骤一 -> 判断间隔时间是否大于 0 ->
     * 若间隔大于 0，则等待冷却窗口自然过期，不主动删除；
     * 若间隔为 0，则主动删除在途请求防重标记，允许下一次提交。
     *
     * @param ticket              统一规范的防重提交 Redis 凭证键
     * @param intervalMilliSecond 注解配置的防重间隔时间（毫秒）
     */
    @Override
    public void unLock(String ticket, Long intervalMilliSecond) {
        if (intervalMilliSecond > 0) {
            return;
        }
        // 间隔为 0 的在途请求正常结束后立即清除防重标记，60 秒 TTL 仅作崩溃兜底
        redisTemplate.delete(ticket);
    }

}
