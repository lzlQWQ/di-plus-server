package com.diluxue.diplus.boot.module.business.mps.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.*;

/** 制单样衣借出草稿。制单、款号、规格、色码与仓位均由原成品批次推导。 */
@Getter
@Setter
@FieldResource(value = "mpsSampleCreate", purpose = FieldResource.Purpose.CREATE)
public class MpsSampleAddDTO {
    /** 业务日期。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    private LocalDate date;
    /** 用途。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank @Pattern(regexp = "PHOTO|INSPECTION")
    private String purpose;
    /** 送检类型。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Pattern(regexp = "INTERNAL|EXTERNAL|HQ")
    private String inspection;
    /** 借还人员。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull @Positive
    private Long employeeId;
    /** 仓库。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull @Positive
    private Long warehouseId;
    /** 成品批次。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull @Positive
    private Long lotId;
    /** 件数。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull @Positive @Digits(integer = 12, fraction = 0)
    private BigDecimal quantity;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String remark;
    /** 单据动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
