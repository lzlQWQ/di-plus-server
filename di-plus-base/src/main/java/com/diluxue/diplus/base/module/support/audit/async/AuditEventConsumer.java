package com.diluxue.diplus.base.module.support.audit.async;

import com.diluxue.diplus.base.module.support.audit.event.AuditEventCommand;

/**
 * 审计事件持久化消费者。
 *
 * @author Codex
 * @since 2026/08/30
 */
@FunctionalInterface
public interface AuditEventConsumer {

    /**
     * 在异步线程中消费不可变审计事件。
     *
     * @param event 待消费事件
     */
    void consume(AuditEventCommand event);
}
