package com.diluxue.diplus.boot.module.business.cost.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

/**
 * 制单成本明细。来源与成本字段均授权后才返回，操作日志不写入成本内容。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "mpsCostLine", name = "制单成本明细", purpose = FieldResource.Purpose.OUTPUT)
public class MpsCostLineVO {
    /** 来源主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long sourceId;

    /** 费用类别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用类别", editable = false, order = 1)
    private String kind;

    /** 来源类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = false, order = 2)
    private String kindCode;

    /** 来源单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单号", editable = false, order = 3)
    private String sourceNo;

    /** 项目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目", editable = false, order = 4)
    private String name;

    /** 净数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净数量", editable = false, order = 5)
    private String quantity;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = false, order = 6)
    private String price;

    /** 金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 7)
    private String amount;

    /** 缺项原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺项原因", editable = false, order = 8)
    private String issue;
}
