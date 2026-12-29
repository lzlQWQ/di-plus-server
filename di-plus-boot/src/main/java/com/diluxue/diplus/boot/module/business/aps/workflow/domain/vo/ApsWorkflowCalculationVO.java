package com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 排产档案生产流程推算目标视图对象，定义 {@code apsWorkflowCalc} 完整字段权限目录。
 *
 * <p>同时在嵌套静态类 {@link Term} 上定义 {@code apsWorkflowTerm} 字段权限目录，并在
 * {@link DefaultMissingPayload} 中承载生成默认推算时新行缺失授权必填动态字段的结构化响应。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsWorkflowEntity.RESOURCE_CALC, name = "生产流程推算目标", purpose = FieldResource.Purpose.OUTPUT)
public class ApsWorkflowCalculationVO implements DetailColumn {

    /** 推算目标雪花主键 ID。 */
    @Schema(description = "推算目标 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属生产流程主键 ID。 */
    @Schema(description = "所属生产流程 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long workflowId;

    /** 推算目标明细动态列值映射。 */
    @Schema(description = "推算目标动态列值")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> rowExtensions;

    /**
     * 起点类别（1 流程行、2 开单日期、3 倒排基准日期）。
     *
     * @see ApsWorkflowEntity.CalcStartType
     */
    @Schema(description = "起点类别：1流程节点、2开单日期、3倒排基准日期")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起点类别", editable = true, order = 1)
    private Integer startType;

    /** 起点流程行主键 ID（{@code startType=1} 非空，日期基准为 null）。 */
    @Schema(description = "起点流程行 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起点节点", editable = true, order = 2)
    private Long startRowId;

    /** 起点展示名称（流程行返回授权节点名，日期基准返回对应口径名称）。 */
    @Schema(description = "起点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "startRowId")
    private String startNodeName;

    /** 目标流程行主键 ID。 */
    @Schema(description = "目标流程行 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "推算节点", editable = true, order = 3)
    private Long targetRowId;

    /** 目标节点名称回显（服务层同步核验来源节点名称查看权）。 */
    @Schema(description = "推算节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "targetRowId")
    private String targetNodeName;

    /** 参与推算的周期节点列表（映射主档 {@code apsWorkflow.terms} 父组权限）。 */
    @Schema(description = "参与推算的周期节点列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE, value = "terms")
    private List<Term> terms;

    /**
     * 参与推算的周期节点视图对象，定义 {@code apsWorkflowTerm} 字段权限目录。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    @FieldResource(value = ApsWorkflowEntity.RESOURCE_TERM, name = "生产流程推算参与项", purpose = FieldResource.Purpose.OUTPUT)
    public static class Term implements DetailColumn {

        /** 参与项主键 ID。 */
        @Schema(description = "参与项 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 所属推算目标主键 ID。 */
        @Schema(description = "所属推算目标 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long calcId;

        /** 参与项明细动态列值映射。 */
        @Schema(description = "推算参与项动态列值")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Map<String, List<String>> rowExtensions;

        /** 提供周期时长的流程行主键 ID。 */
        @Schema(description = "周期节点流程行 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期节点", editable = true, order = 1)
        private Long workflowRowId;

        /** 周期节点名称回显（服务层同步核验来源节点名称查看权）。 */
        @Schema(description = "周期节点名称")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "workflowRowId")
        private String workflowRowNodeName;

        /**
         * 推算方式（1 加周期、2 减周期）。
         *
         * @see ApsWorkflowEntity.CalcTermMode
         */
        @Schema(description = "推算方式：1加周期、2减周期")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "推算方式", editable = true, order = 2)
        private Integer mode;
    }

    /**
     * 生成默认推算缺少必填动态字段时的结构化回传数据（随校验失败响应返回，不含未授权列）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class DefaultMissingPayload {

        /** 服务端当前锁定的页面设计发布版本，客户端补填重交时原样回传。 */
        @Schema(description = "当前页面设计发布版本")
        private Integer designRevision;

        /** 缺失授权必填动态字段的新推算目标列表。 */
        @Schema(description = "缺失必填动态字段的新推算目标列表")
        private List<MissingCalcItem> missingCalculations;

        /** 缺失授权必填动态字段的新参与项列表。 */
        @Schema(description = "缺失必填动态字段的新参与项列表")
        private List<MissingTermItem> missingTerms;
    }

    /**
     * 单条缺失必填动态字段的新推算目标定位键（起点类别 + 起点行 + 目标行）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class MissingCalcItem {

        /** 起点类别（1 流程行、3 倒排基准）。 */
        @Schema(description = "起点类别")
        private Integer startType;

        /** 起点流程行主键 ID（倒排基准为 null）。 */
        @Schema(description = "起点流程行 ID")
        @SerializeAsString
        private Long startRowId;

        /** 起点展示名称（按查看权裁剪）。 */
        @Schema(description = "起点名称")
        private String startNodeName;

        /** 目标流程行主键 ID。 */
        @Schema(description = "目标流程行 ID")
        @SerializeAsString
        private Long targetRowId;

        /** 目标节点展示名称（按查看权裁剪）。 */
        @Schema(description = "目标节点名称")
        private String targetNodeName;

        /** 缺失的授权可新增填写必填动态字段编码列表。 */
        @Schema(description = "缺失字段编码列表")
        private List<String> missingFieldCodes;
    }

    /**
     * 单条缺失必填动态字段的新推算参与项定位键（起点类别 + 起点行 + 目标行 + 周期节点行）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class MissingTermItem {

        /** 起点类别（1 流程行、3 倒排基准）。 */
        @Schema(description = "起点类别")
        private Integer startType;

        /** 起点流程行主键 ID（倒排基准为 null）。 */
        @Schema(description = "起点流程行 ID")
        @SerializeAsString
        private Long startRowId;

        /** 起点展示名称（按查看权裁剪）。 */
        @Schema(description = "起点名称")
        private String startNodeName;

        /** 目标流程行主键 ID。 */
        @Schema(description = "目标流程行 ID")
        @SerializeAsString
        private Long targetRowId;

        /** 目标节点展示名称（按查看权裁剪）。 */
        @Schema(description = "目标节点名称")
        private String targetNodeName;

        /** 提供周期时长的流程行主键 ID。 */
        @Schema(description = "周期节点流程行 ID")
        @SerializeAsString
        private Long workflowRowId;

        /** 周期节点展示名称（按查看权裁剪）。 */
        @Schema(description = "周期节点名称")
        private String workflowRowNodeName;

        /** 推算方式（1 加周期、2 减周期）。 */
        @Schema(description = "推算方式")
        private Integer mode;

        /** 缺失的授权可新增填写必填动态字段编码列表。 */
        @Schema(description = "缺失字段编码列表")
        private List<String> missingFieldCodes;
    }
}
