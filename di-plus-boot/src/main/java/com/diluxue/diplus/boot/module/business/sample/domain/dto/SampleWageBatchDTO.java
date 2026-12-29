package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 样衣批量转计件。只接受已审工作单标识、版本及核准的工价，人员和产量从锁定的原单读取。 */
public record SampleWageBatchDTO(@NotNull LocalDate date,
        @AuditField(policy=AuditFieldPolicy.IGNORE) @NotNull @Size(min=1,max=50) List<@NotNull @Valid Source> sources) {
    /** 来源类型见 {@link SampleKind}，仅允许样板进度与产能登记。 */
    public record Source(@NotNull SampleKind kind, @NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
            @NotNull @Positive @Digits(integer=10,fraction=8) BigDecimal price) {}
}
