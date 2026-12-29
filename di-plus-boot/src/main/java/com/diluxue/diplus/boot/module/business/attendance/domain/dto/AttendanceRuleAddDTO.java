package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.attendance.constant.RuleKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 考勤规则新增。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "attendanceRuleCreate", purpose = FieldResource.Purpose.CREATE)
public class AttendanceRuleAddDTO {

    /** 规则类型，{@link RuleKind}。 */
    @Schema(description = "规则类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "规则类型不能为空")
    private RuleKind kind;

    /** 规则名称。 */
    @Schema(description = "规则名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "规则名称不能为空")
    @Size(max = 80)
    private String name;

    /** 开始分钟。 */
    @Schema(description = "开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 1439)
    private Integer startMinute;

    /** 结束分钟。 */
    @Schema(description = "结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 2879)
    private Integer endMinute;

    /** 第二段开始分钟。 */
    @Schema(description = "第二段开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 2879)
    private Integer secondStartMinute;

    /** 第二段结束分钟。 */
    @Schema(description = "第二段结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 2879)
    private Integer secondEndMinute;

    /** 第三段开始分钟。 */
    @Schema(description = "第三段开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 2879)
    private Integer thirdStartMinute;

    /** 第三段结束分钟。 */
    @Schema(description = "第三段结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 2879)
    private Integer thirdEndMinute;

    /** 休息分钟。 */
    @Schema(description = "休息分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 1439)
    private Integer breakMinutes;

    /** 迟到宽限分钟。 */
    @Schema(description = "迟到宽限分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0)
    @Max(value = 1439)
    private Integer tolerance;

    /** 带薪。 */
    @Schema(description = "带薪")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean paid;

    /** 停用。 */
    @Schema(description = "停用")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean disabledFlag;

    /** 备注。 */
    @Schema(description = "备注")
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
