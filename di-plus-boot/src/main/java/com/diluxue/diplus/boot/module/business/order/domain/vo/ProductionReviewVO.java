package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Set;
import lombok.Data;

/** 仅投影生产单上受独立动作控制的审核结果，不接收客户端写入。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "productionReview", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单提交与审核")
public class ProductionReviewVO {
    /** 已提交。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已提交", editable = false, order = 1)
    private Boolean submitted;

    /** 已下发。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已下发", editable = false, order = 2)
    private Boolean released;

    /** 款色审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色审核", editable = false, order = 3)
    private Boolean colors;

    /** 箱规配比审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱规配比审核", editable = false, order = 4)
    private Boolean packing;

    /** 工时审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时审核", editable = false, order = 5)
    private Boolean hours;

    /** 生产说明审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产说明审核", editable = false, order = 6)
    private Boolean instructions;

    /** 面料用料审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料用料审核", editable = false, order = 7)
    private Boolean fabric;

    /** 辅料用料审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料用料审核", editable = false, order = 8)
    private Boolean accessory;

    /** 兼容未留痕的历史单据。 */
    public static ProductionReviewVO from(Set<String> values) {
        var result = new ProductionReviewVO();
        result.setSubmitted(values != null && values.contains("submitted"));
        result.setReleased(values != null && values.contains("released"));
        result.setColors(values != null && values.contains("colors"));
        result.setPacking(values != null && values.contains("packing"));
        result.setHours(values != null && values.contains("hours"));
        result.setInstructions(values != null && values.contains("instructions"));
        result.setFabric(values != null && values.contains("fabric"));
        result.setAccessory(values != null && values.contains("accessory"));
        return result;
    }
}
