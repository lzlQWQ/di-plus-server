package com.diluxue.diplus.boot.module.business.stock.packing.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;

/**
 * 计划按实际库存行拆件，前端不提供件数与条码。
 * @author DiPlus
 * @since 2026/12/29
 */
public record PackingAddDTO(@NotNull StockKind kind, @NotNull @Positive Long documentId,
        @NotNull @PositiveOrZero Integer documentVersion, @NotNull @Min(1) @Max(500) Integer capacity,
        @Size(max = 200) @AuditField(policy = AuditFieldPolicy.IGNORE) String mark,
        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> boxDefaults,
        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {
}
