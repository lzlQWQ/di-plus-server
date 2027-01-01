package com.diluxue.diplus.boot.module.business.personnel.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;
import lombok.Data;

/** 业务员工关联或解除职务等级。只接收双方的身份、版本和生效日，不接收名称、薪资或任意历史行。 */
@Data
@FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.UPDATE)
public class EmployeeGradeDTO {
    /** 业务员工主键。 */
    @SerializeAsString
    @NotNull @Positive
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long employeeId;
    /** 当前业务员工版本。 */
    @NotNull @Positive
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 指定职务等级；解除时必须与当前关联一致。 */
    @SerializeAsString
    @NotNull @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Long gradeId;
    /** 关联时使用档案最新版本，解除时使用原关联快照版本。 */
    @NotNull @PositiveOrZero
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer gradeVersion;
    /** 生效日期不早于已留存的最近一次变更。 */
    @NotNull
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate gradeDate;
}
