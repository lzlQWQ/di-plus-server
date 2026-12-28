package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import lombok.Data;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.EqualsAndHashCode;

/** 采购单分期付款，持久化快照。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "trade_order_installment", autoResultMap = true)
public class OrderInstallmentEntity extends BaseEntity {
    /** 自动分期生成时机，手工行无标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String paymentTrigger;

    @TableId
    @SerializeAsString
    private Long id;

    /** 账期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("账期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String period;

    /** 比例（%）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("比例（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal percentage;

    /** 付款日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("付款日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate payDate;

    /** 分期金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("分期金额")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal amount;

    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 继承采购单权限和范围。 */
    @SerializeAsString
    private Long orderId;

    /** 客户端提交序列的行号。 */
    private Integer positionNo;

    /** 乐观锁。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
