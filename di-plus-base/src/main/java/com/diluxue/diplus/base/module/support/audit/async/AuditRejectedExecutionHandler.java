package com.diluxue.diplus.base.module.support.audit.async;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 审计任务拒绝处理器。
 *
 * <p>队列耗尽时只记录拒绝指标并丢弃任务，绝不让日志数据库写入回退到业务请求线程。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Slf4j
public class AuditRejectedExecutionHandler implements RejectedExecutionHandler {

    private final AtomicLong rejectedCount = new AtomicLong();

    /**
     * 拒绝任务并递增指标。
     *
     * @param runnable 被拒绝的任务
     * @param executor 当前执行器
     */
    @Override
    public void rejectedExecution(Runnable runnable, ThreadPoolExecutor executor) {
        long count = rejectedCount.incrementAndGet();
        log.warn("审计日志投递 - 队列已满, rejectedCount: {}", count);
    }

    /**
     * 返回累计拒绝数量。
     *
     * @return 拒绝任务数
     */
    public long getRejectedCount() {
        return rejectedCount.get();
    }
}
