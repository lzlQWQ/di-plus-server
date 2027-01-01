package com.diluxue.diplus.boot.module.business.dispatch.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.dispatch.dao.DispatchDao;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchAddDTO;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchUpdateDTO;
import com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchAction;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchActionDTO;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchAction.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 现场派工校验与状态转换，不连接外部服务。
 * @author DiPlus
 * @since 2026/12/29
 */
class DispatchServiceTest {
    /** 工票选单同时受应用、制单、配码和字段权限约束，不改变原派工保存入口。 */
    @Test
    void ticketProcessesRequireAuthorizedSourceAndMatchTheScannedLine() {
        // 初始化测试用实体列映射，核实本次查询确实附加启用、审核和原单限定。
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "dispatch-ticket-process");
        TableInfoHelper.initTableInfo(metadata, MpsStep.class);
        TableInfoHelper.initTableInfo(metadata, MpsLine.class);
        TableInfoHelper.initTableInfo(metadata, ProcessOperationEntity.class);
        // 模拟完成应用身份验证且代办人员有派工查询权，外部路径仍须逐项授权。
        var operator = mock(RequestUser.class);
        when(operator.getAdministratorFlag()).thenReturn(true);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 已扫码票由服务端定位到制单和配码。
        var cutting = mock(CuttingService.class);
        when(cutting.ticket(7L, false)).thenReturn(new CuttingService.Ticket(7L, "TC-7", BigDecimal.TEN, 11L, 12L, 1));
        var mps = mock(MpsService.class);
        var order = new MpsOrder();
        order.id = 11L;
        when(mps.get(11L, false)).thenReturn(order);
        // 分别拦截行归属、制单工序和档案有效性查询。
        var lines = mock(MpsLineDao.class);
        var steps = mock(MpsStepDao.class);
        var operations = mock(ProcessOperationDao.class);
        var service = new DispatchService(fields, null, null, null, null, cutting, operations, null,
                null, null, null, null, null, mps, lines, steps, null);
        RequestUtil.setRequestUser(operator);
        RequestUtil.setOpenAccount(1L);
        try {
            // 未授制单查询路径时，在查询原始工票前即被拒绝。
            RequestUtil.setOpenRouteVerifier(key -> {
                if (key.equals("GET /openapi/mps/order/{id}")) throw new BusinessException("未授权制单");
            });
            assertThrows(BusinessException.class, () -> service.ticketProcesses(7L));
            verifyNoInteractions(cutting, mps);
            // 允许制单路径，但缺明细组权限也不得查询工序行。
            RequestUtil.setOpenRouteVerifier(key -> {});
            assertThrows(BusinessException.class, () -> service.ticketProcesses(7L));
            verifyNoInteractions(lines, steps);
            when(mps.authorized("steps")).thenReturn(true);
            when(mps.authorized("operationId")).thenReturn(true);
            // 配码不属于本制单时不能返回任何工序。
            assertThrows(BusinessException.class, () -> service.ticketProcesses(7L));
            verifyNoInteractions(steps);
            when(lines.exists(any())).thenReturn(true);
            // 没有制单工序不能让空集合条件变成全档案查询。
            assertTrue(service.ticketProcesses(7L).isEmpty());
            verifyNoInteractions(operations);
            // 第二项已停用，第一、三项为相同工序在不同制单步骤的快照。
            var first = new MpsStep();
            first.id = 21L;
            first.operationId = 31L;
            first.operationName = "门襟";
            first.operationCode = "P01";
            first.price = BigDecimal.ONE;
            first.workHours = BigDecimal.TEN;
            var inactive = new MpsStep();
            inactive.id = 22L;
            inactive.operationId = 32L;
            var last = new MpsStep();
            last.id = 23L;
            last.operationId = 31L;
            last.operationName = "门襟复缝";
            when(steps.selectList(any())).thenReturn(List.of(first, inactive, last));
            // 模拟档案查询返回唯一合格项，并核实选择条件。
            var active = new ProcessOperationEntity();
            active.setId(31L);
            when(operations.selectList(any())).thenAnswer(call -> {
                String where = call.<Wrapper<?>>getArgument(0).getSqlSegment();
                assertTrue(where.contains("status") && where.contains("check_state") && where.contains(" IN "));
                return List.of(active);
            });
            // 未授权工价、工时和编码，仍可按序选择工序名称和主键。
            var limited = service.ticketProcesses(7L);
            assertEquals(List.of(21L, 23L), limited.stream().map(DispatchVO.TicketProcess::stepId).toList());
            assertEquals(new DispatchVO.TicketProcess(21L, 31L, "门襟", null, null, null), limited.getFirst());
            // 单列授权独立生效，制单工价不能由工序档案默认值替代。
            when(mps.authorized("price")).thenReturn(true);
            assertEquals(new DispatchVO.TicketProcess(21L, 31L, "门襟", null, null, BigDecimal.ONE),
                    service.ticketProcesses(7L).getFirst());
        } finally {
            // 清理本测试线程的代办与授权上下文。
            RequestUtil.remove();
        }
    }

    /** 已签收派工被质检计薪占用 -> 拦截反签收 -> 解除后仍须通过派工工资及入库检查。 */
    @Test
    void qualityWageBlocksReversalUntilReleased() {
        // 用同一原派工验证两条独立计薪链，不依赖实际数据库。
        var row = ready();
        row.setId(71L);
        for (var step : List.of(ONLINE, OFFLINE, HANDOVER, RECEIVE)) run(row, step);
        var signedAt = row.getReceivedAt();
        var workshop = mock(WorkshopService.class);
        var wages = mock(WorkpayService.class);
        var stock = mock(StockService.class);
        var providers = new StaticListableBeanFactory();
        providers.addBean("workshop", workshop);
        providers.addBean("wages", wages);
        providers.addBean("stock", stock);
        var service = new DispatchService(null, null, null, null, null, null, null, null,
                providers.getBeanProvider(WorkshopService.class), providers.getBeanProvider(WorkpayService.class),
                providers.getBeanProvider(StockService.class), null, null, null, null, null, null);
        // 质检工资未作废时不能触发后续冲销。
        doThrow(new BusinessException("质检工资占用")).doNothing().when(workshop).requirePayFree(71L);
        assertThrows(BusinessException.class, () -> service.verifyReversal(row));
        assertEquals("RECEIVED", row.getStatus());
        assertEquals(signedAt, row.getReceivedAt());
        verifyNoInteractions(wages, stock);
        // 质检工资释放后，按原单号核实另两种占用，全部通过后才退回待收。
        service.verifyReversal(row);
        verify(workshop, times(2)).requirePayFree(71L);
        verify(wages).requireFree("DISPATCH", 71L);
        verify(wages).requireTimingDispatchFree(71L);
        verify(stock).requireDispatchFree(71L);
        run(row, REVERSE);
        assertEquals("PENDING", row.getStatus());
        assertNull(row.getReceivedAt());
    }

    /** 实际解析锁定查询 -> 验证本人、部门交集括号、拒绝和空范围分支。 */
    @Test
    void scopedLock() throws Exception {
        var config = new Configuration();
        String xml = "mapper/business/dispatch/DispatchDao.xml";
        try (var stream = getClass().getClassLoader().getResourceAsStream(xml)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, xml, config.getSqlFragments()).parse();
        }
        var select = config.getMappedStatement(DispatchDao.class.getName() + ".lockJob");
        var combined = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(12L));
        String sql = select.getBoundSql(Map.of("id", 1L, "scope", combined)).getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("AND (department_id IN") && sql.contains("OR create_by = ?") && sql.endsWith("FOR UPDATE"));
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of());
        assertTrue(select.getBoundSql(Map.of("id", 1L, "scope", self)).getSql().contains("AND create_by = ?"));
        assertTrue(select.getBoundSql(Map.of("id", 1L)).getSql().contains("AND 1 = 0"));
    }

    /** 验证字段目录 -> 确认初次选工票与后续工票只读分离。 */
    @Test
    void fieldContracts() {
        var fields = new FieldAccess(DispatchVO.class, DispatchVO.Create.class, DispatchAddDTO.class,
                DispatchUpdateDTO.class, DispatchActionDTO.class);
        assertTrue(fields.definition("dispatchJobCreate", "ticketId").editable());
        assertFalse(fields.definition("dispatchJob", "ticketId").editable());
        assertTrue(fields.definition("dispatchJob", "quantity").editable());
        assertFalse(fields.definition("dispatchJob", "status").editable());
        assertFalse(fields.definition("dispatchJob", "number").editable());
        assertFalse(fields.canView("dispatchJob", "employeeId"));
    }

    /** 创建待审核计划 -> 走两级审核。 */
    private DispatchEntity ready() {
        var row = new DispatchEntity();
        row.setStatus("DRAFT");
        row.setPlanQuantity(BigDecimal.TEN);
        row.setEmployeeId(7L);
        row.setNumber("DP001");
        row.setTicketNumber("00023");
        run(row, APPROVE);
        run(row, CONFIRM);
        return row;
    }

    /** 使用同一票号和数量 -> 便于重复扫码、交接与返工的反向核验。 */
    private DispatchActionDTO input() {
        var request = new DispatchActionDTO();
        request.setScanCode("00023");
        request.setQuantity(BigDecimal.TEN);
        request.setReason("交接复核");
        request.setReceiverId(12L);
        request.setReworkQuantity(BigDecimal.ONE);
        return request;
    }

    /** 默认受控输入 -> 对指定状态推进一次。 */
    private void run(DispatchEntity row, DispatchAction action) {
        DispatchService.apply(row, input(), action);
    }

    /** 分批签收 -> 拒绝小数和超余量 -> 冲销签收后保留送出 -> 默认签清余量。 */
    @Test
    void receiptWaitsForEveryPiece() {
        // 下线十件后先签收四件。
        var row = ready();
        for (var action : List.of(ONLINE, OFFLINE, HANDOVER)) run(row, action);
        var batch = input();
        batch.setReceiptQuantity(BigDecimal.valueOf(4));
        DispatchService.apply(row, batch, RECEIVE);
        assertEquals("PENDING", row.getStatus());
        assertNull(row.getReceivedAt());
        // 非法批次不得改变已签收数量。
        for (var amount : List.of("0", "-1", "0.1", "7")) {
            batch.setReceiptQuantity(new BigDecimal(amount));
            assertThrows(BusinessException.class, () -> DispatchService.apply(row, batch, RECEIVE));
            assertEquals(BigDecimal.valueOf(4), row.getReceivedQuantity());
        }
        // 退回签收保留收件人，下一次可重新分批。
        run(row, REVERSE);
        assertNull(row.getReceivedQuantity());
        assertEquals(12L, row.getReceiverId());
        assertEquals("PENDING", row.getStatus());
        DispatchService.apply(row, batch, RECEIVE);
        run(row, RECEIVE);
        assertEquals("RECEIVED", row.getStatus());
        assertEquals(BigDecimal.TEN, row.getReceivedQuantity());
        assertNotNull(row.getReceivedAt());
        // 全部签收后禁止重入，冲销也不减少原下线数。
        assertThrows(BusinessException.class, () -> run(row, RECEIVE));
        run(row, REVERSE);
        assertNull(row.getReceivedQuantity());
        assertEquals(BigDecimal.TEN, row.getQuantity());
    }

    /** 多批修复 -> 下线件数不变 -> 新一轮重新计量，未完工时不允许签收。 */
    @Test
    void partialRepairsKeepQualityAndNeverAddProduction() {
        // 十件中的五件进入本轮返修。
        var row = ready();
        for (var action : List.of(ONLINE, OFFLINE)) run(row, action);
        var batch = input();
        batch.setReworkQuantity(BigDecimal.valueOf(5));
        DispatchService.apply(row, batch, REWORK);
        row.setQualityId(33L);
        batch.setRepairQuantity(BigDecimal.valueOf(2));
        DispatchService.apply(row, batch, REPAIR);
        // 超量、越级交接和从派工反冲质检返工均拒绝。
        assertEquals("REWORK", row.getStatus());
        assertEquals(33L, row.getQualityId());
        batch.setRepairQuantity(BigDecimal.valueOf(4));
        assertThrows(BusinessException.class, () -> DispatchService.apply(row, batch, REPAIR));
        assertThrows(BusinessException.class, () -> run(row, HANDOVER));
        assertThrows(BusinessException.class, () -> run(row, REVERSE));
        assertEquals(BigDecimal.valueOf(2), row.getRepairedQuantity());
        // 末批恰好补满可完成返工，下一轮不能继承上次的累计量。
        batch.setRepairQuantity(BigDecimal.valueOf(3));
        DispatchService.apply(row, batch, REPAIR);
        assertEquals("OFFLINE", row.getStatus());
        assertNull(row.getQualityId());
        assertEquals(BigDecimal.TEN, row.getQuantity());
        assertEquals(BigDecimal.valueOf(5), row.getRepairedQuantity());
        run(row, REWORK);
        assertNull(row.getRepairedQuantity());
        run(row, REPAIR);
        assertEquals(BigDecimal.ONE, row.getRepairedQuantity());
    }

    /** 同票工序分配 -> 同员工和超量均被拒绝 -> 允许正好用满。 */
    @Test
    void sharedTicket() {
        var first = ready();
        var second = ready();
        assertThrows(BusinessException.class, () -> DispatchService.verifyAllocation(first, BigDecimal.valueOf(20), List.of(second)));
        second.setEmployeeId(8L);
        assertThrows(BusinessException.class, () -> DispatchService.verifyAllocation(first, BigDecimal.TEN, List.of(second)));
        DispatchService.verifyAllocation(first, BigDecimal.valueOf(20), List.of(second));
    }

    /** 前导零敏感 -> 重复上下线和交接被拒 -> 逐级冲销恢复。 */
    @Test
    void noDuplicateScansOrReceipts() {
        var row = ready();
        var wrong = input();
        wrong.setScanCode("23");
        assertThrows(BusinessException.class, () -> DispatchService.apply(row, wrong, ONLINE));
        for (var action : List.of(ONLINE, OFFLINE, HANDOVER, RECEIVE)) {
            run(row, action);
            assertThrows(BusinessException.class, () -> run(row, action));
        }
        assertEquals("RECEIVED", row.getStatus());
        run(row, REVERSE);
        assertNull(row.getReceivedAt());
        run(row, REVERSE);
        assertNull(row.getReceiverId());
        run(row, REVERSE);
        assertNull(row.getQuantity());
        run(row, REVERSE);
        assertNull(row.getOnlineAt());
        run(row, UNCONFIRM);
        run(row, REVOKE);
        run(row, CANCEL);
        assertThrows(BusinessException.class, () -> run(row, APPROVE));
    }

    /** 数量调整不可超额 -> 返工完成不重复计算产量 -> 质检返工必须从原单冲销。 */
    @Test
    void reworkPreservesOriginalQuantity() {
        var row = ready();
        run(row, ONLINE);
        run(row, OFFLINE);
        var change = input();
        change.setQuantity(BigDecimal.valueOf(11));
        assertThrows(BusinessException.class, () -> DispatchService.apply(row, change, ADJUST));
        change.setQuantity(BigDecimal.valueOf(8));
        DispatchService.apply(row, change, ADJUST);
        run(row, REWORK);
        assertThrows(BusinessException.class, () -> run(row, HANDOVER));
        run(row, REPAIR);
        assertEquals(BigDecimal.valueOf(8), row.getQuantity());
        run(row, REWORK);
        run(row, REVERSE);
        assertNull(row.getReworkQuantity());
        run(row, REWORK);
        row.setQualityId(99L);
        assertThrows(BusinessException.class, () -> run(row, REVERSE));
    }

    /** 补录时间和件数非法则拒绝 -> 合法补录不允许再次提交。 */
    @Test
    void supplementChecksTimeAndWholePieces() {
        var row = ready();
        var patch = input();
        patch.setOnlineAt(DateUtil.now().minusHours(3));
        patch.setOfflineAt(DateUtil.now().minusHours(4));
        assertThrows(BusinessException.class, () -> DispatchService.apply(row, patch, SUPPLEMENT));
        patch.setOfflineAt(DateUtil.now().minusHours(1));
        patch.setQuantity(new BigDecimal("1.5"));
        assertThrows(BusinessException.class, () -> DispatchService.apply(row, patch, SUPPLEMENT));
        patch.setQuantity(BigDecimal.ONE);
        DispatchService.apply(row, patch, SUPPLEMENT);
        assertEquals("OFFLINE", row.getStatus());
        assertThrows(BusinessException.class, () -> DispatchService.apply(row, patch, SUPPLEMENT));
    }
}
