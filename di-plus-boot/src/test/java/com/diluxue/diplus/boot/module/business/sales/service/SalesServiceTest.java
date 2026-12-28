package com.diluxue.diplus.boot.module.business.sales.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 销售单数量、金额、额度与状态的边界。 */
class SalesServiceTest {
    private static SalesLine orderLine() {
        var row = new SalesLine();
        row.id = 7L;
        row.skuId = 8L;
        row.po = "华东";
        row.quantity = BigDecimal.TEN;
        return row;
    }

    private static StockLine allocation(String quantity) {
        var row = new StockLine();
        row.salesLineId = 7L;
        row.skuId = 8L;
        row.po = "华东";
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    @Test
    void quantitiesArePositiveAndPrecise() {
        assertEquals(new BigDecimal("0.00000001"),SalesService.decimal("0.00000001"));
        for (String text : List.of("-1","1E30","0.000000001","12345678901234567","")) {
            assertThrows(BusinessException.class,()->SalesService.decimal(text));
        }
        var row = orderLine();
        row.quantity = BigDecimal.ZERO;
        assertThrows(BusinessException.class,()->SalesService.calculate(new SalesOrder(),List.of(row)));
    }

    @Test
    void sumRoundedDetailAmountsAndPermitUnpricedLines() {
        var row = orderLine();
        row.quantity = SalesService.decimal("0.00000001");
        row.price = SalesService.decimal("1.005");
        var second = orderLine();
        var doc = new SalesOrder();
        SalesService.calculate(doc,List.of(row,second));
        assertEquals(BigDecimal.ZERO,second.price);
        assertEquals(new BigDecimal("10.00000001"),doc.totalQuantity);
        assertEquals(new BigDecimal("0.0000000101"),doc.totalAmount);
    }

    @Test
    void overflowIsRejectedBeforeInsert() {
        var row = orderLine();
        row.quantity = SalesService.decimal("9999999999999999.99999999");
        row.price = SalesService.decimal("9999999999999999.99999999");
        assertThrows(BusinessException.class,()->SalesService.calculate(new SalesOrder(),List.of(row)));
    }

    @Test
    void approvedAndClosedStatesAreDistinct() {
        assertEquals("APPROVED",SalesService.next("DRAFT","approve"));
        assertEquals("DRAFT",SalesService.next("APPROVED","unapprove"));
        assertEquals("CLOSED",SalesService.next("APPROVED","close"));
        assertEquals("APPROVED",SalesService.next("CLOSED","reopen"));
        assertEquals("VOID",SalesService.next("DRAFT","void"));
        for (String op : SalesService.TRANSITIONS) {
            assertThrows(BusinessException.class,()->SalesService.next("VOID",op));
        }
        assertThrows(BusinessException.class,()->SalesService.next("CLOSED","unapprove"));
        assertThrows(BusinessException.class,()->SalesService.next("APPROVED","void"));
    }

    @Test
    void splitReservationsShareTheSameLimitAndReleaseIsAllowed() {
        var used = Map.of(7L,new BigDecimal("4"));
        var pieces = List.of(allocation("5"),allocation("1"));
        SalesBridge.validate(pieces,List.of(orderLine()),used,true);
        pieces.getLast().quantity = new BigDecimal("1.00000001");
        assertThrows(BusinessException.class,()->SalesBridge.validate(pieces,List.of(orderLine()),used,true));
        SalesBridge.validate(pieces,List.of(orderLine()),used,false);
    }

    @Test
    void sourceCannotBeReusedOrCrossed() {
        var row = allocation("1");
        row.sourceLineId = 10L;
        assertThrows(BusinessException.class,()->SalesBridge.validate(List.of(row),List.of(orderLine()),Map.of(),true));
        row.sourceLineId = null;
        row.skuId = 9L;
        assertThrows(BusinessException.class,()->SalesBridge.validate(List.of(row),List.of(orderLine()),Map.of(),true));
        row.skuId = 8L;
        row.po = "华南";
        assertThrows(BusinessException.class,()->SalesBridge.validate(List.of(row),List.of(orderLine()),Map.of(),true));
    }
}
