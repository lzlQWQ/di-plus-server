package com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 排产档案生产流程节点行视图对象，定义 {@code apsWorkflowRow} 完整字段权限目录。
 *
 * <p>同时在嵌套静态类 {@link Child} 上定义 {@code apsWorkflowChild} 完整字段权限目录；
 * 两者均实现 {@link DetailColumn} 以无缝接入动态明细列与明细工作簿。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsWorkflowEntity.RESOURCE_ROW, name = "生产流程节点", purpose = FieldResource.Purpose.OUTPUT)
public class ApsWorkflowRowVO implements DetailColumn {

    /** 流程行雪花主键 ID（定位键，不单独控制权限）。 */
    @Schema(description = "流程行 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属生产流程主键 ID（定位键）。 */
    @Schema(description = "所属生产流程 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long workflowId;

    /** 流程行明细动态列值映射。 */
    @Schema(description = "流程行动态列值")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> rowExtensions;

    /** 生产节点主键 ID。 */
    @Schema(description = "生产节点 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产节点", editable = true, order = 1)
    private Long nodeId;

    /** 生产节点名称回显（跨资源复用 {@code apsNode.name} 查看权，服务层同步核对来源范围）。 */
    @Schema(description = "生产节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "name")
    private String nodeName;

    /** 生产节点类型回显（跨资源复用 {@code apsNode.nodeType} 查看权）。 */
    @Schema(description = "生产节点类型")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "nodeType")
    private Integer nodeType;

    /**
     * 排产类型（1 主排产、2 次要排产、3 不排产）。
     *
     * @see ApsWorkflowEntity.ScheduleType
     */
    @Schema(description = "排产类型：1主排产、2次要排产、3不排产")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排产类型", editable = true, order = 2)
    private Integer scheduleType;

    /** 前置流程行主键 ID。 */
    @Schema(description = "前置流程行 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "前置节点", editable = true, order = 3)
    private Long previousRowId;

    /** 前置节点名称回显（服务层同步核验前置行查看权与来源节点名称查看权）。 */
    @Schema(description = "前置节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "previousRowId")
    private String previousNodeName;

    /** 后续流程行主键 ID。 */
    @Schema(description = "后续流程行 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "后续节点", editable = true, order = 4)
    private Long nextRowId;

    /** 后续节点名称回显（服务层同步核验后续行查看权与来源节点名称查看权）。 */
    @Schema(description = "后续节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nextRowId")
    private String nextNodeName;

    /** 工序组主键 ID 列表（多选）。 */
    @Schema(description = "工序组 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序组", editable = true, order = 5)
    private List<Long> processGroupIds;

    /** 工序组名称回显列表（跨资源复用 {@code processGroup.name} 查看权）。 */
    @Schema(description = "工序组名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_GROUP, value = "name")
    private List<String> processGroupNames;

    /** 生产单位（指定部门）主键 ID 列表（多选）。 */
    @Schema(description = "生产单位（部门）ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单位", editable = true, order = 6)
    private List<Long> departmentIds;

    /** 生产单位（部门）名称回显列表（与 {@code departmentIds} 共用字段权限，服务层同步核验部门查询权）。 */
    @Schema(description = "生产单位名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departmentIds")
    private List<String> departmentNames;

    /** 排序号（升序排列）。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 7)
    private Integer sortOrder;

    /** 前置控制流程行主键 ID。 */
    @Schema(description = "前置控制流程行 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "前置控制节点", editable = true, order = 8)
    private Long controlRowId;

    /** 前置控制节点名称回显（服务层同步核验来源节点名称查看权）。 */
    @Schema(description = "前置控制节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "controlRowId")
    private String controlNodeName;

    /** 最末节点标志（0 否、1 是）。 */
    @Schema(description = "最末节点标志：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最末节点", editable = true, order = 9)
    private Integer endFlag;

    /** 节点类型为 7（子流程）时所属的子流程节点列表（映射主档 {@code apsWorkflow.children} 父组权限）。 */
    @Schema(description = "子流程节点列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE, value = "children")
    private List<Child> children;

    /**
     * 生产流程子节点视图对象，定义 {@code apsWorkflowChild} 字段权限目录。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    @FieldResource(value = ApsWorkflowEntity.RESOURCE_CHILD, name = "生产流程子节点", purpose = FieldResource.Purpose.OUTPUT)
    public static class Child implements DetailColumn {

        /** 子流程节点行主键 ID。 */
        @Schema(description = "子流程节点行 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 所属流程行主键 ID。 */
        @Schema(description = "所属流程行 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long workflowRowId;

        /** 子流程节点明细动态列值映射。 */
        @Schema(description = "子流程节点动态列值")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Map<String, List<String>> rowExtensions;

        /** 子节点关联的生产节点主键 ID。 */
        @Schema(description = "生产节点 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子节点", editable = true, order = 1)
        private Long nodeId;

        /** 子节点名称回显（跨资源复用 {@code apsNode.name} 查看权）。 */
        @Schema(description = "子节点名称")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "name")
        private String nodeName;

        /** 子节点类型回显（跨资源复用 {@code apsNode.nodeType} 查看权）。 */
        @Schema(description = "子节点类型")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "nodeType")
        private Integer nodeType;

        /** 子节点排产类型（仅 2 次要排产、3 不排产）。 */
        @Schema(description = "排产类型：2次要排产、3不排产")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排产类型", editable = true, order = 2)
        private Integer scheduleType;

        /** 子节点排序号。 */
        @Schema(description = "序号")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 3)
        private Integer sortOrder;
    }
}
