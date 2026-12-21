package com.diluxue.diplus.base.module.support.audit.async;

import com.diluxue.diplus.base.module.support.audit.event.AuditEventCommand;

/**
 * 统一审计事件发布边界。
 *
 * @author Codex
 * @since 2026/08/30
 */
public interface AuditEventPublisher {

    /**
     * 非阻塞发布事件；方法只负责入队，不等待数据库写入。
     *
     * @param event 已完成上下文快照和安全清洗的事件
     */
    void publish(AuditEventCommand event);
}
