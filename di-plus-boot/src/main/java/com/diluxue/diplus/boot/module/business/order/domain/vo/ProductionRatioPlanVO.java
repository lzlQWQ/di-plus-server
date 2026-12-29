package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/** 生产订单配比方案，只读快照由服务端生成。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "productionOrderRatioPlan", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单配比方案")
public class ProductionRatioPlanVO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;

    /** 明细行主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 1)
    @SerializeAsString
    private Long itemId;

    /** 款号编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号编码", editable = false, order = 2)
    private String itemCode;

    /** 方案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 3)
    private String planName;

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 4)
    private String po;

    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 5)
    private String color;

    /** 尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 6)
    private String sizeName;

    /** 配比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比", editable = true, order = 7)
    @SerializeAsString
    private BigDecimal ratio;

    /** 预下总数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预下总数", editable = true, order = 8)
    private Integer plannedQty;

    /** 包数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包数", editable = true, order = 9)
    private Integer packCount;

    /** 箱数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱数", editable = true, order = 11)
    private Integer boxCount;

    /** 散件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "散件数", editable = true, order = 12)
    private Integer looseQty;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;

    /** 新增与编辑分别授权。 */
    @FieldResource(value = "productionOrderRatioPlanCreate", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单配比方案·新增")
    public static class Creation {
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 1)
        private Boolean itemId;

        /** 方案名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 3)
        private Boolean planName;

        /** PO。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 4)
        private Boolean po;

        /** 颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 5)
        private Boolean color;

        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 6)
        private Boolean sizeName;

        /** 配比。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比", editable = true, order = 7)
        private Boolean ratio;

        /** 预下总数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预下总数", editable = true, order = 8)
        private Boolean plannedQty;

        /** 包数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包数", editable = true, order = 9)
        private Boolean packCount;

        /** 箱数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱数", editable = true, order = 11)
        private Boolean boxCount;

        /** 散件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "散件数", editable = true, order = 12)
        private Boolean looseQty;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }
}
