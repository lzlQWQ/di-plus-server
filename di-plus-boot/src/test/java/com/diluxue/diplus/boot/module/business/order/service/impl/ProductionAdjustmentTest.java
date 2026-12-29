package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.order.controller.admin.ProductionOrderController;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.AdjustmentHistoryQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseMaterialPolicies;
import com.diluxue.diplus.boot.module.business.material.pricing.service.PricingMatch;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 调整时以单头版本锁保护业务记录，单据状态及字段授权由真实服务判断。 */
class ProductionAdjustmentTest {
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final OrderLineDao lines = mock(OrderLineDao.class);
    private final AdjustmentHistoryDao history = mock(AdjustmentHistoryDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    // 范围包装器保留原查询，原单锁与可见性由后续 DAO 模拟结果控制。
    private final DataScopeOperations scopes = mock(DataScopeOperations.class, call ->
            List.of("query", "read").contains(call.getMethod().getName()) ? call.getArgument(0) : RETURNS_DEFAULTS.answer(call));
    private final ProductionAdjustmentHistory log = new ProductionAdjustmentHistory(history, fields);
    private final TradeOrderServiceImpl service = new TradeOrderServiceImpl(mock(DemandLedger.class), orders, lines, mock(PurchaseSettlement.class), null, null, log,
            scopes, null, fields, null, null, null, null, null, null, null);
    private final TradeOrderEntity order = new TradeOrderEntity();
    private final OrderLineEntity first = new OrderLineEntity();
    private final OrderLineEntity other = new OrderLineEntity();
    private final List<AdjustmentHistoryEntity> events = new ArrayList<>();

    /** 绑定生产订单控制器，与实际请求使用相同的类型识别方式。 */
    @BeforeEach
    void setup() throws Exception {
        var request = new MockHttpServletRequest();
        request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, new HandlerMethod(
                new ProductionOrderController(service, null, null),
                ProductionOrderController.class.getMethod("updateApplyAdjustment", ProductionAdjustmentDTO.class)));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        var user = mock(RequestUser.class);
        when(user.getUserName()).thenReturn("测试跟单");
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        order.setId(7L);
        order.setVersion(4);
        order.setStatus("APPROVED");
        order.setExchangeRate(new BigDecimal("1.25"));
        first.setId(11L);
        other.setId(12L);
        for (var line : List.of(first, other)) {
            line.setPo("A");
            line.setQuantity(BigDecimal.TEN);
            line.setPrice(new BigDecimal("1.23123456"));
            line.setAmount(new BigDecimal("12.31234560"));
            line.setPositionNo(line == first ? 1 : 2);
        }
        when(orders.selectOne(any())).thenReturn(order);
        when(orders.update(any(TradeOrderEntity.class), any())).thenReturn(1);
        when(lines.selectList(any())).thenReturn(List.of(first, other));
        when(lines.update(any(OrderLineEntity.class), any())).thenReturn(1);
        when(history.insert(any(AdjustmentHistoryEntity.class))).thenAnswer(call -> {
            events.add(call.getArgument(0));
            return 1;
        });
    }

