package com.diluxue.diplus.boot.module.business.aps.period.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 排产档案生产周期专用动作请求参数，分别承载主档批删、周期节点/子节点参数保存及启禁用状态流转。
 *
 * <p>通过独立校验分组约束各动作允许字段边界，行保存同时核对周期版本与来源流程版本，
 * 启禁用同时核对原状态、目标状态与周期版本号。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
public class ApsPeriodActionDTO {

    /** 批量逻辑删除生产周期校验分组。 */
    public interface Delete {
    }

    /** 保存周期节点参数及子流程子节点参数校验分组。 */
    public interface SaveRows {
    }

    /** 启用/禁用生产周期状态流转校验分组。 */
    public interface ChangeStatus {
    }

    /** 待批量删除的生产周期主键与版本配对列表（1～200 条）。 */
    @Schema(description = "待删除生产周期列表")
    @NotEmpty(groups = Delete.class, message = "请选择要删除的生产周期")
    @Size(groups = Delete.class, max = ApsPeriodEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 条生产周期")
    @Valid
    private List<@NotNull(groups = Delete.class, message = "删除项不能为空") Item> items;

    /** 目标生产周期主键 ID（行保存、启禁用必填）。 */
    @Schema(description = "生产周期 ID")
    @SerializeAsString
    @NotNull(groups = {SaveRows.class, ChangeStatus.class}, message = "生产周期 ID 不能为空")
    @Positive(groups = {SaveRows.class, ChangeStatus.class}, message = "生产周期 ID 必须为正数")
    private Long id;

    /** 目标生产周期乐观锁版本号（行保存、启禁用必填）。 */
    @Schema(description = "生产周期版本号")
    @NotNull(groups = {SaveRows.class, ChangeStatus.class}, message = "版本号不能为空")
    @PositiveOrZero(groups = {SaveRows.class, ChangeStatus.class}, message = "版本号不能小于 0")
    private Integer version;

    /** 来源生产流程版本号（行保存必填，锁流程后校验一致，防流程结构变化）。 */
    @Schema(description = "来源生产流程版本号")
    @NotNull(groups = SaveRows.class, message = "来源流程版本号不能为空")
    @PositiveOrZero(groups = SaveRows.class, message = "来源流程版本号不能小于 0")
    private Integer workflowVersion;

    /** 可选页面设计发布版本（保存明细动态列时核对）。 */
    @Schema(description = "页面设计发布版本")
    @Min(value = 0, message = "页面设计版本不合法")
    private Integer designRevision;

    /** 本次变动的周期节点与子节点参数列表（{@code PUT /rows}）。 */
    @Schema(description = "变动的周期节点参数列表")
    @NotEmpty(groups = SaveRows.class, message = "请提交需要保存的周期节点参数")
    @Size(groups = SaveRows.class, max = ApsPeriodEntity.MAX_BATCH_SIZE, message = "单次最多提交 200 条周期节点参数")
    @Valid
    private List<@NotNull(groups = SaveRows.class, message = "周期节点参数不能为空") ApsPeriodRowDTO> rows;

    /**
     * 期望的当前禁用标志（0 启用、1 禁用；启禁用前置状态核对）。
     *
     * @see ApsPeriodEntity.DisabledFlag
     */
    @Schema(description = "当前禁用标志：0启用、1禁用")
    @NotNull(groups = ChangeStatus.class, message = "原状态不能为空")
    @CheckEnum(groups = ChangeStatus.class, value = ApsPeriodEntity.DisabledFlag.class, message = "原状态取值不合法")
    private Integer currentDisabledFlag;

    /**
     * 目标禁用标志（0 启用、1 禁用；与 {@code currentDisabledFlag} 必须不同）。
     *
     * @see ApsPeriodEntity.DisabledFlag
     */
    @Schema(description = "目标禁用标志：0启用、1禁用")
    @NotNull(groups = ChangeStatus.class, message = "目标状态不能为空")
    @CheckEnum(groups = ChangeStatus.class, value = ApsPeriodEntity.DisabledFlag.class, message = "目标状态取值不合法")
    private Integer targetDisabledFlag;

    /**
     * 单条生产周期主键与乐观锁版本号配对项。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class Item {

        /** 生产周期主键 ID。 */
        @Schema(description = "生产周期 ID")
        @SerializeAsString
        @NotNull(groups = Delete.class, message = "生产周期 ID 不能为空")
        @Positive(groups = Delete.class, message = "生产周期 ID 必须为正数")
        private Long id;

        /** 生产周期乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(groups = Delete.class, message = "版本号不能为空")
        @PositiveOrZero(groups = Delete.class, message = "版本号不能小于 0")
        private Integer version;
    }
}
