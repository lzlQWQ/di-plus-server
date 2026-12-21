package com.diluxue.diplus.base.module.support.audit.security;

/**
 * 安全处理后的文本及长度状态。
 *
 * @param value 处理后的文本
 * @param truncated 是否因长度上限被截断
 * @author Codex
 * @since 2026/08/30
 */
public record SanitizedContent(String value, boolean truncated) {
}
