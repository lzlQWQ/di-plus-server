package com.diluxue.diplus.base.module.support.audit.security;

/**
 * 审计字段处理策略。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum AuditFieldPolicy {
    /** 完全忽略字段。 */
    IGNORE,
    /** 使用脱敏策略处理字段。 */
    MASK,
    /** 保留字段值，但仍受硬拒绝列表约束。 */
    PLAIN
}
