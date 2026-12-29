package com.diluxue.diplus.boot.module.business.personnel.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 班组日人力修改输入。 */
@Data
@FieldResource(value = "personnelCapacity", purpose = FieldResource.Purpose.UPDATE)
public class CapacityUpdateDTO {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本")
    @Positive(message = "请检查版本")
    private Integer version;

    /** 班组。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "请检查班组")
    @Positive(groups = FieldAccess.Update.class, message = "请检查班组")
    private Long teamId;

    /** 工作日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "请检查工作日期")
    private LocalDate workDate;

    /** 基础人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class, message = "请检查基础人数")
    @Max(value = 100000, groups = FieldAccess.Update.class, message = "请检查基础人数")
    private Integer people;

    /** 每人工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", groups = FieldAccess.Update.class, message = "请检查每人工时")
    @DecimalMax(value = "24", groups = FieldAccess.Update.class, message = "请检查每人工时")
    @Digits(integer = 2, fraction = 2, groups = FieldAccess.Update.class, message = "请检查每人工时")
    private BigDecimal hours;

    /** 增员人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class, message = "请检查增员人数")
    @Max(value = 100000, groups = FieldAccess.Update.class, message = "请检查增员人数")
    private Integer extraPeople;

    /** 每人加时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", groups = FieldAccess.Update.class, message = "请检查每人加时")
    @DecimalMax(value = "24", groups = FieldAccess.Update.class, message = "请检查每人加时")
    @Digits(integer = 2, fraction = 2, groups = FieldAccess.Update.class, message = "请检查每人加时")
    private BigDecimal extraHours;

    /** 目标产量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class, message = "请检查目标产量")
    @Max(value = 99999999, groups = FieldAccess.Update.class, message = "请检查目标产量")
    private Integer targetQty;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 256, groups = FieldAccess.Update.class, message = "请检查备注")
    private String remark;

    /** 扩展字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
}
