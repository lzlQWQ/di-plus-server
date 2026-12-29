package com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 排产档案生产流程行及子流程节点写入模型。
 *
 * <p>旧行携带已有主键 {@code id}，新行留空由服务端分配雪花主键；可通过 {@code clearPreviousRow}、
 * {@code clearNextRow}、{@code clearControlRow} 或显式传递对应字段标识区分省略保留与主动清空，
 * 同时支持集合全量或增删差异提交（拒绝同键同时增删）。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
public class ApsWorkflowRowDTO implements DetailColumn {

    /** 已有流程行主键 ID；新增流程行时留空。 */
    @Schema(description = "流程行 ID（新增留空）")
    @SerializeAsString
    @Positive(message = "流程行 ID 必须为正数")
    private Long id;

    /** 同批次新增多行时用于行间互指的可选客户端临时键。 */
    @Schema(description = "新增临时键（同批引用用）")
    @Size(max = 64, message = "临时键最多 64 字符")
    private String clientKey;

    /** 关联生产节点主键 ID（新增必填，保存后禁止更换）。 */
    @Schema(description = "生产节点 ID")
    @SerializeAsString
    @Positive(message = "生产节点 ID 必须为正数")
    private Long nodeId;

    /**
     * 排产类型（1 主排产、2 次要排产、3 不排产）。
     *
     * @see ApsWorkflowEntity.ScheduleType
     */
    @Schema(description = "排产类型：1主排产、2次要排产、3不排产")
    @CheckEnum(value = ApsWorkflowEntity.ScheduleType.class, message = "排产类型取值不合法")
    private Integer scheduleType;

    /** 排序号（新增省略排在当前流程末尾）。 */
    @Schema(description = "序号")
    @Min(value = 0, message = "序号不能小于 0")
    private Integer sortOrder;

    /** 前置流程行主键 ID（与后续节点互斥）。 */
    @Schema(description = "前置流程行 ID")
    @SerializeAsString
    @Positive(message = "前置流程行 ID 必须为正数")
    private Long previousRowId;

    /** 指向同批新增前置行的可选临时键。 */
    @Schema(description = "前置行临时键")
    @Size(max = 64, message = "前置行临时键最多 64 字符")
    private String previousClientKey;

    /** 显式清空前置流程行标志。 */
    @Schema(description = "是否清空前置节点")
    private Boolean clearPreviousRow;

    /** 后续流程行主键 ID（与前置节点互斥）。 */
    @Schema(description = "后续流程行 ID")
    @SerializeAsString
    @Positive(message = "后续流程行 ID 必须为正数")
    private Long nextRowId;

    /** 指向同批新增后续行的可选临时键。 */
    @Schema(description = "后续行临时键")
    @Size(max = 64, message = "后续行临时键最多 64 字符")
    private String nextClientKey;

    /** 显式清空后续流程行标志。 */
    @Schema(description = "是否清空后续节点")
    private Boolean clearNextRow;

    /** 前置控制流程行主键 ID。 */
    @Schema(description = "前置控制流程行 ID")
    @SerializeAsString
    @Positive(message = "前置控制流程行 ID 必须为正数")
    private Long controlRowId;

    /** 指向同批新增控制行的可选临时键。 */
    @Schema(description = "前置控制行临时键")
    @Size(max = 64, message = "前置控制行临时键最多 64 字符")
    private String controlClientKey;

    /** 显式清空前置控制流程行标志。 */
    @Schema(description = "是否清空前置控制节点")
    private Boolean clearControlRow;

    /** 最末节点标志（0 否、1 是；同流程至多一个为 1）。 */
    @Schema(description = "最末节点标志：0否、1是")
    @Min(value = 0, message = "最末节点标志取值不合法")
    @Max(value = 1, message = "最末节点标志取值不合法")
    private Integer endFlag;

    /** 工序组 ID 全量替换列表（与 added/removed 差异模式二选一）。 */
    @Schema(description = "工序组 ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "工序组最多选择 200 项")
    private List<@NotNull(message = "工序组 ID 不能为空") @Positive(message = "工序组 ID 必须为正数") Long> processGroupIds;

    /** 工序组 ID 增量添加列表。 */
    @Schema(description = "新增工序组 ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多新增 200 项工序组")
    private List<@NotNull(message = "工序组 ID 不能为空") @Positive(message = "工序组 ID 必须为正数") Long> addedProcessGroupIds;

    /** 工序组 ID 明确移除列表。 */
    @Schema(description = "移除工序组 ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多移除 200 项工序组")
    private List<@NotNull(message = "工序组 ID 不能为空") @Positive(message = "工序组 ID 必须为正数") Long> removedProcessGroupIds;

    /** 指定生产单位（部门）ID 全量替换列表（与 added/removed 差异模式二选一）。 */
    @Schema(description = "生产单位（部门）ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "生产单位最多选择 200 项")
    private List<@NotNull(message = "部门 ID 不能为空") @Positive(message = "部门 ID 必须为正数") Long> departmentIds;

    /** 指定生产单位（部门）ID 增量添加列表。 */
    @Schema(description = "新增生产单位 ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多新增 200 项生产单位")
    private List<@NotNull(message = "部门 ID 不能为空") @Positive(message = "部门 ID 必须为正数") Long> addedDepartmentIds;

    /** 指定生产单位（部门）ID 明确移除列表。 */
    @Schema(description = "移除生产单位 ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多移除 200 项生产单位")
    private List<@NotNull(message = "部门 ID 不能为空") @Positive(message = "部门 ID 必须为正数") Long> removedDepartmentIds;

    /** 流程行明细动态列值增量补丁（审计忽略原文）。 */
    @Schema(description = "流程行动态列值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;

    /** 仅节点类型 7（子流程）父行允许维护的子流程节点增改差异列表。 */
    @Schema(description = "子流程节点增改列表")
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "子流程节点单次最多提交 200 项")
    @Valid
    private List<@NotNull(message = "子流程节点不能为空") Child> children;

    /** 仅节点类型 7（子流程）父行明确移除的子流程节点主键 ID 列表。 */
    @Schema(description = "明确删除的子流程节点 ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 项子流程节点")
    private List<@NotNull(message = "子节点 ID 不能为空") @Positive(message = "子节点 ID 必须为正数") Long> removedChildIds;

    /**
     * 子流程节点写入模型（映射 {@code aps_workflow_child}，仅允许排产类型 2/3，排除类型 7）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class Child implements DetailColumn {

        /** 已有子流程节点行主键 ID；新增子项时留空。 */
        @Schema(description = "子流程节点行 ID（新增留空）")
        @SerializeAsString
        @Positive(message = "子流程节点行 ID 必须为正数")
        private Long id;

        /** 子节点关联的生产节点主键 ID（新增必填，保存后禁止更换，排除节点类型 7）。 */
        @Schema(description = "生产节点 ID")
        @SerializeAsString
        @Positive(message = "生产节点 ID 必须为正数")
        private Long nodeId;

        /** 排产类型（仅允许 2 次要排产、3 不排产）。 */
        @Schema(description = "排产类型：2次要排产、3不排产")
        @Min(value = 2, message = "子流程节点排产类型仅支持次要排产或不排产")
        @Max(value = 3, message = "子流程节点排产类型仅支持次要排产或不排产")
        private Integer scheduleType;

        /** 子节点排序号（新增省略排在所属父行末尾）。 */
        @Schema(description = "序号")
        @Min(value = 0, message = "序号不能小于 0")
        private Integer sortOrder;

        /** 子流程节点明细动态列值增量补丁（审计忽略原文）。 */
        @Schema(description = "子流程节点动态列值")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }
}
