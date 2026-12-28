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
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * 价格管理新增输入，单独核验首次填写权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productPriceCreate", purpose = FieldResource.Purpose.CREATE)
public class ProductPriceAddDTO {

    /** 规格主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;

    /** 规格版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long itemId;

    /** 吊牌价。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal tagPrice;

    /** 出货价。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal outPrice;

    /** 成本价。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal costPrice;

    /** 生效日期。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveFrom;

    /** 失效日期（含）。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveTo;
}
