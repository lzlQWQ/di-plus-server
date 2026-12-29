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

/**
 * 新建工序派工。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "dispatchJobCreate", purpose = FieldResource.Purpose.CREATE)
public class DispatchAddDTO {
    /** 裁剪工票。 */
    @FieldProperty(requiredOnCreate = true)
    @SerializeAsString
    @NotNull
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long ticketId;
    /** 生产工序。 */
    @FieldProperty(requiredOnCreate = true)
    @SerializeAsString
    @NotNull
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long processId;
    /** 派工员工。 */
    @FieldProperty(requiredOnCreate = true)
    @SerializeAsString
    @NotNull
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long employeeId;
    /** 计划日期。 */
    @FieldProperty(requiredOnCreate = true)
    @NotNull
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate planDate;
    /** 日计划件数。 */
    @FieldProperty(requiredOnCreate = true)
    @NotNull
    @Positive
    @Digits(integer = 12, fraction = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal planQuantity;
    /** 计划备注。 */
    @FieldProperty
    @Size(max = 255)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 公司动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
}
