package com.diluxue.diplus.boot.module.business.cutting.service;

import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.time.LocalDate;
import java.util.ArrayList;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsFields;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingDao;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingTicketDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingTicketEntity;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/** 核对裁剪件数、尾扎、异常卡与重复扫码。 */
class CuttingServiceTest {
    /**
     * 打印票据只选原票。构造一张待扫和一张已扫票 -> 按反序选票 ->
     * 检查隐藏扎序及异常资料，逐项验证跨单、重复、缺行和不可用状态均整批失败。
     */
    @Test
    void preservesSelectedTicketOrderAndRejectsAnyInvalidRow() {
        // 两张票在同一已审核计划下，编号包含前导零和大小写。
        var first = new CuttingTicketEntity();
        first.setId(9007199254740993L);
        first.setPlanId(81L);
        first.setTicketNo("00aB");
        first.setTicketQty(8);
        first.setTicketStatus("READY");
        first.setSeq(1);
        first.setReason("历史处理记录");
        // 补打票可随待扫码票一起打印，原号码保持不变。
        var second = new CuttingTicketEntity();
        second.setId(9007199254740994L);
        second.setPlanId(81L);
        second.setTicketNo("00Cd");
        second.setTicketQty(2);
        second.setTicketStatus("SCANNED");
        // 刻意让数据库结果与选择顺序相反。
        var rows = List.of(first, second);
        var ids = List.of(second.getId(), first.getId());
        var labels = CuttingService.labelRows(81L, ids, rows, false);
        // 已授权标识、数量和票号逐一匹配，隐藏列和历史异常内容不进入标签。
        assertEquals("00Cd", labels.get(0).getTicketNo());
        assertEquals("00aB", labels.get(1).getTicketNo());
        assertEquals(8, labels.get(1).getTicketQty());
        assertNull(labels.get(1).getSeq());
        assertNull(labels.get(1).getReason());
        assertEquals(1, CuttingService.labelRows(81L, ids, rows, true).get(1).getSeq());
        // 缺行、跨单、重复选票、同数异票均须拒绝。
        assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, ids, List.of(first), true));
        assertThrows(BusinessException.class, () -> CuttingService.labelRows(82L, ids, rows, true));
        assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, List.of(first.getId(), first.getId()), rows, true));
        assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, List.of(first.getId(), 7L), rows, true));
        // 两票同号或任一不可用时不能返回部分成功。
        second.setTicketNo(first.getTicketNo());
        assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, ids, rows, true));
        for (var damaged : List.of(" ", " 00Cd", "1234567890123456789")) {
            second.setTicketNo(damaged);
            assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, ids, rows, true));
        }
        second.setTicketNo("00Cd");
        second.setTicketQty(0);
        assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, ids, rows, true));
        second.setTicketQty(1);
        assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, List.of(), List.of(), true));
        for (var state : List.of("VOID", "EXCEPTION", "UNKNOWN")) {
            second.setTicketStatus(state);
            assertThrows(BusinessException.class, () -> CuttingService.labelRows(81L, ids, rows, true));
        }
    }

    /**
     * 查询权不代表打印权。模拟角色和配码字段 -> 在同一版本下预览 ->
     * 撤回字段或更改主单版本后再次打印，必须在取票前终止。
     */
    @Test
    void labelReadRechecksPermissionVersionStatusAndRange() {
        // 在无数据库测试中初始化查询投影需要的映射。
        if (TableInfoHelper.getTableInfo(CuttingTicketEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "cutting-print"), CuttingTicketEntity.class);
        }
        // DAO 仅提供受控计划和本批票，不访问真实库存、制单或打印设备。
        var plans = mock(CuttingDao.class);
        var cards = mock(CuttingTicketDao.class);
        var mps = mock(MpsService.class);
        var fields = mock(FieldAccess.class);
        // 使用业务范围 query。关联查看 read 不应进入打印路径。
        var scopes = mock(DataScopeOperations.class, invocation -> "query".equals(invocation.getMethod().getName())
                ? invocation.getArgument(0) : RETURNS_DEFAULTS.answer(invocation));
        // 只读流程无需其他写入领域的协作对象。
        var service = new CuttingService(plans, cards, mps, null, null, null, fields, scopes, null, null, null, null,
                null, null, null, null, null, mock(CuttingCrewService.class));
        // 计划号隐藏、款号不授权，仍可按原工票号核验件数。
        var plan = new CuttingEntity();
        plan.setId(81L);
        plan.setStatus("APPROVED");
        plan.setMpsNumber("M20");
        plan.setNumber("hidden");
        plan.setItemCode("hidden");
        plan.setVersion(2);
        // 准备一张有效原票，核对首次查询以及重读撤审。
        var ticket = new CuttingTicketEntity();
        ticket.setId(82L);
        ticket.setPlanId(81L);
        ticket.setTicketNo("00aB");
        ticket.setTicketStatus("READY");
        ticket.setTicketQty(3);
        var input = new CuttingDTO.Labels(2, List.of(82L));
        // 独立禁用计划号和制单款号。计划原范围不包含任何排产。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("cuttingPlan", "number")).thenReturn(false);
        when(mps.authorized(anyString())).thenReturn(true);
        when(mps.authorized("itemCode")).thenReturn(false);
        when(mps.visibleOrderIds(false)).thenReturn(List.of(9L));
        when(plans.selectOne(any())).thenReturn(plan);
        when(cards.selectList(any())).thenReturn(List.of(ticket));
        // 用独立会话替身切换同一账号的授权，验证先鉴权、再查票。
        var rights = mock(UserPermission.class);
        var operator = mock(RequestUser.class);
        try (var session = mockStatic(RequestUtil.class)) {
            session.when(RequestUtil::getRequestUser).thenReturn(operator);
            session.when(RequestUtil::getUserPermission).thenReturn(rights);
            // 有查询无打印时不可预览。只授打印而无查询也应拒绝。
            when(rights.getPermissionList()).thenReturn(List.of("cutting:plan:query", "mps:order:query"));
            assertThrows(BusinessException.class, () -> service.ticketLabels(81L, input));
            when(rights.getPermissionList()).thenReturn(List.of("cutting:plan:print", "mps:order:query"));
            assertThrows(BusinessException.class, () -> service.ticketLabels(81L, input));
            verifyNoInteractions(plans, cards);
            // 取得两项业务权后读取授权字段，隐藏资料不回显。
            when(rights.getPermissionList()).thenReturn(List.of("cutting:plan:query", "cutting:plan:print", "mps:order:query"));
            var result = service.ticketLabels(81L, input);
            assertNull(result.getNumber());
            assertNull(result.getItemCode());
            assertEquals("00aB", result.getTickets().get(0).getTicketNo());
            // 预览后撤回件数权，再次读取不能延用旧结果。
            when(fields.canView("cuttingPlan", "ticketQty")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.ticketLabels(81L, input));
            when(fields.canView("cuttingPlan", "ticketQty")).thenReturn(true);
            // 撤审、重新审核的新版本及主单范围变化均使旧预览失效。
            plan.setStatus("DRAFT");
            assertThrows(BusinessException.class, () -> service.ticketLabels(81L, input));
            plan.setStatus("APPROVED");
            plan.setVersion(3);
            assertThrows(BusinessException.class, () -> service.ticketLabels(81L, input));
            when(plans.selectOne(any())).thenReturn(null);
            assertThrows(BusinessException.class, () -> service.ticketLabels(81L, input));
            verify(cards, times(1)).selectList(any());
        }
    }

    /** 不同配码按主键顺序加锁 -> 请求顺序不变 -> 排产与直接来源重复占用被拒。 */
    @Test
    void batchesLockDistinctLinesInOrder() throws Exception {
        // 验证大主键字符串及批量包装反序列化。
        var mapper = new ObjectMapper();
        var batch = mapper.readValue("""
                {"plans":[{"mpsLineId":"9007199254740993","quantity":3},{"mpsLineId":"2","quantity":1}]}
                """, CuttingDTO.Batch.class);
        // 服务内部排序不影响响应映射。
        assertEquals(2L, CuttingService.batchOrder(batch.plans()).getFirst().mpsLineId());
        assertEquals(9007199254740993L, batch.plans().getFirst().mpsLineId());
        // 同一制单配码行不能在一批中重复使用。
        var scheduled = mapper.readValue("{\"mpsLineId\":\"2\",\"scheduleId\":\"34\"}", CuttingDTO.class);
        assertThrows(BusinessException.class, () -> CuttingService.batchOrder(List.of(batch.plans().getLast(), scheduled)));
        assertThrows(BusinessException.class, () -> CuttingService.batchOrder(List.of(scheduled, mapper.readValue("{}", CuttingDTO.class))));
    }

    /** 反序列化边界拒绝小数件和小数版本。 */
    @Test
    void rejectsFractionalTicketInput() throws Exception {
        var mapper = new ObjectMapper();
        assertEquals(3, mapper.readValue("{\"splitQty\":\"3\"}", CuttingDTO.Action.class).splitQty());
        assertThrows(MismatchedInputException.class,
                () -> mapper.readValue("{\"splitQty\":1.4}", CuttingDTO.Action.class));
        assertThrows(MismatchedInputException.class,
                () -> mapper.readValue("{\"version\":2.3}", CuttingDTO.Action.class));
    }

    /** 实际输出注册 -> 计算、来源及工票状态不可作为修改字段。 */
    @Test
    void registersProjectionFieldsWithoutEscalatingAccess() {
        var fields = new FieldAccess(MpsFields.Edit.class, MpsFields.Create.class,
                CuttingVO.class, CuttingVO.Bundle.class, CuttingVO.Source.class, CuttingVO.Create.class,
                CuttingService.Ticket.class, CuttingService.Excess.class);
        assertFalse(fields.definition("mpsOrder", "cutAllowedFlag").editable());
        assertTrue(fields.definition("cuttingPlanCreate", "actualQty").editable());
        assertTrue(fields.definition("cuttingPlan", "actualQty").editable());
        assertFalse(fields.definition("cuttingPlan", "ticketStatus").editable());
        assertFalse(fields.definition("cuttingPlan", "excessQty").editable());
        assertFalse(fields.definition("cuttingPlan", "mpsLineId").editable());
    }

    /** 明确无范围、本人部门不匹配和指定部门边界都在创建前核对。 */
    @Test
    void verifiesDepartmentBeforeOccupyingSource() {
        assertFalse(CuttingService.canCreate(new ResolvedDataScope(Kind.NONE, 1L, List.of()), 2L));
        assertFalse(CuttingService.canCreate(new ResolvedDataScope(Kind.DEPARTMENTS, 1L, List.of(3L)), 2L));
        assertFalse(CuttingService.canCreate(new ResolvedDataScope(Kind.SELF, 1L, List.of(), 3L), 2L));
        assertTrue(CuttingService.canCreate(new ResolvedDataScope(Kind.DEPARTMENTS, 1L, List.of(2L)), 2L));
        assertTrue(CuttingService.canCreate(new ResolvedDataScope(Kind.SELF, 1L, List.of(), 2L), 2L));
    }

    /** 只登记本用例所需的映射，允许选单及锁定条件在不访问数据库时生成。 */
    private static void cutSourceMappings() {
        for (var type : List.of(MpsOrder.class, MpsLine.class, SupplyRecord.class, CuttingEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    /** 开关默认关闭。开启后只有可查看许可的经办人能选单，数据库必须在截断前过滤。 */
    @Test
    void sourceListFiltersCutAllowanceBeforeApplyingLimit() {
        cutSourceMappings();
        var key = CuttingPolicies.CUT_REQUIRED;
        assertTrue(new CuttingPolicies().keys().contains(key));
        assertFalse(key.parse(key.defaultValue()));
        // 记录实际交给 DAO 的条件，无需模拟整个配码和排产结果集。
        var orders = mock(MpsOrderDao.class);
        var clauses = new ArrayList<String>();
        when(orders.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<MpsOrder> query = call.getArgument(0);
            clauses.add(query.getSqlSegment());
            return List.of();
        });
        var mps = mock(MpsService.class);
        when(mps.visibleOrderIds(false)).thenReturn(List.of(5L));
        when(mps.authorized(anyString())).thenReturn(true);
        when(mps.authorized("cutAllowedFlag")).thenReturn(false);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var automation = mock(AutomationService.class);
        when(automation.get(key)).thenReturn(false, true);
        var service = new CuttingService(null, null, mps, null, orders, null, fields, null, null, null, automation, null,
                null, null, null, null, null, mock(CuttingCrewService.class));
        var rights = mock(UserPermission.class);
        var operator = mock(RequestUser.class);
        when(rights.getPermissionList()).thenReturn(List.of("cutting:plan:query", "mps:order:query"));
        var search = new CuttingDTO.Search(null, 5L);
        try (var session = mockStatic(RequestUtil.class)) {
            session.when(RequestUtil::getRequestUser).thenReturn(operator);
            session.when(RequestUtil::getUserPermission).thenReturn(rights);
            // 停用时无许可查看权也能按原方式查询。开启后不能透过选单判断隐藏许可。
            assertTrue(service.sources(search).isEmpty());
            assertFalse(clauses.getFirst().contains("cut_allowed_flag"));
            assertThrows(BusinessException.class, () -> service.sources(search));
            assertEquals(1, clauses.size());
            when(mps.authorized("cutAllowedFlag")).thenReturn(true);
            assertTrue(service.sources(search).isEmpty());
            var sql = clauses.getLast();
            assertTrue(sql.contains("cut_allowed_flag") && sql.indexOf("cut_allowed_flag") < sql.indexOf("LIMIT 100"), sql);
        }
    }

    /** 选单之后撤销许可，手工、批量和排产转入均须在锁定实际制单后拒绝，不能先占用件数。 */
    @Test
    void everyCreatePathRechecksCurrentCutAllowanceUnderMpsLock() {
        cutSourceMappings();
        var plans = mock(CuttingDao.class);
        var mps = mock(MpsService.class);
        var lines = mock(MpsLineDao.class);
        var supplies = mock(SupplyDao.class);
        var fields = mock(FieldAccess.class);
        var scopes = mock(DataScopeOperations.class, invocation -> "query".equals(invocation.getMethod().getName())
                ? invocation.getArgument(0) : RETURNS_DEFAULTS.answer(invocation));
        var resolver = mock(DataScopeResolver.class);
        var automation = mock(AutomationService.class);
        // 经由代理调用真实 create，不能只验证传参而遗漏自动转入对许可的复核。
        @SuppressWarnings("unchecked")
        ObjectProvider<CuttingService> self = mock(ObjectProvider.class);
        var service = new CuttingService(plans, null, mps, lines, null, supplies, fields, scopes, resolver, null, automation,
                null, self, null, null, null, null, mock(CuttingCrewService.class));
        when(self.getObject()).thenReturn(service);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(mps.authorized(anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(Kind.ALL, 7L, List.of()));
        when(automation.get(CuttingPolicies.CUT_REQUIRED)).thenReturn(true);
        when(automation.get(CuttingPolicies.ENABLED)).thenReturn(true);
        // 关联排产版本不同于制单，旧排产版本仍然正确不能作为允许开裁的凭证。
        var doc = new MpsOrder();
        doc.id = 5L;
        doc.version = 3;
        doc.status = MpsService.APPROVED;
        doc.cutAllowedFlag = false;
        var item = new MpsLine();
        item.id = 8L;
        item.orderId = doc.id;
        item.productionLineId = 11L;
        item.quantity = BigDecimal.TEN;
        var schedule = new SupplyRecord();
        schedule.id = 17L;
        schedule.mpsLineId = item.id;
        schedule.productionId = item.productionLineId;
        schedule.quantity = BigDecimal.TEN;
        schedule.version = 9;
        schedule.bizDate = LocalDate.of(2026, 12, 31);
        when(lines.selectOne(any())).thenReturn(item);
        when(supplies.selectOne(any())).thenReturn(schedule);
        when(mps.executionLine(8L, 11L, true)).thenReturn(item);
        when(mps.get(5L, true)).thenReturn(doc);
        var input = new CuttingDTO(null, null, 8L, null, 3, 9, null, schedule.bizDate, 1, null, null, null, null, null, null, null,
                null, null, null, null);
        var other = new CuttingDTO(null, null, 9L, null, 3, 1, null, schedule.bizDate, 1, null, null, null, null, null, null, null,
                null, null, null, null);
        var rights = mock(UserPermission.class);
        var operator = mock(RequestUser.class);
        when(operator.getDepartmentId()).thenReturn(7L);
        when(rights.getPermissionList()).thenReturn(List.of("cutting:plan:query", "cutting:plan:add", "cutting:plan:batch",
                "mps:order:query", "supply:schedule:query"));
        try (var session = mockStatic(RequestUtil.class)) {
            session.when(RequestUtil::getRequestUser).thenReturn(operator);
            session.when(RequestUtil::getUserPermission).thenReturn(rights);
            assertThrows(BusinessException.class, () -> service.create(input));
            assertThrows(BusinessException.class, () -> service.createBatch(new CuttingDTO.Batch(List.of(other, input))));
            assertThrows(BusinessException.class, () -> service.fromSchedule(schedule));
            verify(mps, times(3)).get(5L, true);
            verify(automation, times(3)).get(CuttingPolicies.CUT_REQUIRED);
            verifyNoInteractions(plans);
            // 有许可但查看权已撤销，仍不能使用缓存中的选择。
            doc.cutAllowedFlag = true;
            when(mps.authorized("cutAllowedFlag")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.create(input));
            verifyNoInteractions(plans);
            // 恢复权限或关闭开关后进入余量检查。故意传旧余量阻止发号与写入。
            when(mps.authorized("cutAllowedFlag")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.create(input));
            doc.cutAllowedFlag = false;
            when(automation.get(CuttingPolicies.CUT_REQUIRED)).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.create(input));
            verify(plans, times(2)).selectList(any());
            verifyNoMoreInteractions(plans);
        }
    }

    /** 按制单和排产各自占用的剩余量取较小值。 */
    @Test
    void quantityIsBoundedByBothSources() {
        var used = new CuttingEntity();
        used.setQuantity(4);
        used.setScheduleId(9L);
        var selected = new SupplyRecord();
        selected.id = 9L;
        selected.quantity = BigDecimal.TEN;
        assertEquals(6, CuttingService.available(BigDecimal.valueOf(13), selected, List.of(used)));
        selected.id = 10L;
        assertEquals(9, CuttingService.available(BigDecimal.valueOf(13), selected, List.of(used)));
        assertEquals(0, CuttingService.available(new BigDecimal("4.9"), null, List.of(used)));
    }

    /** 尾扎不能多发件数，错配和极端发号请求拒绝。 */
    @Test
    void bundleRemainderAndLimits() {
        var plan = new CuttingEntity();
        plan.setMarker("A");
        plan.setMarkerLength(new BigDecimal("2.300"));
        plan.setLayers(6);
        plan.setRatio(4);
        plan.setQuantity(20);
        assertThrows(BusinessException.class, () -> CuttingService.bundles(plan));
        plan.setActualQty(24);
        plan.setBundleSize(10);
        assertEquals(List.of(10, 10, 4), CuttingService.bundles(plan));
        plan.setBundleSize(8);
        assertEquals(List.of(8, 8, 8), CuttingService.bundles(plan));
        plan.setActualQty(25);
        assertThrows(BusinessException.class, () -> CuttingService.bundles(plan));
        plan.setLayers(10000);
        plan.setActualQty(40000);
        assertThrows(BusinessException.class, () -> CuttingService.bundles(plan));
    }

    /** 实裁按制单累计超量，只计入本次跨越额度的增量。 */
    @Test
    void confirmsOnlyActualExcessIncrement() {
        assertEquals(0, CuttingService.excessIncrement(BigDecimal.TEN, 6, 4));
        assertEquals(2, CuttingService.excessIncrement(BigDecimal.TEN, 6, 6));
        assertEquals(5, CuttingService.excessIncrement(BigDecimal.TEN, 12, 5));
        assertThrows(BusinessException.class, () -> CuttingService.excessIncrement(new BigDecimal("10.1"), 6, 6));
    }

    /** 正向、异常、反向和作废扫码覆盖同一状态机。 */
    @Test
    void cardLifecycleRejectsInvalidReplays() {
        assertEquals("SCANNED", CuttingService.nextState("READY", "scan"));
        assertEquals("READY", CuttingService.nextState("SCANNED", "unscan"));
        assertEquals("EXCEPTION", CuttingService.nextState("READY", "exception"));
        assertEquals("READY", CuttingService.nextState("EXCEPTION", "restore"));
        assertEquals("READY", CuttingService.nextState("READY", "split"));
        for (var status : List.of("SCANNED", "EXCEPTION", "VOID")) {
            assertThrows(BusinessException.class, () -> CuttingService.nextState(status, "scan"));
            assertThrows(BusinessException.class, () -> CuttingService.nextState(status, "split"));
        }
        assertThrows(BusinessException.class, () -> CuttingService.nextState("READY", "unscan"));
        assertThrows(BusinessException.class, () -> CuttingService.nextState("READY", "restore"));
    }
}
