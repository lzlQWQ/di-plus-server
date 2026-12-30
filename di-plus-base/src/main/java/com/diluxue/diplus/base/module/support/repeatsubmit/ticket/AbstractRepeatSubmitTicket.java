package com.diluxue.diplus.base.module.support.repeatsubmit.ticket;

import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;
import java.util.function.BiFunction;

/**
 * 凭证（用于校验重复提交的东西）
 *
 * @author lzl
 * @date 2026-08-19
 */
public abstract class AbstractRepeatSubmitTicket {

    /** 在途请求异常中止时的兜底过期秒数，Redis 和本地内存使用同一时限。 */
    protected static final long REQUEST_IN_FLIGHT_TTL_SECONDS = 60L;

    /** 由统一配置根据请求身份与可选记录主键计算防重凭证。 */
    private final BiFunction<HttpServletRequest, Long, String> generateTicketFunction;

    /**
     * 接收项目统一的防重键生成规则 -> 保留规则供每次请求使用。
     *
     * @param generateTicketFunction 由项目配置按请求和可选的单条修改目标生成凭证
     */
    protected AbstractRepeatSubmitTicket(BiFunction<HttpServletRequest, Long, String> generateTicketFunction) {
        this.generateTicketFunction = generateTicketFunction;
    }

    /**
     * 将请求和已绑定主键交给统一规则 -> 返回本次加锁和释放共用的凭证。
     *
     * @param request 当前 HTTP 请求
     * @param targetId 显式按记录防重时的主键，其他场景为空
     * @return 防重键，空串表示本次请求无需加锁
     */
    public String generateTicket(HttpServletRequest request, Long targetId) {
        // 统一在生成侧区分网页与开放平台，票据存储层不修改凭证。
        return this.generateTicketFunction.apply(request, targetId);
    }

    /**
     * 为本次调用生成独立持有标识 -> 尝试原子占位 -> 仅成功时返回本次持有的凭证。
     * 正间隔沿用原时间戳，冷却期内不主动释放。在途标识由服务端生成，不依赖请求号或时钟精度。
     *
     * @param ticket 统一生成的防重键
     * @param currentTimestamp 请求开始时的毫秒时间戳
     * @param intervalMilliSecond 注解配置的冷却毫秒数，零表示只拦截在途请求
     * @return 当前持有的凭证，已被其他请求占用时返回空
     */
    public final Attempt tryLock(String ticket, long currentTimestamp, long intervalMilliSecond) {
        // 保留冷却窗口的原值格式，只有需要主动释放的在途请求使用随机值。
        String value = intervalMilliSecond > 0 ? String.valueOf(currentTimestamp) : UUID.randomUUID().toString();
        // 每次都新建对象，避免同线程嵌套调用或相同毫秒内的两次请求共享释放凭证。
        Attempt attempt = new Attempt(ticket, currentTimestamp, intervalMilliSecond, value);
        // 占位失败时不将释放凭证交给调用者。
        return occupy(attempt) ? attempt : null;
    }

    /**
     * 原子检查并占用防重键，已有有效占位时保留原持有者。
     *
     * @param attempt 本次请求生成的候选凭证
     * @return 仅本次成功取得占位时返回真
     */
    protected abstract boolean occupy(Attempt attempt);

    /**
     * 请求结束时只释放仍属于本次调用的在途占位，冷却窗口等待自然过期。
     *
     * @param attempt 成功占位时返回的凭证
     */
    public abstract void unLock(Attempt attempt);

    /**
     * 一次调用持有的不可变凭证，避免释放时重新读取可能变化的请求上下文。
     *
     * @param ticket 统一防重键
     * @param currentTimestamp 请求开始时间，供内存实现计算占位是否到期
     * @param intervalMilliSecond 原注解的冷却毫秒数
     * @param value 在途请求的独立持有标识或冷却窗口的原时间戳
     * @author DiPlus
     * @since 2026/12/30
     */
    public record Attempt(String ticket, long currentTimestamp, long intervalMilliSecond, String value) {
    }

}
