package com.diluxue.diplus.boot.module.business.schedule.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 预览指定产线及班组同日人力。班组与生产线都必须显式指定。
 * @param teamId 生产班组
 * @param factoryId 加工厂
 * @param lineId 生产线
 * @param startDate 起始日期
 * @param endDate 截止日期
 */
public record ScheduleTeamDTO(@NotNull @Positive @SerializeAsString Long teamId,
                              @NotNull @Positive @SerializeAsString Long factoryId,
                              @NotNull @Positive @SerializeAsString Long lineId,
                              @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                              @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

    /** 同日来源与日容量版本。首次设置时不提供产线日容量主键及版本。 */
    public record Target(@NotNull @Valid CapacityPlanDTO.Source source,
                         @Positive @SerializeAsString Long id, @Min(0) Integer version) {}

    /**
     * 按已保存的日人力刷新勾选日期，出勤与每人工作小时由服务端重读。
     * @param teamId 班组
     * @param teamVersion 预览时的班组版本
     * @param factoryId 加工厂
     * @param lineId 生产线
     * @param minutesPerPiece 每件标准分钟
     * @param days 用户勾选的日人力及同日目标配置
     */
    public record Refresh(@NotNull @Positive @SerializeAsString Long teamId, @NotNull @Positive Integer teamVersion,
                          @NotNull @Positive @SerializeAsString Long factoryId,
                          @NotNull @Positive @SerializeAsString Long lineId,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @NotNull @Positive
                          @Digits(integer = 6, fraction = 4) @Schema(type = "string") BigDecimal minutesPerPiece,
                          @AuditField(policy = AuditFieldPolicy.IGNORE)
                          @NotNull @Size(min = 1, max = 31) List<@NotNull @Valid Target> days) {}
}
