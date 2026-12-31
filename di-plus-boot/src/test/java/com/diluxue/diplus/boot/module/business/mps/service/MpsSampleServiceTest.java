package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO.Action;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO.Returns;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO.Source;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsSampleVO.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity.*;
import static com.diluxue.diplus.boot.module.business.mps.service.MpsSampleService.*;
import static java.math.BigDecimal.ONE;
import static java.math.BigDecimal.ZERO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 制单样衣账的来源、状态、额度与库存原子性。全部使用内存对象，不写入共享库。 */
class MpsSampleServiceTest {
    /** 已审核借出五件，已归还三件。 */
    private static MpsSampleEntity loan() {
        var row = new MpsSampleEntity();
        row.setId(101L);
        row.setVersion(4);
        row.setNumber("ZY-101");
        row.setKind(LOAN);
        row.setStatus(APPROVED);
        row.setPurpose("INSPECTION");
        row.setInspection("HQ");
        row.setEmployeeId(21L);
        row.setWarehouseId(7L);
        row.setMpsLineId(31L);
        row.setStyleId(32L);
        row.setSkuId(33L);
        row.setLotId(34L);
        row.setBinId(35L);
        row.setPo("B");
        row.setColor("蓝");
        row.setSize("M");
        row.setQuantity(BigDecimal.valueOf(5));
        row.setReturnedQuantity(BigDecimal.valueOf(3));
        row.setStockId(201L);
        row.setStockVersion(2);
        return row;
    }

    /** 仅显式输入本次人员、日期、说明及所选借出单。 */
    private static Returns request() {
        return new Returns(List.of(new Source(101L, 4, null)), LocalDate.of(2026, 12, 31),
                25L, "归还到原仓位", false, null);
    }

    @Test
    void wholeReturnUsesOnlyRemainingAndKeepsSourceDimensionsWithoutCopyingPosting() {
        var source = loan();
        var doc = returning(source, request(), null);
        assertEquals(BigDecimal.valueOf(2), doc.getQuantity());
        assertEquals(RETURN, doc.getKind());
        assertEquals(101L, doc.getSourceId());
        assertEquals(25L, doc.getEmployeeId());
        assertEquals("归还到原仓位", doc.getRemark());
        assertEquals("HQ", doc.getInspection());
        assertEquals(31L, doc.getMpsLineId());
        assertEquals(34L, doc.getLotId());
        assertEquals(35L, doc.getBinId());
        assertNull(doc.getId());
        assertNull(doc.getNumber());
        assertNull(doc.getStockId());
        assertNull(doc.getStockVersion());
        assertNull(doc.getVersion());
        assertEquals(BigDecimal.valueOf(3), source.getReturnedQuantity());
        assertDoesNotThrow(() -> verifyReturn(doc, source, false));
        assertEquals(ONE, returning(source, request(), ONE).getQuantity());
    }

    @Test
    void approvalRechecksLockedRemainingWhenAnotherDraftAlreadyPosted() {
        var source = loan();
        var draft = returning(source, request(), null);
        source.setReturnedQuantity(BigDecimal.valueOf(4));
        assertThrows(BusinessException.class, () -> verifyReturn(draft, source, false));
        source.setReturnedQuantity(source.getQuantity());
        assertThrows(BusinessException.class, () -> returning(source, request(), null));
        assertThrows(BusinessException.class, () -> returning(source, request(), ONE));
    }

    @Test
    void returnCannotReplaceSkuBinOrSourceAndReversalMustBeCovered() {
        var source = loan();
        var doc = returning(source, request(), null);
        doc.setSkuId(50L);
        assertThrows(BusinessException.class, () -> verifyReturn(doc, source, false));
        doc.setSkuId(source.getSkuId());
        doc.setBinId(null);
        assertThrows(BusinessException.class, () -> verifyReturn(doc, source, true));
        doc.setBinId(source.getBinId());
        doc.setSourceId(99L);
        assertThrows(BusinessException.class, () -> verifyReturn(doc, source, false));
        doc.setSourceId(source.getId());
        assertDoesNotThrow(() -> verifyReturn(doc, source, true));
        source.setReturnedQuantity(ONE);
        assertThrows(BusinessException.class, () -> verifyReturn(doc, source, true));
    }

