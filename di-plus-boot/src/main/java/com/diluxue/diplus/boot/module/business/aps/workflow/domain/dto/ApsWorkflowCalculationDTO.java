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
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 排产档案生产流程推算目标及参与周期节点写入模型。
 *
 * <p>推算目标按旧行主键 {@code id} 定位，新行留空由服务端分配主键；同一目标下可增量提交
 * {@code terms} 增改项与 {@code removedTermIds} 明确删除项。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
public class ApsWorkflowCalculationDTO implements DetailColumn {

    /** 已有推算目标主键 ID；新增目标时留空。 */
    @Schema(description = "推算目标 ID（新增留空）")
    @SerializeAsString
    @Positive(message = "推算目标 ID 必须为正数")
    private Long id;

    /**
     * 起点类别（1 流程行、2 开单日期、3 倒排基准日期）。
     *
     * @see ApsWorkflowEntity.CalcStartType
     */
    @Schema(description = "起点类别：1流程节点、2开单日期、3倒排基准日期")
    @CheckEnum(value = ApsWorkflowEntity.CalcStartType.class, message = "推算起点类别取值不合法")
    private Integer startType;

    /** 起点流程行主键 ID（仅 {@code startType=1} 时必填，其他起点类别须为 null）。 */
    @Schema(description = "起点流程行 ID")
    @SerializeAsString
    @Positive(message = "起点流程行 ID 必须为正数")
    private Long startRowId;

    /** 目标流程行主键 ID（必为本流程有效行）。 */
    @Schema(description = "目标流程行 ID")
    @SerializeAsString
    @Positive(message = "目标流程行 ID 必须为正数")
    private Long targetRowId;

    /** 推算目标明细动态列值增量补丁（审计忽略原文）。 */
    @Schema(description = "推算目标动态列值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;

    /** 参与推算的周期节点增改列表。 */
    @Schema(description = "参与推算的周期节点增改列表")
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单个推算目标最多提交 200 个参与节点")
    @Valid
    private List<@NotNull(message = "参与节点不能为空") Term> terms;

    /** 明确删除的参与周期节点主键 ID 列表。 */
    @Schema(description = "明确删除的参与节点 ID 列表")
    @SerializeElementsAsString
    @Size(max = ApsWorkflowEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 个参与节点")
    private List<@NotNull(message = "参与节点 ID 不能为空") @Positive(message = "参与节点 ID 必须为正数") Long> removedTermIds;

    /**
     * 参与推算的周期节点写入模型（映射 {@code aps_workflow_term}）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class Term implements DetailColumn {

        /** 已有参与项主键 ID；新增时留空。 */
        @Schema(description = "参与项 ID（新增留空）")
        @SerializeAsString
        @Positive(message = "参与项 ID 必须为正数")
        private Long id;

        /** 提供周期时长的本流程行主键 ID（允许等于目标行本身）。 */
        @Schema(description = "周期节点流程行 ID")
        @SerializeAsString
        @Positive(message = "周期节点流程行 ID 必须为正数")
        private Long workflowRowId;

        /**
         * 推算方式（1 加周期、2 减周期）。
         *
         * @see ApsWorkflowEntity.CalcTermMode
         */
        @Schema(description = "推算方式：1加周期、2减周期")
        @CheckEnum(value = ApsWorkflowEntity.CalcTermMode.class, message = "推算方式取值不合法")
        private Integer mode;

        /** 推算参与项明细动态列值增量补丁（审计忽略原文）。 */
        @Schema(description = "推算参与项动态列值")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 生成默认推算时针对新目标行按业务键补填动态字段的请求项（仅允许匹配新行，拒绝覆写旧行或伪造键）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class DefaultCalcSupplement {

        /** 起点类别（1 流程行、3 倒排基准日期）。 */
        @Schema(description = "起点类别")
        @NotNull(message = "起点类别不能为空")
        @CheckEnum(value = ApsWorkflowEntity.CalcStartType.class, message = "起点类别取值不合法")
        private Integer startType;

        /** 起点流程行主键 ID（{@code startType=1} 时非空，{@code startType=3} 时为 null）。 */
        @Schema(description = "起点流程行 ID")
        @SerializeAsString
        @Positive(message = "起点流程行 ID 必须为正数")
        private Long startRowId;

        /** 目标流程行主键 ID。 */
        @Schema(description = "目标流程行 ID")
        @SerializeAsString
        @NotNull(message = "目标流程行 ID 不能为空")
        @Positive(message = "目标流程行 ID 必须为正数")
        private Long targetRowId;

        /** 仅针对该新目标行补填的授权动态列值（审计忽略原文）。 */
        @Schema(description = "新目标行动态列补填值")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 生成默认推算时针对新参与项行按业务键补填动态字段的请求项（仅允许匹配新行，拒绝覆写旧行或伪造键）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class DefaultTermSupplement {

        /** 起点类别（1 流程行、3 倒排基准日期）。 */
        @Schema(description = "起点类别")
        @NotNull(message = "起点类别不能为空")
        @CheckEnum(value = ApsWorkflowEntity.CalcStartType.class, message = "起点类别取值不合法")
        private Integer startType;

        /** 起点流程行主键 ID（{@code startType=1} 时非空，{@code startType=3} 时为 null）。 */
        @Schema(description = "起点流程行 ID")
        @SerializeAsString
        @Positive(message = "起点流程行 ID 必须为正数")
        private Long startRowId;

        /** 目标流程行主键 ID。 */
        @Schema(description = "目标流程行 ID")
        @SerializeAsString
        @NotNull(message = "目标流程行 ID 不能为空")
        @Positive(message = "目标流程行 ID 必须为正数")
        private Long targetRowId;

        /** 提供周期时长的流程行主键 ID。 */
        @Schema(description = "周期节点流程行 ID")
        @SerializeAsString
        @NotNull(message = "周期节点流程行 ID 不能为空")
        @Positive(message = "周期节点流程行 ID 必须为正数")
        private Long workflowRowId;

        /** 仅针对该新参与项补填的授权动态列值（审计忽略原文）。 */
        @Schema(description = "新参与项动态列补填值")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }
}
