package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.util.RequestUtil;
import java.util.LinkedHashSet;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import lombok.Data;

/** 采购单其他费用，仅合并已提交的可编辑字段。 */
@Data
@FieldResource(value = "fabricPurchaseExpense", purpose = FieldResource.Purpose.UPDATE, newRow = OrderExpenseAddDTO.class)
public class OrderExpenseUpdateDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 费用名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 160)
    private String name;

    /** 数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @Digits(integer = 12, fraction = 8)
    private BigDecimal quantity;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal price;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;
    /** 入口建议仅跟踪单头，明细独立记录出现过的键，区分省略和显式清空。 */
    private void record(String key) {
        var previous = RequestUtil.getSubmittedProperties(this);
        var submitted = previous == null ? new LinkedHashSet<String>() : new LinkedHashSet<>(previous);
        submitted.add(key);
        RequestUtil.recordSubmittedProperties(this, submitted);
    }


    /** 明确记录费用名称是否提交，支持清空可选值。 */
    public void setName(String value) {
        record("name");
        this.name = value;
    }

    /** 明确记录数量是否提交，支持清空可选值。 */
    public void setQuantity(BigDecimal value) {
        record("quantity");
        this.quantity = value;
    }

    /** 明确记录单价是否提交，支持清空可选值。 */
    public void setPrice(BigDecimal value) {
        record("price");
        this.price = value;
    }

    /** 明确记录备注是否提交，支持清空可选值。 */
    public void setRemark(String value) {
        record("remark");
        this.remark = value;
    }
}
