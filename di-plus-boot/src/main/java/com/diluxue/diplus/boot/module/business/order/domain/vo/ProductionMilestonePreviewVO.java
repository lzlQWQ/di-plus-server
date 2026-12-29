package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 生产订单按交期预览周期节点的返回模型，按新增、更新、保留分组输出试算结果及版本依据。
 *
 * <p>严格不返回实际完工日期等受限完工信息，防止通过预览响应或说明文案侧信道泄露无权查看的字段。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productionOrder", purpose = FieldResource.Purpose.OUTPUT)
public class ProductionMilestonePreviewVO {

    /** 本次预览依据的生产周期主键 ID。 */
    @Schema(description = "生产周期 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "periodName")
    private Long periodId;

    /** 本次预览依据的生产周期名称。 */
    @Schema(description = "生产周期名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "periodName")
    private String periodName;

    /** 本次预览依据的生产周期乐观锁版本号。 */
    @Schema(description = "生产周期版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer periodVersion;

    /** 来源生产流程主键 ID。 */
    @Schema(description = "来源生产流程 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long workflowId;

    /** 来源生产流程乐观锁版本号。 */
    @Schema(description = "来源生产流程版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer workflowVersion;

    /** 来源流程全部生产节点的版本号映射（键为节点主键字符串）。 */
    @Schema(description = "来源生产节点版本号映射")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, Integer> nodeVersions;

    /** 本次排期试算使用的起点日期。 */
    @Schema(description = "排期起点日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDate startDate;

    /** 本次普通节点均分使用的止点日期（最晚下线日与出厂日中较早者）。 */
    @Schema(description = "普通节点均分止点日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDate endDate;

    /** 预览建议新增的自动节点列表。 */
    @Schema(description = "建议新增节点列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "milestones")
    private List<Row> added;

    /** 预览建议更新计划完成日期的已有自动节点列表。 */
    @Schema(description = "建议更新节点列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "milestones")
    private List<Row> updated;

    /** 预览中按保护或重合规则原样保留的节点列表。 */
    @Schema(description = "保留不变节点列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "milestones")
    private List<Row> kept;

    /**
     * 预览结果中的单条周期节点展示项（不含实际完成日期或受限完工资料）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "productionOrderMilestone", purpose = FieldResource.Purpose.OUTPUT)
    public static class Row {

        /** 已有订单周期节点行主键 ID（新增建议项为空）。 */
        @Schema(description = "原周期节点行 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 自动排入来源的生产流程行主键 ID（手工或历史纯文本行为空）。 */
        @Schema(description = "来源生产流程行 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeName")
        private Long workflowRowId;

        /** 关联的生产节点主键 ID（纯手工文本行为空）。 */
        @Schema(description = "关联生产节点 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeName")
        private Long nodeId;

        /** 节点名称（绑定档案取档案名称，手工/历史行保留原名称）。 */
        @Schema(description = "节点名称")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeName")
        private String nodeName;

        /** 更新前的原计划完成日期（仅更新行回传）。 */
        @Schema(description = "原计划完成日期")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedDate")
        private LocalDate previousPlannedDate;

        /** 本次预览计算或保留的计划完成日期。 */
        @Schema(description = "目标或保留的计划完成日期")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedDate")
        private LocalDate plannedDate;

        /** 来源流程行排序号（无来源流程行的保留项可为空）。 */
        @Schema(description = "来源流程排序号")
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Integer sortOrder;

        /** 计划日期手调标志（0 未手调，1 已手调）。 */
        @Schema(description = "手调标志：0未手调、1已手调")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedDate")
        private Integer manualAdjustedFlag;

        /** 分组说明文案（无 actualDate 查看权时不泄露完工状态）。 */
        @Schema(description = "变动或保留原因说明")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private String reason;
    }
}
