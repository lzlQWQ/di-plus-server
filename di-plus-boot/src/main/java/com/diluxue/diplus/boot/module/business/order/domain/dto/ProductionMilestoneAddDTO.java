package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

/** 生产订单周期节点新增。 */
@Data
@FieldResource(value = "productionOrderMilestoneCreate", purpose = FieldResource.Purpose.CREATE)
public class ProductionMilestoneAddDTO {
    /** 节点名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank
    @Size(max = 100)
    private String nodeName;

    /** 计划日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    private LocalDate plannedDate;

    /** 实际日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate actualDate;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;
}
