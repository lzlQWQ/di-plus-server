package com.diluxue.diplus.boot.module.business.performance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/** 状态动作只接受单据定位和并发版本，拒绝通过审核变更金额。
 * @author DiPlus
 * @since 2026/12/29
 */
public record PerformanceActionDTO(@NotNull @Positive @SerializeAsString Long id,
                                   @NotNull @PositiveOrZero Integer version) {
    /** 审核只接收已选择单据的标识及版本，禁止利用批量审批携带金额。 */
    public record Batch(@NotEmpty @Size(max = 100) List<@NotNull @Valid PerformanceActionDTO> rows) {
    }
}
