package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

/** 采购单其他费用，按字段授权输出。 */
@Data
@FieldResource(value = "fabricPurchaseExpense", purpose = FieldResource.Purpose.OUTPUT, name = "采购单其他费用")
public class OrderExpenseVO implements DetailColumn {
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
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用名称", editable = true, order = 1)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String name;

    /** 数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 2)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal quantity;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 3)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal price;

    /** 金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 4)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal amount;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String remark;

    /** 新增和复制使用的独立写权限。 */
    @FieldResource(value = "fabricPurchaseExpenseCreate", purpose = FieldResource.Purpose.OUTPUT, name = "采购单其他费用·新增")
    public static class Creation {

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用名称", editable = true, order = 1)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 2)
        private Boolean quantity;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 3)
        private Boolean price;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }
}
