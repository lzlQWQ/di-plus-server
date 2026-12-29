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

/** 生产订单物料清单，只读快照由服务端生成。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "productionOrderBom", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单物料清单")
public class ProductionBomVO implements DetailColumn {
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

    /** 用料所属套装子款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料所属子款", editable = true, order = 19)
    @SerializeAsString
    private Long childItemId;

    /** 只展示仍在档案范围内的子款编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "childItemId")
    private String childItemCode;

    /** 款号编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号编码", editable = false, order = 2)
    private String itemCode;

    /** 物料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 3)
    @SerializeAsString
    private Long materialId;

    /** 物料编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", editable = false, order = 4)
    private String materialCode;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = false, order = 5)
    private String materialName;

    /** 是否辅料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否辅料", editable = false, order = 6)
    private Boolean accessoryFlag;

    /** 物料版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料版本", editable = false, order = 7)
    private Integer sourceVersion;

    /** 使用部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "使用部位", editable = true, order = 8)
    private String usageName;

    /** 对应旧物料来源，库存来源可从自动抵扣中排除。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料来源", editable = true, order = 20)
    private String mateSource;

    /** 仅用于区分备料，不代表已完成确认。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否备料", editable = true, order = 21)
    private Boolean spareFlag;

    /** 物料规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 9)
    private String specName;

    /** 物料色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料色号", editable = true, order = 10)
    private String colorNumber;

    /** 款色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 11)
    private String styleColor;

    /** 款码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码", editable = true, order = 12)
    private String styleSize;

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 13)
    private String po;

    /** 用量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用量单位", editable = true, order = 14)
    private String unitName;

    /** 单耗。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = true, order = 15)
    @SerializeAsString
    private BigDecimal quantity;

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 16)
    @SerializeAsString
    private BigDecimal lossRate;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 17)
    @SerializeAsString
    private BigDecimal price;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
    private String remark;

    /** 新增与编辑分别授权。 */
    @FieldResource(value = "productionOrderBomCreate", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单物料清单·新增")
    public static class Creation {
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 1)
        private Boolean itemId;

        /** 新增时单独控制子款归属。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料所属子款", editable = true, order = 19)
        private Boolean childItemId;

        /** 物料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 3)
        private Boolean materialId;

        /** 使用部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "使用部位", editable = true, order = 8)
        private Boolean usageName;

        /** 新增物料来源。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料来源", editable = true, order = 20)
        private Boolean mateSource;

        /** 新增备料标记。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否备料", editable = true, order = 21)
        private Boolean spareFlag;

        /** 物料规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 9)
        private Boolean specName;

        /** 物料色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料色号", editable = true, order = 10)
        private Boolean colorNumber;

        /** 款色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 11)
        private Boolean styleColor;

        /** 款码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码", editable = true, order = 12)
        private Boolean styleSize;

        /** PO。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 13)
        private Boolean po;

        /** 用量单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用量单位", editable = true, order = 14)
        private Boolean unitName;

        /** 单耗。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = true, order = 15)
        private Boolean quantity;

        /** 损耗率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 16)
        private Boolean lossRate;

        /** 单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 17)
        private Boolean price;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
    }
}
