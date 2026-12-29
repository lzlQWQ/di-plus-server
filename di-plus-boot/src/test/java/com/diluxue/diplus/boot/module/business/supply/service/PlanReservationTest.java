package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.ReservationBatchDTO;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 自动抵扣与手工转单使用相同的单位、规格、颜色和在途口径。 */
class PlanReservationTest {
    @Test
    void manualTransfersNeverAutoApproveAndUseTheOriginalLotAndBin() {
        var stock = mock(StockService.class);
        var documents = mock(StockDocumentDao.class);
        var automation = mock(AutomationService.class);
        var hold = transferHold();
        new ReservationAllot(stock, documents, automation).create(hold, false);
        verify(stock).createReservationTransfer(argThat(input ->
                input.getValues().get("warehouseId").equals("3") && input.getValues().get("targetWarehouseId").equals("3")
                        && input.getLines().size() == 1 && input.getLines().getFirst().getValues().equals(java.util.Map.of(
                                "lotId", "77", "targetBinId", "34", "quantity", "4.5"))), eq(hold.id));
        verifyNoMoreInteractions(stock);
        verifyNoInteractions(documents, automation);
    }

    @Test
    void automaticApprovalAndPostingUseLatestVersionsAndReleaseUsesStoredStatus() {
        var stock = mock(StockService.class);
        var documents = mock(StockDocumentDao.class);
        var automation = mock(AutomationService.class);
        var allot = new ReservationAllot(stock, documents, automation);
        var hold = transferHold();
        when(automation.get(ReservationPolicies.APPROVE)).thenReturn(true);
        when(automation.get(ReservationPolicies.POST)).thenReturn(true);
        var draft = linked(hold.id, 0, "DRAFT");
        var approved = linked(hold.id, 1, "APPROVED");
        var posted = linked(hold.id, 2, "POSTED");
        when(documents.selectById(hold.id)).thenReturn(draft, approved, posted);
        allot.create(hold, true);
        reset(automation);
        allot.release(hold.id);
        var order = inOrder(stock);
        order.verify(stock).createReservationTransfer(any(), eq(hold.id));
        order.verify(stock).transition(StockKind.transfer, "approve", new StockUpdateDTO.Transition(hold.id, 0));
        order.verify(stock).transition(StockKind.transfer, "post", new StockUpdateDTO.Transition(hold.id, 1));
        order.verify(stock).transition(StockKind.transfer, "reverse", new StockUpdateDTO.Transition(hold.id, 2));
        verifyNoInteractions(automation);
        when(documents.selectById(hold.id)).thenReturn(approved);
        allot.release(hold.id);
        verify(stock).transition(StockKind.transfer, "void", new StockUpdateDTO.Transition(hold.id, 1));
    }

    /** 冲销入库不能代替调拨作废或冲销接口授权，状态和版本来自同一份原单。 */
    @Test
    void inboundReleaseRequiresTheActualDownstreamRouteBeforeAnyStockChange() {
        for (var status : List.of("DRAFT", "APPROVED", "POSTED")) {
            var stock = mock(StockService.class);
            var documents = mock(StockDocumentDao.class);
            var allot = new ReservationAllot(stock, documents, mock(AutomationService.class));
            when(documents.selectById(81L)).thenReturn(linked(81L, 7, status));
            String route = "POST /openapi/stock/transfer/transitions/" + ("POSTED".equals(status) ? "reverse" : "void");
            try (var routes = mockStatic(RequestUtil.class)) {
                routes.when(() -> RequestUtil.requireOpenRoute(route)).thenThrow(new BusinessException("未授权调拨操作"));
                assertThrows(BusinessException.class, () -> allot.release(81L));
                routes.verify(() -> RequestUtil.requireOpenRoute(route));
            }
            verify(documents).selectById(81L);
            verifyNoInteractions(stock);
        }
    }

