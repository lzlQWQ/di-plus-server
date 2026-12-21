package com.diluxue.diplus.base.module.support.audit.security;

/**
 * 审计内容脱敏模式。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum AuditSanitizationMode {
    /** 操作日志、错误日志等默认模式，按需求保留普通个人信息。 */
    DEFAULT,
    /** 数据变更日志模式，手机号、证件号、银行卡和地址默认脱敏。 */
    DATA_CHANGE
}
