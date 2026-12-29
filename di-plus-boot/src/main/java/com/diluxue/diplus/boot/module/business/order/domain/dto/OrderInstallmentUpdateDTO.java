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

/** 采购单分期付款，仅合并已提交的可编辑字段。 */
@Data
@FieldResource(value = "fabricPurchaseInstallment", purpose = FieldResource.Purpose.UPDATE, newRow = OrderInstallmentAddDTO.class)
public class OrderInstallmentUpdateDTO implements DetailColumn {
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

    /** 账期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String period;

    /** 比例（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    @Max(100)
    private BigDecimal percentage;

    /** 付款日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate payDate;

    /** 分期金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 26, fraction = 8)
    private BigDecimal amount;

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


    /** 明确记录账期是否提交，支持清空可选值。 */
    public void setPeriod(String value) {
        record("period");
        this.period = value;
    }

    /** 明确记录比例（%）是否提交，支持清空可选值。 */
    public void setPercentage(BigDecimal value) {
        record("percentage");
        this.percentage = value;
    }

    /** 明确记录付款日期是否提交，支持清空可选值。 */
    public void setPayDate(LocalDate value) {
        record("payDate");
        this.payDate = value;
    }

    /** 明确记录分期金额是否提交，支持清空可选值。 */
    public void setAmount(BigDecimal value) {
        record("amount");
        this.amount = value;
    }

    /** 明确记录备注是否提交，支持清空可选值。 */
    public void setRemark(String value) {
        record("remark");
        this.remark = value;
    }
}
