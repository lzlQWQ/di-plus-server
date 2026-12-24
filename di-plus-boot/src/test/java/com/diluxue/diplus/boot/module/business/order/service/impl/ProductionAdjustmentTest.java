package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.controller.admin.ProductionOrderController;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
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
    private final ProductionAdjustmentHistory log = new ProductionAdjustmentHistory(history, fields);
    private final TradeOrderServiceImpl service = new TradeOrderServiceImpl(mock(DemandLedger.class), orders, lines, null, null, null, log,
            mock(DataScopeOperations.class), null, fields, null, null, null, null, null, null, null);
    private final TradeOrderEntity order = new TradeOrderEntity();
    private final OrderLineEntity first = new OrderLineEntity();
    private final OrderLineEntity other = new OrderLineEntity();
    private final List<AdjustmentHistoryEntity> events = new ArrayList<>();

    /** 绑定生产订单控制器，与实际请求使用相同的类型识别方式。 */
    @BeforeEach
    void setup() throws Exception {
        var request = new MockHttpServletRequest();
        request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, new HandlerMethod(
                new ProductionOrderController(service, null),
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
        var row = service.adjustmentHistory(7L, 1, 20).getList().getFirst();
        assertNull(row.getOperatorName());
        assertNull(row.getAdjustmentReason());
        assertNull(row.getOldPo());
        assertNull(row.getNewPo());
        assertEquals("交期太紧", row.getReply());
        assertEquals(new BigDecimal("21"), row.getNewQuantity());
        when(fields.canView("fabricPurchaseLine", "quantity")).thenReturn(false);
        assertEquals(0L, service.adjustmentHistory(7L, 1, 20).getTotal());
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
        assertThrows(BusinessException.class, () -> service.adjustmentHistory(7L, 1, 20));
        when(fields.canView("fabricPurchase", "lines")).thenReturn(true);
        when(orders.selectOne(any())).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.adjustmentHistory(7L, 1, 20));
        verifyNoInteractions(history, lines);
    }

    /** 只提交保留行的主键也须具备被删除行的数量修改权。 */
    @Test
    void cannotDeleteWithoutQuantityEdit() {
        order.setStatus("DRAFT");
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
