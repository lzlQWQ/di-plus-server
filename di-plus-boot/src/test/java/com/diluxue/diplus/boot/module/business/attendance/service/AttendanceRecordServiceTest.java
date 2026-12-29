package com.diluxue.diplus.boot.module.business.attendance.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.attendance.constant.*;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.attendance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.vo.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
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
}
