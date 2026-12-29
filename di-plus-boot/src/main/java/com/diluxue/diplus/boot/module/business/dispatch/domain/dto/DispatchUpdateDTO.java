package com.diluxue.diplus.boot.module.business.dispatch.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jakarta.validation.constraints.*;
import com.diluxue.diplus.base.common.permission.FieldAccess;

/**
 * 编辑未审核计划。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "dispatchJob", purpose = FieldResource.Purpose.UPDATE)
public class DispatchUpdateDTO {
    /** 派工主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 派工员工。 */
    @FieldProperty
    @SerializeAsString
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long employeeId;
    /** 计划日期。 */
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate planDate;
    /** 日计划件数。 */
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @Digits(integer = 12, fraction = 6, groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal planQuantity;
    /** 计划备注。 */
    @FieldProperty
    @Size(max = 255, groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 公司动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
}
