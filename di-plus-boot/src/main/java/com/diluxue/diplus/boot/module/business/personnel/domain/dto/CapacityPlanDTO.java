package com.diluxue.diplus.boot.module.business.personnel.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 按日读取已建档的班组工时。
 * @param teamId 生产班组
 * @param startDate 起始工作日
 * @param endDate 截止工作日，包含当日
 */
public record CapacityPlanDTO(@NotNull @Positive @SerializeAsString Long teamId,
                              @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                              @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

    /** 日人力来源，主键和预览版本必须匹配。 */
    public record Source(@NotNull @Positive @SerializeAsString Long id, @NotNull @Positive Integer version) {}

    /**
     * 仅提交用户勾选的日人力，不接受前端提供的工时及合计。
     * @param teamId 班组主键
     * @param teamVersion 预览时的班组版本
     * @param days 对应日人力及版本
     */
    public record Apply(@NotNull @Positive @SerializeAsString Long teamId, @NotNull @Positive Integer teamVersion,
                        @AuditField(policy = AuditFieldPolicy.IGNORE)
                        @NotNull @Size(min = 1, max = 31) List<@NotNull @Valid Source> days) {}
}
