package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 同类抵扣单批量流转，只接受原单身份和版本。
 * @param rows 选择顺序，响应保持相同顺序
 * @author DiPlus
 * @since 2026/12/29
 */
public record ReservationBatchDTO(@NotNull @Size(min = 1, max = 50) List<@Valid @NotNull Row> rows) {
    /** 已保存的抵扣单，不能在审核、作废和冲销时同时更新内容。 */
    public record Row(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version) {}
}
