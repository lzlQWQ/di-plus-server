package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DemandLedgerTest {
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
