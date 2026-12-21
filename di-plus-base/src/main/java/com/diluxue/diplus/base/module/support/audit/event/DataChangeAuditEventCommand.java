package com.diluxue.diplus.base.module.support.audit.event;

import com.diluxue.diplus.base.module.support.audit.context.AuditContext;

import java.util.List;

/**
 * 字段级数据变更审计事件。
 *
 * @param context 请求上下文
 * @param targetDataId 被变更数据标识
 * @param businessType 业务类型枚举值
 * @param changeAction 新增、修改或删除值
 * @param sourceType 操作者来源
 * @param targetDataName 数据名称快照
 * @param operation 业务操作名称
 * @param url 来源接口
 * @param routePath 路由模板
 * @param method HTTP 方法
 * @param handler Controller 处理器
 * @param changeSummary 列表摘要
 * @param fields 字段差异列表
 * @param beforeData 历史兼容的变更前快照
 * @param afterData 历史兼容的变更后快照
 * @param extensionData 扩展内容
 * @author Codex
 * @since 2026/08/30
 */
public record DataChangeAuditEventCommand(
        AuditContext context,
        Long targetDataId,
        Integer businessType,
        Integer changeAction,
        Integer sourceType,
        String targetDataName,
        String operation,
        String url,
        String routePath,
        String method,
        String handler,
        String changeSummary,
        List<AuditFieldChange> fields,
        String beforeData,
        String afterData,
        String extensionData) implements AuditEventCommand {

    public DataChangeAuditEventCommand {
        fields = fields == null ? List.of() : List.copyOf(fields);
    }

    /** 兼容无历史快照的新结构化事件构造。 */
    public DataChangeAuditEventCommand(AuditContext context, Long targetDataId, Integer businessType,
                                       Integer changeAction, Integer sourceType, String targetDataName,
                                       String operation, String url, String routePath, String method,
                                       String handler, String changeSummary, List<AuditFieldChange> fields) {
        this(context, targetDataId, businessType, changeAction, sourceType, targetDataName, operation,
                url, routePath, method, handler, changeSummary, fields, null, null, null);
    }

    @Override
    public AuditEventType eventType() {
        return AuditEventType.DATA_CHANGE;
    }
}
