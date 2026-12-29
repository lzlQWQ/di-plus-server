package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.controller.admin.ProductionOrderController;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 生产订单跨模块转单按原始范围重读，每种目标单据独立授权。 */
class ProductionTransferTest {
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final OrderLineDao lines = mock(OrderLineDao.class);
    private final OrderReferences refs = mock(OrderReferences.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class, invocation -> {
        assertEquals("query", invocation.getMethod().getName(), "不能以本人额外查看范围转单");
        return invocation.getArgument(0);
    });
    private final TradeOrderServiceImpl service = new TradeOrderServiceImpl(null, orders, lines, null, null, null, null,
            scopes, null, fields, null, refs, null, null, null, null, null);
    private final TradeOrderEntity source = new TradeOrderEntity();
    private final UserPermission permission = new UserPermission();

    @BeforeEach
    void setup() throws Exception {
        var request = new MockHttpServletRequest();
        request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, new HandlerMethod(
                new ProductionOrderController(service, null, null),
                ProductionOrderController.class.getMethod("previewTransfer", Long.class, Integer.class, String.class)));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        permission.setPermissionList(List.of("order:productionorder:query", "order:productionorder:transfer",
                "sample:order:query", "sample:order:add", "supply:schedule:query", "supply:schedule:add"));
        RequestUtil.setPermissionSource(() -> permission);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        source.setId(100L);
        source.setVersion(0);
        source.setStatus("APPROVED");
        source.setOrderNo("MO-DEMO");
        when(orders.selectOne(any())).thenReturn(source);
    }

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        RequestUtil.remove();
    }

    @Test
    void onlyAuthorizedStylesWithoutFinancialOrHiddenFields() {
        var visible = new OrderLineEntity();
        visible.setId(1001L);
        visible.setItemId(2L);
        visible.setItemCode("KH-2");
        visible.setPrice(BigDecimal.TEN);
        visible.setQuantity(BigDecimal.ONE);
        visible.setPo("A");
        var denied = new OrderLineEntity();
        denied.setId(1002L);
        denied.setItemId(3L);
        when(lines.selectList(any())).thenReturn(List.of(visible, denied));
        when(refs.items(anySet(), eq(false))).thenReturn(Map.of(2L, visible));
        when(fields.canView("productionOrderLine", "itemCode")).thenReturn(false);
        var preview = service.transferPreview(100L, 0, "order");
        assertEquals(1, preview.getLines().size());
        var line = preview.getLines().getFirst();
        assertEquals(1001L, line.getId());
        assertEquals("A", line.getPo());
        assertNull(line.getItemCode());
        assertNull(line.getPrice());
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
    }

    @Test
    void staleClosedAdjustingOrOutOfScopeCannotTransfer() {
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 1, "order"));
        source.setStatus("CLOSED");
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 0, "order"));
        source.setStatus("APPROVED");
        source.setAdjustmentStatus("PENDING");
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 0, "order"));
        when(orders.selectOne(any())).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 0, "order"));
        verifyNoInteractions(lines);
    }

    @Test
    void unknownTargetMissingOperationsAndHiddenFieldsAreRefusedBeforeReading() {
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 0, "Other"));
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 0, "quote"));
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 0, "Schedule"));
        when(fields.canView("productionOrderLine", "po")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.transferPreview(100L, 0, "order"));
        verifyNoInteractions(orders, lines);
    }
}
