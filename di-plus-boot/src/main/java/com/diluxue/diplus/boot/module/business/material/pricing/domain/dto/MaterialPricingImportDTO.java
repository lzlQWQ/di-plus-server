package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.time.LocalDate;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.Data;

/** 按已审原单引价。 */
@Data
public class MaterialPricingImportDTO {
    /** 只接受原单固定类型。 */
    @NotBlank
    @Pattern(regexp = "PRODUCTION_ORDER|FABRIC_REQUISITION|ACCESSORY_REQUISITION|FABRIC_PURCHASE|ACCESSORY_PURCHASE")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String kind;
    /** 原单号按类型精确匹配。 */
    @NotEmpty
    @Size(max = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotBlank @Size(max = 64) String> orderNos;
    /** 目标供应商。 */
    @NotNull
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long supplierId;
    /** 生效日。 */
    @NotNull
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate validFrom;
}
