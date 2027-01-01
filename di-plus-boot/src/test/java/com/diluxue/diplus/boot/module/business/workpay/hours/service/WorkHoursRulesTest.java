package com.diluxue.diplus.boot.module.business.workpay.hours.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.workpay.hours.constant.WorkHoursStatus.*;
import static org.junit.jupiter.api.Assertions.*;

/** 独立计时按分钟、核准价和完成量核算，覆盖撤销顺序与临界值。 */
class WorkHoursRulesTest {

    /** 浮点近似值不得进入工资。 */
    private static WorkHoursEntity clock(String from, String to) {
        var row = new WorkHoursEntity();
        row.setTaskName("整理样片");
        row.setStartTime(from);
        row.setEndTime(to);
        row.setPrice(new BigDecimal("12.300001"));
        return row;
    }

    /** 时段和手填总量统一校验正加班，工资保持原总工时乘单价且只舍入一次。 */
    @Test void optionalPairUsesTotalPriceOnceAndNeverInventsHistory() {
        var row = clock("09:00", "09:01");
        WorkHoursRules.calculate(row);
        assertNull(row.getRegularHours());
        assertNull(row.getOvertimeHours());
        var original = row.getAmount();
        row.setRegularHours(new BigDecimal("0.01000000"));
        row.setOvertimeHours(new BigDecimal("0.00666667"));
        WorkHoursRules.calculate(row);
        assertEquals(original, row.getAmount());
        assertEquals(new BigDecimal("0.01666667"), row.getHours());
        var manual = clock(null, null);
        manual.setManualHours(BigDecimal.valueOf(24));
        manual.setRegularHours(BigDecimal.ZERO);
        manual.setOvertimeHours(new BigDecimal("24.00000000"));
        WorkHoursRules.calculate(manual);
        assertEquals(new BigDecimal("295.20"), manual.getAmount());
        manual.setRegularHours(null);
        manual.setOvertimeHours(null);
        WorkHoursRules.calculate(manual);
        assertEquals(new BigDecimal("295.20"), manual.getAmount());
        assertNull(manual.getRegularHours());
        assertNull(manual.getOvertimeHours());
    }

    /** 缺项、负值冲销、精度超限和小数尾差不能靠金额相同放行。 */
    @Test void noImplicitZeroOrToleranceForSplit() {
        var row = clock("10:00", "11:30");
        row.setRegularHours(new BigDecimal("1.50"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(row));
        row.setRegularHours(null);
        row.setOvertimeHours(new BigDecimal("1.50"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(row));
        row.setRegularHours(new BigDecimal("-0.1"));
        row.setOvertimeHours(new BigDecimal("1.6"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(row));
        row.setRegularHours(new BigDecimal("1.000000001"));
        row.setOvertimeHours(new BigDecimal("0.499999999"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(row));
        row.setRegularHours(BigDecimal.ONE);
        row.setOvertimeHours(new BigDecimal("0.49999999"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(row));
        row.setOvertimeHours(new BigDecimal("0.50"));
        WorkHoursRules.calculate(row);
        assertEquals(new BigDecimal("18.45"), row.getAmount());
    }

    /** 工时到工资精度，金额按分舍入。无效时间、双口径和超长均拒绝。 */
    @Test void minutePrecisionAndExclusiveInput() {
        var row = clock("08:00", "08:01");
        WorkHoursRules.calculate(row);
        assertEquals(new BigDecimal("0.01666667"), row.getHours());
        assertEquals(new BigDecimal("0.21"), row.getAmount());
        row.setManualHours(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(row));
        for (String end : List.of("08:00", "07:59", "24:00", "23:60", "9:30", "08:01:20")) {
            assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(clock("08:00", end)));
        }
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(clock(null, "10:00")));
        var manual = clock(null, null);
        manual.setManualHours(new BigDecimal("24"));
        WorkHoursRules.calculate(manual);
        assertEquals(new BigDecimal("295.20"), manual.getAmount());
        manual.setManualHours(new BigDecimal("24.00000001"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(manual));
        manual.setManualHours(new BigDecimal("0.00000001"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.calculate(manual));
    }

    /** 首尾相接可拆分，重复事项与同人跨部门重叠不能累计。 */
    @Test void noOverlapOrDuplicateManualTime() {
        var row = clock("09:00", "11:00");
        var old = clock("07:00", "09:00");
        WorkHoursRules.calculate(row);
        WorkHoursRules.calculate(old);
        WorkHoursRules.attendance(row, List.of(old));
        old.setEndTime("09:01");
        WorkHoursRules.calculate(old);
        assertThrows(BusinessException.class, () -> WorkHoursRules.attendance(row, List.of(old)));
        var manual = clock(null, null);
        manual.setManualHours(BigDecimal.ONE);
        WorkHoursRules.calculate(manual);
        assertThrows(BusinessException.class, () -> WorkHoursRules.attendance(row, List.of(manual)));
        manual.setTaskName("整理样板");
        manual.setManualHours(new BigDecimal("22.00000001"));
        WorkHoursRules.calculate(manual);
        assertThrows(BusinessException.class, () -> WorkHoursRules.attendance(row, List.of(manual)));
    }

    /** 计划上限、实裁上限与同派工累计额度分别核验，不能借另一员工重复领取。 */
    @Test void bothProductionCapsAndReceivedSubset() {
        var row = clock(null, null);
        row.setQuantity(4);
        row.setDispatchId(2L);
        var others = clock(null, null);
        others.setQuantity(6);
        others.setDispatchId(3L);
        WorkHoursRules.capacity(row, List.of(others), 10, 10, new BigDecimal("4.000"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.capacity(row, List.of(others), 9, 10, BigDecimal.TEN));
        assertThrows(BusinessException.class, () -> WorkHoursRules.capacity(row, List.of(others), 10, 9, BigDecimal.TEN));
        others.setDispatchId(2L);
        assertThrows(BusinessException.class, () -> WorkHoursRules.capacity(row, List.of(others), 10, 10, new BigDecimal("9.9")));
    }

    /** 原草稿只能审核或作废，已财核必须先撤财核，作废不可再启。 */
    @Test void reviewOrderIsReversibleButVoidIsFinal() {
        assertEquals(APPROVED, WorkHoursRules.next(DRAFT, "approve"));
        assertEquals(FINANCED, WorkHoursRules.next(APPROVED, "finance"));
        assertEquals(APPROVED, WorkHoursRules.next(FINANCED, "unfinance"));
        assertEquals(DRAFT, WorkHoursRules.next(APPROVED, "revoke"));
        assertEquals(VOID, WorkHoursRules.next(DRAFT, "void"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.next(DRAFT, "finance"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.next(FINANCED, "revoke"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.next(APPROVED, "void"));
        assertThrows(BusinessException.class, () -> WorkHoursRules.next(VOID, "approve"));
    }
}
