package com.diluxue.diplus.boot.module.business.attendance.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.attendance.constant.*;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.attendance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.vo.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.*;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 考勤审批、跨月、跨夜与工资计算回归。
 * @author Codex
 * @since 2026/12/29
 */

class AttendanceRecordServiceTest {
    /** 校验真实注册模型 -> 验证字段新增与修改隔离、只读字段无写权限。 */
    @Test
    void fieldRegistry() {
        var fields = new FieldAccess(AttendanceRuleVO.class, AttendanceRuleVO.Creation.class,
                AttendanceRuleAddDTO.class, AttendanceRuleUpdateDTO.class, AttendanceRecordVO.class,
                AttendanceRecordVO.Creation.class, AttendanceRecordAddDTO.class, AttendanceRecordUpdateDTO.class,
                AttendanceSummaryVO.class);
        assertTrue(fields.definition("attendanceRecordCreate", "employeeId").editable());
        assertFalse(fields.definition("attendanceRecord", "employeeId").editable());
        assertTrue(fields.definition("attendanceRuleCreate", "kind").editable());
        assertFalse(fields.definition("attendanceRule", "kind").editable());
        assertTrue(fields.definition("attendanceRecord", "day").editable());
        assertFalse(fields.definition("attendanceRecord", "number").editable());
        assertFalse(fields.definition("attendanceRecord", "status").editable());
        assertFalse(fields.definition("attendanceSummary", "salary").editable());
        // 冻结动作不能通过字段编辑授权。
        assertFalse(fields.definition("attendanceSummary", "frozen").editable());
        for (String key : List.of("secondStartMinute", "secondEndMinute", "thirdStartMinute", "thirdEndMinute")) {
            // 班次新增与修改各自有授权项。
            assertTrue(fields.definition("attendanceRuleCreate", key).editable());
            assertTrue(fields.definition("attendanceRule", key).editable());
        }
    }