    /** 清理请求上下文，防止权限影响后续用例。 */
    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        RequestUtil.remove();
    }

    /** 在办色行物测拦截手工及达量结案，只有审核或作废报告时允许结案。 */
    @Test
    void closeRechecksUnfinishedColorTestsAfterLockingOrder() {
        order.setStatus("FINANCED");
        when(orders.hasUnfinishedPhysical(7L, "OrderColor")).thenReturn(true);
        var manual = assertThrows(BusinessException.class, () -> service.transition(request(), "close"));
        assertTrue(manual.getMessage().contains("物测单"));
        // 模拟上次结案事务回滚后重新读取财审状态。
        order.setStatus("FINANCED");
        var automatic = assertThrows(BusinessException.class,
                () -> service.transitionAfterStock(request(), "close", "sale", new BigDecimal("80")));
        assertTrue(automatic.getMessage().contains("物测单"));
        var sequence = inOrder(orders);
        for (int i = 0; i < 2; i++) {
            sequence.verify(orders).update(any(TradeOrderEntity.class), any());
            sequence.verify(orders).hasUnfinishedPhysical(7L, "OrderColor");
        }
        // 已审核报告仍占用色行，结案不需要作废该报告。
        order.setStatus("FINANCED");
        when(orders.hasUnfinishedPhysical(7L, "OrderColor")).thenReturn(false);
        when(orders.hasPhysical(7L, "OrderColor")).thenReturn(true);
        var settings = mock(AutomationService.class);
        when(settings.get(OrderBomPolicies.SYNC_CLOSE)).thenReturn(false);
        ReflectionTestUtils.setField(service, "closureSettings", settings);
        service.transition(request(), "close");
        assertEquals("CLOSED", order.getStatus());
    }

    /** 只申请首行的 PO 和数量。 */
    private ProductionAdjustmentDTO request() {
        var input = new ProductionAdjustmentDTO();
        input.setId(order.getId());
        input.setVersion(order.getVersion());
        input.setReason("追单");
        var change = new ProductionAdjustmentDTO.Change();
        change.setId(first.getId());
        change.setPo("B");
        change.setQuantity(new BigDecimal("21"));
        input.setChanges(List.of(change));
        return input;
    }

    /** 执行流程：复用已审原单 -> 模拟授权的行调价 -> 比对版本、金额及历史。 */
    @Test
    void repriceUpdatesOnlyChangedLineAndKeepsHistory() {
        // 初始来源保留两行，改价只动第一行。其他模块的档案授权在独立校验用例中覆盖。
        order.setKind(OrderKind.ACCESSORY_PURCHASE.name());
        ReflectionTestUtils.setField(service, "purchaseReview", mock(PurchaseReview.class));
        ReflectionTestUtils.setField(service, "warehouseMaterialPolicies", mock(WarehouseMaterialPolicies.class));
        var pricing = mock(PricingMatch.class);
        when(pricing.purchase(any(), any(), any())).thenReturn(1);
        ReflectionTestUtils.setField(service, "pricingMatch", pricing);
        var price = new PurchasePriceDTO.Change();
        price.setId(first.getId());
        price.setPrice(new BigDecimal("0.00000001"));
        var input = new PurchasePriceDTO();
        input.setId(7L);
        input.setVersion(4);
        input.setReason("  确认报价  ");
        input.setChanges(List.of(price));
        OrderKind.ACCESSORY_PURCHASE.withTarget(() -> {
            service.updatePrices(input);
            return null;
        });
        assertEquals(new BigDecimal("12.31234570"), order.getTotalAmount());
        assertEquals(new BigDecimal("15.39043213"), order.getLocalAmount());
        assertEquals(1, events.size());
        assertEquals(4, events.getFirst().getOrderVersion());
        assertEquals(first.getPrice(), events.getFirst().getOldPrice());
        assertEquals(price.getPrice(), events.getFirst().getNewPrice());
        assertEquals("确认报价", events.getFirst().getReason());
        assertNull(events.getFirst().getNewPo());
        verify(lines).update(any(OrderLineEntity.class), any());
        verify(pricing).recordAdjustment(7L, 1);
    }

    /** 申请不提前改金额，通过后只更新真正变动的行，审批快照保留原始值。 */
    @Test
    void approvalRecalculatesAndOnlyUpdatesChangedLines() {
        service.applyAdjustment(request());
        assertEquals("PENDING", order.getAdjustmentStatus());
        assertEquals(BigDecimal.TEN, first.getQuantity());
        assertEquals("A", first.getPo());
        assertEquals(new BigDecimal("12.31234560"), first.getAmount());
        assertThrows(BusinessException.class, () -> service.transition(request(), "finance"));
        order.setVersion(5);
        service.reviewAdjustment(request(), true);
        assertEquals("ACCEPTED", order.getAdjustmentStatus());
        assertEquals("B", first.getPo());
        assertEquals(new BigDecimal("31"), order.getTotalQty());
        assertEquals(new BigDecimal("38.16827136"), order.getTotalAmount());
        assertEquals(new BigDecimal("47.71033920"), order.getLocalAmount());
        verify(lines, times(2)).update(same(first), any());
        verify(lines, never()).update(same(other), any());
        assertEquals(List.of("申请调整", "通过调整"), events.stream().map(AdjustmentHistoryEntity::getOperation).toList());
        assertEquals(List.of(4, 5), events.stream().map(AdjustmentHistoryEntity::getOrderVersion).toList());
        for (var entry : events) {
            assertEquals("A", entry.getOldPo());
            assertEquals("B", entry.getNewPo());
            assertEquals(BigDecimal.TEN, entry.getOldQuantity());
            assertEquals(new BigDecimal("21"), entry.getNewQuantity());
            assertEquals("测试跟单", entry.getOperatorName());
        }
    }

    /** 驳回、重新申请后保留原审查意见。历史读取按当前字段授权。 */
    @Test
    void rejectionRemainsAfterReapplyAndHiddenColumnsAreRedacted() {
        service.applyAdjustment(request());
        var reject = request();
        reject.setReason("交期太紧");
        service.reviewAdjustment(reject, false);
        assertEquals("A", first.getPo());
        assertEquals(BigDecimal.TEN, first.getQuantity());
        verify(lines, times(1)).update(same(first), any());
        var next = request();
        next.getChanges().getFirst().setPo("C");
        service.applyAdjustment(next);
        assertEquals(3, events.size());
        var rejected = events.get(1);
        assertEquals("驳回调整", rejected.getOperation());
        assertEquals("交期太紧", rejected.getReply());
        assertEquals("B", rejected.getNewPo());
        assertNull(events.get(2).getReply());
        when(fields.canView("fabricPurchaseLine", "requestedPo")).thenReturn(false);
        when(fields.canView("fabricPurchase", "updateBy")).thenReturn(false);
        when(fields.canView("fabricPurchase", "adjustmentReason")).thenReturn(false);
        var page = new Page<AdjustmentHistoryEntity>(1, 20, 1);
        page.setRecords(List.of(rejected));
        when(history.selectPage(any(Page.class), any())).thenReturn(page);
        var row = service.adjustmentHistory(7L, historyQuery()).getList().getFirst();
        assertNull(row.getOperatorName());
        assertNull(row.getAdjustmentReason());
        assertNull(row.getOldPo());
        assertNull(row.getNewPo());
        assertEquals("交期太紧", row.getReply());
        assertEquals(new BigDecimal("21"), row.getNewQuantity());
        when(fields.canView("fabricPurchaseLine", "quantity")).thenReturn(false);
        assertEquals(0L, service.adjustmentHistory(7L, historyQuery()).getTotal());
    }

    /**
     * 创建未附加表头条件的调整历史查询。
     * 执行流程：指定首页 -> 指定每页条数。
     * @return 默认分页条件
     */
    private AdjustmentHistoryQueryDTO historyQuery() {
        // 保持原测试的页码与条数。
        var query = new AdjustmentHistoryQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        return query;
    }

    /**
     * 验证绑定参数、可见变更类型、稳定次序和分页参数同时传给持久层。
     * 执行流程：构造第二页请求 -> 检查实际查询构造器 -> 核对返回总数。
     */
    @Test
    void filtersAndSortsVisibleChangesBeforePaging() {
        // 只初始化实体映射，不访问数据库。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "history"), AdjustmentHistoryEntity.class);
        // PO 新值不可读时只能查询件数发生变更的记录。
        when(fields.canView("fabricPurchaseLine", "requestedPo")).thenReturn(false);
        var query = historyQuery();
        query.setPageNum(2L);
        // 申请原因使用别名，通配符必须按字面匹配。
        var filter = new PageParam.HeaderFilter();
        filter.setField("adjustmentReason");
        filter.setValue("A_%");
        query.setHeaderFilters(List.of(filter));
        // 原件数倒序应优先于业务默认顺序。
        var sort = new PageParam.HeaderSort();
        sort.setField("oldQuantity");
        sort.setAsc(false);
        query.setHeaderSort(sort);
        // 在分页入口验证生成的条件与次序，防止改为在当前页内过滤。
        when(history.selectPage(any(Page.class), any())).thenAnswer(call -> {
            Page<AdjustmentHistoryEntity> page = call.getArgument(0);
            LambdaQueryWrapper<AdjustmentHistoryEntity> wrapper = call.getArgument(1);
            String sql = wrapper.getSqlSegment().replaceAll("\\s+", " ").replace(", ", ",");
            assertTrue(sql.contains("order_id =") && sql.contains("new_quantity IS NOT NULL") && sql.contains("reason LIKE"), sql);
            assertTrue(sql.contains("ORDER BY old_quantity DESC,order_version DESC,position_no ASC,id ASC"), sql);
            assertTrue(wrapper.getParamNameValuePairs().containsValue("%A\\_\\%%"));
            assertTrue(wrapper.getParamNameValuePairs().containsValue(7L));
            assertEquals(2L, page.getCurrent());
            assertEquals(20L, page.getSize());
            page.setTotal(27L);
            return page;
        });
        // 总数沿用数据库分页结果。
        assertEquals(27L, service.adjustmentHistory(7L, query).getTotal());
    }

    /**
     * 验证不可见、内部和重复表头均被拒绝。
     * 执行流程：撤销单头和明细权限 -> 逐列验证筛选与排序 -> 检查未查询历史表。
     */
    @Test
    void deniesHiddenUnknownOrDuplicateHeadersEvenForEmptyPages() {
        // 先保留件数权限，验证不可见的单头和 PO 不能用于查排。
        when(fields.canView("fabricPurchase", "updateBy")).thenReturn(false);
        when(fields.canView("fabricPurchase", "updateTime")).thenReturn(false);
        when(fields.canView("fabricPurchase", "adjustmentReason")).thenReturn(false);
        when(fields.canView("fabricPurchase", "adjustmentReply")).thenReturn(false);
        when(fields.canView("fabricPurchaseLine", "requestedPo")).thenReturn(false);
        var query = historyQuery();
        var sort = new PageParam.HeaderSort();
        sort.setAsc(true);
        var filter = new PageParam.HeaderFilter();
        filter.setValue("A");
        // 件数权限撤销后，即使无可见轨迹也不得跳过字段校验。
        for (String key : List.of("operatorName", "time", "adjustmentReason", "reply", "oldPo", "newPo",
                "orderId", "lineId", "orderVersion", "oldQuantity", "newQuantity")) {
            if (key.equals("oldQuantity")) {
                when(fields.canView("fabricPurchaseLine", "quantity")).thenReturn(false);
            }
            filter.setField(key);
            query.setHeaderFilters(List.of(filter));
            query.setHeaderSort(null);
            assertThrows(BusinessException.class, () -> service.adjustmentHistory(7L, query), key);
            sort.setField(key);
            query.setHeaderFilters(null);
            query.setHeaderSort(sort);
            assertThrows(BusinessException.class, () -> service.adjustmentHistory(7L, query), key);
        }
        // 公共列仍需遵循平台重复筛选校验。
        filter.setField("operation");
        query.setHeaderSort(null);
        query.setHeaderFilters(List.of(filter, filter));
        assertThrows(BusinessException.class, () -> service.adjustmentHistory(7L, query));
        verifyNoInteractions(history);
    }

    /** 金额越界时不占用版本也不留错误的待审批状态。 */
    @Test
    void amountOverflowFailsBeforePersistingApplication() {
        first.setPrice(new BigDecimal("10000000000"));
        order.setExchangeRate(new BigDecimal("100000"));
        var input = request();
        input.getChanges().getFirst().setQuantity(new BigDecimal("100000000000"));
        assertThrows(BusinessException.class, () -> service.applyAdjustment(input));
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
        verify(lines, never()).update(any(OrderLineEntity.class), any());
        verifyNoInteractions(history);
    }

    /** 越界、版本不符、无明细查看权均不返回调整明细。 */
    @Test
    void scopeAndFieldFailuresDoNotReachHistory() {
        var input = request();
        input.setVersion(3);
        assertThrows(BusinessException.class, () -> service.applyAdjustment(input));
        when(fields.canView("fabricPurchase", "lines")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.adjustmentHistory(7L, historyQuery()));
        when(fields.canView("fabricPurchase", "lines")).thenReturn(true);
        when(orders.selectOne(any())).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.adjustmentHistory(7L, historyQuery()));
        verifyNoInteractions(history, lines);
    }

    /** 只提交保留行的主键也须具备被删除行的数量修改权。 */
    @Test
    void cannotDeleteWithoutQuantityEdit() {
        order.setStatus("DRAFT");
        // 普通生产订单没有样单来源，排除模拟数值默认返回的零主键。
        when(orders.sampleOrigin(order.getId())).thenReturn(null);
        var input = new TradeOrderUpdateDTO();
        input.setId(order.getId());
        input.setVersion(order.getVersion());
        var line = new OrderLineUpdateDTO();
        line.setId(first.getId());
        input.setLines(List.of(line));
        when(fields.submitted(input, "lines")).thenReturn(true);
        when(fields.canEdit("fabricPurchase", "lines")).thenReturn(true);
        when(fields.merge(any(TradeOrderUpdateDTO.class), same(input))).thenReturn(input);
        when(fields.merge(any(OrderLineUpdateDTO.class), same(line))).thenReturn(line);
        var denied = new BusinessException("无数量修改权");
        doThrow(denied).when(fields).requireEdit("fabricPurchaseLine", "quantity");
        assertSame(denied, assertThrows(BusinessException.class, () -> service.update(input)));
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
    }
}
