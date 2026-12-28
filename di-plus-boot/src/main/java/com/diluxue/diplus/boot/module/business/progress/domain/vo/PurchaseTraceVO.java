package com.diluxue.diplus.boot.module.business.progress.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDate;
import lombok.Data;

/**
 * 采购进度追溯。按采购行和业务发生记录分别授权，不公开内部人员主键。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "purchaseTrace", purpose = FieldResource.Purpose.OUTPUT, name = "采购进度追溯")
public class PurchaseTraceVO {
    /** 来源记录主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 来源类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = false, order = 1)
    private String kind;

    /** 来源单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单号", editable = false, order = 2)
    private String number;

    /** 业务日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = false, order = 3)
    private LocalDate bizDate;

    /** 来源状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源状态", editable = false, order = 4)
    private String status;

    /** 数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = false, order = 5)
    private String quantity;

    /** 不合格数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = false, order = 6)
    private String rejected;

    /** 批次。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 7)
    private String batch;
}
