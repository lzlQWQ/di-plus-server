package com.diluxue.diplus.base.module.support.audit.context;

/**
 * 当前请求审计上下文的轻量线程持有器。
 *
 * <p>持有器只服务于同步 Web 采集阶段；发布到异步队列前必须复制为 {@link AuditContext}，
 * 请求结束时由过滤器清理。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
public final class AuditContextHolder {

    private static final ThreadLocal<AuditContext> CONTEXT = new ThreadLocal<>();

    private AuditContextHolder() {
    }

    /**
     * 设置当前请求的上下文。
     *
     * @param context 已完成安全快照的上下文
     */
    public static void set(AuditContext context) {
        CONTEXT.set(context);
    }

    /**
     * 获取当前线程上下文。
     *
     * @return 当前上下文，没有时返回 {@code null}
     */
    public static AuditContext get() {
        return CONTEXT.get();
    }

    /**
     * 清理当前线程上下文，避免线程池复用造成串线。
     */
    public static void clear() {
        CONTEXT.remove();
    }
}
