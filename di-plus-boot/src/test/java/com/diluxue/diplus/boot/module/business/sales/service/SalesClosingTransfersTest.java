package com.diluxue.diplus.boot.module.business.sales.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 结案追溯必须来自销售单明细本次真实存档，切换公司开关后仍可只读查看。 */
class SalesClosingTransfersTest {
    private final SalesService sales = mock(SalesService.class);
    private final StockService stock = mock(StockService.class);
    private final AutomationService settings = mock(AutomationService.class);
    private final SalesAutomation service = new SalesAutomation(settings, sales, null, null, null, null,
            null, stock, null, null, null, null, null);
    private final SalesOrder order = new SalesOrder();

    @BeforeEach
    void setup() {
        order.id = 3L;
        order.customerId = 4L;
        order.version = 5;
        when(sales.authorized(anyString())).thenReturn(true);
        when(sales.get(order.id, false)).thenReturn(order);
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    private SalesLine line(long id, Long... transfers) {
        var row = new SalesLine();
        row.id = id;
        row.skuId = id + 10;
        row.po = "PO-" + id;
        row.orderId = order.id;
        row.lineClosed = true;
        row.closeTransferIds = List.of(transfers);
        return row;
    }

    @Test
    void orderAndSkuAreReadFromPersistedRowsInOriginalSequence() throws Exception {
        var calls = new ArrayList<String>();
        RequestUtil.setOpenAccount(71L);
        RequestUtil.setSessionVerifier(() -> {});
        RequestUtil.setOpenRouteVerifier(calls::add);
        var rows = List.of(line(30, 70L, 71L), line(20, 70L));
        when(sales.children(3L)).thenReturn(rows);
        when(stock.salesClosingTransfers(eq(4L), eq(5), anyMap())).thenAnswer(call -> {
            Map<Long, Map<Long, StockService.ClosingSource>> groups = call.getArgument(2);
            assertEquals(List.of(70L, 71L), List.copyOf(groups.keySet()));
            assertEquals(List.of(30L, 20L), List.copyOf(groups.get(70L).keySet()));
            assertEquals(new StockService.ClosingSource(30L, "PO-20"), groups.get(70L).get(20L));
            assertEquals(List.of(30L), List.copyOf(groups.get(71L).keySet()));
            return List.of();
        });
        assertTrue(service.closingTransfers(3L).isEmpty());
        assertEquals(List.of("GET /openapi/sales/order/{id}"), calls);
        verify(sales).require("delivery");
        verify(sales).verifySources(same(order), same(rows), eq(false), eq(false));
        verify(stock).salesClosingTransfers(eq(4L), eq(5), anyMap());
        verifyNoMoreInteractions(stock);
        verifyNoInteractions(settings);
        assertTrue(SalesAutomation.class.getMethod("closingTransfers", Long.class)
                .getAnnotation(Transactional.class).readOnly());
    }

    @Test
    void staleCrossOrderAndDuplicateLinksCannotBecomePartialGroups() {
        var stale = line(1, 70L);
        stale.lineClosed = false;
        var foreign = line(2, 71L);
        foreign.orderId = 7L;
        var recovered = line(5);
        recovered.closeTransferIds = null;
        when(sales.children(3L)).thenReturn(List.of(line(6, 70L, 71L), stale, foreign,
                line(3, 72L, 72L), line(4, -1L, 0L), recovered));
        service.closingTransfers(3L);
        verify(stock).salesClosingTransfers(4L, 5, Map.of());
        verifyNoMoreInteractions(stock);
        verifyNoInteractions(settings);
    }

    @Test
    void salesFieldRevocationRejectsBeforeLoadingTheOrder() {
        for (var field : List.of("number", "status", "customerId", "lines", "lineClosed",
                "quantity", "skuId", "po", "used", "available")) {
            when(sales.authorized(field)).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.closingTransfers(3L), field);
            when(sales.authorized(field)).thenReturn(true);
        }
        verify(sales, never()).get(anyLong(), anyBoolean());
        verifyNoInteractions(stock);
    }

    @Test
    void unlistedOpenDetailRouteCannotReadAnyRecord() {
        RequestUtil.setOpenAccount(71L);
        assertThrows(BusinessException.class, () -> service.closingTransfers(3L));
        verify(sales, never()).get(anyLong(), anyBoolean());
        verifyNoInteractions(stock);
    }
}
