package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 样板节点跟踪同名分组、完成口径和授权边界。
 * @author DiPlus
 * @since 2026/12/29
 */
class SampleProgressTest {
    /** 统一的业务日期用于检查截止当日与跨日提示。 */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);

    /** 清理本次模拟请求，避免管理员标记影响其他验收。 */
    @AfterEach void clear() {
        // 移除线程内用户和权限。
        RequestUtil.remove();
    }

    /** 准备单头 -> 设置来源类型、报工日期 -> 返回只读统计的必要字段。 */
    private static SampleDocument header(SampleKind kind, int offset) {
        // 单头日期用相对业务日表示，排期只取明细上的计划区间。
        var doc = new SampleDocument();
        doc.kind = kind.name();
        doc.date = TODAY.plusDays(offset);
        return doc;
    }

    /** 按行主键、员工主键和完成数量建行 -> 返回同一节点的排期或进度。 */
    private static SampleLine line(long id, long doc, long employee, long quantity) {
        // 各行用不同主键，即使同一天录入也保留独立工作量。
        var row = new SampleLine();
        row.id = id;
        row.documentId = doc;
        row.nodeId = 7L;
        row.employeeId = employee;
        row.quantity = BigDecimal.valueOf(quantity);
        return row;
    }

    /** 分段计划、同名员工、多人多次报工 -> 核对分组与达成率 -> 检查不可见人员及停用节点。 */
    @Test void summarizesOnlyVisibleSourcesWithoutMergingNames() {
        // 首名员工分两期排产，第二名同名，第三名无计划，第四名不在可见范围。
        var first = line(11, 1, 1, 2);
        first.startDate = TODAY.minusDays(6);
        first.endDate = TODAY.minusDays(3);
        var second = line(12, 1, 1, 1);
        second.startDate = TODAY.minusDays(2);
        second.endDate = TODAY.minusDays(1);
        var unreported = line(13, 1, 2, 6);
        unreported.startDate = TODAY;
        unreported.endDate = TODAY;
        // 同人分次上报，以业务日期取最近报工，不累加手填百分数。
        var reports = List.of(second, first, unreported, line(17, 3, 1, 1), line(14, 2, 1, 1),
                line(15, 2, 3, 2), line(16, 2, 4, 9));
        var sources = Map.of(1L, header(SampleKind.schedule, -8), 2L, header(SampleKind.progress, -3),
                3L, header(SampleKind.progress, -1));
        var names = Map.of("nodeId", Map.of("7", "车缝"), "employeeId", Map.of("1", "陈", "2", "陈", "3", "王"));
        // 组内最小行键可定位，完成件数为两次上报之和，百分比只向下取两位。
        var rows = SampleService.progressRows(reports, sources, names, TODAY);
        assertEquals(3, rows.size());
        assertEquals("11", rows.getFirst().id());
        assertEquals(first.startDate, rows.getFirst().startDate());
        assertEquals(second.endDate, rows.getFirst().endDate());
        assertEquals("3", rows.getFirst().plannedQuantity());
        assertEquals("2", rows.getFirst().reportedQuantity());
        assertEquals("66.66", rows.getFirst().attainment());
        assertEquals(TODAY.minusDays(1), rows.getFirst().lastReportDate());
        assertTrue(rows.getFirst().overdue());
        // 截止当天未报工不算逾期，无排期不臆造完成率。
        assertEquals("0", rows.get(1).attainment());
        assertNull(rows.get(1).lastReportDate());
        assertFalse(rows.get(1).overdue());
        assertNull(rows.getLast().attainment());
        assertNull(rows.getLast().endDate());
        assertFalse(rows.getLast().overdue());
        // 字典失效或撤回人员查看时整组消失。
        assertTrue(SampleService.progressRows(reports, sources, Map.of("employeeId", names.get("employeeId")), TODAY).isEmpty());
    }

    /** 构造同一计划的两种上报 -> 核对差一件与超出计划时的显示，百分比不触发关单。 */
    @Test void neverRoundsUpToCompletedOrHidesExcess() {
        // 99.999% 不能提前显示为 100%，超出计划时保留实际达成率。
        var plan = line(11, 1, 1, 100000);
        plan.startDate = TODAY.minusDays(2);
        plan.endDate = TODAY.minusDays(1);
        var sources = Map.of(1L, header(SampleKind.schedule, -2), 2L, header(SampleKind.progress, 0));
        var names = Map.of("nodeId", Map.of("7", "裁剪"), "employeeId", Map.of("1", "林"));
        // 仍少一件且已跨过计划结束日，应继续提示逾期。
        var shortfall = SampleService.progressRows(List.of(plan, line(12, 2, 1, 99999)), sources, names, TODAY).getFirst();
        assertEquals("99.99", shortfall.attainment());
        assertTrue(shortfall.overdue());
        // 超过计划时以真实上报数量和百分数表示，不再提示逾期。
        var excess = SampleService.progressRows(List.of(plan, line(13, 2, 1, 105000)), sources, names, TODAY).getFirst();
        assertEquals("105", excess.attainment());
        assertFalse(excess.overdue());
    }

    /** 先撤销操作权 -> 恢复操作权后撤回关键字段 -> 各次都必须在读取单头前拒绝。 */
    @Test void refusesHiddenSourcesBeforeReadingRecords() {
        // 模拟已登录但未授权的普通用户和支持全部字段的初始环境。
        var user = mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var documents = mock(SampleDocumentDao.class);
        var lines = mock(SampleLineDao.class);
        var service = new SampleService(documents, lines, fields, null, null, null, null, null, null, null, null, null, null, null);
        // 操作本身无权不能试探订单。
        assertThrows(BusinessException.class, () -> service.trackProgress(1L));
        // 仅开放菜单不意味着可见员工、报工量与计划日期。
        when(user.getAdministratorFlag()).thenReturn(true);
        when(fields.canView("sampleProgress", "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.trackProgress(1L));
        when(fields.canView("sampleProgress", "quantity")).thenReturn(true);
        when(fields.canView("sampleSchedule", "endDate")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.trackProgress(1L));
        verifyNoInteractions(documents, lines);
    }
}
