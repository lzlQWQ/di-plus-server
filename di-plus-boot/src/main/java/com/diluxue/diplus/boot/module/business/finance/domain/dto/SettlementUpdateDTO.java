package com.diluxue.diplus.boot.module.business.finance.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

/** 同一张原单的结算操作。费用取真实核销单，禁止提交系统金额。 */
public record SettlementUpdateDTO(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
        @NotEmpty @Size(max = 200) List<@NotNull @Positive Long> lineIds,
        @Positive @AuditField(policy = AuditFieldPolicy.IGNORE) Long consumptionId,
        @PositiveOrZero Integer consumptionVersion,
        @Digits(integer = 16, fraction = 2) @AuditField(policy = AuditFieldPolicy.IGNORE) BigDecimal delta) {}
