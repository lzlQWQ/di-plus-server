package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 款码展示模型。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productItemSize", name = "款码", purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemSizeVO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 主键 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;

    /** 款号 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemId;

    /** 来源尺码 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long sizeId;

    /** 本款尺码编码。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String code;

    /** 本款尺码名称。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 客户编码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户编码", editable = true, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String customerCode;

    /** 客户产品名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户产品名称", editable = true, order = 21)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String customerProductName;

    /** 单件长。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件长", editable = true, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal pieceLength;

    /** 单件宽。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件宽", editable = true, order = 23)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal pieceWidth;

    /** 单件高。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件高", editable = true, order = 24)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal pieceHeight;

    /** 单件体积。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件体积", editable = true, order = 25)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal pieceVolume;

    /** 净重。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净重", editable = true, order = 26)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal netWeight;

    /** 本款号型。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sizeSpec;

    /** 本款杯型。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String cupModel;

    /** 单件重量（克）。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal pieceWeight;

    /** 整箱重量（克）。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal cartonWeight;

    /** 每箱件数。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer piecesPerCarton;

    /** 尺码出货价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码出货价（元）", editable = true, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal outPrice;

    /** 排序号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer sortOrder;

    /** 停用状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
}
