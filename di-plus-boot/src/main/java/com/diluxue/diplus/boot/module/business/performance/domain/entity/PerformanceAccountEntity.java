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

/** 绩效与额外奖励，金额与人员不记录明文。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("performance_account")
public class PerformanceAccountEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 核算单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 核算类型，参见 {@link PerformanceKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String kind;
    /** 来源任务。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long taskId;
    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String productionNo;
    /** 完成时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime completedAt;
    /** 员工。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long employeeId;
    /** 岗位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String position;
    /** 核算月份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String period;
    /** 同一月份内的奖励期次，节点绩效不填。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer bonusTerm;
    /** 款号工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal hours;
    /** 绩效等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String grade;
    /** 绩效基数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal baseAmount;
    /** 订单类别比例。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal classRate;
    /** 调整比例。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal adjustRate;
    /** 关单原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String closeReason;
    /** 计入工龄奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Boolean includeTenure;
    /** 整年工龄。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer tenureYears;
    /** 工龄奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal tenureAmount;
    /** 培训天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer trainingBonusDays;
    /** 夜班天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer nightSubsidyDays;
    /** 报餐次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer mealOrders;
    /** 用餐次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer mealUses;
    /** E级技术奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal technicalAward;
    /** 责任奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal responsibilityBonus;
    /** 绩效奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal performanceBonus;
    /** 水电费。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal waterElec;
    /** 特殊加款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal otherAddPrice;
    /** 加款说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String otherAddDesc;
    /** 特殊减款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal otherReducePrice;
    /** 减款说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String otherReduceDesc;
    /** 社保。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal socialSecurity;
    /** 实得金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal actualAmount;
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
    /** 适用规则。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long ruleId;
    /** 适用规则版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer ruleVersion;
    /** 生产款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long itemId;
    /** 建档部门。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long departmentId;
    /** 并发版本。 */
    @Version
    private Integer version;
}
