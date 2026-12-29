package com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowCalculationDTO.DefaultCalcSupplement;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowCalculationDTO.DefaultTermSupplement;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query.ApsWorkflowQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 排产档案生产流程专用动作请求参数，分别承载主档批删、流程行/子行保存、流程行/子行删除、
 * 流程行相邻调序、推算保存及生成默认推算。
 *
 * <p>通过独立校验分组精确约束各动作入参边界，每次写动作均强制核对父流程主键与乐观锁版本号。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
public class ApsWorkflowActionDTO {

    /** 批量删除生产流程主档校验分组。 */
    public interface Delete {
    }

    /** 保存流程行及子流程节点差异校验分组。 */
    public interface SaveRows {
    }

    /** 明确删除流程行或子流程节点校验分组。 */
    public interface DeleteRows {
    }

    /** 流程行相邻上下移排序校验分组。 */
    public interface Sequence {
    }

    /** 保存推算目标与参与周期节点校验分组。 */
    public interface SaveCalculations {
    }

    /** 生成默认推算（含补填新行动态值）校验分组。 */
    public interface RestoreDefaults {
    }

    /** 待批量删除的生产流程主档定位与版本列表（1～200 条）。 */
    @Schema(description = "待删除生产流程列表")
    @NotEmpty(groups = Delete.class, message = "请选择要删除的生产流程")
    @Size(groups = Delete.class, max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 条生产流程")
    @Valid
    private List<@NotNull(groups = Delete.class, message = "删除项不能为空") Item> items;

    /** 所属生产流程主档主键 ID（行操作、排序、推算与默认推算必填）。 */
    @Schema(description = "所属生产流程 ID")
    @SerializeAsString
    @NotNull(groups = {SaveRows.class, DeleteRows.class, Sequence.class, SaveCalculations.class, RestoreDefaults.class},
            message = "生产流程 ID 不能为空")
    @Positive(groups = {SaveRows.class, DeleteRows.class, Sequence.class, SaveCalculations.class, RestoreDefaults.class},
            message = "生产流程 ID 必须为正数")
    private Long workflowId;

    /** 所属生产流程主档乐观锁版本号。 */
    @Schema(description = "所属生产流程版本号")
    @NotNull(groups = {SaveRows.class, DeleteRows.class, Sequence.class, SaveCalculations.class, RestoreDefaults.class},
            message = "生产流程版本号不能为空")
    @PositiveOrZero(groups = {SaveRows.class, DeleteRows.class, Sequence.class, SaveCalculations.class, RestoreDefaults.class},
            message = "生产流程版本号不能小于 0")
    private Integer version;

    /** 可选页面设计发布版本（保存明细动态列或补填默认推算动态值时核对）。 */
    @Schema(description = "页面设计发布版本")
    @Min(value = 0, message = "页面设计版本不合法")
    private Integer designRevision;

    /** 本次新增或修改的流程行及子行差异列表（{@code PUT /rows}）。 */
    @Schema(description = "流程行增改列表")
    @NotEmpty(groups = SaveRows.class, message = "请提交需要保存的流程节点")
    @Size(groups = SaveRows.class, max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多提交 200 条流程节点")
    @Valid
    private List<@NotNull(groups = SaveRows.class, message = "流程节点不能为空") ApsWorkflowRowDTO> rows;

    /** 明确待删除的流程行主键 ID 列表（{@code DELETE /rows}）。 */
    @Schema(description = "待删除流程行 ID 列表")
    @SerializeElementsAsString
    @Size(groups = DeleteRows.class, max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 条流程节点")
    private List<@NotNull(groups = DeleteRows.class, message = "流程行 ID 不能为空")
            @Positive(groups = DeleteRows.class, message = "流程行 ID 必须为正数") Long> rowIds;

    /** 明确待删除的子流程节点行主键 ID 列表（{@code DELETE /rows}）。 */
    @Schema(description = "待删除子流程节点 ID 列表")
    @SerializeElementsAsString
    @Size(groups = DeleteRows.class, max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 条子流程节点")
    private List<@NotNull(groups = DeleteRows.class, message = "子流程节点 ID 不能为空")
            @Positive(groups = DeleteRows.class, message = "子流程节点 ID 必须为正数") Long> childIds;

    /** 调序目标流程行主键 ID（{@code PUT /sequence}）。 */
    @Schema(description = "调序流程行 ID")
    @SerializeAsString
    @NotNull(groups = Sequence.class, message = "调序流程行 ID 不能为空")
    @Positive(groups = Sequence.class, message = "调序流程行 ID 必须为正数")
    private Long rowId;

    /** 相邻流程行主键 ID（{@code PUT /sequence}，用于锁后核对真实相邻行）。 */
    @Schema(description = "相邻流程行 ID")
    @SerializeAsString
    @NotNull(groups = Sequence.class, message = "相邻流程行 ID 不能为空")
    @Positive(groups = Sequence.class, message = "相邻流程行 ID 必须为正数")
    private Long adjacentRowId;

    /** 移动方向（{@code UP} 上移、{@code DOWN} 下移）。 */
    @Schema(description = "移动方向：UP上移、DOWN下移")
    @NotBlank(groups = Sequence.class, message = "移动方向不能为空")
    private String direction;

    /** 可选当前列表视图查询参数（存在自定义筛选或排序时拒绝调序）。 */
    @Schema(description = "当前视图查询条件（可选）")
    @Valid
    private ApsWorkflowQueryDTO query;

    /** 推算目标增改差异列表（{@code PUT /calculations}）。 */
    @Schema(description = "推算目标增改列表")
    @Size(groups = SaveCalculations.class, max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多提交 200 条推算目标")
    @Valid
    private List<@NotNull(groups = SaveCalculations.class, message = "推算目标不能为空") ApsWorkflowCalculationDTO> calculations;

    /** 明确待删除的推算目标主键 ID 列表（{@code PUT /calculations}）。 */
    @Schema(description = "待删除推算目标 ID 列表")
    @SerializeElementsAsString
    @Size(groups = SaveCalculations.class, max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 条推算目标")
    private List<@NotNull(groups = SaveCalculations.class, message = "推算目标 ID 不能为空")
            @Positive(groups = SaveCalculations.class, message = "推算目标 ID 必须为正数") Long> removedCalcIds;

    /** 生成默认推算时针对新目标行按业务键补填的动态字段值列表（{@code PUT /calculation-defaults}）。 */
    @Schema(description = "默认推算新目标行动态列补填列表")
    @Size(groups = RestoreDefaults.class, max = 1000, message = "补填目标数量超过上限")
    @Valid
    private List<@NotNull(groups = RestoreDefaults.class, message = "补填目标不能为空")
            DefaultCalcSupplement> calculationSupplements;

    /** 生成默认推算时针对新参与项行按业务键补填的动态字段值列表（{@code PUT /calculation-defaults}）。 */
    @Schema(description = "默认推算新参与项动态列补填列表")
    @Size(groups = RestoreDefaults.class, max = 2000, message = "补填参与项数量超过上限")
    @Valid
    private List<@NotNull(groups = RestoreDefaults.class, message = "补填参与项不能为空")
            DefaultTermSupplement> termSupplements;

    /**
     * 单条生产流程主键与乐观锁版本号配对项。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class Item {

        /** 生产流程主键 ID。 */
        @Schema(description = "生产流程 ID")
        @SerializeAsString
        @NotNull(groups = Delete.class, message = "生产流程 ID 不能为空")
        @Positive(groups = Delete.class, message = "生产流程 ID 必须为正数")
        private Long id;

        /** 生产流程乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(groups = Delete.class, message = "版本号不能为空")
        @PositiveOrZero(groups = Delete.class, message = "版本号不能小于 0")
        private Integer version;
    }
}
