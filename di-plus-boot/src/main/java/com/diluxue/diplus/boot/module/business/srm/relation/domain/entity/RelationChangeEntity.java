package com.diluxue.diplus.boot.module.business.srm.relation.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供货组合申请。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_relation_change", autoResultMap = true)
public class RelationChangeEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    @DataChangeLogFieldLabel("主键")
    private Long id;

    /** 往来单位。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("往来单位")
    private Long archiveId;

    /** 发起部门。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("发起部门")
    private Long departmentId;

    /** 供货组合。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("供货组合")
    private Long relationId;

    /** 申请分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "category_ids", typeHandler = LongJsonListTypeHandler.class)
    @DataChangeLogFieldLabel("申请分类")
    private List<Long> categoryIds;

    /** 供货路径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("供货路径")
    private String categoryPath;

    /** 变更类型，见 {@link RelationAction}。 */
    @DataChangeLogFieldLabel("变更类型")
    private RelationAction action;

    /** 申请状态，见 {@link RelationStatus}。 */
    @DataChangeLogFieldLabel("申请状态")
    private RelationStatus status;

    /** 原合作状态，见 {@link CooperationState}。 */
    @DataChangeLogFieldLabel("原合作状态")
    private CooperationState previousState;

    /** 申请状态值，见 {@link CooperationState}。 */
    @DataChangeLogFieldLabel("申请状态值")
    private CooperationState targetState;

    /** 原维护人。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("原维护人")
    private Long previousOwnerId;

    /** 新维护人。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("新维护人")
    private Long targetOwnerId;

    /** 替代主要组合。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("替代主要组合")
    private Long replacementId;

    /** 替代分类路径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("替代分类路径")
    private String replacementPath;

    /** 申请原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("申请原因")
    private String reason;

    /** 申请附件。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("申请附件")
    private Long attachmentId;

    /** 审批意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("审批意见")
    private String opinion;

    /** 当前审批人。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("当前审批人")
    private Long approverId;

    /** 关联业务影响。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("关联业务影响")
    private String impact;

    /** 申请时的组合版本。 */
    @DataChangeLogFieldLabel("申请时的组合版本")
    private Integer relationVersion;

    /** 审批节点人员。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "route", typeHandler = LongJsonListTypeHandler.class)
    @DataChangeLogFieldLabel("审批节点人员")
    private List<Long> route;

    /** 当前节点序号。 */
    @DataChangeLogFieldLabel("当前节点序号")
    private Integer stage;

    /** 申请时的主要组合。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("申请时的主要组合")
    private Long primaryId;

    /** 当前主要组合版本。 */
    @DataChangeLogFieldLabel("当前主要组合版本")
    private Integer primaryVersion;

    /** 并发版本号。 */
    @DataChangeLogFieldLabel("并发版本号")
    private Integer version;

    /** 申请单号。 */
    @DataChangeLogFieldLabel("申请单号")
    private String number;
}
