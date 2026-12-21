package com.diluxue.diplus.base.module.support.audit.event;

/**
 * 审计事件类型。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum AuditEventType {
    /** 登录生命周期事件。 */
    LOGIN,
    /** 已认证接口操作事件。 */
    OPERATE,
    /** 接口错误事件。 */
    ERROR,
    /** 数据字段变更事件。 */
    DATA_CHANGE
}
