package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.DemandShares;
import java.util.List;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DemandLedgerTest {
    /** 调整待批时先尝试新增、恢复、增量或改订单 -> 均拒绝 -> 等量及减量不能增加任何一个尺码。 */
    @Test
    void pendingProductionAllowsOnlyPriorClaimWithoutIncreasingAnySize() {
        // 订单原先两码分别占用九件和一件。
        var old = new OrderLineEntity();
        old.setSourceOrderId(10L);
        old.setSourceBomId(20L);
        old.setSourceLineIds(List.of("31", "32"));
        old.setQuantity(n("10"));
        old.setDemandShares(new DemandShares(Map.of("31", "9", "32", "1")));
        // 若按当前剩余额度重分配，第二个尺码会被放大。
        var free = new LinkedHashMap<String, BigDecimal>();
        free.put("31", n("9"));
        free.put("32", n("99"));
        var next = new OrderLineEntity();
        next.setSourceOrderId(10L);
        next.setSourceBomId(20L);
        next.setSourceLineIds(List.of("31", "32"));
        next.setQuantity(n("10.00000001"));
        // 新增、恢复及增量不能绕过调整待批。
        assertThrows(BusinessException.class, () -> DemandLedger.limitPendingClaim(null, next, false, free));
        assertThrows(BusinessException.class, () -> DemandLedger.limitPendingClaim(old, next, false, free));
        next.setQuantity(n("10"));
        assertThrows(BusinessException.class, () -> DemandLedger.limitPendingClaim(old, next, true, free));
        next.setSourceOrderId(11L);
        assertThrows(BusinessException.class, () -> DemandLedger.limitPendingClaim(old, next, false, free));
        // 相同来源可以原样保留；减少时只能在原来的两个上限内分配。
        next.setSourceOrderId(10L);
        DemandLedger.limitPendingClaim(old, next, false, free);
        assertEquals(n("1"), free.get("32"));
        next.setQuantity(n("8"));
        DemandLedger.limitPendingClaim(old, next, false, free);
        var shares = DemandLedger.split(next.getQuantity(), free);
        assertTrue(n(shares.get("32")).compareTo(n("1")) <= 0);
        assertEquals(0, n(shares.get("31")).add(n(shares.get("32"))).compareTo(n("8")));
    }
    private static BigDecimal n(String value) {
        return new BigDecimal(value);
    }

    @Test
    void smallestUnitAndLargeQuantitiesBalanceExactly() {
        var limits = new LinkedHashMap<String,BigDecimal>();
        limits.put("21",n("0"));
        limits.put("22",n("100"));
        limits.put("23",n("100"));
        limits.put("24",n("100"));
        for (var qty : new String[]{"0.00000001","1","100.33333333","300"}) {
            var shares = DemandLedger.split(n(qty),limits);
            var sum = shares.portions().values().stream().map(BigDecimal::new).reduce(BigDecimal.ZERO,BigDecimal::add);
            assertEquals(0,n(qty).compareTo(sum));
            shares.forEach((key,value) -> assertTrue(n(value).compareTo(limits.get(key)) <= 0));
        }
        assertThrows(BusinessException.class, () -> DemandLedger.split(n("300.00000001"),limits));
    }

    @Test
    void partialTransferOnlyMovesOwnership() {
        var totals = new DemandLedger.Balances();
        var row = new OrderLineEntity();
        row.setSourceBomId(100L);
        var key = new DemandLedger.Key(100L,"11");
        row.setDemandShares(DemandLedger.split(n("50"),Map.of("11",n("61.8"))));
        totals.apply(row,true,true);
        row.setRequisitionLineId(20L);
        row.setDemandShares(DemandLedger.split(n("20"),Map.of("11",n("50"))));
        totals.apply(row,false,true);
        assertEquals(0,n("50").compareTo(totals.occupied(key)));
        assertEquals(0,n("30").compareTo(totals.pending.get(key)));
        var closed = new DemandLedger.Balances();
        closed.apply(row,false,false);
        assertEquals(0,n("20").compareTo(closed.occupied(key)));
    }
}
