package com.diluxue.diplus.boot.module.business.sales.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;

/** 已审核单据的单行专用动作，不接受改客户、规格、PO、行归属或任意状态。 */
public record SalesCorrectionDTO(
        @Positive @NotNull @SerializeAsString Long id,
        @PositiveOrZero @NotNull Integer version,
        @Positive @NotNull @SerializeAsString Long lineId,
        @Size(max = 25) @AuditField(policy = AuditFieldPolicy.IGNORE) String quantity,
        @Size(max = 25) @AuditField(policy = AuditFieldPolicy.IGNORE) String price) {}
