package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 验证跨仓调拨与领料配库共享的精度、需求与可用量约束。 */
class NoticeAllotTest {
    private static NoticeLine line(long id, String quantity) {
        var row = new NoticeLine();
        row.id = id;
        row.bomId = id;
        row.styleLineId = 1L;
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    private static NoticeDocument draft() {
        var doc = new NoticeDocument();
        doc.sourceType = "plan";
        doc.sourceId = 1L;
        doc.warehouseId = 10L;
        doc.lines = List.of(line(1, "3"), line(2, "4"));
        return doc;
    }

    private static NoticeSource.Source source() {
        var demand = new NoticeSource.Demand("1/1/1", "生产需求", 5L, "棉", "A", "蓝", "米", BigDecimal.TEN);
        return new NoticeSource.Source("订单", null, Map.of("1/1/1", demand, "1/2/1", demand));
    }

    private static SupplyRecord lot(long id, long warehouse, int day) {
        var lot = new SupplyRecord();
        lot.id = id;
        lot.warehouseId = warehouse;
        lot.materialId = 5L;
        lot.color = "蓝";
        lot.spec = "A";
        lot.unit = "米";
        lot.bizDate = LocalDate.of(2026, 12, day);
        return lot;
    }

    @Test
    void onlyDraftRemainsDraft() {
        assertEquals("DRAFT", NoticeService.next("DRAFT", "autoAllot"));
        for (var status : List.of("APPROVED", "ALLOCATED", "TRANSFERRED", "VOID")) {
            assertThrows(RuntimeException.class, () -> NoticeService.next(status, "autoAllot"));
        }
    }

    @Test
    void deductLocalThenLeftoversThenEarlierStockAndCombineSharedBatches() {
        var lots = Map.of(1L, lot(1, 10, 28), 2L, lot(2, 20, 27), 3L, lot(3, 30, 24), 4L, lot(4, 30, 23));
        var free = new HashMap<>(Map.of(1L, BigDecimal.ONE, 2L, BigDecimal.valueOf(4),
                3L, BigDecimal.TEN, 4L, BigDecimal.TEN));
        var plan = NoticeAllot.plan(draft(), source(), lots, free, Set.of(20L), NoticeStock::matches);
        assertEquals(Map.of(20L, Map.of(2L, BigDecimal.valueOf(4)), 30L, Map.of(4L, BigDecimal.valueOf(2))), plan);
        assertEquals(BigDecimal.ZERO, free.get(1L));
        assertEquals(BigDecimal.TEN, free.get(3L));
    }

    @Test
    void rejectShortageInsteadOfRoundingOrTakingWrongColor() {
        var wrong = lot(3, 30, 20);
        wrong.color = "红";
        var lots = Map.of(1L, lot(1, 10, 28), 2L, lot(2, 20, 27), 3L, wrong);
        var free = new HashMap<>(Map.of(1L, BigDecimal.ONE, 2L, new BigDecimal("5.9999999999"), 3L, BigDecimal.TEN));
        assertThrows(RuntimeException.class, () -> NoticeAllot.plan(draft(), source(), lots, free, Set.of(), NoticeStock::matches));
    }

    @Test
    void legacyColorFallbackRemainsLocalBecauseInternalReceiptsLosePurchaseReference() {
        var legacy = lot(2, 20, 27);
        legacy.color = "蓝色旧名";
        var local = lot(1, 10, 28);
        local.color = "蓝色旧名";
        var lots = Map.of(1L, local, 2L, legacy, 3L, lot(3, 30, 25));
        var free = new HashMap<>(Map.of(1L, BigDecimal.ONE, 2L, BigDecimal.TEN, 3L, BigDecimal.TEN));
        var plan = NoticeAllot.plan(draft(), source(), lots, free, Set.of(20L), (demand, row) -> true);
        assertEquals(Map.of(30L, Map.of(3L, BigDecimal.valueOf(6))), plan);
        assertEquals(BigDecimal.TEN, free.get(2L));
    }

    @Test
    void localStockEnoughDoesNotCreateEmptyTransfer() {
        var lots = Map.of(1L, lot(1, 10, 28), 2L, lot(2, 20, 27));
        var free = new HashMap<>(Map.of(1L, BigDecimal.TEN, 2L, BigDecimal.TEN));
        assertThrows(RuntimeException.class, () -> NoticeAllot.plan(draft(), source(), lots, free, Set.of(20L), NoticeStock::matches));
        assertEquals(BigDecimal.TEN, free.get(2L));
    }
}
