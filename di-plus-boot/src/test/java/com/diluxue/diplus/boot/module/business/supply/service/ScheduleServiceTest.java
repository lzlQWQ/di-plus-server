package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.schedule.domain.bo.ScheduleLineBO;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleTeamDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityPlanVO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import com.diluxue.diplus.boot.module.business.schedule.domain.entity.ScheduleCapacityEntity;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 生产排产试排、锁排和容量配置回归。 */
class ScheduleServiceTest {
    /** 验证有权来源走原产线锁及新增、更新入口，已排产时不能更新，独立修改解除来源。 */
    @Test
    @SuppressWarnings("unchecked")
    void refreshTeamThroughOriginalWorkloadWriter() {
        // 用真实排程业务逻辑，替代数据库、日历和落库代理。
        var fields = mock(FieldAccess.class);
        var supply = mock(SupplyService.class);
        var records = mock(SupplyDao.class);
        var personnel = mock(PersonnelService.class);
        var calendar = mock(WorkdayService.class);
        var proxy = mock(ScheduleService.class);
        ObjectProvider<ScheduleService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(proxy);
        var service = spy(new ScheduleService(supply, records, fields, calendar, null, null, provider, personnel));
        LambdaQueryChainWrapper<ScheduleCapacityEntity> query = mock(LambdaQueryChainWrapper.class);
        doReturn(query).when(query).eq(any(), any());
        doReturn(query).when(query).between(any(), any(), any());
        doReturn(query).when(service).lambdaQuery();
        var day = new CapacityPlanVO(2L, 1, 4, START, 8, new BigDecimal("8"), false,
                2, new BigDecimal("0.75"), new BigDecimal("87.50"), null);
        var source = new CapacityPlanDTO.Source(2L, 1);
        var apply = new CapacityPlanDTO.Apply(3L, 4, List.of(source));
        when(personnel.lockScheduleDays(apply)).thenReturn(List.of(day));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 隐藏产线工时列时，不得读取日人力。
            var add = new ScheduleTeamDTO.Refresh(3L, 4, 5L, 6L, BigDecimal.valueOf(12),
                    List.of(new ScheduleTeamDTO.Target(source, null, null)));
            assertThrows(BusinessException.class, () -> service.refreshTeam(add));
            verifyNoInteractions(personnel);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            assertEquals(1, service.refreshTeam(add));
            verify(supply).checkScheduleLine(5L, 6L, true);
            verify(fields).requireEdit("supplyScheduleCreate", "minutesPerPiece");
            var captured = ArgumentCaptor.forClass(ScheduleCapacityEntity.class);
            verify(proxy).createDay(captured.capture());
            var prior = captured.getValue();
            assertEquals(new BigDecimal("437"), prior.getCapacity());
            assertEquals(2L, prior.getSourceCapacityId());
            assertEquals(0, new BigDecimal("80").compareTo(prior.getRegularPersonHours()));
            assertEquals(0, new BigDecimal("7.50").compareTo(prior.getExtraPersonHours()));
            assertEquals(0, prior.getVersion());
            assertEquals(START, prior.getBizDate());
            // 重复申请同一日须提供已保存的日容量版本。
            prior.setId(11L);
            when(query.list()).thenReturn(List.of(prior));
            assertThrows(BusinessException.class, () -> service.refreshTeam(add));
            var update = new ScheduleTeamDTO.Refresh(3L, 4, 5L, 6L, BigDecimal.valueOf(11),
                    List.of(new ScheduleTeamDTO.Target(source, 11L, 0)));
            var usage = new SupplyRecord();
            usage.bizDate = START;
            usage.capacity = prior.getCapacity();
            usage.quantity = BigDecimal.ONE;
            when(records.scheduleUsage(6L, START, START)).thenReturn(List.of(usage));
            assertThrows(BusinessException.class, () -> service.refreshTeam(update));
            verify(proxy, never()).updateDay(any());
            when(records.scheduleUsage(6L, START, START)).thenReturn(List.of());
            assertEquals(1, service.refreshTeam(update));
            // 原始人数和总工时相同，只有快照分项改变时仍须写入，重复刷新和历史缺快照均不补写。
            var same = new ScheduleTeamDTO.Refresh(3L, 4, 5L, 6L, BigDecimal.valueOf(12),
                    List.of(new ScheduleTeamDTO.Target(source, 11L, 0)));
            assertEquals(0, service.refreshTeam(same));
            var shifted = new CapacityPlanVO(2L, 1, 4, START, 8, new BigDecimal("7.50"), false,
                    2, new BigDecimal("1.25"), new BigDecimal("87.50"), null);
            when(personnel.lockScheduleDays(apply)).thenReturn(List.of(shifted));
            assertEquals(1, service.refreshTeam(same));
            prior.setRegularPersonHours(null);
            prior.setExtraPersonHours(null);
            assertEquals(0, service.refreshTeam(same));
            prior.setRegularPersonHours(new BigDecimal("80.00"));
            prior.setExtraPersonHours(new BigDecimal("7.50"));
            // 通过旧有按工时入口独立调整后，仍走原字段校验并解除继承关系。
            var manual = new ScheduleDTO.Labor(11L, 0, START, 8, BigDecimal.valueOf(7), BigDecimal.TEN);
            assertEquals(1, service.updateWorkloads(new ScheduleDTO.Workloads(5L, 6L, List.of(manual))));
            var updates = ArgumentCaptor.forClass(ScheduleCapacityEntity.class);
            verify(proxy, times(3)).updateDay(updates.capture());
            assertEquals(2L, updates.getAllValues().getFirst().getSourceCapacityId());
            var split = updates.getAllValues().get(1);
            assertEquals(0, new BigDecimal("75").compareTo(split.getRegularPersonHours()));
            assertEquals(0, new BigDecimal("12.50").compareTo(split.getExtraPersonHours()));
            assertEquals(0, prior.getCapacity().compareTo(split.getCapacity()));
            assertNull(updates.getAllValues().getLast().getSourceCapacityId());
            assertNull(updates.getAllValues().getLast().getRegularPersonHours());
            assertNull(updates.getAllValues().getLast().getExtraPersonHours());
            verify(fields, atLeastOnce()).requireEdit("supplySchedule", "capacity");
        } finally {
            RequestUtil.remove();
        }
    }

    /** 复用真实日历读口径，来源范围、字段与接口身份逐项收紧。 */
    @Test
    @SuppressWarnings("unchecked")
    void laborHoursRespectSnapshotAndCurrentSourceVisibility() {
        var fields = mock(FieldAccess.class);
        var people = mock(PersonnelService.class);
        var supply = mock(SupplyService.class);
        var records = mock(SupplyDao.class);
        var service = spy(new ScheduleService(supply, records, fields, mock(WorkdayService.class),
                null, null, null, people));
        LambdaQueryChainWrapper<ScheduleCapacityEntity> query = mock(LambdaQueryChainWrapper.class);
        doReturn(query).when(query).eq(any(), any());
        doReturn(query).when(query).between(any(), any(), any());
        doReturn(query).when(service).lambdaQuery();
        var setting = new ScheduleCapacityEntity();
        setting.setBizDate(START);
        setting.setWorkers(10);
        setting.setShiftHours(new BigDecimal("8.75"));
        setting.setMinutesPerPiece(BigDecimal.valueOf(12));
        setting.setCapacity(BigDecimal.valueOf(437));
        setting.setSourceCapacityId(88L);
        when(query.list()).thenReturn(List.of(setting));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        var period = new ScheduleDTO.Calendar(5L, 6L, START, START);
        try {
            // 旧档只看合计，即使保存过来源键也不回读今日人力。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var old = service.capacities(period).getFirst().laborHours();
            assertEquals(new BigDecimal("87.50"), old.total());
            assertNull(old.regular());
            assertNull(old.extra());
            verifyNoInteractions(people);
            // 旧班组仍有记录但不在当前来源范围时，同样只给原产线合计。
            setting.setRegularPersonHours(new BigDecimal("80.00"));
            setting.setExtraPersonHours(new BigDecimal("7.50"));
            var denied = service.capacities(period).getFirst().laborHours();
            assertNull(denied.regular());
            assertNull(denied.extra());
            when(people.visibleScheduleCapacityIds(List.of(88L))).thenReturn(List.of(88L));
            var actual = service.capacities(period).getFirst().laborHours();
            assertEquals(new BigDecimal("80.00"), actual.regular());
            assertEquals(new BigDecimal("7.50"), actual.extra());
            // 任一工时字段被收回时不能借合计恢复人数或单项。
            when(fields.canView("supplySchedule", "workers")).thenReturn(false);
            assertNull(service.capacities(period).getFirst().laborHours());
            when(fields.canView("supplySchedule", "workers")).thenReturn(true);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            assertNull(service.capacities(period).getFirst().laborHours());
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            RequestUtil.setOpenAccount(12L);
            assertNull(service.capacities(period).getFirst().laborHours());
            verify(people, times(2)).visibleScheduleCapacityIds(anyList());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 日、周、月均只累计工作日。保留零加班，缺分项只给总数，缺总工时则不作部分累计。 */
    @Test
    void macroHoursRequireCompleteWorkingDays() {
        var normal = new ScheduleCapacityVO.Hours(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ZERO);
        var extra = new ScheduleCapacityVO.Hours(new BigDecimal("8.50"), new BigDecimal("7.25"), new BigDecimal("1.25"));
        var old = new ScheduleCapacityVO.Hours(new BigDecimal("8.50"), null, null);
        var first = laborDay(0, true, normal);
        var other = laborDay(1, true, extra);
        var closed = laborDay(2, false, null);
        var days = List.of(first, other, closed);
        var daily = ScheduleService.summarize(days, List.of(), "DAY");
        assertEquals(BigDecimal.ZERO, daily.getFirst().laborHours().extra());
        assertNull(daily.getLast().laborHours());
        for (var period : List.of("WEEK", "MONTH")) {
            var complete = ScheduleService.summarize(days, List.of(), period).getFirst().laborHours();
            assertEquals(new BigDecimal("18.50"), complete.total());
            assertEquals(new BigDecimal("17.25"), complete.regular());
            assertEquals(new BigDecimal("1.25"), complete.extra());
            var mixed = ScheduleService.summarize(List.of(first, laborDay(1, true, old)), List.of(), period);
            assertEquals(new BigDecimal("18.50"), mixed.getFirst().laborHours().total());
            assertNull(mixed.getFirst().laborHours().regular());
            assertNull(mixed.getFirst().laborHours().extra());
            var missing = ScheduleService.summarize(List.of(first, laborDay(1, true, null)), List.of(), period);
            assertNull(missing.getFirst().laborHours());
        }
    }

    /** 取同周同月的连续日期，便于单独验证工时口径。 */
    private static ScheduleCapacityVO laborDay(int offset, boolean working, ScheduleCapacityVO.Hours hours) {
        return new ScheduleCapacityVO(null, null, LocalDate.of(2026, 12, 7).plusDays(offset), BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.TEN, working, null, null, null, hours);
    }

    /** 一条日人力只能用于空白或同一来源的产线，手工容量不允许覆盖。 */
    @Test
    void teamRefreshProtectsManualAndDifferentSources() {
        // 无来源代表手工记录，不能仅通过产线权限修改其绑定。
        var prior = new ScheduleCapacityEntity();
        ScheduleService.verifyTeamSource(null, 2L);
        assertThrows(BusinessException.class, () -> ScheduleService.verifyTeamSource(prior, 2L));
        prior.setSourceCapacityId(1L);
        assertThrows(BusinessException.class, () -> ScheduleService.verifyTeamSource(prior, 2L));
        ScheduleService.verifyTeamSource(prior, 1L);
        ScheduleService.verifyTeamSource(prior, null);
    }

    /** 复核人数上限与来源工时，先汇总正班加班，再一次向下取整。 */
    @Test
    void teamWorkloadUsesSavedHoursAndTargetVersion() {
        // 十人工作八小时另加四十五分钟，每件十二分钟。
        var day = new CapacityPlanVO(2L, 1, 4, START, 8, new BigDecimal("8"), false,
                2, new BigDecimal("0.75"), new BigDecimal("87.50"), null);
        var target = new ScheduleTeamDTO.Target(new CapacityPlanDTO.Source(2L, 1), 8L, 0);
        var labor = ScheduleService.laborFromTeam(day, target, BigDecimal.valueOf(12));
        assertEquals(8L, labor.id());
        assertEquals(0, labor.version());
        assertEquals(10, labor.workers());
        assertEquals(new BigDecimal("8.75"), labor.shiftHours());
        assertEquals(new BigDecimal("437"), ScheduleService.dailyLimit(labor));
        var excessive = new CapacityPlanVO(2L, 1, 4, START, 99999, BigDecimal.ONE, false,
                1, BigDecimal.ZERO, new BigDecimal("100000"), null);
        var mismatch = new CapacityPlanVO(2L, 1, 4, START, 1, BigDecimal.ONE, false,
                0, BigDecimal.ZERO, BigDecimal.TEN, null);
        assertThrows(BusinessException.class, () -> ScheduleService.laborFromTeam(excessive, target, BigDecimal.ONE));
        assertThrows(BusinessException.class, () -> ScheduleService.laborFromTeam(mismatch, target, BigDecimal.ONE));
    }

    /** 固定试排首日。 */
    private static final LocalDate START = LocalDate.of(2027, 1, 1);

    /** 跨年周不拆分 -> 周一另起一组 -> 只统计可见原单，日历调整不消除历史占用。 */
    @Test
    void macroPlansUseNaturalPeriodsAndSeparateLineUsageFromVisibleOrders() {
        // 2026-12-31 至 2027-01-04 跨月、跨年且末日为下周一。
        var days = List.of(
                new ScheduleCapacityVO(null, null, START.minusDays(1), BigDecimal.TEN, BigDecimal.valueOf(4), BigDecimal.valueOf(6), true),
                new ScheduleCapacityVO(null, null, START, BigDecimal.valueOf(5), BigDecimal.valueOf(2), BigDecimal.valueOf(3), true),
                new ScheduleCapacityVO(null, null, START.plusDays(1), BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ZERO, false),
                new ScheduleCapacityVO(null, null, START.plusDays(2), null, BigDecimal.ZERO, BigDecimal.ZERO, false),
                new ScheduleCapacityVO(null, null, START.plusDays(3), null, BigDecimal.ZERO, null, true));
        // 同一订单部分下达，仍有另一张草稿。不可见排产只在全线上体现。
        var plans = List.of(new ScheduleCapacityVO.Plan(1L, "A", START, "DRAFT", "订单一", new BigDecimal("0.11")),
                new ScheduleCapacityVO.Plan(2L, "B", START, "APPROVED", "订单一", new BigDecimal("1.23")));
        var weeks = ScheduleService.summarize(days, plans, "WEEK");
        assertEquals(2, weeks.size());
        var first = weeks.getFirst();
        assertEquals(START.minusDays(1), first.startDate());
        assertEquals(START.plusDays(2), first.endDate());
        assertEquals(2, first.workingDays());
        assertEquals(0, first.missingDays());
        assertEquals(BigDecimal.valueOf(15), first.capacity());
        assertEquals(BigDecimal.valueOf(7), first.occupied());
        assertEquals(BigDecimal.valueOf(9), first.available());
        assertEquals(new BigDecimal("46.67"), first.loadRate());
        assertEquals(plans, first.plans());
        assertEquals(new BigDecimal("0.11"), first.draftQty());
        assertEquals(new BigDecimal("1.23"), first.approvedQty());
        assertEquals(1, weeks.getLast().missingDays());
        assertNull(weeks.getLast().capacity());
        assertNull(weeks.getLast().available());
        assertNull(weeks.getLast().loadRate());
        assertTrue(weeks.getLast().plans().isEmpty());
        // 月内任一工作日产能未知则不返回误导性的合计与百分数。
        var months = ScheduleService.summarize(days, plans, "MONTH");
        assertEquals(START, months.getLast().startDate());
        assertNull(months.getLast().capacity());
        assertEquals(BigDecimal.valueOf(3), months.getLast().occupied());
        // 非工作日容量为零，负载率不以零为分母。
        var daily = ScheduleService.summarize(days, plans, "DAY");
        assertEquals(5, daily.size());
        assertEquals(BigDecimal.ZERO, daily.get(2).capacity());
        assertNull(daily.get(2).loadRate());
    }

    /** 缺字段授权或超出一年时 -> 拒绝查询，禁止调用底层业务表。 */
    @Test
    void macroPlansRejectDeniedFieldsAndInvalidDatesBeforeRead() {
        var fields = mock(FieldAccess.class);
        var supply = mock(SupplyService.class);
        var service = new ScheduleService(supply, null, fields, null, null, null, null, null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("supplySchedule", "status")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.macroPlans(new ScheduleDTO.Calendar(1L, 2L, START, START), "DAY"));
            when(fields.canView("supplySchedule", "status")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.macroPlans(new ScheduleDTO.Calendar(1L, 2L, START, START.plusDays(366)), "MONTH"));
            assertThrows(BusinessException.class, () -> service.macroPlans(new ScheduleDTO.Calendar(1L, 2L, START, START.minusDays(1)), "WEEK"));
            verifyNoInteractions(supply);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 整件产能只取可完成的数量，零人停工，分数临界点不能四舍五入。 */
    @Test
    void laborUsesExactWholePieces() {
        assertEquals(BigDecimal.valueOf(320), ScheduleService.dailyLimit(new ScheduleDTO.Labor(
                null, null, START, 8, BigDecimal.valueOf(8), BigDecimal.valueOf(12))));
        assertEquals(BigDecimal.ZERO, ScheduleService.dailyLimit(new ScheduleDTO.Labor(
                null, null, START, 0, BigDecimal.valueOf(24), BigDecimal.ONE)));
        assertEquals(BigDecimal.valueOf(2), ScheduleService.dailyLimit(new ScheduleDTO.Labor(
                null, null, START, 1, BigDecimal.ONE, new BigDecimal("20.0001"))));
    }

    /** 同日大余量优先，休息日跳过，不可换线伪造确认或只返回部分结果。 */
    @Test
    void optimizeByDateThenRemaining() {
        var lines = new LinkedHashMap<ScheduleDTO.Line, List<ScheduleCapacityVO>>();
        lines.put(new ScheduleDTO.Line(1L, 2L, BigDecimal.TEN),
                List.of(day(0, true, 4, "1"), day(1, false, 90, "0"), day(2, true, null, "0")));
        lines.put(new ScheduleDTO.Line(3L, 4L, BigDecimal.TEN),
                List.of(day(0, true, 9, "2"), day(1, true, 0, "0"), day(2, true, 10, "0")));
        var rows = ScheduleService.optimize(lines, BigDecimal.valueOf(11));
        assertEquals(List.of(4L, 2L, 2L), rows.stream().map(ScheduleDTO.Placement::lineId).toList());
        assertEquals(List.of(BigDecimal.valueOf(7), BigDecimal.valueOf(3), BigDecimal.ONE),
                rows.stream().map(ScheduleDTO.Placement::quantity).toList());
        assertEquals(START.plusDays(2), rows.getLast().bizDate());
        assertDoesNotThrow(() -> ScheduleService.verifyCross(rows, rows));
        assertThrows(BusinessException.class, () -> ScheduleService.verifyCross(null, rows));
        assertThrows(BusinessException.class, () -> ScheduleService.verifyCross(List.of(
                rows.getFirst(), rows.get(1), new ScheduleDTO.Placement(3L, 4L, START.plusDays(2), BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ONE)), rows));
        // 试排和保存之间出现新增占用时，即使分配结果相同也要重新确认。
        assertThrows(BusinessException.class, () -> ScheduleService.verifyCross(List.of(
                rows.getFirst(), rows.get(1), new ScheduleDTO.Placement(1L, 2L, START.plusDays(2), BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE)), rows));
        assertThrows(BusinessException.class, () -> ScheduleService.optimize(lines, BigDecimal.valueOf(31)));
    }

    /** 组内重复或字段缺权直接拒绝，下游占用异常必须传播给外层事务。 */
    @Test
    void groupChecksPermissionsAndPropagatesFailure() {
        var fields = mock(FieldAccess.class);
        var supply = mock(SupplyService.class);
        var service = new ScheduleService(supply, null, fields, null, null, null, null, null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var one = new ScheduleDTO.Lock(1L, 3);
            var two = new ScheduleDTO.Lock(2L, 7);
            var group = new ScheduleDTO.Group(List.of(two, one));
            assertThrows(BusinessException.class, () -> service.processGroup(group, true));
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.processGroup(new ScheduleDTO.Group(List.of(one, one)), true));
            verifyNoInteractions(supply);
            when(supply.execute(SupplyKind.Schedule, "reverse", new SupplyService.Command(2L, 7, null, null)))
                    .thenThrow(new IllegalStateException("下游已占用"));
            assertThrows(IllegalStateException.class, () -> service.processGroup(group, false));
            verify(supply).execute(SupplyKind.Schedule, "reverse", new SupplyService.Command(1L, 3, null, null));
            assertEquals(2, service.processGroup(group, true));
            verify(supply).execute(SupplyKind.Schedule, "approve", new SupplyService.Command(2L, 7, null, null));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 停用工厂 -> 拒绝直接作废、旧版本和越权解锁 -> 允许原草稿解锁后作废，仍不能新锁排。 */
    @Test
    void disabledFactoryAllowsUnlockThenVoidButNotLock() {
        // 单独运行也必须具备真实的列映射，来源范围查询不能依赖其他测试预热缓存。
        var config = new MybatisConfiguration();
        for (var type : List.of(SupplyRecord.class, TradeOrderEntity.class, OrderLineEntity.class, ProductItemEntity.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(config, type.getName()), type);
        }
        // 模拟已锁定的历史排产，工厂已不在可选范围，生产线仍归原工厂。
        var row = new SupplyRecord();
        row.id = 1L;
        row.kind = SupplyKind.Schedule.name();
        row.version = 3;
        row.status = "DRAFT";
        row.scheduleLocked = true;
        row.factoryId = 2L;
        row.lineId = 3L;
        row.orderId = 4L;
        row.productionId = 5L;
        // 工厂候选默认返回空集合，仅允许查验历史归属。
        var dao = mock(SupplyDao.class);
        when(dao.lock(row.id)).thenReturn(row.id);
        when(dao.lockLine(row.lineId, row.factoryId)).thenReturn(row.lineId);
        when(dao.lockOrder(row.orderId)).thenReturn(row.orderId);
        doReturn(new Page<SupplyRecord>(1, 1).setRecords(List.of(row))).when(dao).selectPage(any(), any());
        // 模拟每次成功写入后的乐观锁版本和事件。
        when(dao.update(same(row), any())).thenAnswer(call -> { row.version++; return 1; });
        when(dao.event(anyLong(), same(row), anyString(), any(), any(), any())).thenReturn(1);
        // 原单、生产明细及款号均在操作人范围内。
        var header = new TradeOrderEntity();
        header.setId(row.orderId);
        var orders = mock(TradeOrderDao.class);
        doReturn(new Page<TradeOrderEntity>(1, 1).setRecords(List.of(header))).when(orders).selectPage(any(), any());
        var line = new OrderLineEntity();
        line.setId(row.productionId);
        line.setOrderId(row.orderId);
        line.setItemId(6L);
        var lines = mock(OrderLineDao.class);
        when(lines.selectById(row.productionId)).thenReturn(line);
        when(lines.selectList(any())).thenReturn(List.of(line));
        var styles = mock(ProductItemDao.class);
        var item = new ProductItemEntity();
        item.setId(line.getItemId());
        item.setDesignFlag(false);
        when(styles.selectList(any())).thenReturn(List.of(item));
        // 本用例单独切换产线名称权，其他字段、操作和仓库范围保持可用。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.FORMAL));
        var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                orders, lines, null, styles, null, null, null, null, null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 未解锁不能作废，过期版本或来源字段缺权不能解锁。
            var unlock = new SupplyService.Command(row.id, 3, null, null);
            assertThrows(BusinessException.class, () -> service.execute(SupplyKind.Schedule, "void", unlock));
            assertThrows(BusinessException.class, () -> service.execute(SupplyKind.Schedule, "unlock",
                    new SupplyService.Command(row.id, 2, null, null)));
            when(fields.canView("partnerFactoryLine", "groupName")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.execute(SupplyKind.Schedule, "unlock", unlock));
            verify(dao, never()).update(same(row), any());
            // 失败事务不影响数据库，下一次读回的是原始锁定草稿。
            row.scheduleLocked = true;
            when(fields.canView("partnerFactoryLine", "groupName")).thenReturn(true);
            assertEquals("1", service.execute(SupplyKind.Schedule, "unlock", unlock));
            assertFalse(row.scheduleLocked);
            verify(dao).lockLine(row.lineId, row.factoryId);
            // 停用后不可再锁定，解锁只为原单释放占用。
            var current = new SupplyService.Command(row.id, 4, null, null);
            assertThrows(BusinessException.class, () -> service.execute(SupplyKind.Schedule, "lock", current));
            row.scheduleLocked = false;
            assertEquals("1", service.execute(SupplyKind.Schedule, "void", current));
            assertEquals("VOID", row.status);
        } finally {
            // 不向后续用例传递请求身份。
            RequestUtil.remove();
        }
    }

    /** 创建测试产能日，已占用量包含已有锁排单和普通草稿。 */
    private static ScheduleCapacityVO day(int offset, boolean open, Integer limit, String used) {
        // 只设置算法实际使用的字段。
        return new ScheduleCapacityVO(null, null, START.plusDays(offset),
                limit == null ? null : BigDecimal.valueOf(limit), new BigDecimal(used), null, open);
    }

    /** 排除休息、停工及满量日 -> 精确补齐剩余量。 */
    @Test
    void splitsOnlyOnDaysWithRemainingCapacity() {
        var result = ScheduleService.allocate(List.of(day(0, false, 99, "0"), day(1, true, 0, "0"),
                day(2, true, 5, "5"), day(3, true, 10, "7.0000000001"), day(4, true, null, "0")),
                BigDecimal.TEN, BigDecimal.TEN, false);
        assertEquals(2, result.size());
        assertEquals(START.plusDays(3), result.getFirst().bizDate());
        assertEquals(new BigDecimal("2.9999999999"), result.getFirst().quantity());
        assertEquals(new BigDecimal("7.0000000001"), result.getLast().quantity());
    }

    /** 顺延必须保留原单，不能将整张草稿自动拆成零散订单。 */
    @Test
    void shiftsWholeDocument() {
        var result = ScheduleService.allocate(List.of(day(0, true, 10, "5"), day(1, true, 12, "2")),
                BigDecimal.TEN, BigDecimal.TEN, true);
        assertEquals(List.of(new ScheduleDTO.Allocation(START.plusDays(1), BigDecimal.valueOf(12), BigDecimal.TEN)), result);
    }

    /** 休息日已有排产即使日期不变，调数量或换线也须重验，备注和小数末尾零不受影响。 */
    @Test
    void changedOccupationRequiresWorkday() {
        var previous = new SupplyRecord();
        previous.quantity = BigDecimal.ONE;
        previous.capacity = BigDecimal.TEN;
        previous.lineId = 2L;
        previous.bizDate = START;
        var next = new SupplyRecord();
        next.quantity = new BigDecimal("1.0000000000");
        next.capacity = BigDecimal.TEN;
        next.lineId = 2L;
        next.bizDate = START;
        next.remark = "修正备注";
        assertFalse(SupplyService.changedSchedule(previous, next));
        next.quantity = BigDecimal.TEN;
        assertTrue(SupplyService.changedSchedule(previous, next));
        next.quantity = BigDecimal.ONE;
        next.lineId = 3L;
        assertTrue(SupplyService.changedSchedule(previous, next));
    }

    /** 配置为停产时不能使用兜底容量，无法安排必须整体失败。 */
    @Test
    void noPartialResultOnExhaustion() {
        assertThrows(BusinessException.class, () -> ScheduleService.allocate(
                List.of(day(0, true, 5, "0"), day(1, true, 0, "0")), BigDecimal.TEN, BigDecimal.TEN, false));
        assertThrows(BusinessException.class, () -> ScheduleService.allocate(
                List.of(day(0, true, 5, "0"), day(1, true, 5, "0")), BigDecimal.TEN, BigDecimal.TEN, true));
    }

    /** 100 张上限应放行，101 张必须拒绝。 */
    @Test
    void splitLimit() {
        var days = IntStream.range(0, 101).mapToObj(i -> day(i, true, 1, "0")).toList();
        assertEquals(100, ScheduleService.allocate(days, BigDecimal.valueOf(100), BigDecimal.TEN, false).size());
        assertThrows(BusinessException.class, () -> ScheduleService.allocate(days, BigDecimal.valueOf(101), BigDecimal.TEN, false));
    }

    /** 预览再次提交允许不同精度的相同值，禁止篡改日期、数量或容量。 */
    @Test
    void previewCannotReplaceRecalculation() {
        var expected = List.of(new ScheduleDTO.Allocation(START, BigDecimal.TEN, BigDecimal.ONE));
        assertDoesNotThrow(() -> ScheduleService.verifyPreview(expected,
                List.of(new ScheduleDTO.Allocation(START, new BigDecimal("10.00"), new BigDecimal("1.00")))));
        for (var invalid : List.of(new ScheduleDTO.Allocation(START.plusDays(1), BigDecimal.TEN, BigDecimal.ONE),
                new ScheduleDTO.Allocation(START, BigDecimal.ONE, BigDecimal.ONE),
                new ScheduleDTO.Allocation(START, BigDecimal.TEN, BigDecimal.TEN))) {
            assertThrows(BusinessException.class, () -> ScheduleService.verifyPreview(expected, List.of(invalid)));
        }
        assertThrows(BusinessException.class, () -> ScheduleService.verifyPreview(null, expected));
        assertThrows(BusinessException.class, () -> ScheduleService.verifyPreview(List.of(), expected));
    }

    /** 已有产能必须按日期对应原配置主键和版本，旧记录不能用新增权限覆盖。 */
    @Test
    void capacityRequiresExactIdentityAndVersion() {
        var old = new ScheduleCapacityEntity();
        old.setId(2L);
        old.setVersion(3);
        var request = new ScheduleDTO.Day(2L, 3, START, BigDecimal.TEN);
        assertDoesNotThrow(() -> ScheduleService.verifyCapacity(request, old, null));
        assertThrows(BusinessException.class, () -> ScheduleService.verifyCapacity(request, null, null));
        assertThrows(BusinessException.class, () -> ScheduleService.verifyCapacity(
                new ScheduleDTO.Day(null, null, START, BigDecimal.TEN), old, null));
        old.setVersion(4);
        assertThrows(BusinessException.class, () -> ScheduleService.verifyCapacity(request, old, null));
    }

    /** 有原单占用时不能变更当日额度。 */
    @Test
    void capacityCannotRewriteOriginalPlans() {
        var used = new SupplyRecord();
        used.capacity = BigDecimal.TEN;
        used.quantity = BigDecimal.ONE;
        assertDoesNotThrow(() -> ScheduleService.verifyCapacity(new ScheduleDTO.Day(null, null, START, BigDecimal.TEN), null, used));
        assertThrows(BusinessException.class, () -> ScheduleService.verifyCapacity(
                new ScheduleDTO.Day(null, null, START, BigDecimal.ZERO), null, used));
    }

    /** 批量投影不允许越过字段权限或将换线前的主键与换线后的名称拼接。 */
    @Test
    void batchProjectionRequiresMatchingLineAndSourceReadPermission() {
        var fields = mock(FieldAccess.class);
        var dao = mock(SupplyDao.class);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var service = new SupplyService(dao,null,fields,null,null,null,null,null,null,null,null,null,null,null,null);
            var row = new SupplyRecord();
            row.id = 1L;
            row.factoryId = 2L;
            row.lineId = 3L;
            var pair = new ScheduleLineBO();
            pair.setId(row.id);
            pair.setFactoryId(row.factoryId);
            pair.setLineId(4L);
            pair.setFactoryName("示例工厂");
            pair.setLineName("示例生产线");
            when(dao.scheduleLabels(List.of(1L))).thenReturn(List.of(pair));
            when(fields.canView("supplySchedule", "factoryId")).thenReturn(true);
            when(fields.canView("supplySchedule", "lineId")).thenReturn(true);
            when(fields.canView("partnerFactory", "code")).thenReturn(true);
            when(fields.canView("partnerFactoryLine", "groupName")).thenReturn(true);
            var output = new HashMap<String, Object>();
            Runnable project = () -> ReflectionTestUtils.invokeMethod(service, "bindScheduleLabels",
                    List.of(row), List.of(output));
            project.run();
            assertTrue(output.isEmpty());
            verifyNoInteractions(dao);
            when(fields.canView("partnerFactory", "name")).thenReturn(true);
            project.run();
            assertEquals(Map.of("factoryId", "2", "factoryIdLabel", "示例工厂"), output);
            pair.setLineId(row.lineId);
            project.run();
            assertEquals("3", output.get("lineId"));
            assertEquals("示例生产线", output.get("lineIdLabel"));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 生产单明细、制单、产线只允许名称出现在导出行，不能回退到原始内部主键。 */
    @Test
    void exportNeverFallsBackToIds() {
        var row = ScheduleService.exportRow(Map.of("id", "88", "factoryId", "1", "lineId", "2",
                "productionId", "5", "mpsLineId", "9", "status", "DRAFT", "scheduleLocked", true));
        assertNull(row.getFactoryId());
        assertNull(row.getLineId());
        assertNull(row.getProductionId());
        assertNull(row.getMpsLineId());
        assertEquals("已锁排", row.getScheduleLocked());
        assertEquals("草稿", row.getStatus());
    }
}
