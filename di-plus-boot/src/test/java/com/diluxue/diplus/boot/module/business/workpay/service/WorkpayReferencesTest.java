package com.diluxue.diplus.boot.module.business.workpay.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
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
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import com.diluxue.diplus.boot.module.business.workpay.hours.service.WorkHoursService;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayDao;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayItemDao;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayEntity;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayItemEntity;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService.Wage;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
            scopes, resolver, null, null, null, null, null, null, null, null, null);
    private final DispatchService dispatch = new DispatchService(fields, scopes, resolver, null, null, cutting, operations,
            staff, null, null, null, null, null, mps, null, null, null);
    private final WorkshopService workshop = new WorkshopService(quality, dispatch, null, null, null, mps, fields,
            null, scopes, resolver, null, null, null, null, null);
    private final PerformanceService performance = new PerformanceService(null, accounts, null, null, null, staff,
            null, null, scopes, resolver, fields, null, null, null, null);
    private final WorkHoursService hours = mock(WorkHoursService.class);
    private final WorkpayService payroll = new WorkpayService(sheets, lines, null, null, provider(cutting), provider(workshop),
            null, provider(performance), staff, fields, scopes, resolver, null, mock(PageDesignService.class), null, provider(hours));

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

    /** 计时转入须核对实际人员、月、占用、原工单可见性；旧手填工资继续按原口径审核。 */
    @Test
    void timedSheetMustMatchAuthorizedOriginal() {
        var doc = posted(8L);
        var linked = piece(8L, WorkpayKind.TIMED, 72L, "TW-1", "熨烫");
        var hour = new WorkHoursEntity();
        hour.setEmployeeId(7L);
        hour.setWorkDate(java.time.LocalDate.of(2026, 12, 3));
        hour.setNumber("TW-1");
        hour.setTaskName("熨烫");
        hour.setHours(new BigDecimal("10.00000000"));
        when(sheets.selectList(any())).thenReturn(List.of(doc));
        when(lines.selectList(any())).thenReturn(List.of(linked));
        var requests = Map.of(90L, snapshot(8L));
        when(hours.paySources(List.of(72L), true)).thenReturn(Map.of(), Map.of(72L, hour));
        assertTrue(payroll.wageNumbers(requests).isEmpty());
        assertEquals(Map.of(90L, "DEMO-W8"), payroll.wageNumbers(requests));
        hour.setEmployeeId(9L);
        assertTrue(payroll.wageNumbers(requests).isEmpty());
        hour.setEmployeeId(7L);
        hour.setWorkDate(java.time.LocalDate.of(2026, 11, 3));
        assertTrue(payroll.wageNumbers(requests).isEmpty());
        hour.setWorkDate(java.time.LocalDate.of(2026, 12, 3));
        linked.activeSourceId = null;
        assertTrue(payroll.wageNumbers(requests).isEmpty());
        linked.kind = WorkpayKind.HOURS.name();
        linked.sourceId = null;
        assertEquals(Map.of(90L, "DEMO-W8"), payroll.wageNumbers(requests));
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

    /** 按已登记的业务分支仅授予核实这五张工资所需的字段，不授工资单价、明细金额或编辑。 */
    private static final Set<String> CHECK_FIELDS = Set.of(
            "workpaySheet.number", "workpaySheet.status", "workpaySheet.employeeId", "workpaySheet.amount",
            "workpaySheet.month", "workpaySheet.reward", "personnelEmployee.name",
            "performanceAccount.status", "performanceAccount.employeeId", "performanceAccount.period", "performanceAccount.actualAmount",
            "cuttingPlan.mpsLineId", "cuttingPlan.tickets", "cuttingPlan.ticketNo", "cuttingPlan.ticketQty",
            "cuttingPlan.ticketStatus", "cuttingPlan.status", "cuttingPlan.scheduleId",
            "supplySchedule.number", "supplySchedule.mpsLineId", "supplySchedule.productionId",
            "supplySchedule.status", "supplySchedule.quantity", "supplySchedule.bizDate",
            "mpsOrder.number", "mpsOrder.status", "mpsOrder.productionId", "mpsOrder.lines",
            "mpsOrder.productionLineId", "mpsOrder.quantity", "productionOrder.orderNo", "productionOrder.status",
            "productionOrder.adjustmentStatus", "productionOrder.lines", "productionOrderLine.itemId",
            "productionOrderLine.quantity", "productItem.code", "processOperation.name",
            "dispatchJob.number", "dispatchJob.quantity", "dispatchJob.employeeId", "dispatchJob.processId",
            "dispatchJob.ticketId", "dispatchJob.status", "qualityWorkshop.number", "qualityWorkshop.status",
            "qualityWorkshop.inspectionQty", "qualityWorkshop.badQty", "qualityWorkshop.acceptedQty",
            "qualityWorkshop.repairedQty", "qualityWorkshop.processName", "qualityWorkshop.mpsId");

    /** 只按真实查询绑定返回合成记录，避免将已无权的工资行重新填给下游。 */
    private static Collection<Object> keys(LambdaQueryWrapper<?> query) {
        query.getSqlSegment();
        return query.getParamNameValuePairs().values();
    }

    /** 组装不同员工的五张已过账单。仅 13 同时包含合并绩效、排产工票和派工。 */
    private Map<Long, Wage> mixedSources() {
        // 工资键和分摊键分开。所有记录均为本测试内存构造。
        var docs = LongStream.rangeClosed(11, 15).mapToObj(WorkpayReferencesTest::posted).toList();
        for (var doc : docs) {
            doc.employeeId = 1000L + doc.id;
            doc.includeReward = doc.id == 13L;
        }
        when(sheets.selectList(any())).thenReturn(docs);
        when(staff.employeeNames(anyCollection(), eq(false))).thenAnswer(call -> {
            Collection<Long> requested = call.getArgument(0);
            return docs.stream().filter(doc -> requested.contains(doc.employeeId))
                    .collect(Collectors.toMap(doc -> doc.employeeId, doc -> "DEMO-" + doc.id));
        });
        var reward = new PerformanceAccountEntity();
        reward.setId(901L);
        reward.setEmployeeId(1013L);
        reward.setPeriod("2026-12");
        when(accounts.selectList(any())).thenReturn(List.of(reward));
        var pieces = List.of(piece(11L, WorkpayKind.TEMP, null, null, "手填"),
                piece(12L, WorkpayKind.CUT, 101L, "TC1", "裁床计件"),
                piece(13L, WorkpayKind.CUT, 102L, "TC2", "裁床计件"),
                piece(13L, WorkpayKind.DISPATCH, 301L, "JOB301", "锁边"),
                piece(14L, WorkpayKind.DISPATCH, 302L, "JOB302", "锁边"),
                piece(15L, WorkpayKind.QUALITY, 401L, "QA", "锁边"));
        when(lines.selectList(any())).thenAnswer(call -> {
            var ids = keys(call.getArgument(0));
            return pieces.stream().filter(row -> ids.contains(row.sheetId)).toList();
        });
        // 只有第二张裁床工票绑定排产。其他派工和质检沿用未绑定计划的独立工票。
        var linked = plan(42L, 52L);
        linked.setScheduleId(61L);
        var sourcePlans = List.of(plan(41L, 51L), linked);
        var sourceCards = List.of(card(101L, 41L, "TC1"), card(102L, 42L, "TC2"), card(103L, 41L, "TC3"),
                card(104L, 41L, "TC4"), card(105L, 41L, "TC5"));
        when(plans.selectList(any())).thenAnswer(call -> {
            var ids = keys(call.getArgument(0));
            return sourcePlans.stream().filter(row -> ids.contains(row.getId())).toList();
        });
        when(cards.selectList(any())).thenAnswer(call -> {
            var ids = keys(call.getArgument(0));
            return sourceCards.stream().filter(row -> ids.contains(row.getId())).toList();
        });
        var schedule = new SupplyRecord();
        schedule.id = 61L;
        schedule.mpsLineId = 52L;
        when(schedules.selectList(any())).thenReturn(List.of(schedule));
        var order = new MpsService.Source(70L, "DEMO-M", 90L, List.of());
        when(mps.historyLines(anySet())).thenAnswer(call -> {
            Set<Long> ids = call.getArgument(0);
            return ids.stream().filter(Set.of(51L, 52L)::contains).collect(Collectors.toMap(id -> id, id -> order));
        });
        // 真实制单可见权负责向上核对生产订单、配码和款号。
        ReflectionTestUtils.setField(mps, "fields", fields);
        when(mps.authorized(anyString())).thenCallRealMethod();
        var process = new ProcessOperationEntity();
        process.setId(20L);
        when(operations.selectList(any())).thenReturn(List.of(process));
        var received = LongStream.rangeClosed(301, 303).mapToObj(id -> {
            var job = new DispatchEntity();
            job.setId(id);
            job.setNumber("JOB" + id);
            job.setTicketId(id - 198L);
            job.setEmployeeId(id + 712L);
            job.setProcessId(20L);
            job.setProcessName("锁边");
            job.setQuantity(BigDecimal.TEN);
            return job;
        }).toList();
        when(jobs.selectList(any())).thenAnswer(call -> {
            var ids = keys(call.getArgument(0));
            return received.stream().filter(row -> ids.contains(row.getId())).toList();
        });
        var report = new Workshop();
        report.id = 401L;
        report.dispatchId = 303L;
        report.mpsId = 70L;
        report.number = "QA";
        report.status = "RESULT";
        report.badQty = report.repairedQty = BigDecimal.ONE;
        report.acceptedQty = new BigDecimal("9");
        when(quality.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<?> query = call.getArgument(0);
            var ids = keys(query);
            // 即使不能查看质检结果，直接派工仍按全局有效占用判断。这里未占用 301 或 302。
            if ("dispatch_id".equals(query.getSqlSelect())) {
                assertTrue(ids.contains("VOID"));
                return ids.contains(303L) ? List.of(report) : List.of();
            }
            assertTrue(query.getSqlSegment().contains("project_id IS NULL"));
            return ids.contains(401L) ? List.of(report) : List.of();
        });
        return docs.stream().collect(Collectors.toMap(doc -> 2000L + doc.id, doc -> snapshot(doc.id)));
    }

    /** 每次只收回一个动作或字段。返回值按分摊单实际关联的工资键核对。 */
    private static Stream<Arguments> withdrawals() {
        var plain = Set.of(11L, 12L);
        var noMixed = Set.of(11L, 12L, 14L, 15L);
        return Stream.of(Arguments.of("personnelEmployee.name", Set.of()),
                Arguments.of("workpay:sheet:query", Set.of()),
                Arguments.of("performance:account:query", noMixed),
                Arguments.of("workpaySheet.reward", noMixed),
                Arguments.of("supplySchedule.bizDate", noMixed),
                Arguments.of("dispatchJob.status", plain),
                Arguments.of("process:operation:query", plain),
                Arguments.of("qualityWorkshop.badQty", Set.of(11L, 12L, 13L, 14L)),
                Arguments.of("cuttingPlan.ticketStatus", Set.of(11L)),
                Arguments.of("productionOrderLine.quantity", Set.of(11L)));
    }

    /**
     * 同一批五张工资核对完整身份、单项撤权及恢复，不能借用同单其他工票或上一轮的授权结果。
     * @param removed 唯一撤回的授权
     * @param retained 撤权后仍可保留的工资主键
     */
    @ParameterizedTest
    @MethodSource("withdrawals")
    void mixedWagesRespectSingleWithdrawal(String removed, Set<Long> retained) {
        var snapshots = mixedSources();
        var rights = RequestUtil.getUserPermission();
        var commands = Stream.concat(rights.getPermissionList().stream(),
                Stream.of("order:productionorder:query", "product:item:query")).toList();
        rights.setPermissionList(commands);
        var fieldsInForce = new HashSet<>(CHECK_FIELDS);
        when(fields.canView(anyString(), anyString())).thenAnswer(call ->
                fieldsInForce.contains(call.getArgument(0) + "." + call.getArgument(1)));
        var full = snapshots.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> "DEMO-W" + e.getValue().id()));
        assertEquals(full, payroll.wageNumbers(snapshots));
        clearInvocations(sheets, lines, quality, cards, jobs, accounts, schedules, staff);
        if (removed.contains(":")) {
            assertTrue(commands.contains(removed));
            rights.setPermissionList(commands.stream().filter(key -> !removed.equals(key)).toList());
        } else {
            assertTrue(fieldsInForce.remove(removed));
        }
        var expected = retained.stream().collect(Collectors.toMap(id -> 2000L + id, id -> "DEMO-W" + id));
        assertEquals(expected, payroll.wageNumbers(snapshots));
        if (retained.isEmpty()) verifyNoInteractions(sheets, lines, quality, cards, jobs, accounts, schedules, staff);
        if ("supplySchedule.bizDate".equals(removed)) verifyNoInteractions(schedules);
        if (Set.of("performance:account:query", "workpaySheet.reward").contains(removed)) verifyNoInteractions(accounts);
        if ("qualityWorkshop.badQty".equals(removed)) verify(quality).selectList(any());
        // 恢复同一项后才能重新展示先前被隐藏的工资单号。
        rights.setPermissionList(commands);
        fieldsInForce.addAll(CHECK_FIELDS);
        assertEquals(full, payroll.wageNumbers(snapshots));
        verify(resolver, never()).read(any());
    }

    /** 裁床工资详情。执行流程：指定两行相同票号 -> 反序返回父计划 -> 确认只按真实票键批读。 */
    @Test
    void detailUsesVerifiedParentKeysWithoutReadingEachTicket() {
        // 工资明细号和裁剪工票号独立；相同可见票号不应使两行串用父键。
        var first = piece(11L, WorkpayKind.CUT, 101L, "TC1", "裁床计件");
        first.id = 301L;
        var second = piece(11L, WorkpayKind.CUT, 102L, "TC1", "裁床计件");
        second.id = 302L;
        // 手填行的工序名不能成为裁床引用。
        var manual = piece(11L, WorkpayKind.TEMP, null, null, "裁床计件");
        manual.id = 303L;
        when(sheets.selectOne(any())).thenReturn(posted(11L));
        when(lines.selectList(any())).thenReturn(List.of(first, second, manual));
        when(plans.selectList(any())).thenReturn(List.of(plan(42L, 52L), plan(41L, 51L)));
        when(cards.selectList(any())).thenReturn(List.of(card(102L, 42L, "TC1"), card(101L, 41L, "TC1")));
        // 两个计划使用同一制单的不同配码行。
        var order = new MpsService.Source(70L, "DEMO-M", 90L, List.of());
        when(mps.historyLines(Set.of(51L, 52L))).thenReturn(Map.of(51L, order, 52L, order));
        // 同轮详情只查询一次裁剪工票及父计划。
        var rows = payroll.detail(11L).items;
        assertEquals(101L, rows.get(0).sourceId());
        assertEquals(41L, rows.get(0).cuttingPlanId());
        assertEquals(42L, rows.get(1).cuttingPlanId());
        assertNull(rows.get(2).cuttingPlanId());
        verify(cards).selectList(any());
        verify(plans).selectList(any());
        verify(cards, never()).selectOne(any());
        verify(plans, never()).selectOne(any());
    }

    /** 逐项撤权。执行流程：保留工资工票 -> 隐藏来源或计划编号 -> 恢复后再查，作废后不再提供计划。 */
    @Test
    void detailParentRequiresEachFieldAndAnActiveClaim() {
        // 来源指向独占的已审核计划工票。
        var doc = posted(11L);
        var row = piece(11L, WorkpayKind.CUT, 101L, "TC1", "裁床计件");
        row.id = 301L;
        when(sheets.selectOne(any())).thenReturn(doc);
        when(lines.selectList(any())).thenReturn(List.of(row));
        when(plans.selectList(any())).thenReturn(List.of(plan(41L, 51L)));
        when(cards.selectList(any())).thenReturn(List.of(card(101L, 41L, "TC1")));
        when(mps.historyLines(Set.of(51L))).thenReturn(Map.of(51L, new MpsService.Source(70L, "DEMO-M", 90L, List.of())));
        // 来源字段隐藏后，计划键也必须消失；恢复不依赖上一次响应。
        for (var key : List.of("kind", "sourceId")) {
            when(fields.canView("workpaySheet", key)).thenReturn(false);
            assertNull(payroll.detail(11L).items.getFirst().cuttingPlanId());
            when(fields.canView("workpaySheet", key)).thenReturn(true);
        }
        when(fields.canView("cuttingPlan", "number")).thenReturn(false);
        assertNull(payroll.detail(11L).items.getFirst().cuttingPlanId());
        when(fields.canView("cuttingPlan", "number")).thenReturn(true);
        assertEquals(41L, payroll.detail(11L).items.getFirst().cuttingPlanId());
        when(fields.canView("cuttingPlan", "ticketNo")).thenReturn(false);
        assertThrows(BusinessException.class, () -> payroll.detail(11L));
        when(fields.canView("cuttingPlan", "ticketNo")).thenReturn(true);
        // 数量漂移、释放占用及整个明细组被撤回时均不得暴露父键。
        row.quantity = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> payroll.detail(11L));
        row.quantity = BigDecimal.TEN;
        row.activeSourceId = null;
        assertThrows(BusinessException.class, () -> payroll.detail(11L));
        doc.status = WorkpayStatus.VOID.name();
        assertNull(payroll.detail(11L).items.getFirst().cuttingPlanId());
        when(fields.canView("workpaySheet", "items")).thenReturn(false);
        assertNull(payroll.detail(11L).items);
    }

    /** 入口边界。执行流程：非管理端逐笔取票 -> 不带父计划；开放入口无路由授权 -> 原样拒绝。 */
    @Test
    void detailDoesNotExposeAnAdminKeyToAnotherEntry() {
        // 使用同一张已扫码工票；非管理端必须走原有逐笔校验。
        var row = piece(11L, WorkpayKind.CUT, 101L, "TC1", "裁床计件");
        row.id = 301L;
        when(sheets.selectOne(any())).thenReturn(posted(11L));
        when(lines.selectList(any())).thenReturn(List.of(row));
        when(cards.selectOne(any())).thenReturn(card(101L, 41L, "TC1"));
        when(plans.selectOne(any())).thenReturn(plan(41L, 51L));
        when(mps.visibleOrderIds(false)).thenReturn(List.of(70L));
        RequestUtil.setInterfaceEntry(null);
        assertNull(payroll.detail(11L).items.getFirst().cuttingPlanId());
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertThrows(BusinessException.class, () -> payroll.detail(11L));
        verify(cards, never()).selectList(any());
    }
}
