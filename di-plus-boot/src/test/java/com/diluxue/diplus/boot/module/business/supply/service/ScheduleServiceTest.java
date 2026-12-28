package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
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
import com.diluxue.diplus.boot.module.business.schedule.domain.entity.ScheduleCapacityEntity;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 生产排产试排、锁排和容量配置回归。 */
class ScheduleServiceTest {
    /** 固定试排首日。 */
    private static final LocalDate START = LocalDate.of(2027, 1, 1);

    /** 停用工厂 -> 拒绝直接作废、旧版本和越权解锁 -> 允许原草稿解锁后作废，仍不能新锁排。 */
    @Test
    void disabledFactoryAllowsUnlockThenVoidButNotLock() {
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
        when(styles.selectList(any())).thenReturn(List.of(new ProductItemEntity()));
        // 本用例单独切换产线名称权，其他字段、操作和仓库范围保持可用。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        var service = new SupplyService(dao, null, fields, null, mock(DataScopeOperations.class), resolver,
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
