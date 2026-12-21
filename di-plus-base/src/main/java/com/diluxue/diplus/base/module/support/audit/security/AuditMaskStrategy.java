package com.diluxue.diplus.base.module.support.audit.security;

/**
 * 审计字段脱敏策略。
 *
 * @author Codex
 * @since 2026/08/30
 */
@FunctionalInterface
public interface AuditMaskStrategy {

    /**
     * 将字段值转换为可审计的脱敏文本。
     *
     * @param fieldName 字段名称
     * @param value 原始文本
     * @return 脱敏后的文本
     */
    String mask(String fieldName, String value);
}
