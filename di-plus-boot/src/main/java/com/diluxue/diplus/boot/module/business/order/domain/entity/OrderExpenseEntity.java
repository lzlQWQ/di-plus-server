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

/** 采购单其他费用，持久化快照。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "trade_order_expense", autoResultMap = true)
public class OrderExpenseEntity extends BaseEntity {
    @TableId
    @SerializeAsString
    private Long id;

    /** 费用名称。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("费用名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 数量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("数量")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal quantity;

    /** 单价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("单价")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal price;

    /** 金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @DataChangeLogFieldLabel("金额")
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
