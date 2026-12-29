package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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

/** 工厂产能计划编辑输入。 */
@Data
@FieldResource(value = "basicCapacity", purpose = FieldResource.Purpose.UPDATE)
public class BasicCapacityUpdateDTO {
    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请填写主键")
    @Positive
    @SerializeAsString
    private Long id;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请填写版本")
    @PositiveOrZero
    private Integer version;

    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写加工厂", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @SerializeAsString
    private Long factoryId;

    /** 生产线。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写生产线", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @SerializeAsString
    private Long lineId;

    /** 计划月份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写计划月份", groups = FieldAccess.Update.class)
    private LocalDate periodStart;

    /** 车工人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写车工人数", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    private Integer peopleQty;

    /** 日工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写日工时", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @Digits(integer = 8, fraction = 4, groups = FieldAccess.Update.class)
    @DecimalMax(value = "24", groups = FieldAccess.Update.class)
    private BigDecimal hours;

    /** 工作天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写工作天数", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @Digits(integer = 8, fraction = 4, groups = FieldAccess.Update.class)
    @DecimalMax(value = "31", groups = FieldAccess.Update.class)
    private BigDecimal days;

    /** 出勤率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写出勤率（%）", groups = FieldAccess.Update.class)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 8, fraction = 4, groups = FieldAccess.Update.class)
    @DecimalMax(value = "100", groups = FieldAccess.Update.class)
    private BigDecimal attendance;

    /** 效率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写效率（%）", groups = FieldAccess.Update.class)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 8, fraction = 4, groups = FieldAccess.Update.class)
    @DecimalMax(value = "100", groups = FieldAccess.Update.class)
    private BigDecimal efficiency;

    /** 单件标准分钟。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写单件标准分钟", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @Digits(integer = 8, fraction = 4, groups = FieldAccess.Update.class)
    @DecimalMax(value = "99999999", groups = FieldAccess.Update.class)
    private BigDecimal smv;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 与主档同一事务校验动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
