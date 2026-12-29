package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 工厂产能计划新增输入。 */
@Data
@FieldResource(value = "basicCapacityCreate", purpose = FieldResource.Purpose.CREATE)
public class BasicCapacityAddDTO {
    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写加工厂")
    @Positive
    @SerializeAsString
    private Long factoryId;

    /** 生产线。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写生产线")
    @Positive
    @SerializeAsString
    private Long lineId;

    /** 计划月份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写计划月份")
    private LocalDate periodStart;

    /** 车工人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写车工人数")
    @Positive
    private Integer peopleQty;

    /** 日工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写日工时")
    @Positive
    @Digits(integer = 8, fraction = 4)
    @DecimalMax(value = "24")
    private BigDecimal hours;

    /** 工作天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写工作天数")
    @Positive
    @Digits(integer = 8, fraction = 4)
    @DecimalMax(value = "31")
    private BigDecimal days;

    /** 出勤率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写出勤率（%）")
    @PositiveOrZero
    @Digits(integer = 8, fraction = 4)
    @DecimalMax(value = "100")
    private BigDecimal attendance;

    /** 效率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写效率（%）")
    @PositiveOrZero
    @Digits(integer = 8, fraction = 4)
    @DecimalMax(value = "100")
    private BigDecimal efficiency;

    /** 单件标准分钟。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写单件标准分钟")
    @Positive
    @Digits(integer = 8, fraction = 4)
    @DecimalMax(value = "99999999")
    private BigDecimal smv;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;

    /** 与主档同一事务校验动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
