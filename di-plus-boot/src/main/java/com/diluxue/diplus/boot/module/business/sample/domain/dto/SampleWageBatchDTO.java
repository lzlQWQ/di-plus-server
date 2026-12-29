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
    /** 来源类型见 {@link SampleKind}。核准单价和版单版本二选一，仅已审样板进度支持按版单取价。 */
    public record Source(@NotNull SampleKind kind, @NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
            @Positive @Digits(integer=10,fraction=8) BigDecimal price,
            @Positive Long patternId, @PositiveOrZero Integer patternVersion) {
        /** 旧调用传入已核准单价 -> 继续使用手填工价，不关联版单。 */
        public Source(SampleKind kind, Long id, Integer version, BigDecimal price) {
            // 禁止将旧单价推定成某个版次的计算结果。
            this(kind, id, version, price, null, null);
        }
    }
}
