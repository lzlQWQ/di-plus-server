package com.diluxue.diplus.boot.module.business.workpay.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingDao;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingTicketDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingTicketEntity;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.dao.DispatchDao;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.performance.dao.PerformanceAccountDao;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceAccountEntity;
import com.diluxue.diplus.boot.module.business.performance.service.PerformanceService;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.quality.workshop.dao.WorkshopDao;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.entity.Workshop;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayDao;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayItemDao;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayEntity;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayItemEntity;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService.Wage;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 分摊来源核对。使用正式数据范围及各业务服务，仅在 DAO 与上游档案边界提供示例记录。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
class WorkpayReferencesTest {
    /** 每例独立控制工资、来源字段权限。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 正式范围模拟本人加一个指定部门，不启用额外关联查看。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final DataScopeOperations scopes = new DataScopeOperations(resolver);
    /** 只模拟工资主表及明细的数据库调用，不替换工资服务的判断。 */
    private final WorkpayDao sheets = mock(WorkpayDao.class);
    private final WorkpayItemDao lines = mock(WorkpayItemDao.class);
    /** 员工、制单、工票、派工和车间质检的受控数据源。 */
    private final PersonnelService staff = mock(PersonnelService.class);
    private final MpsService mps = mock(MpsService.class);
    private final CuttingTicketDao cards = mock(CuttingTicketDao.class);
    private final CuttingDao plans = mock(CuttingDao.class);
    private final SupplyDao schedules = mock(SupplyDao.class);
    private final DispatchDao jobs = mock(DispatchDao.class);
    private final ProcessOperationDao operations = mock(ProcessOperationDao.class);
    private final WorkshopDao quality = mock(WorkshopDao.class);
    private final PerformanceAccountDao accounts = mock(PerformanceAccountDao.class);
    /** 裁剪、派工、质检及绩效使用正式服务，核实跨域真实调用次序。 */
    private final CuttingService cutting = new CuttingService(plans, cards, mps, null, null, schedules, fields,
            scopes, resolver, null, null, null, null, null, null, null, null);
    private final DispatchService dispatch = new DispatchService(fields, scopes, resolver, null, null, cutting, operations,
            staff, null, null, null, null, null, mps, null, null);
    private final WorkshopService workshop = new WorkshopService(quality, dispatch, null, null, null, mps, fields,
            null, scopes, resolver, null, null, null, null, null);
    private final PerformanceService performance = new PerformanceService(null, accounts, null, null, null, staff,
            null, null, scopes, resolver, fields, null, null, null, null);
    private final WorkpayService payroll = new WorkpayService(sheets, lines, null, null, provider(cutting), provider(workshop),
            null, provider(performance), staff, fields, scopes, resolver, null, null, null);

