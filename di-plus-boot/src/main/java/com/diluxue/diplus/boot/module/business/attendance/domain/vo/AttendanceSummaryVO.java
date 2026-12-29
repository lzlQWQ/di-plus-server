package com.diluxue.diplus.boot.module.business.attendance.domain.vo;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Data;

/** 日月考勤展示。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "attendanceSummary", name = "日月考勤", purpose = FieldResource.Purpose.OUTPUT)
public class AttendanceSummaryVO {

    /** 日期或月份。 */
    @Schema(description = "日期或月份")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期或月份", editable = false, order = 1)
    private String period;

    /** 应到分钟。 */
    @Schema(description = "应到分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应到分钟", editable = false, order = 2)
    private Integer scheduled;

    /** 实到分钟。 */
    @Schema(description = "实到分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实到分钟", editable = false, order = 3)
    private Integer worked;

    /** 请假分钟。 */
    @Schema(description = "请假分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "请假分钟", editable = false, order = 4)
    private Integer leaveMinutes;

    /** 带薪假分钟。 */
    @Schema(description = "带薪假分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "带薪假分钟", editable = false, order = 5)
    private Integer paidMinutes;

    /** 加班分钟。 */
    @Schema(description = "加班分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加班分钟", editable = false, order = 6)
    private Integer overtime;

    /** 迟到分钟。 */
    @Schema(description = "迟到分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "迟到分钟", editable = false, order = 7)
    private Integer late;

    /** 早退分钟。 */
    @Schema(description = "早退分钟")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "早退分钟", editable = false, order = 8)
    private Integer early;

    /** 缺卡天数。 */
    @Schema(description = "缺卡天数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺卡天数", editable = false, order = 9)
    private Integer missing;

    /** 到场次数。 */
    @Schema(description = "到场次数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到场次数", editable = false, order = 10)
    private Integer rollCalls;

    /** 试算工资。 */
    @Schema(description = "试算工资")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "试算工资", editable = false, order = 11)
    private BigDecimal salary;

    /** 当行独立冻结状态，月冻结对日记录另有约束。 */
    @Schema(description = "本期已冻结")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "冻结状态", editable = false, order = 12)
    private Boolean frozen;

    /** 冻结状态版本，无冻结权或来源受限时不提供。 */
    @Schema(description = "冻结状态版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "frozen")
    private Integer version;

    /** 绑定员工、期间和已审原单版本的校验值。 */
    @Schema(description = "来源校验值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "frozen")
    private String revision;
}
