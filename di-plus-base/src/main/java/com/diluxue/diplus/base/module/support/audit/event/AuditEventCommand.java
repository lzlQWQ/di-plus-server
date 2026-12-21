package com.diluxue.diplus.base.module.support.audit.event;

import com.diluxue.diplus.base.module.support.audit.context.AuditContext;

/**
 * 四类审计事件的类型化、不可变发布协议。
 *
 * @author Codex
 * @since 2026/08/30
 */
public interface AuditEventCommand {

    /**
     * 返回事件上下文快照。
     *
     * @return 不可变审计上下文
     */
    AuditContext context();

    /**
     * 返回事件类型。
     *
     * @return 事件类型
     */
    AuditEventType eventType();
}
