package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import lombok.EqualsAndHashCode;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

/** 生产订单周期节点局部编辑（禁止客户端写入自动来源或手调标志）。 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "productionOrderMilestone", purpose = FieldResource.Purpose.UPDATE, newRow = ProductionMilestoneAddDTO.class)
public class ProductionMilestoneUpdateDTO extends ProductionSnapshotPatch implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;

    /** 绑定的生产节点档案主键，与节点名称共用编辑权限。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeName")
    @Positive
    private Long nodeId;

    /**
     * 记录生产节点主键显式提交。
     *
     * 执行流程：步骤一 -> 在当前请求上下文记录 nodeId 提交痕迹 -> 步骤二 -> 保存传入值。
     *
     * @param input 生产节点档案主键（null 表示解除绑定改为手工节点）
     */
    public void setNodeId(Long input) {
        // 显式记录提交属性以区分省略与主动清空节点绑定
        record("nodeId");
        this.nodeId = input;
    }

    /** 节点名称（选择 nodeId 时由服务端取档案名称，否则手工必填）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String nodeName;

    /** 记录节点名称显式提交。 */
    public void setNodeName(String input) {
        record("nodeName");
        this.nodeName = input;
    }

    /** 计划日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private LocalDate plannedDate;

    /** 记录计划日期显式提交。 */
    public void setPlannedDate(LocalDate input) {
        record("plannedDate");
        this.plannedDate = input;
    }

    /** 实际日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate actualDate;

    /** 记录实际日期显式提交。 */
    public void setActualDate(LocalDate input) {
        record("actualDate");
        this.actualDate = input;
    }

    /** 单件工时（分钟）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.PositiveOrZero
    private Integer workMinutes;

    /** 跟踪显式变更，未提交保留。 */
    public void setWorkMinutes(Integer input) {
        record("workMinutes");
        this.workMinutes = input;
    }

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;

    /** 记录备注显式提交。 */
    public void setRemark(String input) {
        record("remark");
        this.remark = input;
    }
}
