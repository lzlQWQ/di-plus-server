package com.diluxue.diplus.boot.module.business.attendance.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.attendance.constant.RecordKind;
import com.diluxue.diplus.boot.module.business.attendance.constant.RecordStatus;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 考勤与人事展示。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "attendanceRecord", name = "考勤与人事", purpose = FieldResource.Purpose.OUTPUT)
public class AttendanceRecordVO implements PageDesignService.Row, UserService.AuditRow {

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

    /** 业务类型，{@link RecordKind}。 */
    @Schema(description = "业务类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = false, order = 3)
    private RecordKind kind;

    /** 员工。 */
    @Schema(description = "员工")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = false, order = 4)
    private Long employeeId;

    /** 考勤日期。 */
    @Schema(description = "考勤日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "考勤日期", editable = true, order = 5)
    private LocalDate day;

    /** 考勤规则。 */
    @Schema(description = "考勤规则")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "考勤规则", editable = true, order = 6)
    private Long ruleId;

    /** 排班工作日。 */
    @Schema(description = "排班工作日")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排班工作日", editable = true, order = 7)
    private Integer weekMask;

    /** 起始分钟。 */
    @Schema(description = "起始分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始分钟", editable = true, order = 8)
    private Integer startMinute;

    /** 结束分钟。 */
    @Schema(description = "结束分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束分钟", editable = true, order = 9)
    private Integer endMinute;

    /** 到场。 */
    @Schema(description = "到场")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到场", editable = true, order = 10)
    private Boolean present;

    /** 岗位或外出类别。 */
    @Schema(description = "岗位或外出类别")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "岗位或外出类别", editable = true, order = 11)
    private String position;

    /** 需求人数。 */
    @Schema(description = "需求人数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求人数", editable = true, order = 12)
    private Integer headcount;

    /** 参保基数。 */
    @Schema(description = "参保基数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参保基数", editable = true, order = 13)
    private BigDecimal amount;

    /** 事由。 */
    @Schema(description = "事由")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "事由", editable = true, order = 14)
    private String remark;

    /** 单号。 */
    @Schema(description = "单号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 15)
    private String number;

    /** 审批状态，{@link RecordStatus}。 */
    @Schema(description = "审批状态")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批状态", editable = false, order = 16)
    private RecordStatus status;

    /** 员工姓名。 */
    @Schema(description = "员工姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "employeeId")
    private String employeeName;

    /** 规则名称。 */
    @Schema(description = "规则名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ruleId")
    private String ruleName;

    /** 创建人。 */
    @Schema(description = "创建人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 19)
    private Long createBy;

    /** 创建人姓名。 */
    @Schema(description = "创建人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 21)
    private LocalDateTime createTime;

    /** 修改人。 */
    @Schema(description = "修改人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 22)
    private Long updateBy;

    /** 修改人姓名。 */
    @Schema(description = "修改人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 修改时间。 */
    @Schema(description = "修改时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 24)
    private LocalDateTime updateTime;

    /** 本次动态值。 */
    @Schema(description = "本次动态值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;

    /** 考勤与人事新增权限。
     * @author Codex
     * @since 2026/12/29
     */
    @Data
    @FieldResource(value = "attendanceRecordCreate", name = "考勤与人事新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {

        /** 业务类型，{@link RecordKind}。 */
        @Schema(description = "业务类型")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = true, order = 1)
        private RecordKind kind;

        /** 员工。 */
        @Schema(description = "员工")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 2)
        private Long employeeId;

        /** 考勤日期。 */
        @Schema(description = "考勤日期")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "考勤日期", editable = true, order = 3)
        private LocalDate day;

        /** 考勤规则。 */
        @Schema(description = "考勤规则")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "考勤规则", editable = true, order = 4)
        private Long ruleId;

        /** 排班工作日。 */
        @Schema(description = "排班工作日")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排班工作日", editable = true, order = 5)
        private Integer weekMask;

        /** 起始分钟。 */
        @Schema(description = "起始分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始分钟", editable = true, order = 6)
        private Integer startMinute;

        /** 结束分钟。 */
        @Schema(description = "结束分钟")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束分钟", editable = true, order = 7)
        private Integer endMinute;

        /** 到场。 */
        @Schema(description = "到场")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到场", editable = true, order = 8)
        private Boolean present;

        /** 岗位或外出类别。 */
        @Schema(description = "岗位或外出类别")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "岗位或外出类别", editable = true, order = 9)
        private String position;

        /** 需求人数。 */
        @Schema(description = "需求人数")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求人数", editable = true, order = 10)
        private Integer headcount;

        /** 参保基数。 */
        @Schema(description = "参保基数")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参保基数", editable = true, order = 11)
        private BigDecimal amount;

        /** 事由。 */
        @Schema(description = "事由")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "事由", editable = true, order = 12)
        private String remark;
    }
}
