package com.diluxue.diplus.base.module.support.audit.event;

import com.diluxue.diplus.base.module.support.audit.context.AuditContext;

/**
 * 统一接口错误审计事件。
 *
 * @param context 请求上下文
 * @param module 业务模块
 * @param operation 接口操作说明
 * @param url 实际请求地址
 * @param routePath 路由模板
 * @param method HTTP 方法
 * @param handler Controller 处理器
 * @param param 安全处理后的请求摘要
 * @param responseCode 业务错误码
 * @param responseMessage 面向用户的错误信息
 * @param httpStatus HTTP 状态码
 * @param errorType 错误分类值
 * @param errorLevel 错误级别值
 * @param exceptionClass 异常类名
 * @param exceptionMessage 清洗后的异常消息
 * @param exceptionFingerprint 异常指纹
 * @param stackTrace 受限堆栈
 * @param durationMs 失败耗时毫秒
 * @author Codex
 * @since 2026/08/30
 */
public record ErrorAuditEventCommand(
        AuditContext context,
        String module,
        String operation,
        String url,
        String routePath,
        String method,
        String handler,
        String param,
        String responseCode,
        String responseMessage,
        Integer httpStatus,
        Integer errorType,
        Integer errorLevel,
        String exceptionClass,
        String exceptionMessage,
        String exceptionFingerprint,
        String stackTrace,
        long durationMs) implements AuditEventCommand {

    @Override
    public AuditEventType eventType() {
        return AuditEventType.ERROR;
    }
}
