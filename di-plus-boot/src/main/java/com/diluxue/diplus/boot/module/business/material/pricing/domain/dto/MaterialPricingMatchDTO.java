package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * 阶梯损耗与采购价匹配条件。
 * @author Codex
 * @since 2026/12/28
 */
@Data
public class MaterialPricingMatchDTO {
    /** 物料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive
    @NotNull
    private Long materialId;
    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive
    private Long supplierId;
    /** 币种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive
    private Long currencyId;
    /** 计量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32)
    @NotBlank
    private String unitName;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 128)
    private String spec;
    /** 色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String colorCode;
    /** 适用数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Digits(integer = 12, fraction = 8)
    @PositiveOrZero
    private BigDecimal quantity;
    /** 生产单耗，仅固定损耗试算时用于换算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Digits(integer = 12, fraction = 8)
    @Positive
    private BigDecimal singleQty;
    /** 匹配日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate date;
}
