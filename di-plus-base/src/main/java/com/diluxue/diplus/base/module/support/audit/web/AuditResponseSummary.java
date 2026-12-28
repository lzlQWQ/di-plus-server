package com.diluxue.diplus.base.module.support.audit.web;

import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.SanitizedContent;

/**
 * 响应序列化前提取的不可变业务摘要。
 *
 * @param ok 业务是否成功
 * @param code 业务响应码
 * @param message 面向用户的响应消息
 * @param dataSummary 受限数据摘要
 * @param truncated 消息或数据摘要是否被截断
 * @author Codex
 * @since 2026/08/30
 */
public record AuditResponseSummary(Boolean ok, Integer code, String message, String dataSummary, boolean truncated) {

    /**
     * 执行流程：在序列化操作日志前裁剪消息 -> 合并消息与数据的截断标识，保持摘要 JSON 完整。
     */
    public AuditResponseSummary {
        // 超长业务提示只在审计副本上限制，避免操作日志保留完整错误内容。
        SanitizedContent safeMessage = AuditContentSanitizer.auditMessage(message);
        // 使用同一份摘要同步错误日志和操作日志。
        message = safeMessage.value();
        // 任一部分被裁剪时提示审计人员。
        truncated = truncated || safeMessage.truncated();
    }
}