    private SupplyRecord transferHold() {
        var hold = row("Hold", "4.5");
        hold.id = 81L;
        hold.bizDate = java.time.LocalDate.of(2026, 12, 29);
        hold.sourceId = 77L;
        hold.warehouseId = 3L;
        hold.binId = 34L;
        return hold;
    }

    private StockDocument linked(Long id, int version, String status) {
        var doc = new StockDocument();
        doc.reservationHoldId = id;
        doc.version = version;
        doc.status = status;
        return doc;
    }

    @Test
    void postedReservationHasOnePositiveEventAndReversalCompensatesWithoutInventoryMovement() {
        var qty = new BigDecimal("3.125");
        for (var action : List.of("reserveAllot", "transitAllot", "approve", "reverse", "void")) {
            var event = java.util.Map.<String, Object>of("time", "2026-12-29", "action", action);
            assertFalse(SupplyService.reservationHistory(event, null).containsKey("allotDelta"));
            var record = SupplyService.reservationHistory(event, qty);
            assertFalse(record.containsKey("delta"));
            if (action.equals("approve")) assertFalse(record.containsKey("allotDelta"));
            else assertEquals(action.equals("reverse") || action.equals("void") ? "-3.125" : "3.125", record.get("allotDelta"));
        }
    }

    @Test
    void transitAllotHonorsPostedLotCapacityEarlierConversionsAndIssuedQuantity() {
        var first = row("Transit", "8");
        first.id = 1L;
        first.status = "APPROVED";
        var later = row("Transit", "9");
        later.id = 2L;
        later.status = "APPROVED";
        var draft = row("Transit", "3");
        draft.id = 3L;
        draft.status = "DRAFT";
        var moved = row("Hold", "3");
        moved.reservationId = first.id;
        var issued = row("Issue", "2");
        issued.reservationId = first.id;
        var pool = List.of(later, draft, first, moved, issued);
        var plan = SupplyService.inboundPortions(pool, BigDecimal.valueOf(5));
        assertEquals(List.of(1L, 2L), List.copyOf(plan.keySet()));
        assertEquals(BigDecimal.valueOf(3), plan.get(1L));
        assertEquals(BigDecimal.valueOf(2), plan.get(2L));
        assertTrue(SupplyService.inboundPortions(pool, BigDecimal.ZERO).isEmpty());
        assertEquals(BigDecimal.valueOf(9), SupplyService.inboundPortions(pool, BigDecimal.valueOf(100)).get(2L));
    }

    @Test
    void transferShiftsOrderOwnershipWithoutDoubleStockOrTransitClaim() {
        var service = mock(SupplyService.class, CALLS_REAL_METHODS);
        var dao = mock(com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao.class);
        ReflectionTestUtils.setField(service, "dao", dao);
        var original = row("Transit", "7");
        original.id = 51L;
        var lot = row("Inbound", "10");
        lot.id = 60L;
        lot.purchaseId = 9L;
        lot.status = "POSTED";
        lot.beforeSupply = BigDecimal.TEN;
        var target = row("Hold", "4");
        target.id = 62L;
        target.sourceId = lot.id;
        target.reservationId = original.id;
        when(dao.purchasePool(9L, null, null)).thenReturn(List.of(original, lot, target));
        assertEquals(new SupplyService.LotCapacity(BigDecimal.valueOf(3), BigDecimal.valueOf(3)),
                service.reserved(lot, null, null, null));
        // 反拨时释放目标四米，原在途恢复七米。批次剩余仍是三米。
        assertEquals(new SupplyService.LotCapacity(BigDecimal.valueOf(3), BigDecimal.valueOf(7)),
                service.reserved(lot, target.id, null, null));
        original.kind = "Hold";
        original.sourceId = lot.id;
        assertEquals(BigDecimal.valueOf(3), service.availableForStock(lot, null));
    }

