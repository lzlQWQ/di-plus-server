package com.diluxue.diplus.boot.module.business.aps.period.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 排产档案生产周期节点参数视图对象，定义 {@code apsPeriodRow} 完整字段权限目录。
 *
 * <p>同时在嵌套静态类 {@link Child} 上定义 {@code apsPeriodChild} 完整字段权限目录；
 * 其中 {@code summaryDays} 与 {@code diffDays} 为系统计算的只读字段（{@code editable = false}），
 * 来源流程与生产节点属性跨资源复用原查看权；全模型不含提前期字段。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsPeriodEntity.RESOURCE_ROW, name = "周期明细", purpose = FieldResource.Purpose.OUTPUT)
public class ApsPeriodRowVO implements DetailColumn {

    /** 周期参数行主键 ID（定位键；流程新增尚未填写参数时为 {@code null}）。 */
    @Schema(description = "周期参数行 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属生产周期主键 ID。 */
    @Schema(description = "所属生产周期 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long periodId;

    /** 对应的生产流程行主键 ID（稳定来源键，流程调序不挪用参数）。 */
    @Schema(description = "流程行 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long workflowRowId;

    /** 流程后续新增、当前周期尚未落参数行的待填写标志。 */
    @Schema(description = "是否待填写参数")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean pendingFlag;

    /** 来源生产节点乐观锁版本号（仅 {@code queryForOrder} 订单选方案与重排预览时填充）。 */
    @Schema(description = "来源生产节点版本号")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer nodeVersion;

    /** 周期明细动态列值映射。 */
    @Schema(description = "周期明细动态列值")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> rowExtensions;

    /** 关联生产节点主键 ID（跨资源复用 {@code apsWorkflowRow.nodeId} 查看权）。 */
    @Schema(description = "生产节点 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "nodeId")
    private Long nodeId;

    /** 生产节点名称回显（跨资源复用 {@code apsNode.name} 查看权）。 */
    @Schema(description = "生产节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "name")
    private String nodeName;

    /** 生产节点类型回显（跨资源复用 {@code apsNode.nodeType} 查看权；7 为子流程）。 */
    @Schema(description = "生产节点类型")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "nodeType")
    private Integer nodeType;

    /**
     * 排产类型回显（跨资源复用 {@code apsWorkflowRow.scheduleType} 查看权：1 主、2 次、3 不排）。
     *
     * @see ApsWorkflowEntity.ScheduleType
     */
    @Schema(description = "排产类型：1主排产、2次要排产、3不排产")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "scheduleType")
    private Integer scheduleType;

    /** 流程行序号回显（跨资源复用 {@code apsWorkflowRow.sortOrder} 查看权）。 */
    @Schema(description = "序号")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "sortOrder")
    private Integer sortOrder;

    /** 前置流程行主键 ID 回显（供流程图连线，复用 {@code apsWorkflowRow.previousRowId} 查看权）。 */
    @Schema(description = "前置流程行 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "previousRowId")
    private Long previousRowId;

    /** 前置节点名称回显（复用 {@code apsWorkflowRow.previousRowId} 查看权）。 */
    @Schema(description = "前置节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "previousRowId")
    private String previousNodeName;

    /** 后续流程行主键 ID 回显（供流程图连线，复用 {@code apsWorkflowRow.nextRowId} 查看权）。 */
    @Schema(description = "后续流程行 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "nextRowId")
    private Long nextRowId;

    /** 后续节点名称回显（复用 {@code apsWorkflowRow.nextRowId} 查看权）。 */
    @Schema(description = "后续节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "nextRowId")
    private String nextNodeName;

    /** 前置控制流程行主键 ID 回显（供流程图虚线渲染，复用 {@code apsWorkflowRow.controlRowId} 查看权）。 */
    @Schema(description = "前置控制流程行 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "controlRowId")
    private Long controlRowId;

    /** 前置控制节点名称回显（复用 {@code apsWorkflowRow.controlRowId} 查看权）。 */
    @Schema(description = "前置控制节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "controlRowId")
    private String controlNodeName;

    /** 最末节点标志回显（供流程图徽标，复用 {@code apsWorkflowRow.endFlag} 查看权）。 */
    @Schema(description = "最末节点标志：0否、1是")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "endFlag")
    private Integer endFlag;

    /** 准备周期天数（普通节点可写；类型 7 子流程父行固定返回 0 或 null，不可手改）。 */
    @Schema(description = "准备周期（天）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "准备周期", editable = true, order = 1)
    private Integer readyDays;

    /** 生产周期天数（普通节点可写；类型 7 子流程父行不落库，展示汇总周期）。 */
    @Schema(description = "生产周期（天）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产周期", editable = true, order = 2)
    private Integer productionDays;

    /** 预警周期天数（不影响汇总与主节点相差天数）。 */
    @Schema(description = "预警周期（天）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预警周期", editable = true, order = 3)
    private Integer warningDays;

    /** 目标产能（高精度十进制小数，JSON 全局序列化为字符串）。 */
    @Schema(description = "目标产能")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目标产能", editable = true, order = 4)
    private BigDecimal targetCapacity;

    /**
     * 子流程父行串并行标志（0 串行、1 并行；仅类型 7 父行生效）。
     *
     * @see ApsPeriodEntity.ParallelFlag
     */
    @Schema(description = "串并行：0串行、1并行")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "串并行", editable = true, order = 5)
    private Integer parallelFlag;

    /** 类型 7 子流程汇总周期天数（系统只读计算结果，禁止手改提交）。 */
    @Schema(description = "汇总周期（天，只读计算）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇总周期", editable = false, order = 6)
    private Integer summaryDays;

    /** 与主排产节点相差天数（系统按完整结构计算，只读禁止手改提交；缺参数受影响路径返回 null）。 */
    @Schema(description = "与主节点相差天数（只读计算）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "与主节点相差天数", editable = false, order = 7)
    private Integer diffDays;

    /** 类型 7 子流程父行下挂的子节点周期参数列表（映射主档 {@code apsPeriod.children} 父组权限）。 */
    @Schema(description = "周期子节点列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsPeriodEntity.RESOURCE, value = "children")
    private List<Child> children;

    /**
     * 生产周期子节点参数视图对象，定义 {@code apsPeriodChild} 完整字段权限目录。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    @FieldResource(value = ApsPeriodEntity.RESOURCE_CHILD, name = "周期子节点", purpose = FieldResource.Purpose.OUTPUT)
    public static class Child implements DetailColumn {

        /** 周期子节点参数主键 ID（流程新增尚未落库时为 {@code null}）。 */
        @Schema(description = "周期子节点参数 ID")
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 所属周期参数行主键 ID。 */
        @Schema(description = "所属周期参数行 ID")
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long periodRowId;

        /** 所属流程父行主键 ID。 */
        @Schema(description = "所属流程父行 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long workflowRowId;

        /** 对应流程子节点行主键 ID。 */
        @Schema(description = "流程子节点行 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long workflowChildId;

        /** 流程后续新增子节点、当前周期尚未落参数行的待填写标志。 */
        @Schema(description = "是否待填写子节点参数")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Boolean pendingFlag;

        /** 周期子节点明细动态列值映射。 */
        @Schema(description = "周期子节点动态列值")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Map<String, List<String>> rowExtensions;

        /** 关联生产节点主键 ID（复用 {@code apsWorkflowChild.nodeId} 查看权）。 */
        @Schema(description = "生产节点 ID")
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_CHILD, value = "nodeId")
        private Long nodeId;

        /** 子节点生产节点名称回显（复用 {@code apsNode.name} 查看权）。 */
        @Schema(description = "子节点名称")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "name")
        private String nodeName;

        /** 子节点生产节点类型回显（复用 {@code apsNode.nodeType} 查看权）。 */
        @Schema(description = "子节点类型")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "nodeType")
        private Integer nodeType;

        /** 子节点排产类型回显（复用 {@code apsWorkflowChild.scheduleType} 查看权）。 */
        @Schema(description = "排产类型")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_CHILD, value = "scheduleType")
        private Integer scheduleType;

        /** 子节点排序号回显（复用 {@code apsWorkflowChild.sortOrder} 查看权）。 */
        @Schema(description = "序号")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_CHILD, value = "sortOrder")
        private Integer sortOrder;

        /**
         * 参与子流程周期汇总标志（0 不参与、1 参与）。
         *
         * @see ApsPeriodEntity.SelectedFlag
         */
        @Schema(description = "参与选择：0不参与、1参与")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参与选择", editable = true, order = 1)
        private Integer selectedFlag;

        /** 子节点准备周期天数（非负整数）。 */
        @Schema(description = "准备周期（天）")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "准备周期", editable = true, order = 2)
        private Integer readyDays;

        /** 子节点生产周期天数（非负整数）。 */
        @Schema(description = "生产周期（天）")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产周期", editable = true, order = 3)
        private Integer productionDays;

        /** 子节点预警周期天数（非负整数，不影响汇总）。 */
        @Schema(description = "预警周期（天）")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预警周期", editable = true, order = 4)
        private Integer warningDays;
    }
}
