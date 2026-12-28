package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * 货品规格展示模型。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productSku", name = "货品规格", purpose = FieldResource.Purpose.OUTPUT)
public class ProductSkuVO {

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

    /** 款色 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemColorId;

    /** 款码 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemSizeId;

    /** 款号品牌关系 ID，分品牌时填写。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemBrandId;

    /** 条码。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;

    /** 吊牌价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌价（元）", editable = true, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal tagPrice;

    /** 出货价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出货价（元）", editable = true, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal outPrice;

    /** 成本价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成本价（元）", editable = true, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal costPrice;

    /** 价格开始日期，沿用价格页面的独立查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productPrice", value = "effectiveFrom")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveFrom;

    /** 价格截止日期，包含该日，查看权独立于起始日期。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productPrice", value = "effectiveTo")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveTo;

    /** 规格价格审核状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格价格审核状态", editable = true, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean priceApprovedFlag;

    /** 停用状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
}
