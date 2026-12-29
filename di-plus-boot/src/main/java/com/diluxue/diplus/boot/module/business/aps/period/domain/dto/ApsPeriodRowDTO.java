package com.diluxue.diplus.boot.module.business.aps.period.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 排产档案生产周期节点参数与子流程节点参数写入模型。
 *
 * <p>以所属流程行主键 {@code workflowRowId} 定位（子项以 {@code workflowChildId} 定位），
 * 仅允许修改有权周期参数与明细动态列；显式禁止提交只读计算列（{@code summaryDays}、{@code diffDays}），
 * 且接口层不设提前期输入。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
public class ApsPeriodRowDTO implements DetailColumn {

    /** 已有周期参数行主键 ID（可选定位核验；待填行首次保存时留空）。 */
    @Schema(description = "周期参数行 ID（首次填写留空）")
    @SerializeAsString
    @Positive(message = "周期参数行 ID 必须为正数")
    private Long id;

    /** 对应生产流程行主键 ID（必填，按流程行主键绑定，调序不挪用参数）。 */
    @Schema(description = "流程行 ID")
    @SerializeAsString
    @NotNull(message = "流程行 ID 不能为空")
    @Positive(message = "流程行 ID 必须为正数")
    private Long workflowRowId;

    /** 准备周期天数（普通节点非负整数，显式 0 保留；类型 7 子流程父行禁止提交）。 */
    @Schema(description = "准备周期天数")
    @Min(value = 0, message = "准备周期不能小于 0")
    private Integer readyDays;

    /** 生产周期天数（普通节点非负整数，显式 0 保留；类型 7 子流程父行禁止提交）。 */
    @Schema(description = "生产周期天数")
    @Min(value = 0, message = "生产周期不能小于 0")
    private Integer productionDays;

    /** 预警周期天数（非负整数，不影响汇总与相差天数）。 */
    @Schema(description = "预警周期天数")
    @Min(value = 0, message = "预警周期不能小于 0")
    private Integer warningDays;

    /** 显式清空预警周期标志。 */
    @Schema(description = "是否清空预警周期")
    private Boolean clearWarningDays;

    /** 目标产能（非负高精度小数，最多 14 位整数 4 位小数）。 */
    @Schema(description = "目标产能")
    @DecimalMin(value = "0", message = "目标产能不能小于 0")
    @Digits(integer = 14, fraction = 4, message = "目标产能最多 14 位整数和 4 位小数")
    private BigDecimal targetCapacity;

    /** 显式清空目标产能标志。 */
    @Schema(description = "是否清空目标产能")
    private Boolean clearTargetCapacity;

    /**
     * 子流程父行串并行标志（仅类型 7 父行生效：0 串行、1 并行）。
     *
     * @see ApsPeriodEntity.ParallelFlag
     */
    @Schema(description = "子流程串并行：0串行、1并行")
    @CheckEnum(value = ApsPeriodEntity.ParallelFlag.class, message = "子流程串并行取值不合法")
    private Integer parallelFlag;

    /** 只读计算列防御检测位：客户端严禁提交汇总周期，非空即整笔拒绝。 */
    @Schema(description = "只读计算列（禁止提交）", hidden = true)
    private Integer summaryDays;

    /** 只读计算列防御检测位：客户端严禁提交与主节点相差天数，非空即整笔拒绝。 */
    @Schema(description = "只读计算列（禁止提交）", hidden = true)
    private Integer diffDays;

    /** 周期明细动态列增量补丁（审计忽略原文）。 */
    @Schema(description = "周期明细动态列值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;

    /** 类型 7 子流程父行下挂子节点参数列表。 */
    @Schema(description = "周期子节点参数列表")
    @Size(max = ApsPeriodEntity.MAX_BATCH_SIZE, message = "单个子流程最多提交 200 条子节点参数")
    @Valid
    private List<@NotNull(message = "周期子节点参数不能为空") Child> children;

    /**
     * 类型 7 子流程子节点周期参数写入模型，映射 {@code aps_period_child}。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class Child implements DetailColumn {

        /** 已有周期子节点参数主键 ID（可选核验；待填子项首次保存留空）。 */
        @Schema(description = "周期子节点参数 ID")
        @SerializeAsString
        @Positive(message = "周期子节点参数 ID 必须为正数")
        private Long id;

        /** 对应流程子节点行主键 ID（必填）。 */
        @Schema(description = "流程子节点行 ID")
        @SerializeAsString
        @NotNull(message = "流程子节点行 ID 不能为空")
        @Positive(message = "流程子节点行 ID 必须为正数")
        private Long workflowChildId;

        /**
         * 参与汇总计算标志（0 不参与、1 参与）。
         *
         * @see ApsPeriodEntity.SelectedFlag
         */
        @Schema(description = "参与计算标志：0不参与、1参与")
        @CheckEnum(value = ApsPeriodEntity.SelectedFlag.class, message = "参与计算标志取值不合法")
        private Integer selectedFlag;

        /** 子节点准备周期天数（非负整数，显式 0 保留）。 */
        @Schema(description = "准备周期天数")
        @Min(value = 0, message = "子节点准备周期不能小于 0")
        private Integer readyDays;

        /** 子节点生产周期天数（非负整数，显式 0 保留）。 */
        @Schema(description = "生产周期天数")
        @Min(value = 0, message = "子节点生产周期不能小于 0")
        private Integer productionDays;

        /** 子节点预警周期天数（非负整数，不影响汇总）。 */
        @Schema(description = "预警周期天数")
        @Min(value = 0, message = "子节点预警周期不能小于 0")
        private Integer warningDays;

        /** 周期子节点明细动态列增量补丁（审计忽略原文）。 */
        @Schema(description = "周期子节点动态列值")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }
}
