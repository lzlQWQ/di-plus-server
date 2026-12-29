package com.diluxue.diplus.boot.module.business.performance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/** 状态动作只接受单据定位和并发版本，拒绝通过审核变更金额。
 * @author DiPlus
 * @since 2026/12/29
 */
public record PerformanceActionDTO(@NotNull @Positive @SerializeAsString Long id,
                                   @NotNull @PositiveOrZero Integer version) {
}
