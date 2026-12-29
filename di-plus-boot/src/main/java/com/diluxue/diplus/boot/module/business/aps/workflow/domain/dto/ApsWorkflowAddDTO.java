package com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 排产档案生产流程主档新增请求参数。
 *
 * <p>{@code name} 与 {@code orderType} 标记 {@code requiredOnCreate = true}；流程允许先保存空主档，
 * 未传的可选口径由服务端按业务默认规则补齐。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsWorkflowEntity.RESOURCE, purpose = FieldResource.Purpose.CREATE)
public class ApsWorkflowAddDTO {

    /** 随新建同事务保存的主档动态字段值映射（审计忽略原文）。 */
    @Schema(description = "动态字段值")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 可选页面设计发布版本（传入时服务端共享锁核验与当前发布版本一致）。 */
    @Schema(description = "页面设计发布版本")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Min(value = 0, message = "页面设计版本不合法")
    private Integer designRevision;

    /** 流程名称（必填，公司内有效名称唯一）。 */
    @Schema(description = "流程名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "流程名称不能为空")
    @Size(max = 255, message = "流程名称最多 255 字符")
    private String name;

    /**
     * 适用订单类型（必填项；省略时服务端按默认 0 订单流程补齐）。
     *
     * @see ApsWorkflowEntity.OrderType
     */
    @Schema(description = "适用订单类型：0订单流程、1样板流程、2面料生产订单流程")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @CheckEnum(value = ApsWorkflowEntity.OrderType.class, message = "适用订单类型取值不合法")
    private Integer orderType;

    /**
     * 倒排依据（默认 0 出厂日期、1 交货日期）。
     *
     * @see ApsWorkflowEntity.ReverseDateType
     */
    @Schema(description = "倒排依据：0出厂日期、1交货日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ApsWorkflowEntity.ReverseDateType.class, message = "倒排依据取值不合法")
    private Integer reverseDateType;

    /**
     * 开始日期算法（默认 0 完成日期减准备周期和生产周期、1 完成日期减准备周期）。
     *
     * @see ApsWorkflowEntity.StartDateCalc
     */
    @Schema(description = "开始日期算法：0减准备和生产周期、1只减准备周期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ApsWorkflowEntity.StartDateCalc.class, message = "开始日期算法取值不合法")
    private Integer startDateCalc;

    /** 订单类别（关联字典 {@code order_class}，允许留空）。 */
    @Schema(description = "订单类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "订单类别最多 100 字符")
    private String orderClass;

    /**
     * 单据标签（0 首单、1 返单，允许留空）。
     *
     * @see ApsWorkflowEntity.BillTag
     */
    @Schema(description = "单据标签：0首单、1返单")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ApsWorkflowEntity.BillTag.class, message = "单据标签取值不合法")
    private Integer billTag;

    /**
     * 汇报方式（默认 1 按节点顺序、2 不限顺序）。
     *
     * @see ApsWorkflowEntity.ReportType
     */
    @Schema(description = "汇报方式：1按节点顺序、2不限顺序")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ApsWorkflowEntity.ReportType.class, message = "汇报方式取值不合法")
    private Integer reportType;

    /**
     * 正排依据（默认 1 开单日期、2 预计上线日、3 审核时间）。
     *
     * @see ApsWorkflowEntity.ForwardDateType
     */
    @Schema(description = "正排依据：1开单日期、2预计上线日、3审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ApsWorkflowEntity.ForwardDateType.class, message = "正排依据取值不合法")
    private Integer forwardDateType;

    /**
     * 延期天数口径（默认 1 最新日期、2 最早日期）。
     *
     * @see ApsWorkflowEntity.DelayDayType
     */
    @Schema(description = "延期天数口径：1最新日期、2最早日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ApsWorkflowEntity.DelayDayType.class, message = "延期天数口径取值不合法")
    private Integer delayDayType;
}
