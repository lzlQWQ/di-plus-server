package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;

/** 仅按生产订单范围输出用料计划。 */
@Data
@FieldResource(value = "materialPlan", purpose = FieldResource.Purpose.OUTPUT, name = "订单物料计划")
public class MaterialPlanVO {
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据编号", editable = false, order = 2)
    private String orderNo;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = false, order = 3)
    private LocalDate deliveryDate;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求明细", editable = false, order = 5)
    private List<MaterialPlanLineVO> lines;

    /** 公司是否要求转单前审核计划。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "须审核计划", editable = false, order = 6)
    private Boolean approvalRequired;

    /** 生产单冻结的物料计划审核结果。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划已审核", editable = false, order = 7)
    private Boolean approved;

    /** 部分审核时整单尚未通过。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划部分审核", editable = false, order = 8)
    private Boolean partialApproved;

    /** 公司启用后，需先确认所选行才可审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "须确认备料", editable = false, order = 9)
    private Boolean confirmationRequired;
}
