package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

/** 样板排期试算。按草稿行顺序逐个传入工序、人员和自然日数，不提交排期。 */
public record SamplePlanDTO(
        @Positive @SerializeAsString Long scheduleId,
        @NotNull @Positive @SerializeAsString Long sourceId,
        @Positive @SerializeAsString Long repairReviewId,
        @NotNull LocalDate startDate,
        @NotNull @Size(min=1,max=500) List<@NotNull @Valid Task> tasks) {
    /** 节点和员工必须可见且启用。返修问题仅允许关联所选评审内的明细。 */
    public record Task(@NotNull @Positive @SerializeAsString Long nodeId,
                       @NotNull @Positive @SerializeAsString Long employeeId,
                       @NotNull @Min(1) @Max(365) Integer days,
                       @Positive @SerializeAsString Long repairLineId) {}
}
