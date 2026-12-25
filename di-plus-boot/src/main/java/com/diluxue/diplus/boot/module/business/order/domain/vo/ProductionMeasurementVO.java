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

/** 生产订单尺寸表，只读快照由服务端生成。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "productionOrderMeasurement", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单尺寸表")
public class ProductionMeasurementVO implements DetailColumn {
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

    /** 测量部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "测量部位", editable = true, order = 3)
    private String position;

    /** 测量方法。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "测量方法", editable = true, order = 4)
    private String method;

    /** 款码编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码编码", editable = true, order = 5)
    private String sizeCode;

    /** 尺寸。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸", editable = true, order = 6)
    @SerializeAsString
    private BigDecimal value;

    /** 允差。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允差", editable = true, order = 7)
    @SerializeAsString
    private BigDecimal tolerance;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 8)
    private String remark;

    /** 新增与编辑分别授权。 */
    @FieldResource(value = "productionOrderMeasurementCreate", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单尺寸表·新增")
    public static class Creation {
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 1)
        private Boolean itemId;

        /** 测量部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "测量部位", editable = true, order = 3)
        private Boolean position;

        /** 测量方法。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "测量方法", editable = true, order = 4)
        private Boolean method;

        /** 款码编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码编码", editable = true, order = 5)
        private Boolean sizeCode;

        /** 尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸", editable = true, order = 6)
        private Boolean value;

        /** 允差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允差", editable = true, order = 7)
        private Boolean tolerance;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 8)
        private Boolean remark;
    }
}
