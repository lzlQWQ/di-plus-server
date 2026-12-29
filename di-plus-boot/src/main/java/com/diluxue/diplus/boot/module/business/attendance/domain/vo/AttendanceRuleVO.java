package com.diluxue.diplus.boot.module.business.attendance.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.attendance.constant.RuleKind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 考勤规则展示。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "attendanceRule", name = "考勤规则", purpose = FieldResource.Purpose.OUTPUT)
public class AttendanceRuleVO implements PageDesignService.Row, UserService.AuditRow {

    /** 详情的脱敏变更摘要。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更记录", editable = false, order = 80)
    private List<String> history;

    /** 内部主键。 */
    @Schema(description = "内部主键")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本。 */
    @Schema(description = "乐观锁版本")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 规则类型，{@link RuleKind}。 */
    @Schema(description = "规则类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则类型", editable = false, order = 3)
    private RuleKind kind;

    /** 规则名称。 */
    @Schema(description = "规则名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则名称", editable = true, order = 4)
    private String name;

    /** 开始分钟。 */
    @Schema(description = "开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开始分钟", editable = true, order = 5)
    private Integer startMinute;

    /** 结束分钟。 */
    @Schema(description = "结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束分钟", editable = true, order = 6)
    private Integer endMinute;

    /** 第二段开始分钟。 */
    @Schema(description = "第二段开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第二段开始分钟", editable = true, order = 18)
    private Integer secondStartMinute;

    /** 第二段结束分钟。 */
    @Schema(description = "第二段结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第二段结束分钟", editable = true, order = 19)
    private Integer secondEndMinute;

    /** 第三段开始分钟。 */
    @Schema(description = "第三段开始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第三段开始分钟", editable = true, order = 20)
    private Integer thirdStartMinute;

    /** 第三段结束分钟。 */
    @Schema(description = "第三段结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第三段结束分钟", editable = true, order = 21)
    private Integer thirdEndMinute;

    /** 休息分钟。 */
    @Schema(description = "休息分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "休息分钟", editable = true, order = 7)
    private Integer breakMinutes;

    /** 迟到宽限分钟。 */
    @Schema(description = "迟到宽限分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "迟到宽限分钟", editable = true, order = 8)
    private Integer tolerance;

    /** 带薪。 */
    @Schema(description = "带薪")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "带薪", editable = true, order = 9)
    private Boolean paid;

    /** 停用。 */
    @Schema(description = "停用")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 10)
    private Boolean disabledFlag;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
    private String remark;

    /** 创建人。 */
    @Schema(description = "创建人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 12)
    private Long createBy;

    /** 创建人姓名。 */
    @Schema(description = "创建人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 14)
    private LocalDateTime createTime;

    /** 修改人。 */
    @Schema(description = "修改人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 15)
    private Long updateBy;

    /** 修改人姓名。 */
    @Schema(description = "修改人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 修改时间。 */
    @Schema(description = "修改时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 17)
    private LocalDateTime updateTime;

    /** 本次动态值。 */
    @Schema(description = "本次动态值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;

    /** 考勤规则新增权限。
     * @author Codex
     * @since 2026/12/29
     */
    @Data
    @FieldResource(value = "attendanceRuleCreate", name = "考勤规则新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {

        /** 规则类型，{@link RuleKind}。 */
        @Schema(description = "规则类型")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则类型", editable = true, order = 1)
        private RuleKind kind;

        /** 规则名称。 */
        @Schema(description = "规则名称")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则名称", editable = true, order = 2)
        private String name;

        /** 开始分钟。 */
        @Schema(description = "开始分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开始分钟", editable = true, order = 3)
        private Integer startMinute;

        /** 结束分钟。 */
        @Schema(description = "结束分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束分钟", editable = true, order = 4)
        private Integer endMinute;

        /** 第二段开始分钟。 */
        @Schema(description = "第二段开始分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第二段开始分钟", editable = true, order = 18)
        private Integer secondStartMinute;

        /** 第二段结束分钟。 */
        @Schema(description = "第二段结束分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第二段结束分钟", editable = true, order = 19)
        private Integer secondEndMinute;

        /** 第三段开始分钟。 */
        @Schema(description = "第三段开始分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第三段开始分钟", editable = true, order = 20)
        private Integer thirdStartMinute;

        /** 第三段结束分钟。 */
        @Schema(description = "第三段结束分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "第三段结束分钟", editable = true, order = 21)
        private Integer thirdEndMinute;

        /** 休息分钟。 */
        @Schema(description = "休息分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "休息分钟", editable = true, order = 5)
        private Integer breakMinutes;

        /** 迟到宽限分钟。 */
        @Schema(description = "迟到宽限分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "迟到宽限分钟", editable = true, order = 6)
        private Integer tolerance;

        /** 带薪。 */
        @Schema(description = "带薪")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "带薪", editable = true, order = 7)
        private Boolean paid;

        /** 停用。 */
        @Schema(description = "停用")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 8)
        private Boolean disabledFlag;

        /** 备注。 */
        @Schema(description = "备注")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private String remark;
    }
}
