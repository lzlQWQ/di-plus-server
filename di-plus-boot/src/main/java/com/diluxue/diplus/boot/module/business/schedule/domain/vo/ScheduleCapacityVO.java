package com.diluxue.diplus.boot.module.business.schedule.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 公司共享产能视图，返回前逐项要求产能、占用、余量和日历查看权。
 * @param id 配置主键，仅有历史排产时为空
 * @param version 配置版本
 * @param bizDate 自然日
 * @param capacity 当天已设置或已由排产确定的产能
 * @param occupied 该线有效排产总数，不包含作废和冲销
 * @param available 可再分配数量，未配置且无计划时为空
 * @param working 日历是否允许生产
 * @param workers 排班人数
 * @param shiftHours 人均合计工时
 * @param minutesPerPiece 单件分钟数
 * @param laborHours 管理端获准的当日人时，原档和手工工时没有分项快照
 */
@FieldResource(value = "supplySchedule", purpose = FieldResource.Purpose.OUTPUT, plain = {"id", "version"})
public record ScheduleCapacityVO(@SerializeAsString Long id, Integer version, @FieldProperty LocalDate bizDate,
        @FieldProperty @Schema(type = "string") BigDecimal capacity,
        @FieldProperty @Schema(type = "string") BigDecimal occupied,
        @FieldProperty @Schema(type = "string") BigDecimal available,
        @FieldProperty(resource = "workday", value = "kind") boolean working,
        @FieldProperty Integer workers,
        @FieldProperty @Schema(type = "string") BigDecimal shiftHours,
        @FieldProperty @Schema(type = "string") BigDecimal minutesPerPiece,
        @FieldProperty("shiftHours") @JsonInclude(JsonInclude.Include.NON_NULL) @Schema(hidden = true)
        @AuditField(policy = AuditFieldPolicy.IGNORE) Hours laborHours) {
    /** 直接设置的日容量 -> 不派生工时计算依据。 */
    public ScheduleCapacityVO(Long id, Integer version, LocalDate bizDate, BigDecimal capacity,
                              BigDecimal occupied, BigDecimal available, boolean working) {
        this(id, version, bizDate, capacity, occupied, available, working, null, null, null, null);
    }

    /**
     * 同一产线、同一期间的人时，不表示已完成件数或考勤实绩。
     * @param total 原排班人数乘原人均工时
     * @param regular 已授权的正班人时，缺快照或分项不可见时为空
     * @param extra 已授权的加班人时，缺快照或分项不可见时为空
     */
    @FieldResource(value = "supplySchedule", purpose = FieldResource.Purpose.OUTPUT)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Hours(@FieldProperty("shiftHours") @Schema(type = "string") BigDecimal total,
                        @FieldProperty(resource = "personnelCapacity", value = "hours")
                        @Schema(type = "string") BigDecimal regular,
                        @FieldProperty(resource = "personnelCapacity", value = "extraHours")
                        @Schema(type = "string") BigDecimal extra) {}

    /** 仅保留操作时间与名称，历史差异不进入前台。 */
    public record History(LocalDateTime time, String action) {}

    /**
     * 宏观计划按查询范围截取自然日、周或月。产能与占用沿用产线共享口径，草稿与已下达数量仅合计有权明细。
     * @param startDate 期间首日
     * @param endDate 期间末日
     * @param workingDays 工作日数
     * @param missingDays 仍缺产能的工作日数
     * @param capacity 工作日产能合计，配置不全时为空
     * @param occupied 全线有效排产占用，保留日历调整前已发生的休息日占用
     * @param available 各工作日余量合计，配置不全时为空
     * @param loadRate 占产能的百分比，分母为零或未知时为空
     * @param draftQty 可见草稿数量
     * @param approvedQty 可见已下达数量
     * @param plans 经过排产、生产订单和款号来源复核的明细
     * @param laborHours 管理端工作日人时，缺任一工作日工时不合计，缺分项不作部分汇总
     */
    @FieldResource(value = "supplySchedule", purpose = FieldResource.Purpose.OUTPUT)
    public record Macro(@FieldProperty("bizDate") LocalDate startDate, @FieldProperty("bizDate") LocalDate endDate,
                        @FieldProperty(resource = "workday", value = "kind") int workingDays,
                        @FieldProperty("capacity") int missingDays,
                        @FieldProperty @Schema(type = "string") BigDecimal capacity,
                        @FieldProperty @Schema(type = "string") BigDecimal occupied,
                        @FieldProperty @Schema(type = "string") BigDecimal available,
                        @FieldProperty("occupied") @Schema(type = "string") BigDecimal loadRate,
                        @FieldProperty("quantity") @Schema(type = "string") BigDecimal draftQty,
                        @FieldProperty("quantity") @Schema(type = "string") BigDecimal approvedQty,
                        @FieldProperty("number") List<Plan> plans,
                        @FieldProperty("shiftHours") @JsonInclude(JsonInclude.Include.NON_NULL) @Schema(hidden = true)
                        @AuditField(policy = AuditFieldPolicy.IGNORE) Hours laborHours) {}

    /**
     * 可下钻的排产单，仅携带原单识别信息和已授权的生产行标签。
     * @param id 原排产主键
     * @param number 排产单号
     * @param bizDate 实际排产日
     * @param status 排产草稿或已下达状态
     * @param productionIdLabel 生产订单及配码行说明
     * @param quantity 本张排产件数
     * @param referenceKeys 生产明细与生产订单归属已核实的只读引用
     */
    @FieldResource(value = "supplySchedule", purpose = FieldResource.Purpose.OUTPUT, plain = "id")
    public record Plan(@SerializeAsString Long id, @FieldProperty String number, @FieldProperty LocalDate bizDate,
                       @FieldProperty String status, @FieldProperty("productionId") String productionIdLabel,
                       @FieldProperty @Schema(type = "string") BigDecimal quantity,
                       @FieldProperty("productionId") @JsonInclude(JsonInclude.Include.NON_EMPTY)
                       @Schema(hidden = true)
                       @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, SupplyFields.Reference> referenceKeys) {
        /** 保留原构造方式，不能从生产行标签推测订单。 */
        public Plan(Long id, String number, LocalDate bizDate, String status, String productionIdLabel, BigDecimal quantity) {
            this(id, number, bizDate, status, productionIdLabel, quantity, null);
        }
    }
}
