package com.diluxue.diplus.boot.module.business.personnel.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 业务员工修改输入。 */
@Data
@FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.UPDATE)
public class EmployeeUpdateDTO {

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

    /** 工号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "请检查工号")
    @Size(max = 48, groups = FieldAccess.Update.class, message = "请检查工号")
    private String code;

    /** 姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "请检查姓名")
    @Size(max = 64, groups = FieldAccess.Update.class, message = "请检查姓名")
    private String name;

    /** 班组。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "请检查班组")
    private Long teamId;

    /** 岗位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 60, groups = FieldAccess.Update.class, message = "请检查岗位")
    private String positionName;

    /** 入职日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "请检查入职日期")
    private LocalDate hireDate;

    /** 离职日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate leaveDate;

    /** 员工等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 32, groups = FieldAccess.Update.class, message = "请检查员工等级")
    private String grade;

    /** 擅长技能。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 256, groups = FieldAccess.Update.class, message = "请检查擅长技能")
    private String skills;

    /** 质量评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class, message = "请检查质量评分")
    @Max(value = 100, groups = FieldAccess.Update.class, message = "请检查质量评分")
    private Integer qualityScore;

    /** 效率评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class, message = "请检查效率评分")
    @Max(value = 100, groups = FieldAccess.Update.class, message = "请检查效率评分")
    private Integer speedScore;

    /** 技能评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class, message = "请检查技能评分")
    @Max(value = 100, groups = FieldAccess.Update.class, message = "请检查技能评分")
    private Integer skillScore;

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
