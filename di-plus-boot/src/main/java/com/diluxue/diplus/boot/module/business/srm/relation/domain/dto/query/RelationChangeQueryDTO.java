package com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 组合申请查询。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmRelationChange", value = {"action", "status", "reason", "createTime", "updateTime"})
public class RelationChangeQueryDTO extends ExtensionQuery {

    /** 往来单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long archiveId;

    /** 供货组合。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long relationId;

    /** 变更类型，见 {@link RelationAction}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private RelationAction action;

    /** 申请状态，见 {@link RelationStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private RelationStatus status;

    /** 仅待我审批。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean mine;

    /** 白名单绑定表头 -> 应用筛选和排序 -> 用主键保证分页稳定。 */
    public LambdaQueryWrapper<RelationChangeEntity> toWrapper() {
        // 表头仅开放登记字段，不使用客户端列名拼接 SQL。
        Map<String, SFunction<RelationChangeEntity, ?>> columns = Map.ofEntries(
                Map.entry("action", RelationChangeEntity::getAction),
                Map.entry("status", RelationChangeEntity::getStatus),
                Map.entry("reason", RelationChangeEntity::getReason),
                Map.entry("createTime", RelationChangeEntity::getCreateTime),
                Map.entry("updateTime", RelationChangeEntity::getUpdateTime));
        // 调用公共分页校验，未授权条件由业务入口拒绝。
        return PageUtil.applyHeaders(this, Wrappers.lambdaQuery(RelationChangeEntity.class), columns)
                .orderByDesc(RelationChangeEntity::getCreateTime, RelationChangeEntity::getId);
    }
}
