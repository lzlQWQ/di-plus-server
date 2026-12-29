package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.attendance.constant.RecordKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 考勤与人事新增。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "attendanceRecordCreate", purpose = FieldResource.Purpose.CREATE)
public class AttendanceRecordAddDTO {

    /** 业务类型，{@link RecordKind}。 */
    @Schema(description = "业务类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "业务类型不能为空")
    private RecordKind kind;

    /** 员工。 */
    @Schema(description = "员工")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "员工不能为空")
    private Long employeeId;

    /** 考勤日期。 */
    @Schema(description = "考勤日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "考勤日期不能为空")
    private LocalDate day;

    /** 考勤规则。 */
    @Schema(description = "考勤规则")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Long ruleId;

    /** 排班工作日。 */
    @Schema(description = "排班工作日")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 1)
    @Max(value = 127)
    private Integer weekMask;

    /** 起始分钟，跨夜时次日从 1440 起算。 */
    @Schema(description = "起班日零点起始分钟，次日从1440起算")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 2879)
    private Integer startMinute;

    /** 结束分钟。 */
    @Schema(description = "结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 2879)
    private Integer endMinute;

    /** 到场。 */
    @Schema(description = "到场")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean present;

    /** 岗位或外出类别。 */
    @Schema(description = "岗位或外出类别")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80)
    private String position;

    /** 需求人数。 */
    @Schema(description = "需求人数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 1)
    @Max(value = 99999)
    private Integer headcount;

    /** 参保基数。 */
    @Schema(description = "参保基数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal amount;

    /** 事由。 */
    @Schema(description = "事由")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;

    /** 本次动态值。 */
    @Schema(description = "本次动态值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;
}
