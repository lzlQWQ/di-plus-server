package com.diluxue.diplus.boot.module.business.srm.relation.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供货组合审批历次决定。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_relation_decision", autoResultMap = true)
public class RelationDecisionEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    @DataChangeLogFieldLabel("主键")
    private Long id;

    /** 变更单。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("变更单")
    private Long changeId;

    /** 当前节点序号。 */
    @DataChangeLogFieldLabel("当前节点序号")
    private Integer stage;

    /** 审批结果，见 {@link RelationStatus}。 */
    @DataChangeLogFieldLabel("审批结果")
    private RelationStatus decision;

    /** 审批意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("审批意见")
    private String opinion;
}