    @Test
    void currentBatchMustMatchMpsLineAndActualProductDimensions() {
        var row = loan();
        var lot = new Lot(34L, "批次", "PC-1", 31L, "制单", 32L, "款", 33L, "规格",
                35L, "库位", "蓝", "M", "B", new BigDecimal("1.5"), 7L, "成品仓");
        assertTrue(sameLot(row, lot));
        row.setMpsLineId(355L);
        assertFalse(sameLot(row, lot));
        row.setMpsLineId(31L);
        row.setSize("S");
        assertFalse(sameLot(row, lot));
        row.setSize("M");
        row.setWarehouseId(8L);
        assertFalse(sameLot(row, lot));
        assertFalse(sameLot(row, null));
    }

    @Test
    void validatesPiecesPurposesAndDistinctBatchKeys() {
        assertDoesNotThrow(() -> whole(new BigDecimal("999999999999")));
        for (var q : List.of(ZERO, ONE.negate(), new BigDecimal("1.5"), BigDecimal.TEN.pow(12))) {
            assertThrows(BusinessException.class, () -> whole(q));
        }
        assertDoesNotThrow(() -> purpose("INSPECTION", null));
        assertDoesNotThrow(() -> purpose("PHOTO", null));
        assertThrows(BusinessException.class, () -> purpose("PHOTO", "HQ"));
        assertThrows(BusinessException.class, () -> purpose("INSPECTION", "OTHER"));
        assertThrows(BusinessException.class, () -> unique(List.of()));
        assertThrows(BusinessException.class, () -> unique(List.of(new Action(1L, 2), new Action(1L, 3))));
        assertThrows(BusinessException.class, () -> unique(Collections.nCopies(6, new Action(1L, 1))));
        assertEquals(List.of(1L, 9L), List.copyOf(unique(List.of(new Action(9L, 3), new Action(1L, 2)))));
    }

    @Test
    void partialStockLinksAndNonApprovedSourcesAreNotAccepted() {
        var row = loan();
        assertThrows(BusinessException.class, () -> state(row, false));
        row.setStockVersion(null);
        assertThrows(BusinessException.class, () -> state(row, true));
        row.setStatus(DRAFT);
        assertThrows(BusinessException.class, () -> state(row, false));
        row.setStockId(null);
        assertThrows(BusinessException.class, () -> returnQuantity(row, ONE));
        row.setKind(RETURN);
        assertThrows(BusinessException.class, () -> state(row, false));
    }

    @Test
    void refusedReversalLeavesPostingAndSourceCounterUntouched() {
        var stock = mock(StockService.class);
        var service = new MpsSampleService(null, null, null, null, stock, null, null, null, null);
        var source = loan();
        var doc = returning(source, request(), ONE);
        doc.setId(102L);
        doc.setStatus(APPROVED);
        doc.setStockId(202L);
        doc.setStockVersion(2);
        doc.setVersion(1);
        when(stock.sampleMovement(102L, 1, true)).thenThrow(new BusinessException("成品批次已被领用"));
        assertThrows(BusinessException.class, () -> service.move(doc, source, true));
        assertEquals(APPROVED, doc.getStatus());
        assertEquals(202L, doc.getStockId());
        assertEquals(2, doc.getStockVersion());
        assertEquals(BigDecimal.valueOf(3), source.getReturnedQuantity());
        verify(stock).sampleMovement(102L, 1, true);
    }

    @Test
    void noPostingCannotBeReportedAsSuccessfulApproval() {
        var stock = mock(StockService.class);
        var service = new MpsSampleService(null, null, null, null, stock, null, null, null, null);
        var source = loan();
        var doc = returning(source, request(), ONE);
        doc.setId(102L);
        doc.setVersion(0);
        doc.setStatus(DRAFT);
        assertThrows(BusinessException.class, () -> service.move(doc, source, false));
        assertEquals(DRAFT, doc.getStatus());
        assertNull(doc.getStockId());
        assertEquals(BigDecimal.valueOf(3), source.getReturnedQuantity());
        verify(stock).sampleMovement(102L, 0, false);
    }
}
