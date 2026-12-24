package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import lombok.EqualsAndHashCode;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

/** 生产订单周期节点局部编辑。 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "productionOrderMilestone", purpose = FieldResource.Purpose.UPDATE)
public class ProductionMilestoneUpdateDTO extends ProductionSnapshotPatch {
    /** 节点名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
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
