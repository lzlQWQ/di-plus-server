package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.otherin;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.otherout;
import static java.math.BigDecimal.ONE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 样衣借还必须沿用库存权限和真实批次守卫，手工单不能替代联动单。 */
class StockSampleTransferTest {
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 使用内存权限源，不借助管理员身份。 */
    private static void grant(String... keys) {
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of(keys));
        RequestUtil.setPermissionSource(() -> permissions);
    }

    @Test
    void forwardPostingNeedsBothAddAndSeparateApprovePostRightsAndLineFields() {
        var service = mock(StockService.class, CALLS_REAL_METHODS);
        doReturn(true).when(service).authorized(eq(otherout), anyString());
        grant("mps:sample:approve", "stock:otherout:query", "stock:otherout:add", "stock:otherout:approve");
        assertThrows(BusinessException.class, () -> service.sampleAccess(otherout, false));
        grant("stock:otherout:query", "stock:otherout:approve", "stock:otherout:post");
        assertThrows(BusinessException.class, () -> service.sampleAccess(otherout, false));
        grant("stock:otherout:query", "stock:otherout:add", "stock:otherout:approve", "stock:otherout:post");
        assertDoesNotThrow(() -> service.sampleAccess(otherout, false));
        doReturn(false).when(service).authorized(otherout, "mpsLineId");
        assertThrows(BusinessException.class, () -> service.sampleAccess(otherout, false));
    }

    @Test
    void reversalUsesOriginalDirectionAndRequiresVoidWithoutRequiringNewCreation() {
        var service = mock(StockService.class, CALLS_REAL_METHODS);
        doReturn(true).when(service).authorized(eq(otherin), anyString());
        grant("stock:otherin:query", "stock:otherin:reverse", "stock:otherout:void");
        assertThrows(BusinessException.class, () -> service.sampleAccess(otherin, true));
        grant("stock:otherin:query", "stock:otherin:reverse", "stock:otherin:void");
        assertDoesNotThrow(() -> service.sampleAccess(otherin, true));
        assertThrows(BusinessException.class, () -> service.sampleAccess(otherin, false));
        assertThrows(BusinessException.class, () -> service.sampleAccess(otherout, true));
    }

    @Test
    void ordinaryStockEditsAndTransitionsCannotChangeOriginatedDocument() {
        var service = mock(StockService.class, CALLS_REAL_METHODS);
        var doc = new StockDocument();
        doc.id = 7L;
        doc.kind = "otherin";
        doc.mpsSampleId = 9L;
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "checkManualEdit", doc));
        for (var action : List.of("reverse", "void", "unapprove", "delete", "stopcode")) {
            assertThrows(BusinessException.class,
                    () -> ReflectionTestUtils.invokeMethod(service, "transitionLocked", otherin, action, doc));
        }
        assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "transitionLocked", otherin, "reverse", doc, 10L));
    }

    @Test
    void manualOtherReceiptCannotSupplyItsOwnMpsLine() {
        var references = mock(StockReferences.class, CALLS_REAL_METHODS);
        var doc = new StockDocument();
        var row = new StockLine();
        assertDoesNotThrow(() -> {
            ReflectionTestUtils.invokeMethod(references, "sampleOwners", otherin, doc, List.of(row));
        });
        row.mpsLineId = 31L;
        assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(references, "sampleOwners", otherin, doc, List.of(row)));
    }

    /** 借出及归还共享同一实际制单配码。 */
    private static MpsSampleEntity sample() {
        var source = new MpsSampleEntity();
        source.setId(9L);
        source.setKind(MpsSampleEntity.LOAN);
        source.setDate(LocalDate.of(2026, 12, 31));
        source.setWarehouseId(12L);
        source.setLotId(15L);
        source.setMpsLineId(31L);
        source.setStyleId(100L);
        source.setSkuId(101L);
        source.setBinId(21L);
        source.setPo("PO-A");
        source.setColor("蓝");
        source.setSize("M");
        source.setQuantity(ONE);
        return source;
    }

    @Test
    void onlyBorrowingReferencesAnExistingLotAndReturnDoesNotAcceptClientMpsLine() {
        var source = sample();
        var loan = StockService.sampleInput(source);
        assertEquals(1, loan.getLines().size());
        assertEquals("15", loan.getLines().getFirst().getValues().get("lotId"));
        assertFalse(loan.getLines().getFirst().getValues().containsKey("skuId"));
        source.setKind(MpsSampleEntity.RETURN);
        assertThrows(BusinessException.class, () -> StockService.sampleInput(source));
        source.setSourceId(8L);
        var input = StockService.sampleInput(source);
        var row = input.getLines().getFirst().getValues();
        assertEquals("12", input.getValues().get("warehouseId"));
        assertEquals("101", row.get("skuId"));
        assertEquals("21", row.get("binId"));
        assertEquals("PO-A", row.get("po"));
        assertFalse(row.containsKey("lotId"));
        assertFalse(row.containsKey("mpsLineId"));
        assertFalse(input.getValues().containsKey("mpsSampleId"));
    }

    @Test
    void kitMustMatchFrozenChildSkuInAdditionToMpsStyleAndColorSize() {
        var line = new MpsLine();
        var lot = new StockLots.Lot();
        lot.mpsLineId = line.id = 1L;
        lot.styleId = line.itemId = 2L;
        lot.color = line.color = "蓝";
        lot.size = line.sizeName = "M";
        lot.skuId = 3L;
        assertTrue(StockReferences.sampleVariant(line, lot));
        line.setItemId = 4L;
        assertFalse(StockReferences.sampleVariant(line, lot));
        line.childSkuId = 9L;
        assertFalse(StockReferences.sampleVariant(line, lot));
        line.childSkuId = 3L;
        assertTrue(StockReferences.sampleVariant(line, lot));
        lot.size = "L";
        assertFalse(StockReferences.sampleVariant(line, lot));
    }

    /** 真实库存行，与样衣单的原款、制单、色码及件数一致。 */
    private static StockLine receipt() {
        var row = new StockLine();
        row.id = 81L;
        row.documentId = 7L;
        row.mpsLineId = 31L;
        row.styleId = 100L;
        row.skuId = 101L;
        row.color = "蓝";
        row.size = "M";
        row.quantity = ONE;
        row.binId = 21L;
        row.po = "PO-A";
        row.batch = "PC-81";
        row.unit = "件";
        return row;
    }

    @Test
    void postingMustBeExactlyOneMatchingInventoryLineWithSameSampleOwner() {
        var source = sample();
        var doc = new StockDocument();
        doc.id = 7L;
        doc.kind = "otherout";
        doc.mpsSampleId = source.getId();
        doc.date = source.getDate();
        doc.warehouseId = source.getWarehouseId();
        var row = receipt();
        row.lotId = 15L;
        assertDoesNotThrow(() -> StockService.verifySampleMovement(source, doc, List.of(row)));
        assertThrows(BusinessException.class, () -> StockService.verifySampleMovement(source, doc, List.of(row, row)));
        doc.mpsSampleId = 10L;
        assertThrows(BusinessException.class, () -> StockService.verifySampleMovement(source, doc, List.of(row)));
        doc.mpsSampleId = source.getId();
        source.setKind(MpsSampleEntity.RETURN);
        source.setSourceId(8L);
        doc.kind = "otherin";
        assertThrows(BusinessException.class, () -> StockService.verifySampleMovement(source, doc, List.of(row)));
        row.lotId = null;
        assertDoesNotThrow(() -> StockService.verifySampleMovement(source, doc, List.of(row)));
        row.mpsLineId = 99L;
        assertThrows(BusinessException.class, () -> StockService.verifySampleMovement(source, doc, List.of(row)));
    }

    @Test
    void linkedReturnCannotReverseReservedOrPreviouslyConsumedInventory() {
        var lots = mock(StockLots.class);
        var lines = mock(StockLineDao.class);
        var supply = mock(SupplyDao.class);
        var engine = new StockEngine(lots, mock(StockDocumentDao.class), lines, supply,
                mock(SnowflakeIdGenerator.class), mock(BizNoUtil.class), mock(StockPeriodGuard.class));
        var doc = new StockDocument();
        doc.id = 7L;
        doc.kind = "otherin";
        doc.warehouseId = 12L;
        doc.mpsSampleId = 9L;
        doc.date = LocalDate.of(2026, 12, 31);
        doc.version = 2;
        var row = receipt();
        var lot = new StockLots.Lot();
        lot.id = row.id;
        lot.warehouseId = doc.warehouseId;
        lot.mpsLineId = row.mpsLineId;
        lot.styleId = row.styleId;
        lot.skuId = row.skuId;
        lot.balance = ONE;
        lot.available = BigDecimal.ZERO;
        when(lots.lock(row.id, doc.id)).thenReturn(lot);
        assertThrows(BusinessException.class, () -> engine.verify(otherin, doc, List.of(row), "reverse"));
        lot.available = ONE;
        when(lines.hasMovement(row.id)).thenReturn(true);
        assertThrows(BusinessException.class, () -> engine.verify(otherin, doc, List.of(row), "reverse"));
        verify(lines).hasMovement(row.id);
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
    }
}
