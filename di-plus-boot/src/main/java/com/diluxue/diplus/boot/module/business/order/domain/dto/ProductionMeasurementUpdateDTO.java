package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import lombok.EqualsAndHashCode;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/** 生产订单尺寸表局部编辑。 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "productionOrderMeasurement", purpose = FieldResource.Purpose.UPDATE)
public class ProductionMeasurementUpdateDTO extends ProductionSnapshotPatch {
    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @SerializeAsString
    private Long itemId;

    /** 记录款号显式提交。 */
    public void setItemId(Long input) {
        record("itemId");
        this.itemId = input;
    }

    /** 测量部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 100)
    private String position;

    /** 记录测量部位显式提交。 */
    public void setPosition(String input) {
        record("position");
        this.position = input;
    }

    /** 测量方法。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String method;

    /** 记录测量方法显式提交。 */
    public void setMethod(String input) {
        record("method");
        this.method = input;
    }

    /** 款码编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80)
    private String sizeCode;

    /** 记录款码编码显式提交。 */
    public void setSizeCode(String input) {
        record("sizeCode");
        this.sizeCode = input;
    }

    /** 尺寸。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @Digits(integer = 12, fraction = 8)
    private BigDecimal value;

    /** 记录尺寸显式提交。 */
    public void setValue(BigDecimal input) {
        record("value");
        this.value = input;
    }

    /** 允差。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal tolerance;

    /** 记录允差显式提交。 */
    public void setTolerance(BigDecimal input) {
        record("tolerance");
        this.tolerance = input;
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
