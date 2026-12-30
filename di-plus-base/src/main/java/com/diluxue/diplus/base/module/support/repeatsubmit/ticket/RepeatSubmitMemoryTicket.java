package com.diluxue.diplus.base.module.support.repeatsubmit.ticket;

import jakarta.servlet.http.HttpServletRequest;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

/**
 * 凭证（内存实现）
 *
 * @author lzl
 * @date 2026-08-19
 */
public class RepeatSubmitMemoryTicket extends AbstractRepeatSubmitTicket {

    /** 原子更新同键持有者，避免额外的字符串驻留池长期保留已释放的员工主键。 */
    private final ConcurrentMap<String, Attempt> ticketMap = new ConcurrentHashMap<>();

    /**
     * 接收凭证规则 -> 在本进程以统一作用范围判断重复提交。
     *
     * @param ticketFunction 按身份和可选目标生成凭证的统一规则
     */
    public RepeatSubmitMemoryTicket(BiFunction<HttpServletRequest, Long, String> ticketFunction) {
        // 与 Redis 票据共用相同的键生成约定。
        super(ticketFunction);
    }

    /**
     * 原子检查当前占位 -> 未占用或已过期时替换 -> 仅本次生成的对象成为持有者时允许进入。
     * 冷却窗口按配置间隔判断，在途请求沿用 Redis 的兜底时间，无后台清理任务。
     *
     * @param attempt 当前调用新建的凭证
     * @return 是否由本次调用取得占位
     */
    @Override
    protected boolean occupy(Attempt attempt) {
        // 同一个键的到期判断和替换必须在一次原子操作内完成。
        Attempt owner = ticketMap.compute(attempt.ticket(), (key, current) -> {
            // 尚未占位或已主动释放时，直接由本次调用持有。
            if (current == null) {
                return attempt;
            }
            // 按当前持有者原来的窗口判断过期时间，后来的请求不能缩短其保护期。
            long ttlMillis = current.intervalMilliSecond() > 0 ? current.intervalMilliSecond()
                    : TimeUnit.SECONDS.toMillis(REQUEST_IN_FLIGHT_TTL_SECONDS);
            // 到期后首次重入可直接取得占位，未到期则保留原凭证。
            return attempt.currentTimestamp() - current.currentTimestamp() >= ttlMillis ? attempt : current;
        });
        // 每次占位使用独立对象，即使同毫秒内重入也能区分实际持有者。
        return owner == attempt;
    }

    /**
     * 正间隔等待窗口到期 -> 在途请求只移除与本次凭证一致的占位。
     *
     * @param attempt 成功取得占位时的原凭证
     */
    @Override
    public void unLock(Attempt attempt) {
        // 冷却窗口保持有效，等待后续请求按时间判断。
        if (attempt.intervalMilliSecond() > 0) {
            return;
        }
        // 避免延迟返回的请求删除同一键上后来取得的占位。
        ticketMap.remove(attempt.ticket(), attempt);
    }


}
