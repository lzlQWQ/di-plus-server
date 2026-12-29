package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.Data;

/** 询报价逐行审批。 */
@Data
public class MaterialPricingReviewDTO {
    /** 定价行与并发版本。 */
    @NotEmpty
    @Size(max = 100)
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull MaterialPricingActionDTO> rows;
}
