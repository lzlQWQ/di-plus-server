package com.diluxue.diplus.boot.module.business.performance.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;

/** 岗位绩效与工龄奖，金额与人员不记录明文。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("performance_rule")
public class PerformanceRuleEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 规则类型，参见 {@link PerformanceKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String kind;
    /** 岗位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String position;
    /** 绩效等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String grade;
    /** 工时起点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal minHours;
    /** 工时终点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal maxHours;
    /** 绩效基数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal baseAmount;
    /** 满一年奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal firstMoney;
    /** 逐年增加。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal nextMoney;
    /** 启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Boolean enabled;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 状态，参见 {@link PerformanceStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String status;
    /** 审核人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long approvedBy;
    /** 审核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;
    /** 并发版本。 */
    @Version
    private Integer version;
}
