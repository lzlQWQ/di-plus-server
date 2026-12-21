package com.diluxue.diplus.base.module.support.audit.web;

/**
 * 响应序列化前提取的不可变业务摘要。
 *
 * @param ok 业务是否成功
 * @param code 业务响应码
 * @param message 面向用户的响应消息
 * @param dataSummary 受限数据摘要
 * @param truncated 数据摘要是否被截断
 * @author Codex
 * @since 2026/08/30
 */
public record AuditResponseSummary(Boolean ok, Integer code, String message, String dataSummary, boolean truncated) {
}
