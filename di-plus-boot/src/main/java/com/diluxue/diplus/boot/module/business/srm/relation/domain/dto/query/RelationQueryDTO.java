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
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import jakarta.validation.constraints.Size;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 组合台账查询。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmRelation", value = {"primaryFlag", "cooperationState", "enabled", "formalTime", "stateTime", "removedTime", "createTime", "updateTime"})
public class RelationQueryDTO extends ExtensionQuery {

    /** 往来单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long archiveId;

    /** 供货分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long categoryId;

    /** 维护人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long ownerId;

    /** 有效关联。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean enabled;

    /** 主要分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean primaryFlag;

    /** 合作状态，见 {@link CooperationState}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private CooperationState cooperationState;

    /** 主档名称或编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120)
    private String keyword;

    /** 生效等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120)
    private String effectiveGrade;

    /** 待评中心。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120)
    private String center;

    /** 白名单绑定表头 -> 应用筛选和排序 -> 用主键保证分页稳定。 */
    public LambdaQueryWrapper<RelationEntity> toWrapper() {
        // 表头仅开放登记字段，不使用客户端列名拼接 SQL。
        Map<String, SFunction<RelationEntity, ?>> columns = Map.ofEntries(
                Map.entry("primaryFlag", RelationEntity::getPrimaryFlag),
                Map.entry("cooperationState", RelationEntity::getCooperationState),
                Map.entry("enabled", RelationEntity::getEnabled),
                Map.entry("formalTime", RelationEntity::getFormalTime),
                Map.entry("stateTime", RelationEntity::getStateTime),
                Map.entry("removedTime", RelationEntity::getRemovedTime),
                Map.entry("createTime", RelationEntity::getCreateTime),
                Map.entry("updateTime", RelationEntity::getUpdateTime));
        // 调用公共分页校验，未授权条件由业务入口拒绝。
        return PageUtil.applyHeaders(this, Wrappers.lambdaQuery(RelationEntity.class), columns)
                .orderByDesc(RelationEntity::getCreateTime, RelationEntity::getId);
    }
}