    /** 无权账号、无关部门及越界本人禁止新建。 */
    @Test
    void departmentScope() {
        var none = new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of());
        var dept = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 1L, List.of(3L));
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of(), 4L);
        assertFalse(AttendanceRecordService.canCreate(none, 3L));
        assertFalse(AttendanceRecordService.canCreate(dept, 4L));
        assertTrue(AttendanceRecordService.canCreate(dept, 3L));
        assertFalse(AttendanceRecordService.canCreate(self, 3L));
        assertTrue(AttendanceRecordService.canCreate(self, 4L));
    }

    /** 周一在上月 -> 元旦排班仍命中；打卡与加班只取交集。 */
    @Test
    void monthAndWages() {
        var shift = new AttendanceRuleEntity();
        shift.setStartMinute(540);
        shift.setEndMinute(1080);
        shift.setBreakMinutes(60);
        var schedule = event(RecordKind.SCHEDULE, null, null);
        schedule.setDay(LocalDate.of(2026,12,28));
        schedule.setWeekMask(16);
        schedule.setRuleId(1L);
        var clock = event(RecordKind.CLOCK, 540, 1140);
        var overtime = event(RecordKind.OVERTIME, 1080, 1200);
        var rates = new AttendanceSummaryQueryDTO();
        rates.setHourlyRate(new BigDecimal("20"));
        rates.setOvertimeRate(new BigDecimal("30"));
        var result = AttendanceRecordService.summarize(YearMonth.of(2027,1), List.of(schedule, clock, overtime),
                Map.of(1L, shift), rates);
        assertEquals(2, result.size());
        assertEquals(480, result.getFirst().getWorked());
        assertEquals(60, result.getFirst().getOvertime());
        assertEquals(new BigDecimal("190.00"), result.getFirst().getSalary());
        assertNull(result.getLast().getSalary());
    }

    /** 打卡跨夜 -> 次日相交补卡拒绝，首尾接续及已批加班放行。 */
    @Test
    void overnightOverlap() {
        var clock = event(RecordKind.CLOCK, 1320, 1500);
        var fix = event(RecordKind.CORRECTION, 0, 75);
        fix.setDay(clock.getDay().plusDays(1));
        assertTrue(AttendanceRecordService.conflict(clock, fix));
        fix.setStartMinute(60);
        assertFalse(AttendanceRecordService.conflict(clock, fix));
        assertFalse(AttendanceRecordService.conflict(clock, event(RecordKind.OVERTIME, 1320, 1440)));
    }

    /** 调班覆盖周班 -> 带薪假和补卡分段，不发生重复计时。 */
    @Test
    void overrideAndPaidLeave() {
        var shift = new AttendanceRuleEntity();
        shift.setStartMinute(540);
        shift.setEndMinute(1020);
        var paid = new AttendanceRuleEntity();
        paid.setPaid(true);
        var plan = event(RecordKind.SCHEDULE, null, null);
        plan.setDay(LocalDate.of(2026,12,28));
        plan.setWeekMask(16);
        plan.setRuleId(1L);
        var change = event(RecordKind.ADJUST, null, null);
        change.setRuleId(2L);
        var leave = event(RecordKind.LEAVE, 540, 660);
        leave.setRuleId(3L);
        var fix = event(RecordKind.CORRECTION,660,1020);
        var total = AttendanceRecordService.summarize(YearMonth.of(2027,1),List.of(change,plan,leave,fix),
                Map.of(1L,new AttendanceRuleEntity(),2L,shift,3L,paid),null).getFirst();
        assertEquals(120, total.getPaidMinutes());
        assertEquals(360, total.getWorked());
        assertEquals(0, total.getLate());
        assertNull(total.getSalary());
    }

    /** 审核后禁止驳回或重复审核 -> 可撤审，外出单另可归岗。 */
    @Test
    void rejectIllegalTransitions() {
        var row = event(RecordKind.LEAVE, 60, 180);
        row.setStatus(RecordStatus.APPROVED);
        assertTrue(AttendanceRecordService.allowed(row, RecordStatus.PENDING));
        assertFalse(AttendanceRecordService.allowed(row, RecordStatus.REJECTED));
        assertFalse(AttendanceRecordService.allowed(row, RecordStatus.APPROVED));
        assertFalse(AttendanceRecordService.allowed(row, RecordStatus.RESTORED));
        row.setKind(RecordKind.OUTSIDE);
        assertTrue(AttendanceRecordService.allowed(row, RecordStatus.RESTORED));
    }

    /** 班次净时长、补卡事由与周一锚点必须合法。 */
    @Test
    void rejectInvalidInputs() {
        var shift = new AttendanceRuleEntity();
        shift.setName("夜班");
        shift.setKind(RuleKind.SHIFT);
        shift.setStartMinute(1320);
        shift.setEndMinute(1380);
        shift.setBreakMinutes(60);
        shift.setDisabledFlag(false);
        assertThrows(BusinessException.class, () -> AttendanceRuleService.validate(shift));
        var fix = event(RecordKind.CORRECTION, 540, 600);
        assertThrows(BusinessException.class, () -> AttendanceRecordService.validate(fix));
        var plan = event(RecordKind.SCHEDULE, null, null);
        plan.setWeekMask(31);
        plan.setRuleId(1L);
        assertThrows(BusinessException.class, () -> AttendanceRecordService.validate(plan));
    }

    /** 构造元旦单日考勤，跨月排班由用例另设周一。 */
    private AttendanceRecordEntity event(RecordKind kind, Integer from, Integer until) {
        var row = new AttendanceRecordEntity();
        row.setDay(LocalDate.of(2027,1,1));
        row.setKind(kind);
        row.setStartMinute(from);
        row.setEndMinute(until);
        return row;
    }

    /** 三段跨夜班 -> 两段间隙只认已批加班 -> 核对迟到、早退和缺卡按段计算。 */
    @Test
    void threeShiftSegments() {
        // 同一日第三班结束于次日一点。
        var shift = segmented();
        AttendanceRuleService.validate(shift);
        var plan = event(RecordKind.ADJUST, null, null);
        plan.setRuleId(1L);
        var day = List.of(plan, event(RecordKind.CLOCK, 550, 840), event(RecordKind.OVERTIME, 700, 800),
                event(RecordKind.CORRECTION, 1380, 1500));
        var summary = AttendanceRecordService.summarize(YearMonth.of(2027, 1), day, Map.of(1L, shift), null);
        var total = summary.getFirst();
        // 应到 180+240+120；实到 170+60+120；加班午间 60。
        assertEquals(540, total.getScheduled());
        assertEquals(350, total.getWorked());
        assertEquals(60, total.getOvertime());
        assertEquals(5, total.getLate());
        assertEquals(180, total.getEarly());
        assertEquals(0, total.getMissing());
        // 同一天多个班段未打卡，缺卡天数仍为一。
        assertEquals(1, AttendanceRecordService.summarize(YearMonth.of(2027, 1), List.of(plan),
                Map.of(1L, shift), null).getFirst().getMissing());
    }

    /** 生成首段 9–12 点 -> 次段 13–17 点 -> 末段 23–次日 1 点。 */
    private static AttendanceRuleEntity segmented() {
        // 宽限 5 分钟，段间休息不另扣。
        var shift = new AttendanceRuleEntity();
        shift.setDisabledFlag(false);
        shift.setKind(RuleKind.SHIFT);
        shift.setName("三段班");
        shift.setStartMinute(540);
        shift.setEndMinute(720);
        shift.setSecondStartMinute(780);
        shift.setSecondEndMinute(1020);
        shift.setThirdStartMinute(1380);
        shift.setThirdEndMinute(1500);
        shift.setTolerance(5);
        return shift;
    }

    /** 段间重叠、重复休息、跨度超限及孤立端点均须拒绝。 */
    @Test
    void rejectInvalidSegments() {
        // 逐次恢复上一项条件，避免前一错误掩盖后续断言。
        var shift = segmented();
        shift.setSecondStartMinute(719);
        assertThrows(BusinessException.class, () -> AttendanceRuleService.validate(shift));
        shift.setSecondStartMinute(720);
        AttendanceRuleService.validate(shift);
        shift.setBreakMinutes(30);
        assertThrows(BusinessException.class, () -> AttendanceRuleService.validate(shift));
        shift.setBreakMinutes(0);
        shift.setThirdEndMinute(1981);
        assertThrows(BusinessException.class, () -> AttendanceRuleService.validate(shift));
        shift.setThirdEndMinute(null);
        assertThrows(BusinessException.class, () -> AttendanceRuleService.validate(shift));
    }

    /** 跨月周班按工作日锁月锁日 -> 范围外单据变化不影响当前期间。 */
    @Test
    void crossMonthFreezeAndRevision() {
        // 周一与周五分别在十二月和一月。
        var shift = event(RecordKind.SCHEDULE, null, null);
        shift.setDay(LocalDate.of(2026, 12, 28));
        shift.setId(5L);
        shift.setVersion(1);
        shift.setWeekMask(17);
        assertEquals(Set.of("2026-12", "2026-12-28", "2027-01", "2027-01-01"), AttendanceRecordService.affectedPeriods(shift));
        var unrelated = event(RecordKind.APPLY, null, null);
        assertTrue(AttendanceRecordService.affectedPeriods(unrelated).isEmpty());
        var rev = AttendanceRecordService.revision(42L, "2027-01", List.of(shift));
        assertEquals(64, rev.length());
        assertNotEquals(rev, AttendanceRecordService.revision(42L, "2027-01-01", List.of(shift)));
        assertNotEquals(rev, AttendanceRecordService.revision(43L, "2027-01", List.of(shift)));
        shift.setVersion(2);
        assertNotEquals(rev, AttendanceRecordService.revision(42L, "2027-01", List.of(shift)));
    }

    /** 月冻结后拒绝独立解冻 -> 月解冻后复核日状态、版本及来源。 */
    @Test
    void freezeConflicts() {
        var month = new AttendanceSummaryVO();
        month.setPeriod("2027-01");
        month.setFrozen(true);
        var day = new AttendanceSummaryVO();
        day.setPeriod("2027-01-02");
        day.setFrozen(true);
        day.setRevision("a".repeat(64));
        day.setVersion(1);
        var request = new AttendanceFreezeUpdateDTO();
        request.setPeriod(day.getPeriod());
        request.setVersion(1);
        request.setRevision(day.getRevision());
        var results = List.of(month, day);
        assertThrows(BusinessException.class, () -> AttendanceRecordService.verifyFreeze(request, false, results));
        month.setFrozen(false);
        AttendanceRecordService.verifyFreeze(request, false, results);
        assertThrows(BusinessException.class, () -> AttendanceRecordService.verifyFreeze(request, true, results));
        request.setVersion(0);
        assertThrows(BusinessException.class, () -> AttendanceRecordService.verifyFreeze(request, false, results));
        request.setVersion(1);
        request.setRevision("b".repeat(64));
        assertThrows(BusinessException.class, () -> AttendanceRecordService.verifyFreeze(request, false, results));
    }

    /** 多人建单先固定顺序 -> 重复员工在逐单建档前拒绝。 */
    @Test
    void rejectRepeatedEmployees() {
        var first = new AttendanceRecordAddDTO();
        first.setEmployeeId(1L);
        var second = new AttendanceRecordAddDTO();
        second.setEmployeeId(2L);
        var input = new AttendanceRecordBatchAddDTO();
        input.setItems(List.of(second, first));
        assertSame(first, AttendanceRecordService.batchItems(input).getFirst());
        second.setEmployeeId(1L);
        assertThrows(BusinessException.class, () -> AttendanceRecordService.batchItems(input));
    }

    /** 夜班第二段独立补卡 -> 校验入参及跨日起止 -> 与实际次日同一时刻排重。 */
    @Test
    void nextDayCorrectionAndLeave() {
        // DTO 允许补录次日开始的时段，班次首段仍以起班日为准。
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validateValue(AttendanceRecordAddDTO.class, "startMinute", 1500).isEmpty());
            assertTrue(validator.validateValue(AttendanceRecordUpdateDTO.class, "startMinute", 1500,
                    FieldAccess.Update.class).isEmpty());
            assertFalse(validator.validateValue(AttendanceRecordAddDTO.class, "startMinute", 2880).isEmpty());
            assertFalse(validator.validateValue(AttendanceRuleAddDTO.class, "startMinute", 1500).isEmpty());
        }
        // 同一班次的两个时段分开录入，第二段前 120 分钟补卡、后 60 分钟带薪假。
        var shift = new AttendanceRuleEntity();
        shift.setStartMinute(1200);
        shift.setEndMinute(1380);
        shift.setSecondStartMinute(1500);
        shift.setSecondEndMinute(1680);
        var plan = event(RecordKind.ADJUST, null, null);
        plan.setRuleId(1L);
        var correction = event(RecordKind.CORRECTION, 1500, 1620);
        correction.setRemark("次日分段补卡");
        AttendanceRecordService.validate(correction);
        var paid = new AttendanceRuleEntity();
        paid.setPaid(true);
        var leave = event(RecordKind.LEAVE, 1620, 1680);
        leave.setRemark("调休");
        leave.setRuleId(2L);
        AttendanceRecordService.validate(leave);
        var rows = List.of(plan, event(RecordKind.CLOCK, 1200, 1380), correction, leave);
        var day = AttendanceRecordService.summarize(YearMonth.of(2027, 1), rows, Map.of(1L, shift, 2L, paid), null).getLast();
        assertEquals(300, day.getWorked());
        assertEquals(60, day.getPaidMinutes());
        assertEquals(0, day.getMissing());
        // 次日凌晨 1 点实际打卡与起班日延后 1500 分钟是同一时刻。
        var clock = event(RecordKind.CLOCK, 60, 180);
        clock.setDay(correction.getDay().plusDays(1));
        assertTrue(AttendanceRecordService.conflict(clock, correction));
        assertTrue(AttendanceRecordService.conflict(correction, clock));
        assertFalse(AttendanceRecordService.conflict(leave, clock));
    }
}
