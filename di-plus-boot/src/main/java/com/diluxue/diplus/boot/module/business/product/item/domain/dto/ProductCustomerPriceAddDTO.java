package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * 客户授权价及等级价新增，按所属规格及客户复核权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productCustomerPriceCreate", purpose = FieldResource.Purpose.CREATE)
public class ProductCustomerPriceAddDTO {

    /** 货品规格。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull
    @Positive
    private Long skuId;

    /** 候选规格的版本，防止在用户选择后发生换配。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer skuVersion;

    /** 客户。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive
    private Long customerId;

    /** 价格类型。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String priceType;

    /** 沿用销售明细 PO 权限，限定客户价适用范围。 */
    @Size(max = 100)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "salesOrderCreate")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String po;

    /** 单价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal price;

    /** 生效日期。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveFrom;

    /** 截止日期（含）。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveTo;

    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String remark;
}
