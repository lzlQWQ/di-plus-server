package com.diluxue.diplus.base.module.support.audit.security;

/**
 * 通用审计脱敏策略，保留首尾少量字符以便人工核对。
 *
 * @author Codex
 * @since 2026/08/30
 */
public class DefaultAuditMaskStrategy implements AuditMaskStrategy {

    /**
     * 对手机号、证件号、银行卡号等文本执行中间掩码。
     *
     * @param fieldName 字段名称
     * @param value 原始文本
     * @return 脱敏文本
     */
    @Override
    public String mask(String fieldName, String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        int prefix = Math.min(3, value.length() / 3);
        int suffix = Math.min(2, value.length() - prefix);
        return value.substring(0, prefix) + "****" + value.substring(value.length() - suffix);
    }
}