    @Test
    void reservationActionsRejectOtherDocumentsActionsDuplicateIdsInvalidVersionsAndLargeBatches() {
        var first = new ReservationBatchDTO.Row(3L, 0);
        var second = new ReservationBatchDTO.Row(2L, 1);
        var rows = List.of(first, second);
        for (var kind : List.of(SupplyKind.Hold, SupplyKind.Transit)) {
            for (var action : List.of("approve", "void", "reverse")) {
                SupplyService.checkReservationBatch(kind, action, rows);
            }
            assertThrows(BusinessException.class, () -> SupplyService.checkReservationBatch(kind, "post", rows));
            assertThrows(BusinessException.class, () -> SupplyService.checkReservationBatch(kind, "approve", List.of()));
            assertThrows(BusinessException.class, () -> SupplyService.checkReservationBatch(kind, "void",
                    List.of(first, new ReservationBatchDTO.Row(3L, 1))));
            assertThrows(BusinessException.class, () -> SupplyService.checkReservationBatch(kind, "reverse",
                    List.of(new ReservationBatchDTO.Row(5L, -1))));
            assertThrows(BusinessException.class, () -> SupplyService.checkReservationBatch(kind, "approve",
                    java.util.stream.LongStream.rangeClosed(1, 51).mapToObj(id -> new ReservationBatchDTO.Row(id, 0)).toList()));
        }
        assertThrows(BusinessException.class, () -> SupplyService.checkReservationBatch(SupplyKind.Issue, "approve", rows));
    }

    @Test
    void reservationActionsLockInStableOrderAndReturnOriginalOrderWithoutWritableFields() {
        var service = mock(SupplyService.class, CALLS_REAL_METHODS);
        var batch = new ReservationBatchDTO(List.of(new ReservationBatchDTO.Row(17L, 0), new ReservationBatchDTO.Row(6L, 1)));
        doReturn("6", "17").when(service).execute(eq(SupplyKind.Hold), eq("void"), any());
        assertEquals(List.of("17", "6"), service.transitionReservations(SupplyKind.Hold, "void", batch));
        var order = inOrder(service);
        order.verify(service).execute(SupplyKind.Hold, "void", new SupplyService.Command(6L, 1, null, null));
        order.verify(service).execute(SupplyKind.Hold, "void", new SupplyService.Command(17L, 0, null, null));
    }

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
    void partialInboundDeductsOnlyThePortionOfTransitNotCoveredByPhysicalLots() {
        var service = mock(SupplyService.class, CALLS_REAL_METHODS);
        var lots = mock(StockLotDao.class);
        ReflectionTestUtils.setField(service, "reservationLots", lots);
        var purchase = new OrderLineEntity();
        purchase.setId(18L);
        purchase.setQuantity(BigDecimal.TEN);
        var inbound = row("Inbound", "4");
        var docs = List.of(row("Receipt", "4"), row("Transit", "6"), inbound);
        // 收货但未入库时，全部在途仍待转入实存。
        inbound.status = "APPROVED";
        assertEquals(BigDecimal.ZERO, service.freeTransit(purchase, docs));
        verifyNoInteractions(lots);
        // 收货四米已过账、六米预留中四米已落批次，可再预留四米。
        inbound.status = "POSTED";
        when(lots.pendingTransit(List.of(18L))).thenReturn(List.of(row("Transit", "2")));
        assertEquals(BigDecimal.valueOf(4), service.freeTransit(purchase, docs));
        // 前批另被占用两米，同一采购行的待转在途增至四米。
        when(lots.pendingTransit(List.of(18L))).thenReturn(List.of(row("Transit", "4")));
        assertEquals(BigDecimal.valueOf(2), service.freeTransit(purchase, docs));
        // 即使盘盈足够承接六米，原采购只能再预留四米。
        when(lots.pendingTransit(List.of(18L))).thenReturn(List.of(row("Transit", "0")));
        assertEquals(BigDecimal.valueOf(4), service.freeTransit(purchase, docs));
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
