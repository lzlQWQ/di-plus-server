package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 阶梯损耗与采购价更新参数。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "materialPricing", purpose = FieldResource.Purpose.UPDATE)
public class MaterialPricingUpdateDTO {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 物料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    @SerializeAsString
    @Positive
    private Long materialId;
    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    @SerializeAsString
    @Positive
    private Long supplierId;
    /** 币种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    @SerializeAsString
    @Positive
    private Long currencyId;
    /** 计量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unitName")
    @Size(max = 32)
    private String unitName;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "spec")
    @Size(max = 128)
    private String spec;
    /** 色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorCode")
    @Size(max = 64)
    private String colorCode;
    /** 供应商色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierColorCode")
    @Size(max = 100)
    private String supplierColorCode;
    /** 供应商颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierColor")
    @Size(max = 180)
    private String supplierColor;
    /** 最小适用量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minQty")
    @Digits(integer = 12, fraction = 8)
    @PositiveOrZero
    private BigDecimal minQty;
    /** 适用分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    @Positive
    @SerializeAsString
    private Long categoryId;
    /** 最大适用量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "maxQty")
    @Digits(integer = 12, fraction = 8)
    @PositiveOrZero
    private BigDecimal maxQty;
    /** 固定损耗量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fixedLoss")
    @Digits(integer = 12, fraction = 8)
    @PositiveOrZero
    private BigDecimal fixedLoss;
    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lossRate")
    @Digits(integer = 12, fraction = 8)
    @PositiveOrZero
    private BigDecimal lossRate;
    /** 采购单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "price")
    @Digits(integer = 12, fraction = 8)
    @PositiveOrZero
    private BigDecimal price;
    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "validFrom")
    private LocalDate validFrom;
    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "validTo")
    private LocalDate validTo;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    @Size(max = 300)
    private String remark;
    /** 动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
}
