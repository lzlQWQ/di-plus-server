package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.*;
import static org.junit.jupiter.api.Assertions.*;

/** 只使用明确主键核实配码派工、返修和进度，不在共享库生成测试单。 */
class SampleAssignmentsTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 31);

    /** 两行同色同码，仍是不同的样单额度。 */
    private static SampleLine original(long id, long quantity) {
        var row = new SampleLine();
        row.id = id;
        row.documentId = 1L;
        row.seq = (int) id;
        row.color = "藏青";
        row.size = "M";
        row.quantity = BigDecimal.valueOf(quantity);
        return row;
    }

    private static Map<Long, SampleLine> ordered() {
        return SampleAssignments.ordered(1L, List.of(original(11, 2), original(12, 3)));
    }

    /** 同一员工可以分到同一节点的多行任务。 */
    private static SampleLine task(long id, Long lineId, long node, long quantity) {
        var row = new SampleLine();
        row.id = id;
        row.seq = (int) id;
        row.documentId = 2L;
        row.nodeId = node;
        row.employeeId = 41L;
        row.orderLineId = lineId;
        row.startDate = DAY;
        row.endDate = DAY.plusDays(1);
        row.quantity = BigDecimal.valueOf(quantity);
        return row;
    }

    private static SampleLine reported(long id, SampleLine task, long quantity) {
        var row = task(id, task.orderLineId, task.nodeId, quantity);
        row.documentId = 3L;
        row.scheduleLineId = task.id;
        row.workCode = "手填的工作号";
        return row;
    }

    @Test
    void equalColorAndSizeMayNotConsumeAnotherOrderLineOrAnotherOrder() {
        var rows = ordered();
        var assigned = task(21, 11L, 9, 3);
        assertThrows(BusinessException.class, () -> SampleAssignments.assigned(rows, List.of(), List.of(assigned)));
        assigned.orderLineId = 12L;
        assertDoesNotThrow(() -> SampleAssignments.assigned(rows, List.of(), List.of(assigned)));
        assigned.orderLineId = 99L;
        assertThrows(BusinessException.class, () -> SampleAssignments.assigned(rows, List.of(), List.of(assigned)));
        assertThrows(BusinessException.class, () -> SampleAssignments.ordered(2L, List.of(original(11, 2))));
        assertThrows(BusinessException.class, () -> SampleAssignments.ordered(1L, List.of(original(11, 2), original(11, 3))));
    }

    @Test
    void groupSplitsShareNodeAndLineQuotaAndOtherNodesRemainIndependent() {
        var a = task(21, 11L, 9, 1);
        var b = task(22, 11L, 9, 1);
        b.employeeId = 42L;
        var other = task(23, 11L, 10, 2);
        assertDoesNotThrow(() -> SampleAssignments.assigned(ordered(), List.of(other), List.of(a, b)));
        var earlier = task(24, 11L, 9, 1);
        assertThrows(BusinessException.class,
                () -> SampleAssignments.assigned(ordered(), List.of(earlier), List.of(a, b)));
        assertDoesNotThrow(() -> SampleAssignments.assigned(ordered(), List.of(earlier), List.of(a)));
    }

    @Test
    void legacyTaskCountsAgainstNodeTotalButDoesNotGuessItsColor() {
        var legacy = task(21, null, 9, 3);
        var fresh = task(22, 12L, 9, 2);
        assertDoesNotThrow(() -> SampleAssignments.assigned(ordered(), List.of(legacy), List.of(fresh)));
        fresh.quantity = BigDecimal.valueOf(3);
        assertThrows(BusinessException.class,
                () -> SampleAssignments.assigned(ordered(), List.of(legacy), List.of(fresh)));
        fresh.nodeId = 10L;
        assertDoesNotThrow(() -> SampleAssignments.assigned(ordered(), List.of(legacy), List.of(fresh)));
    }

    @Test
    void legacyNotesRemainEditableButNewOrRescheduledTasksNeedExplicitLine() {
        var old = task(21, null, 9, 1);
        var current = task(21, null, 9, 1);
        current.lineRemark = "备注修正";
        assertDoesNotThrow(() -> SampleAssignments.changed(schedule, old, current));
        current.employeeId = 42L;
        assertThrows(BusinessException.class, () -> SampleAssignments.changed(schedule, old, current));
        current.id = null;
        assertThrows(BusinessException.class, () -> SampleAssignments.changed(schedule, new SampleLine(), current));
        current.orderLineId = 11L;
        assertDoesNotThrow(() -> SampleAssignments.changed(schedule, new SampleLine(), current));
        current.id = 21L;
        assertThrows(BusinessException.class, () -> SampleAssignments.changed(schedule, current, old));
    }

    @Test
    void switchingOrderOrRepairReviewCannotPreserveAnUnidentifiedTask() {
        var before = new SampleDocument();
        before.sourceId = 1L;
        var head = new SampleDocument();
        head.sourceId = 2L;
        var old = task(21, null, 9, 1);
        assertThrows(BusinessException.class, () -> SampleAssignments.switched(before, head, List.of(old)));
        head.sourceId = before.sourceId;
        assertDoesNotThrow(() -> SampleAssignments.switched(before, head, List.of(old)));
        head.repairReviewId = 61L;
        assertThrows(BusinessException.class, () -> SampleAssignments.switched(before, head, List.of(old)));
        old.orderLineId = 11L;
        assertDoesNotThrow(() -> SampleAssignments.switched(before, head, List.of(old)));
    }

    @Test
    void manuallyEnteredWorkCodeDoesNotBindOrRebindAnySchedule() {
        var task = task(21, 11L, 9, 2);
        var old = reported(31, task, 1);
        var current = reported(31, task, 1);
        current.workCode = "排期单号-22";
        assertDoesNotThrow(() -> SampleAssignments.changed(progress, old, current));
        current.orderLineId = null;
        assertThrows(BusinessException.class, () -> SampleAssignments.changed(progress, old, current));
        current.scheduleLineId = null;
        assertThrows(BusinessException.class, () -> SampleAssignments.changed(capacity, old, current));
        assertDoesNotThrow(() -> SampleAssignments.changed(capacity, new SampleLine(), current));
        current.orderLineId = 11L;
        current.scheduleLineId = 22L;
        assertThrows(BusinessException.class, () -> SampleAssignments.changed(progress, old, current));
    }

    @Test
    void reportsUseOriginalEmployeeAndNodeAndCannotOverrideItsOrderLine() {
        var task = task(21, 11L, 9, 2);
        var tasks = Map.of(21L, task);
        var row = reported(31, task, 1);
        row.employeeId = 42L;
        assertThrows(BusinessException.class, () -> SampleAssignments.reported(progress, tasks, List.of(), List.of(row)));
        row.employeeId = task.employeeId;
        row.nodeId = 10L;
        assertThrows(BusinessException.class, () -> SampleAssignments.reported(progress, tasks, List.of(), List.of(row)));
        row.nodeId = null;
        assertDoesNotThrow(() -> SampleAssignments.reported(capacity, tasks, List.of(), List.of(row)));
        row.orderLineId = 12L;
        assertThrows(BusinessException.class, () -> SampleAssignments.reported(capacity, tasks, List.of(), List.of(row)));
    }

    @Test
    void cumulativeReportsIncludeOtherDraftsAndOtherRowsInSameRequest() {
        var task = task(21, 11L, 9, 2);
        var tasks = Map.of(21L, task);
        var a = reported(31, task, 1);
        var b = reported(32, task, 1);
        var c = reported(33, task, 1);
        for (var kind : List.of(progress, capacity)) {
            assertDoesNotThrow(() -> SampleAssignments.reported(kind, tasks, List.of(a), List.of(b)));
            assertThrows(BusinessException.class, () -> SampleAssignments.reported(kind, tasks, List.of(a), List.of(b, c)));
            assertThrows(BusinessException.class, () -> SampleAssignments.reported(kind, tasks, List.of(), List.of(a, b, c)));
        }
    }

    @Test
    void trackingSegmentsOnlyVisibleTasksAndOtherwiseRetainsPriorSummary() {
        var a = task(21, 11L, 9, 2);
        var b = task(22, 12L, 9, 3);
        var line = reported(31, b, 1);
        var plan = new SampleDocument();
        plan.number = "PP-01";
        plan.kind = schedule.name();
        var log = new SampleDocument();
        log.kind = progress.name();
        log.date = DAY;
        var heads = Map.of(2L, plan, 3L, log);
        var rows = List.of(a, b, line);
        var names = new HashMap<String, Map<String, String>>();
        names.put("nodeId", Map.of("9", "缝制"));
        names.put("employeeId", Map.of("41", "员工甲"));
        var before = SampleService.progressRows(rows, heads, names, DAY);
        assertEquals(1, before.size());
        assertNull(before.getFirst().orderLineName());
        assertEquals("5", before.getFirst().plannedQuantity());
        SampleAssignments.track(names, rows, heads, ordered());
        var after = SampleService.progressRows(rows, heads, names, DAY);
        assertEquals(2, after.size());
        assertEquals("0", after.getFirst().reportedQuantity());
        assertEquals("1", after.getLast().reportedQuantity());
        assertEquals("PP-01 · 第22行", after.getLast().scheduleLineName());
        assertEquals("第12行 · 藏青 · M · 原单3件", after.getLast().orderLineName());
        names.remove("scheduleLineId");
        assertEquals(before, SampleService.progressRows(rows, heads, names, DAY));
    }
}
