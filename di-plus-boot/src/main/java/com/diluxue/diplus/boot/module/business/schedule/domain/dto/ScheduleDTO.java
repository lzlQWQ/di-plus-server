package com.diluxue.diplus.boot.module.business.schedule.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 生产订单行拆分试排及保存。实际写入前服务端须重新核对工作日和每日可用量。
 * @param productionId 生产明细主键，非订单主键
 * @param mpsLineId 可选的已下达制单行
 * @param factoryId 所属加工厂
 * @param lineId 加工厂内生产线
 * @param bizDate 允许开始的最早日期
 * @param quantity 本次要拆分的总量
 * @param capacity 未设置日容量且无历史排单时使用的日产能
 * @param remark 各分单备注
 * @param extensions 所有分单使用同一组已授权扩展值
 * @param days 提交时用于核对试排结果，不能作为实际分配依据
 */
public record ScheduleDTO(
        @NotNull @Positive @SerializeAsString Long productionId,
        @Positive @SerializeAsString Long mpsLineId,
        @NotNull @Positive @SerializeAsString Long factoryId,
        @NotNull @Positive @SerializeAsString Long lineId,
        @NotNull LocalDate bizDate,
        @NotNull @Positive @Digits(integer = 14, fraction = 10) @Schema(type = "string") BigDecimal quantity,
        @NotNull @Positive @Digits(integer = 14, fraction = 10) @Schema(type = "string") BigDecimal capacity,
        @Size(max = 1000) @AuditField(policy = AuditFieldPolicy.IGNORE) String remark,
        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions,
        @Size(min = 1, max = 100) List<@Valid @NotNull Allocation> days) {

    /** 一张拆分草稿的日期、产能和计划量。 */
    public record Allocation(@NotNull LocalDate bizDate,
            @NotNull @Positive @Digits(integer = 14, fraction = 10) @Schema(type = "string") BigDecimal capacity,
            @NotNull @Positive @Digits(integer = 14, fraction = 10) @Schema(type = "string") BigDecimal quantity) {}

    /** 锁排或解锁仅接受排产主键和版本。 */
    public record Lock(@NotNull @Positive @SerializeAsString Long id, @NotNull @Min(0) Integer version) {}

    /** 顺延只接受目标草稿、原版本和希望顺延到的最早日期。 */
    public record Shift(@NotNull @Positive @SerializeAsString Long id, @NotNull @Min(0) Integer version,
                        @NotNull LocalDate bizDate) {}

    /** 查询单条产线在指定自然日区间的有效容量。 */
    public record Calendar(@NotNull @Positive @SerializeAsString Long factoryId,
            @NotNull @Positive @SerializeAsString Long lineId,
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {}

    /** 按产线上报本次有变化的日配置。 */
    public record Capacities(@NotNull @Positive @SerializeAsString Long factoryId,
            @NotNull @Positive @SerializeAsString Long lineId,
            @NotNull @Size(min = 1, max = 93) List<@NotNull @Valid Day> days) {}

    /** 仅允许新增、调整产能。零表示当日停产。 */
    public record Day(@Positive @SerializeAsString Long id, @Min(0) Integer version,
            @NotNull LocalDate bizDate, @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 10)
            @Schema(type = "string") BigDecimal capacity) {}
}
