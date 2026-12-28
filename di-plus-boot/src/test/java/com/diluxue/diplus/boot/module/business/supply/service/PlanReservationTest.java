package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 自动抵扣与手工转单使用相同的单位、规格、颜色和在途口径。 */
class PlanReservationTest {
    @Test
    void crossWarehouseReservationRequiresFieldAndOperationScopeWhileUnassignedHistoryIsAllowed() {
        var service = mock(SupplyService.class, CALLS_REAL_METHODS);
        var fields = mock(FieldAccess.class);
        var warehouses = mock(StockReferences.class);
        ReflectionTestUtils.setField(service, "fields", fields);
        ReflectionTestUtils.setField(service, "transitWarehouses", warehouses);
        var purchase = new TradeOrderEntity();
        purchase.setKind("FABRIC_PURCHASE");
        service.requireTransitWarehouse(purchase);
        verifyNoInteractions(warehouses);
        purchase.setWarehouse("B");
        assertThrows(BusinessException.class, () -> service.requireTransitWarehouse(purchase));
        when(fields.canView("fabricPurchase", "warehouse")).thenReturn(true);
        doThrow(BusinessException.class).when(warehouses).requirePurchaseWarehouse("B");
        assertThrows(BusinessException.class, () -> service.requireTransitWarehouse(purchase));
        purchase.setWarehouse("A");
        service.requireTransitWarehouse(purchase);
        verify(warehouses).requirePurchaseWarehouse("A");
    }

    @Test
    void inTransitExcludesReceiptsAndReservationsButNotDeliveryNotices() {
        var line = new OrderLineEntity();
        line.setQuantity(BigDecimal.TEN);
        var claims = List.of(row("Transit", "1.5"), row("Receipt", "4.5"), row("FabricDelivery", "5"));
        assertEquals(new BigDecimal("4.0"), SupplyService.transitRemaining(line, claims));
        line.setQuantity(BigDecimal.ONE);
        assertEquals(BigDecimal.ZERO, SupplyService.transitRemaining(line, claims));
    }

    @Test
    void colorNameFallbackRequiresMissingPurchaseColorCodeAndExactDimensions() {
        var line = new MaterialPlanLineVO();
        line.setItemId(91L);
        line.setColorCode("NV");
        line.setColor("藏青");
        line.setUnitName("米");
        line.setSpec("150cm");
        var lot = row("Inbound", "20");
        lot.materialId = 91L;
        lot.color = "藏青";
        lot.unit = "米";
        lot.spec = "150cm";
        var purchase = new OrderLineEntity();
        purchase.setColor("藏青");
        assertTrue(SupplyService.matchesPlan(line, lot, purchase));
        assertFalse(SupplyService.matchesPlan(line, lot, null));
        purchase.setColorCode("OTHER");
        assertFalse(SupplyService.matchesPlan(line, lot, purchase));
        lot.color = "NV";
        assertTrue(SupplyService.matchesPlan(line, lot, null));
        lot.spec = "120cm";
        assertFalse(SupplyService.matchesPlan(line, lot, null));
        lot.spec = "150cm";
        lot.unit = "码";
        assertFalse(SupplyService.matchesPlan(line, lot, null));
    }

    private SupplyRecord row(String kind, String amount) {
        var row = new SupplyRecord();
        row.kind = kind;
        row.quantity = new BigDecimal(amount);
        return row;
    }
}
