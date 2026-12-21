package com.diluxue.diplus.base.module.support.audit.event;

import com.diluxue.diplus.base.module.support.audit.context.AuditContext;

/**
 * 登录生命周期审计事件。
 *
 * @param context 请求上下文
 * @param loginName 用户输入的账号，未知账号场景仍保留
 * @param loginResult 登录结果枚举值
 * @param authType 认证方式枚举值
 * @param failureCode 失败错误码
 * @param remark 失败或退出原因
 * @author Codex
 * @since 2026/08/30
 */
public record LoginAuditEventCommand(
        AuditContext context,
        String loginName,
        Integer loginResult,
        Integer authType,
        String failureCode,
        String remark) implements AuditEventCommand {

    @Override
    public AuditEventType eventType() {
        return AuditEventType.LOGIN;
    }
}
