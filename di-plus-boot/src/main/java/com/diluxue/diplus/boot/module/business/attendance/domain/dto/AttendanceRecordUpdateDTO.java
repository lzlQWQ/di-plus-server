package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 考勤与人事修改。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "attendanceRecord", purpose = FieldResource.Purpose.UPDATE)
public class AttendanceRecordUpdateDTO {

    /** 内部主键。 */
    @Schema(description = "内部主键")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "内部主键不能为空")
    private Long id;

    /** 乐观锁版本。 */
    @Schema(description = "乐观锁版本")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "乐观锁版本不能为空")
    private Integer version;

    /** 考勤日期。 */
    @Schema(description = "考勤日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "考勤日期不能为空", groups = FieldAccess.Update.class)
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
    @Min(value = 1, groups = FieldAccess.Update.class)
    @Max(value = 127, groups = FieldAccess.Update.class)
    private Integer weekMask;

    /** 起始分钟，跨夜时次日从 1440 起算。 */
    @Schema(description = "起班日零点起始分钟，次日从1440起算")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 2879, groups = FieldAccess.Update.class)
    private Integer startMinute;

    /** 结束分钟。 */
    @Schema(description = "结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 2879, groups = FieldAccess.Update.class)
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
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String position;

    /** 需求人数。 */
    @Schema(description = "需求人数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 1, groups = FieldAccess.Update.class)
    @Max(value = 99999, groups = FieldAccess.Update.class)
    private Integer headcount;

    /** 参保基数。 */
    @Schema(description = "参保基数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", groups = FieldAccess.Update.class)
    @Digits(integer = 10, fraction = 2, groups = FieldAccess.Update.class)
    private BigDecimal amount;

    /** 事由。 */
    @Schema(description = "事由")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 本次动态值。 */
    @Schema(description = "本次动态值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;
}
