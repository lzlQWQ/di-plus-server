package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;

/** 生产订单周期节点，只读快照由服务端生成。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "productionOrderMilestone", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单周期节点")
public class ProductionMilestoneVO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;

    /** 明细行主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 关联生产节点主键，沿用节点名称查看权并按来源可见范围裁剪。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeName")
    private Long nodeId;

    /** 节点名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "节点名称", editable = true, order = 1)
    private String nodeName;

    /** 自动排入来源的生产流程行主键，沿用节点名称查看权并按来源可见范围裁剪。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeName")
    private Long workflowRowId;

    /** 计划日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划日期", editable = true, order = 2)
    private LocalDate plannedDate;

    /** 计划日期手调标志（只读展示：0 未手调、1 已手调，沿用计划日期查看权）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedDate")
    private Integer manualAdjustedFlag;

    /** 实际日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实际日期", editable = true, order = 3)
    private LocalDate actualDate;

    /** 单件工时（分钟）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件工时（分钟）", editable = true, order = 5)
    private Integer workMinutes;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
    private String remark;

    /** 新增与编辑分别授权。 */
    @FieldResource(value = "productionOrderMilestoneCreate", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单周期节点·新增")
    public static class Creation {
        /** 节点名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "节点名称", editable = true, order = 1)
        private Boolean nodeName;

        /** 计划日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划日期", editable = true, order = 2)
        private Boolean plannedDate;

        /** 实际日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实际日期", editable = true, order = 3)
        private Boolean actualDate;

        /** 单件工时（分钟）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件工时（分钟）", editable = true, order = 5)
        private Boolean workMinutes;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }
}
