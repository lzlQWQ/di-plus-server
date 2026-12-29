package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 生产订单周期节点，业务数据冻结在本单，不随来源档案变化。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("trade_order_milestone")
public class ProductionMilestoneEntity extends ProductionSnapshotEntity {
    /** 节点名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String nodeName;

    /** 计划日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate plannedDate;

    /** 实际日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate actualDate;

    /** 单件工时（分钟）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer workMinutes;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
}
