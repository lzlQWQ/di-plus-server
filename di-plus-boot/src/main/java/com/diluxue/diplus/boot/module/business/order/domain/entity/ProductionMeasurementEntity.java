package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 生产订单尺寸表，业务数据冻结在本单，不随来源档案变化。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("trade_order_measurement")
public class ProductionMeasurementEntity extends ProductionSnapshotEntity {
    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long itemId;

    /** 款号编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String itemCode;

    /** 测量部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "measure_position", updateStrategy = FieldStrategy.ALWAYS)
    private String position;

    /** 测量方法。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "measure_method", updateStrategy = FieldStrategy.ALWAYS)
    private String method;

    /** 款码编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sizeCode;

    /** 尺寸。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "measure_value", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal value;

    /** 允差。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal tolerance;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
}