    /** 使用当前用例的业务服务构造延迟依赖，避免连接数据库或开启应用上下文。 */
    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> provider(T value) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(value);
        return provider;
    }

    /** 先注册各业务实体元数据，保证独立运行时可检查真实 Lambda 查询条件。 */
    @BeforeAll
    static void metadata() {
        for (var type : List.of(WorkpayEntity.class, WorkpayItemEntity.class, CuttingTicketEntity.class,
                CuttingEntity.class, DispatchEntity.class, ProcessOperationEntity.class, Workshop.class,
                PerformanceAccountEntity.class, SupplyRecord.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    /** 设置普通操作者 -> 逐项授予查询权 -> 注入正式本人和部门范围。 */
    @BeforeEach
    void login() {
        // 不使用管理员天然放行替代授权。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("workpay:sheet:query", "personnel:employee:query", "performance:account:query",
                "cutting:plan:query", "supply:schedule:query", "dispatch:job:query", "mps:order:query",
                "process:operation:query", "quality:workshop:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any(DataScopeTypeEnum.class)))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(8L)));
        when(staff.employeeNames(anyCollection(), eq(false))).thenReturn(Map.of(7L, "示例甲", 8L, "示例乙"));
        when(mps.authorized(anyString())).thenReturn(true);
        ReflectionTestUtils.setField(dispatch, "baseMapper", jobs);
    }

    /** 清理权限及代办身份，避免线程复用影响其他测试。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 固定已过账工资，归属及金额不会从来源标签猜测。 */
    private static WorkpayEntity posted(long id) {
        var doc = new WorkpayEntity();
        doc.id = id;
        doc.employeeId = 7L;
        doc.includeReward = false;
        doc.status = WorkpayStatus.POSTED.name();
        doc.number = "DEMO-W" + id;
        doc.amount = new BigDecimal("86.00");
        doc.month = "2026-12";
        doc.version = 3;
        return doc;
    }

    /** 按工资主键生成与持久化金额相等、但含更多尾零的分摊快照。 */
    private static Wage snapshot(long id) {
        return new Wage(id, "2026-12", new BigDecimal("86.000"), 3);
    }

    /** 形成已持久化的工票明细，来源键和有效占用一致。 */
    private static WorkpayItemEntity piece(Long sheet, WorkpayKind kind, Long key, String number, String process) {
        var row = new WorkpayItemEntity();
        row.sheetId = sheet;
        row.kind = kind.name();
        row.sourceId = key;
        row.activeSourceId = key;
        row.sourceNumber = number;
        row.processName = process;
        row.quantity = BigDecimal.TEN;
        return row;
    }

    /** SQL 应同时限定本人和部门，实际参数须包含本次核验的状态。 */
    private static boolean scoped(LambdaQueryWrapper<?> q, String status) {
        var sql = q.getSqlSegment();
        return sql.contains("department_id") && sql.contains("create_by")
                && (status == null || q.getParamNameValuePairs().containsValue(status));
    }

    /** 缺权、未知身份、开放和管理端代办在查库前拒绝 -> 100 张工资仅使用一次单头和一次明细查询。 */
    @Test
    void boundedPageRequiresLocalAuthorityAndRejectsStaleCopies() {
        // 100 张工资附带额外历史副本，按真实工资去重，不能按分摊行重复查库。
        var docs = LongStream.rangeClosed(1, 100).mapToObj(WorkpayReferencesTest::posted).toList();
        var snapshots = new HashMap<Long, Wage>();
        docs.forEach(doc -> snapshots.put(1000L + doc.id, snapshot(doc.id)));
        snapshots.put(2001L, new Wage(1L, "2026-11", new BigDecimal("86"), 3));
        snapshots.put(2002L, new Wage(1L, "2026-12", new BigDecimal("85"), 3));
        snapshots.put(2003L, new Wage(1L, "2026-12", new BigDecimal("86"), 2));
        // 失权时不读取业务表。
        RequestUtil.setInterfaceEntry(null);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setOpenAccount(17L);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        RequestUtil.setOpenAccount(null);
        when(fields.canView("workpaySheet", "amount")).thenReturn(false);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        verifyNoInteractions(sheets, lines, staff);
        // 模拟工资已冲销、人员出范围和单号缺失，不准使用同页其他单号。
        when(fields.canView("workpaySheet", "amount")).thenReturn(true);
        docs.get(0).status = "APPROVED";
        docs.get(1).employeeId = 99L;
        docs.get(2).number = "  ";
        when(sheets.selectList(any())).thenReturn(docs);
        when(lines.selectList(any())).thenReturn(docs.stream().skip(3)
                .map(doc -> piece(doc.id, WorkpayKind.TEMP, null, null, "手填")).toList());
        var actual = payroll.wageNumbers(snapshots);
        // 只保留 97 个有效关联，核对精确主键和单号，不读取工票金额、备注或查询其他业务。
        assertEquals(docs.stream().skip(3).collect(Collectors.toMap(doc -> 1000L + doc.id, doc -> doc.number)), actual);
        verify(sheets).selectList(argThat(q -> scoped((LambdaQueryWrapper<?>) q, "POSTED")));
        verify(lines).selectList(argThat(q -> !q.getSqlSelect().contains("price") && !q.getSqlSelect().contains("amount")));
        verify(staff).employeeNames(anyCollection(), eq(false));
        verifyNoInteractions(accounts, quality, cards, jobs);
        verify(resolver, never()).read(any());
    }

    /** 已审核绩效多期合并 -> 一个员工某月缺一期权限时，仅排除该员工当月工资。 */
    @Test
    void rewardsAreCheckedByEmployeeAndMonthInTwoQueries() {
        var december = posted(11L);
        var november = posted(12L);
        var other = posted(13L);
        december.includeReward = november.includeReward = other.includeReward = true;
        november.month = "2026-11";
        other.employeeId = 8L;
        when(sheets.selectList(any())).thenReturn(List.of(december, november, other));
        // 同一人的十二月两期中第二期不可见，十一月及另一名员工均可见。
        var visible = new PerformanceAccountEntity();
        visible.setId(21L);
        visible.setEmployeeId(7L);
        visible.setPeriod("2026-12");
        var hidden = new PerformanceAccountEntity();
        hidden.setId(22L);
        hidden.setEmployeeId(7L);
        hidden.setPeriod("2026-12");
        when(accounts.selectList(any())).thenReturn(List.of(visible, hidden)).thenReturn(List.of(visible));
        var snapshots = Map.of(31L, snapshot(11L), 32L, new Wage(12L, "2026-11", new BigDecimal("86"), 3),
                33L, snapshot(13L), 34L, new Wage(13L, "2026-11", new BigDecimal("86"), 3),
                35L, new Wage(13L, "2026-12", BigDecimal.TEN, 3), 36L, new Wage(13L, "2026-12", new BigDecimal("86"), 4));
        assertEquals(Map.of(32L, "DEMO-W12", 33L, "DEMO-W13"), payroll.wageNumbers(snapshots));
        verify(accounts, times(2)).selectList(argThat(q -> q.getSqlSegment().contains("period")
                && q.getSqlSegment().contains("employee_id") && !q.getSqlSelect().contains("actual_amount")));
        // 核算金额被撤回时，不继续读取绩效或工资明细。
        when(fields.canView("performanceAccount", "actualAmount")).thenReturn(false);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        verify(accounts, times(2)).selectList(any());
        verify(lines).selectList(any());
    }

    /** 真实扫码票、制单和排程按原键复核；缺失来源、手填夹带、占用失效和跨行映射不返回单号。 */
    @Test
    void cuttingRequiresLiveTicketAndSameScheduleLine() {
        // 工资均已过账，后四份分别模拟错配、缺键、手填夹带、已释放占用。
        var docs = LongStream.rangeClosed(1, 5).mapToObj(WorkpayReferencesTest::posted).toList();
        var snapshots = docs.stream().collect(Collectors.toMap(doc -> doc.id + 10, doc -> snapshot(doc.id)));
        when(sheets.selectList(any())).thenReturn(docs);
        var released = piece(5L, WorkpayKind.CUT, 101L, "TC1", "裁床计件");
        released.activeSourceId = null;
        when(lines.selectList(any())).thenReturn(List.of(piece(1L, WorkpayKind.CUT, 101L, "TC1", "裁床计件"),
                piece(2L, WorkpayKind.CUT, 102L, "TC2", "裁床计件"), piece(3L, WorkpayKind.CUT, null, "TC1", "裁床计件"),
                piece(4L, WorkpayKind.HOURS, 101L, "TC1", "计时"), released));
        var plan = plan(41L, 51L);
        plan.setScheduleId(61L);
        var stale = plan(42L, 52L);
        stale.setScheduleId(61L);
        when(plans.selectList(any())).thenReturn(List.of(plan, stale));
        when(cards.selectList(any())).thenReturn(List.of(card(101L, 41L, "TC1"), card(102L, 42L, "TC2")));
        var schedule = new SupplyRecord();
        schedule.id = 61L;
        schedule.mpsLineId = 51L;
        when(schedules.selectList(any())).thenReturn(List.of(schedule));
        var order = new MpsService.Source(70L, "DEMO-M", 90L, List.of());
        when(mps.historyLines(Set.of(51L, 52L))).thenReturn(Map.of(51L, order, 52L, order));
        assertEquals(Map.of(11L, "DEMO-W1"), payroll.wageNumbers(snapshots));
        // 仅一次扫描、计划、制单和排产查询，不得放大为所有历史制单的查询。
        verify(cards).selectList(argThat(q -> {
            var filter = (LambdaQueryWrapper<?>) q;
            return filter.getSqlSegment().contains("ticket_status") && filter.getParamNameValuePairs().containsValue("SCANNED");
        }));
        verify(plans).selectList(argThat(q -> scoped((LambdaQueryWrapper<?>) q, "APPROVED")));
        verify(schedules).selectList(argThat(q -> scoped((LambdaQueryWrapper<?>) q, "Schedule")));
        verify(mps).historyLines(Set.of(51L, 52L));
        verify(mps, never()).visibleOrderIds(anyBoolean());
        // 撤回任何必要来源权限均不得保留上一轮单号。
        when(fields.canView("cuttingPlan", "ticketNo")).thenReturn(false);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        verify(cards).selectList(any());
    }

    /** 生成真实父计划关系，配码行与制单分别校验。 */
    private static CuttingEntity plan(long id, long line) {
        var plan = new CuttingEntity();
        plan.setId(id);
        plan.setMpsId(70L);
        plan.setMpsLineId(line);
        return plan;
    }

    /** 构造一张扫码票，扎号不作为主键。 */
    private static CuttingTicketEntity card(long id, long owner, String name) {
        var ticket = new CuttingTicketEntity();
        ticket.setId(id);
        ticket.setTicketNo(name);
        ticket.setPlanId(owner);
        ticket.setTicketQty(10);
        return ticket;
    }

    /** 复核签收、接收人、质检占用和返修数量，已签收的派工仍不能绕过质检。 */
    @Test
    void receivedJobsAndCompletedRepairsAreRequired() {
        // 按真实派工判定有无质检占用，同一工票由多个派工批量复用。
        var dispatchRow = new DispatchEntity();
        dispatchRow.setId(301L);
        dispatchRow.setTicketId(101L);
        dispatchRow.setEmployeeId(7L);
        dispatchRow.setReceiverId(8L);
        dispatchRow.setNumber("JOB");
        dispatchRow.setProcessId(20L);
        dispatchRow.setProcessName("锁边");
        dispatchRow.setQuantity(BigDecimal.TEN);
        when(jobs.selectList(any())).thenReturn(List.of(dispatchRow));
        var process = new ProcessOperationEntity();
        process.setId(20L);
        when(operations.selectList(any())).thenReturn(List.of(process));
        when(plans.selectList(any())).thenReturn(List.of(plan(41L, 51L)));
        when(cards.selectList(any())).thenReturn(List.of(card(101L, 41L, "TC1")));
        when(mps.historyLines(Set.of(51L))).thenReturn(Map.of(51L, new MpsService.Source(70L, "DEMO-M", 90L, List.of())));
        // 已签收且无质检才允许直接计件。
        var doc = posted(11L);
        var snapshots = Map.of(31L, snapshot(11L));
        when(sheets.selectList(any())).thenReturn(List.of(doc));
        when(lines.selectList(any())).thenReturn(List.of(piece(11L, WorkpayKind.DISPATCH, 301L, "JOB", "锁边")));
        assertEquals(Map.of(31L, "DEMO-W11"), payroll.wageNumbers(snapshots));
        verify(jobs).selectList(argThat(q -> scoped((LambdaQueryWrapper<?>) q, "RECEIVED")));
        // 已有有效质检时，其他部门的占用也不得绕过。
        var report = new Workshop();
        report.id = 401L;
        report.dispatchId = 301L;
        report.mpsId = 70L;
        report.number = "QA";
        report.status = "RESULT";
        report.badQty = BigDecimal.ONE;
        report.acceptedQty = new BigDecimal("9");
        report.repairedQty = BigDecimal.ZERO;
        when(quality.selectList(any())).thenReturn(List.of(report));
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        // 按质检计件，未完成返修、来源制单错配、生产人员不符、数量不符均不展示。
        when(lines.selectList(any())).thenReturn(List.of(piece(11L, WorkpayKind.QUALITY, 401L, "QA", "锁边")));
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        report.repairedQty = BigDecimal.ONE;
        assertEquals(Map.of(31L, "DEMO-W11"), payroll.wageNumbers(snapshots));
        report.mpsId = 71L;
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        report.mpsId = 70L;
        doc.employeeId = 8L;
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        doc.employeeId = 7L;
        report.acceptedQty = BigDecimal.ONE;
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        report.acceptedQty = new BigDecimal("9");
        // 派工接收人越界及车间任务数量被收权分别拒绝。
        dispatchRow.setReceiverId(99L);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        dispatchRow.setReceiverId(8L);
        when(fields.canView("qualityWorkshop", "repairedQty")).thenReturn(false);
        assertTrue(payroll.wageNumbers(snapshots).isEmpty());
        verify(resolver, never()).read(any());
    }
}
