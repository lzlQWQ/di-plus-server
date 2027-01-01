package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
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

    /** 准备跨日和同单多行 -> 验证原汇总序列化 -> 逐笔核验业务日和原行序。 */
    @Test void includesVisibleDailyRowsOnlyOnRequest() {
        // 打乱顺序，覆盖跨日、同日同单分行与无法取得日期的原始记录。
        var earlier = header(SampleKind.progress, -2);
        earlier.number = "DEMO-PG-1";
        // 最新业务日有两条不同的进度行。
        var latest = header(SampleKind.progress, 0);
        latest.number = "DEMO-PG-2";
        // 旧记录缺失单号和日期，仍有真实完成量。
        var unknown = header(SampleKind.progress, 0);
        unknown.date = null;
        // 一张排期与三张进度单均属于同一可见范围。
        var sources = Map.of(1L, header(SampleKind.schedule, -3), 2L, earlier, 3L, latest, 4L, unknown);
        // 只授权一个节点和一名员工，避免把同名文字当作键。
        var names = Map.of("nodeId", Map.of("7", "车缝"), "employeeId", Map.of("1", "甲"));
        // 同单第二行的行键较小，排序不能只取主键。
        var second = line(12, 3, 1, 3);
        second.seq = 2;
        // 第一行使用超过前端安全整数范围的主键。
        var first = line(9007199254740993L, 3, 1, 2);
        first.seq = 1;
        // 行序被刻意打乱，验证业务日优先于读取顺序。
        var lines = List.of(line(11, 1, 1, 10), second, line(13, 2, 1, 1), first, line(14, 4, 1, 1));
        // 原汇总调用不应创建逐次报工记录。
        var summary = SampleService.progressRows(lines, sources, names, TODAY).getFirst();
        assertNull(summary.reports());
        // 核对实际序列化输出，确认省略属性且不泄露单号。
        var data = new ObjectMapper().findAndRegisterModules().valueToTree(summary);
        assertFalse(data.has("reports"));
        assertFalse(data.toString().contains("DEMO-PG"));
        // 两次同日上报分别返回字符串主键和原行序。缺日期和单号的记录仍计入件数。
        var row = SampleService.progressRows(lines, sources, names, TODAY, true).getFirst();
        assertEquals(summary.reportedQuantity(), row.reportedQuantity());
        assertEquals("7", row.reportedQuantity());
        assertEquals(TODAY, row.lastReportDate());
        assertEquals("70", row.attainment());
        // 检查每条原始报工的来源、行序与件数，避免重复或错序。
        var reports = row.reports();
        assertEquals(4, reports.size());
        assertEquals("9007199254740993", reports.getFirst().id());
        assertEquals("DEMO-PG-2", reports.getFirst().number());
        assertEquals("2", reports.getFirst().quantity());
        assertEquals(2, reports.get(1).seq());
        assertEquals(TODAY.minusDays(2), reports.get(2).date());
        assertNull(reports.getLast().number());
        assertNull(reports.getLast().date());
        assertNull(reports.getLast().seq());
    }

    /** 核对同人多任务 -> 收回部分来源授权 -> 复核撤审和越权来源不计件。 */
    @Test void reportsFollowTheSameVisibleSourceSetAndTaskGroups() {
        // 两个计划共用节点、员工和配码，各有独立报工。额外放入撤审单和越权员工的行。
        var planA = line(11, 1, 1, 4);
        // 同人的后一项计划与首项使用不同任务键。
        var planB = line(12, 1, 1, 5);
        // 第一条实际记录只对应首项任务。
        var progressA = line(13, 2, 1, 3);
        // 第二条实际记录只对应后一项任务。
        var progressB = line(14, 2, 1, 2);
        planA.orderLineId = planB.orderLineId = progressA.orderLineId = progressB.orderLineId = 8L;
        progressA.scheduleLineId = planA.id;
        progressB.scheduleLineId = planB.id;
        // 最后两条分别没有可见单头或可见员工，均不得计入。
        var lines = List.of(planA, planB, progressA, progressB, line(15, 3, 1, 100), line(16, 2, 2, 100));
        // 排除第三张已撤审的上报来源。
        var sources = Map.of(1L, header(SampleKind.schedule, -2), 2L, header(SampleKind.progress, 0));
        // 同一配码有两项可见的排期任务，期望两组独立结果。
        var names = Map.of("nodeId", Map.of("7", "裁剪"), "employeeId", Map.of("1", "甲"),
                "orderLineId", Map.of("8", "样单行"), "scheduleLineId", Map.of("11", "任务甲", "12", "任务乙"));
        // 任务、配码双方可读时交叉核对分组及各组完成量。
        var detailed = SampleService.progressRows(lines, sources, names, TODAY, true);
        assertEquals(2, detailed.size());
        assertEquals("任务甲", detailed.getFirst().scheduleLineName());
        assertEquals("3", detailed.getFirst().reports().getFirst().quantity());
        assertEquals("2", detailed.getLast().reports().getFirst().quantity());
        // 单侧没有排期任务查看权时，不能单独显示配码或推断人员范围外的产量。
        var restricted = Map.of("nodeId", names.get("nodeId"), "employeeId", names.get("employeeId"),
                "orderLineId", names.get("orderLineId"));
        // 部分授权时仍保留有权报工总量，不返回隐藏任务与配码名称。
        var grouped = SampleService.progressRows(lines, sources, restricted, TODAY, true);
        assertEquals(1, grouped.size());
        assertNull(grouped.getFirst().scheduleLineName());
        assertNull(grouped.getFirst().orderLineName());
        assertEquals("5", grouped.getFirst().reportedQuantity());
        assertEquals(2, grouped.getFirst().reports().size());
        // 移除进度单头模拟撤审，排期组仍在但工作量归零。
        var withdrawn = SampleService.progressRows(lines, Map.of(1L, sources.get(1L)), restricted, TODAY, true).getFirst();
        assertEquals("0", withdrawn.reportedQuantity());
        assertTrue(withdrawn.reports().isEmpty());
        assertNull(withdrawn.lastReportDate());
    }

    /** 构造缺件数行 -> 核对可见时拒绝 -> 验证员工或节点失权后无间接泄漏。 */
    @Test void missingQuantityIsNeverPresentedAsZero() {
        // 旧行没有可核对数量，不能按零件默算。
        var row = line(11, 1, 1, 3);
        row.quantity = null;
        // 唯一可见的单头是已审进度。
        var sources = Map.of(1L, header(SampleKind.progress, 0));
        // 两侧名称齐备时，缺件数属于可反馈的可见数据问题。
        var names = Map.of("nodeId", Map.of("7", "裁剪"), "employeeId", Map.of("1", "甲"));
        assertThrows(BusinessException.class, () -> SampleService.progressRows(List.of(row), sources, names, TODAY, true));
        // 收回人员查看权后，缺值行不属于当前范围。
        var noEmployee = Map.of("nodeId", names.get("nodeId"));
        assertTrue(SampleService.progressRows(List.of(row), sources, noEmployee, TODAY, true).isEmpty());
        row.nodeId = null;
        assertTrue(SampleService.progressRows(List.of(row), sources, names, TODAY, true).isEmpty());
    }

    /** 构造真实读取条件 -> 复核本人、部门及已审来源 -> 核对进度单号受限与样单撤审。 */
    @Test void checksOrderAndScopesBothSourcesBeforeFetchingLines() {
        // 模拟已授权查询的操作者。DAO 只核验参数，不连接数据库。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sample-reports"), SampleDocument.class);
        // 当前用户拥有跟踪操作权，下面单独限定各来源范围。
        var user = mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        when(user.getAdministratorFlag()).thenReturn(true);
        // 只收回进度单号，保留原汇总所需的字段权限。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("sampleProgress", "number")).thenReturn(false);
        // 样单与排期仅限本人，进度记录另按部门读取。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(SampleKind.order.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 11L, List.of()));
        when(resolver.read(SampleKind.schedule.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 11L, List.of()));
        when(resolver.read(SampleKind.progress.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 11L, List.of(12L)));
        // 单头 DAO 用于捕获状态、来源和授权条件。
        var documents = mock(SampleDocumentDao.class);
        // 单头为空时严禁按空集查询进度行。
        var lines = mock(SampleLineDao.class);
        // 组装真实的数据范围查询逻辑，不启动服务或数据库。
        var service = new SampleService(documents, lines, fields, null, new DataScopeOperations(resolver), resolver,
                null, null, null, null, null, null, null, null);
        // 手工样单未转自生产单，不需要访问生产记录。
        var sample = header(SampleKind.order, -2);
        sample.status = "APPROVED";
        when(documents.selectOne(any())).thenReturn(sample);
        when(documents.selectList(any())).thenAnswer(call -> {
            // 读取实际构造的查询，区分排期和上报投影。
            LambdaQueryWrapper<SampleDocument> query = call.getArgument(0);
            // 先生成 SQL 以便 MyBatis 填充各个绑定参数。
            var sql = query.getSqlSegment();
            // 同时核对原样单、审批状态与两个独立范围的参数。
            var values = query.getParamNameValuePairs().values();
            assertTrue(sql.contains("source_id") && sql.contains("status") && values.contains(71L) && values.contains("APPROVED"));
            if (values.contains("schedule")) {
                assertTrue(sql.contains("create_by") && values.contains(11L));
            } else {
                assertTrue(values.contains("progress") && sql.contains("department_id") && values.contains(12L));
                assertFalse(query.getSqlSelect().contains("number"));
            }
            return List.of();
        });
        // 汇总可按各自范围查空，不能访问任何明细。单号未授权时额外请求不能下探。
        assertTrue(service.trackProgress(71L, false).isEmpty());
        assertThrows(BusinessException.class, () -> service.trackProgress(71L, true));
        verify(documents, times(2)).selectList(any());
        verify(documents).selectOne(any());
        verifyNoInteractions(lines);
        // 恢复单号权限后撤审样单，须在查询排期和报工以前拒绝。
        when(fields.canView("sampleProgress", "number")).thenReturn(true);
        sample.status = "DRAFT";
        assertThrows(BusinessException.class, () -> service.trackProgress(71L, true));
        verify(documents, times(2)).selectList(any());
    }

    /** 先撤销操作权 -> 恢复操作权后撤回关键字段 -> 各次都必须在读取单头前拒绝。 */
    @Test void refusesHiddenSourcesBeforeReadingRecords() {
        // 模拟已登录但未授权的普通用户和支持全部字段的初始环境。
        // 普通操作者先无菜单授权，再逐步放开所需操作。
        var user = mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        // 默认所有字段可见，随后按检查点逐项撤权。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 缺权时不应读取任何单头。
        var documents = mock(SampleDocumentDao.class);
        // 缺权时不能尝试按来源探测任何明细。
        var lines = mock(SampleLineDao.class);
        // 无权检查必须先于任何下游来源读取。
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
        when(fields.canView("sampleSchedule", "endDate")).thenReturn(true);
        // 逐笔查看再复核两边的来源与关键明细字段，任何一个失权都不得读取单头。
        for (var key : List.of("sourceId", "lines", "quantity", "nodeId", "employeeId", "status", "date", "number")) {
            when(fields.canView("sampleProgress", key)).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.trackProgress(1L, true));
            when(fields.canView("sampleProgress", key)).thenReturn(true);
        }
        when(fields.canView("sampleOrder", "number")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.trackProgress(1L, true));
        verifyNoInteractions(documents, lines);
    }
}
