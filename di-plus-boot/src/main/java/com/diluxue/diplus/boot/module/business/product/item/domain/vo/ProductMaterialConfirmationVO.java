package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDateTime;
import lombok.Data;

/** 款号用料行确认、审核结果只读，替代色号独立授权。 */
@Data
@FieldResource(value = "productMaterialConfirmation", name = "款号用料确认", purpose = FieldResource.Purpose.OUTPUT)
public class ProductMaterialConfirmationVO {
    /** 是否已确认。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "确认状态", editable = false, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean confirmed;
    /** 确认人快照。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "确认人", editable = false, order = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String confirmedByName;
    /** 确认时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "确认时间", editable = false, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime confirmedAt;

    /** 审核与确认为不同状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料审核状态", editable = false, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean approved;
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料审核人", editable = false, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String approvedByName;
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料审核时间", editable = false, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime approvedAt;
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "替代色号", editable = true, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String alternateColor;
}
