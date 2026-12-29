package com.diluxue.diplus.boot.module.business.srm.score.domain.entity;

import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreKind;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreStatus;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 评分申请。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_score_application", autoResultMap = true)
public class SrmScoreApplicationEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @DataChangeLogFieldLabel("主键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;

    /** 供货组合。 */
    @DataChangeLogFieldLabel("供货组合")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long relationId;

    /** 往来单位。 */
    @DataChangeLogFieldLabel("往来单位")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long archiveId;

    /** 供方名称。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("供方名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String archiveName;

    /** 分类路径。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("分类路径")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String categoryName;

    /** 申请编号。 */
    @DataChangeLogFieldLabel("申请编号")
    private String applicationNo;

    /** 申请部门。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("申请部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String departmentName;

    /** 规则版本。 */
    @DataChangeLogFieldLabel("规则版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long ruleId;

    /** 评分中心，见 {@link SrmScoreCenter}。 */
    @DataChangeLogFieldLabel("评分中心")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String center;

    /** 本中心原版本。 */
    @DataChangeLogFieldLabel("本中心原版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer centerVersion;

    /** 对方中心原版本。 */
    @DataChangeLogFieldLabel("对方中心原版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer otherVersion;

    /** 评价备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("评价备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 申请状态，见 {@link SrmScoreStatus}。 */
    @DataChangeLogFieldLabel("申请状态")
    private String status;

    /** 办理意见。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("办理意见")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String opinion;

    /** 开发分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("开发分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal devScore;

    /** 供应链分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("供应链分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal supplyScore;

    /** 综合分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("综合分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal totalScore;

    /** 生效等级，见 {@link SrmGradeEnum}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("生效等级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String effectiveGrade;

    /** 办理时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("办理时间")
    private LocalDateTime decisionTime;

    /** 申请类型，见 {@link SrmScoreKind}。 */
    @DataChangeLogFieldLabel("申请类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String applicationType;

    /** 提交时结果版本。 */
    @DataChangeLogFieldLabel("提交时结果版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer scoreVersion;

    /** 版本。 */
    @DataChangeLogFieldLabel("版本")
    private Integer version;

    /** 指派负责人。 */
    @DataChangeLogFieldLabel("指派负责人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long approverId;

    /** 申请部门。 */
    @DataChangeLogFieldLabel("申请部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long departmentId;

    /** 办理人。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("办理人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long decisionBy;
}
