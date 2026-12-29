package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 生产订单周期节点，业务数据冻结在本单，不随来源档案变化（不映射虚拟生成列 active_workflow_row_id）。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("trade_order_milestone")
public class ProductionMilestoneEntity extends ProductionSnapshotEntity {

    /** 计划日期未手调标志值。 */
    public static final int MANUAL_ADJUSTED_NO = 0;

    /** 计划日期已手调标志值。 */
    public static final int MANUAL_ADJUSTED_YES = 1;

    /** 绑定的生产节点档案主键，纯手工或历史文本行留空。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long nodeId;

    /** 节点名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String nodeName;

    /** 自动排入来源的生产流程行主键，手工或解除自动身份后为 NULL。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long workflowRowId;

    /** 计划日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate plannedDate;

    /** 计划日期是否手工调整标志（0 未手调，1 已手调；仅由服务端计算维护）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer manualAdjustedFlag = MANUAL_ADJUSTED_NO;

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
