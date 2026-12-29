package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 考勤规则修改。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "attendanceRule", purpose = FieldResource.Purpose.UPDATE)
public class AttendanceRuleUpdateDTO {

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

    /** 规则名称。 */
    @Schema(description = "规则名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "规则名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String name;

    /** 开始分钟。 */
    @Schema(description = "开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 1439, groups = FieldAccess.Update.class)
    private Integer startMinute;

    /** 结束分钟。 */
    @Schema(description = "结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 2879, groups = FieldAccess.Update.class)
    private Integer endMinute;

    /** 第二段开始分钟。 */
    @Schema(description = "第二段开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 2879, groups = FieldAccess.Update.class)
    private Integer secondStartMinute;

    /** 第二段结束分钟。 */
    @Schema(description = "第二段结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 2879, groups = FieldAccess.Update.class)
    private Integer secondEndMinute;

    /** 第三段开始分钟。 */
    @Schema(description = "第三段开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 2879, groups = FieldAccess.Update.class)
    private Integer thirdStartMinute;

    /** 第三段结束分钟。 */
    @Schema(description = "第三段结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 2879, groups = FieldAccess.Update.class)
    private Integer thirdEndMinute;

    /** 休息分钟。 */
    @Schema(description = "休息分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 1439, groups = FieldAccess.Update.class)
    private Integer breakMinutes;

    /** 迟到宽限分钟。 */
    @Schema(description = "迟到宽限分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, groups = FieldAccess.Update.class)
    @Max(value = 1439, groups = FieldAccess.Update.class)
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
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 本次动态值。 */
    @Schema(description = "本次动态值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;
}
