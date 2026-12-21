package com.diluxue.diplus.base.module.support.audit.event;

import com.diluxue.diplus.base.module.support.audit.context.AuditContext;

/**
 * 已认证 HTTP 接口操作审计事件。
 *
 * @param context 请求上下文
 * @param module 业务模块
 * @param content 业务操作说明
 * @param url 实际请求地址
 * @param routePath 路由模板
 * @param method HTTP 方法
 * @param handler Controller 处理器
 * @param param 安全处理后的请求摘要
 * @param response 安全处理后的响应摘要
 * @param responseCode 业务响应码
 * @param httpStatus HTTP 状态码
 * @param successFlag 是否成功
 * @param failReason 失败摘要
 * @param durationMs 耗时毫秒
 * @author Codex
 * @since 2026/08/30
 */
public record OperateAuditEventCommand(
        AuditContext context,
        String module,
        String content,
        String url,
        String routePath,
        String method,
        String handler,
        String param,
        String response,
        String responseCode,
        Integer httpStatus,
        boolean successFlag,
        String failReason,
        long durationMs) implements AuditEventCommand {

    @Override
    public AuditEventType eventType() {
        return AuditEventType.OPERATE;
    }
}
