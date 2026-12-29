package com.diluxue.diplus.boot.module.business.schedule.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 公司共享产能视图，返回前逐项要求产能、占用、余量和日历查看权。
 * @param id 配置主键，仅有历史排产时为空
 * @param version 配置版本
 * @param bizDate 自然日
 * @param capacity 当天已设置或已由排产确定的产能
 * @param occupied 该线有效排产总数，不包含作废和冲销
 * @param available 可再分配数量，未配置且无计划时为空
 * @param working 日历是否允许生产
 */
@FieldResource(value = "supplySchedule", purpose = FieldResource.Purpose.OUTPUT, plain = {"id", "version"})
public record ScheduleCapacityVO(@SerializeAsString Long id, Integer version, @FieldProperty LocalDate bizDate,
        @FieldProperty @Schema(type = "string") BigDecimal capacity,
        @FieldProperty @Schema(type = "string") BigDecimal occupied,
        @FieldProperty @Schema(type = "string") BigDecimal available,
        @FieldProperty(resource = "workday", value = "kind") boolean working,
        @FieldProperty Integer workers,
        @FieldProperty @Schema(type = "string") BigDecimal shiftHours,
        @FieldProperty @Schema(type = "string") BigDecimal minutesPerPiece) {
    /** 直接设置的日容量 -> 不派生工时计算依据。 */
    public ScheduleCapacityVO(Long id, Integer version, LocalDate bizDate, BigDecimal capacity,
                              BigDecimal occupied, BigDecimal available, boolean working) {
        this(id, version, bizDate, capacity, occupied, available, working, null, null, null);
    }

    /** 仅保留操作时间与名称，历史差异不进入前台。 */
    public record History(LocalDateTime time, String action) {}
}
