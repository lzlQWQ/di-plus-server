package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

/** 样板排期试算。选用工作日时跳过公司休假，缺省保留自然日试排。 */
public record SamplePlanDTO(
        @Positive @SerializeAsString Long scheduleId,
        @NotNull @Positive @SerializeAsString Long sourceId,
        @Positive @SerializeAsString Long repairReviewId,
        @NotNull LocalDate startDate,
        @NotNull @Size(min=1,max=500) List<@NotNull @Valid Task> tasks,
        Boolean useWorkday) {
    /** 旧调用沿用自然日试排，不要求新增的日历权限。 */
    public SamplePlanDTO(Long scheduleId, Long sourceId, Long repairReviewId, LocalDate startDate, List<Task> tasks) {
        this(scheduleId, sourceId, repairReviewId, startDate, tasks, false);
    }
    /** 节点和员工必须可见且启用。返修问题仅允许关联所选评审内的明细。 */
    public record Task(@NotNull @Positive @SerializeAsString Long nodeId,
                       @NotNull @Positive @SerializeAsString Long employeeId,
                       @NotNull @Min(1) @Max(365) Integer days,
                       @Positive @SerializeAsString Long repairLineId) {}
}
