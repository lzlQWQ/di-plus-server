package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** 状态动作只接受选择主键和原版本，防止批量覆盖业务属性。
 * @author Codex
 * @since 2026/12/29
 */
public record AttendanceBatchDTO(@NotEmpty @Size(max = 100) List<@Valid @NotNull Item> items) {
    /** 请求方选中的记录及打开时的版本。 */
    public record Item(@NotNull Long id, @NotNull @PositiveOrZero Integer version) {}
}
