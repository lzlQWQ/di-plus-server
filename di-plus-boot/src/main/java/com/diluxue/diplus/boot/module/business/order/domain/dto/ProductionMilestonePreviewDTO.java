package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 生产订单按交期预览周期节点的请求模型，承载未落库单头草稿、周期标识及人工节点差异。
 *
 * <p>同时在内部类 {@link Reschedule} 与 {@link RescheduleRow} 中定义随整单保存提交的重排意图、
 * 版本依据与预览建议载体，确保网页端与开放接口共用同一份跨端契约。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productionOrder", purpose = FieldResource.Purpose.UPDATE)
public class ProductionMilestonePreviewDTO {

    /** 已有生产订单主键 ID（编辑已有订单预览必传，新建订单预览留空）。 */
    @Schema(description = "已有生产订单 ID（新建可空）")
    @SerializeAsString
    @Positive
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long orderId;

    /** 已有生产订单乐观锁版本号（编辑已有订单预览必传）。 */
    @Schema(description = "已有生产订单版本号")
    @PositiveOrZero
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 选定的生产周期主键 ID（必填，须为当前用户有权查看的启用大货周期）。 */
    @Schema(description = "生产周期 ID")
    @SerializeAsString
    @NotNull(message = "请选择生产周期方案")
    @Positive(message = "生产周期 ID 必须为正数")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long periodId;

    /** 订单开单日期草稿（当生产周期天数为空或 0 时作为排期起点）。 */
    @Schema(description = "开单日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDate orderDate;

    /** 最晚下线日期草稿（未填时按交货日期参与排期计算）。 */
    @Schema(description = "最晚下线日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDate plannedOfflineDate;

    /** 出厂日期草稿（未填时按交货日期参与排期计算）。 */
    @Schema(description = "出厂日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDate exFactoryDate;

    /** 交货日期草稿（必填，作为排期止点与“交货”专用节点计划完成日期）。 */
    @Schema(description = "交货日期")
    @NotNull(message = "请填写交货日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDate deliveryDate;

    /** 订单生产周期天数草稿（大于 0 时自最晚下线日倒推起点；0 或空时取开单日期）。 */
    @Schema(description = "生产周期天数")
    @PositiveOrZero(message = "生产周期天数不能为负数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer cycleDays;

    /** 本次未保存的人工新增或修改周期节点差异列表（新增行无 id，修改行带 id）。 */
    @Schema(description = "未保存的人工节点差异列表")
    @Size(max = 1000, message = "周期节点差异不能超过 1000 条")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<@NotNull @Valid ProductionMilestoneUpdateDTO> milestoneChanges;

    /** 本次明确要求删除的已有周期节点行主键列表（同轮明确删除的自动行不予补回）。 */
    @Schema(description = "本次明确删除的已有节点行 ID 列表")
    @SerializeElementsAsString
    @Size(max = 1000, message = "待删除节点不能超过 1000 条")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<@NotNull @Positive Long> removedMilestoneIds;

    /**
     * 随整单新增或编辑提交的按交期重排确认载荷，包含版本依据与待落库的建议行。
     *
     * <p>服务端在事务锁内按最新周期、流程、节点与订单草稿重新试算并逐项比对，
     * 任意依据变化或建议不一致均整单拒绝。</p>
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class Reschedule {

        /** 预览确认时使用的生产周期主键 ID（必须与本单最终绑定周期一致）。 */
        @Schema(description = "生产周期 ID")
        @SerializeAsString
        @NotNull(message = "重排依据缺少生产周期 ID")
        @Positive(message = "生产周期 ID 必须为正数")
        private Long periodId;

        /** 预览确认时的生产周期乐观锁版本号。 */
        @Schema(description = "生产周期版本号")
        @NotNull(message = "重排依据缺少生产周期版本号")
        @PositiveOrZero(message = "生产周期版本号不能为负数")
        private Integer periodVersion;

        /** 预览确认时的来源生产流程主键 ID。 */
        @Schema(description = "生产流程 ID")
        @SerializeAsString
        @NotNull(message = "重排依据缺少生产流程 ID")
        @Positive(message = "生产流程 ID 必须为正数")
        private Long workflowId;

        /** 预览确认时的来源生产流程乐观锁版本号。 */
        @Schema(description = "生产流程版本号")
        @NotNull(message = "重排依据缺少生产流程版本号")
        @PositiveOrZero(message = "生产流程版本号不能为负数")
        private Integer workflowVersion;

        /** 预览确认时来源流程全部生产节点的版本号映射（键为节点主键字符串）。 */
        @Schema(description = "来源生产节点版本号映射")
        @NotNull(message = "重排依据缺少生产节点版本号")
        @Size(max = 500, message = "来源生产节点版本号数量超出上限")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<@NotBlank String, @NotNull @PositiveOrZero Integer> nodeVersions;

        /** 预览确认的新增自动节点建议列表。 */
        @Schema(description = "确认新增的自动节点列表")
        @Size(max = 1000, message = "重排新增节点不能超过 1000 条")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private List<@NotNull @Valid RescheduleRow> added;

        /** 预览确认的更新计划日期自动节点建议列表。 */
        @Schema(description = "确认更新计划日期的自动节点列表")
        @Size(max = 1000, message = "重排更新节点不能超过 1000 条")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private List<@NotNull @Valid RescheduleRow> updated;
    }

    /**
     * 重排确认载荷中的单条新增或更新节点建议项。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class RescheduleRow {

        /** 已有周期节点行主键 ID（仅更新项必填，新增项必须为空）。 */
        @Schema(description = "已有周期节点行 ID")
        @SerializeAsString
        @Positive(message = "周期节点行 ID 必须为正数")
        private Long id;

        /** 自动排入来源的生产流程行主键 ID。 */
        @Schema(description = "来源生产流程行 ID")
        @SerializeAsString
        @NotNull(message = "来源生产流程行 ID 不能为空")
        @Positive(message = "来源生产流程行 ID 必须为正数")
        private Long workflowRowId;

        /** 关联的生产节点主键 ID（新增项必填，更新项可选用于核对）。 */
        @Schema(description = "关联生产节点 ID")
        @SerializeAsString
        @Positive(message = "生产节点 ID 必须为正数")
        private Long nodeId;

        /** 预览计算得到的目标计划完成日期。 */
        @Schema(description = "计划完成日期")
        @NotNull(message = "计划完成日期不能为空")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDate plannedDate;
    }
}
