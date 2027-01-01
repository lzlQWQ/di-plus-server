package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeSourceDao;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.DemandShares;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import java.util.Set;
import static org.mockito.Mockito.*;
import java.util.List;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DemandLedgerTest {
    /** 一张制单仍需制单服务核权。两张、调价或任一实际计划占用均不得进入同步分支。 */
    @Test
    void salesQuantitySelectsOneCandidateAndKeepsAllMaterialOccupancyGuards() {
        if (TableInfoHelper.getTableInfo(MpsOrder.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "mps"), MpsOrder.class);
        }
        var headers = mock(TradeOrderDao.class);
        var mps = mock(MpsOrderDao.class);
        var notices = mock(NoticeSourceDao.class);
        var ledger = spy(new DemandLedger(mock(SupplyDao.class), mock(CooperationDocumentDao.class), null,
                headers, null, null, null, null, null, null, mps));
        ReflectionTestUtils.setField(ledger, "tasks", mock(OrderTaskDao.class));
        ReflectionTestUtils.setField(ledger, "sampleDocuments", mock(SampleDocumentDao.class));
        ReflectionTestUtils.setField(ledger, "noticeDocuments", mock(NoticeDao.class));
        ReflectionTestUtils.setField(ledger, "noticeSources", notices);
        var owner = new TradeOrderEntity();
        owner.setId(7L);
        owner.setStatus("APPROVED");
        var draft = new MpsOrder();
        draft.id = 51L;
        draft.version = 2;
        var usage = new DemandLedger.Balances();
        var key = new DemandLedger.Key(23L, "31");
        doReturn(List.of(owner)).when(ledger).lockHeaders(Set.of(7L), OrderKind.PRODUCTION_ORDER);
        doReturn(usage).when(ledger).balances(Set.of(7L), null, true);
        when(headers.materialProcessingClaim(7L, null)).thenReturn(null);
        OrderKind.PRODUCTION_ORDER.withTarget(() -> {
            assertNull(ledger.guardSalesQuantity(owner, List.of()));
            when(mps.selectList(any())).thenReturn(List.of(draft, new MpsOrder()));
            assertThrows(BusinessException.class, () -> ledger.guardSalesQuantity(owner, List.of()));
            when(mps.selectList(any())).thenReturn(List.of(draft));
            // 原价、撤回、普通改动仍走旧保护，不能因为只剩一张草稿就放行。
            assertThrows(BusinessException.class, () -> ledger.guard(owner, List.of()));
            assertThrows(BusinessException.class, () -> ledger.guard(owner, List.of(), true));
            assertSame(draft, ledger.guardSalesQuantity(owner, List.of()));
            verify(mps, atLeastOnce()).selectList(argThat(q -> q.getCustomSqlSegment().endsWith("LIMIT 2 FOR UPDATE")));
            for (var occupied : List.of(usage.pending, usage.purchased, usage.offsets, usage.issued)) {
                occupied.put(key, BigDecimal.ONE);
                assertThrows(BusinessException.class, () -> ledger.guardSalesQuantity(owner, List.of()));
                occupied.clear();
            }
            when(notices.pendingIssues(7L)).thenReturn(List.of(new NoticeLine()), List.of());
            assertThrows(BusinessException.class, () -> ledger.guardSalesQuantity(owner, List.of()));
            when(headers.materialProcessingClaim(7L, null)).thenReturn(1, (Integer) null);
            assertThrows(BusinessException.class, () -> ledger.guardSalesQuantity(owner, List.of()));
            when(headers.hasPhysical(7L, "OrderColor")).thenReturn(true, false);
            assertThrows(BusinessException.class, () -> ledger.guardSalesQuantity(owner, List.of()));
            assertSame(draft, ledger.guardSalesQuantity(owner, List.of()));
            return null;
        });
    }

    /** 10 米需求已审 8 米、草稿 1.5 米。计划剩 0.5 米，按 1 米阈值审核时实际还剩 2 米。 */
    @Test
    void draftDoesNotTriggerEarlyClosure() {
        var config = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(config, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(config, OrderLineEntity.class);
        var headers = mock(TradeOrderDao.class);
        var lines = mock(OrderLineDao.class);
        var ledger = new DemandLedger(mock(SupplyDao.class), null, null, headers, lines, null, null, null, null, null, null);
        var approved = new TradeOrderEntity();
        approved.setId(81L);
        approved.setKind("FABRIC_PURCHASE");
        approved.setStatus("APPROVED");
        var draft = new TradeOrderEntity();
        draft.setId(82L);
        draft.setKind("FABRIC_PURCHASE");
        draft.setStatus("DRAFT");
        var first = new OrderLineEntity();
        first.setOrderId(81L);
        first.setSourceBomId(64L);
        first.setDemandShares(DemandLedger.split(n("8"), Map.of("21", n("10"))));
        var second = new OrderLineEntity();
        second.setOrderId(82L);
        second.setSourceBomId(64L);
        second.setDemandShares(DemandLedger.split(n("1.5"), Map.of("21", n("10"))));
        when(lines.selectList(any())).thenReturn(List.of(first,second));
        doAnswer(call -> {
            LambdaQueryWrapper<TradeOrderEntity> query = call.getArgument(0);
            query.getSqlSegment();
            var values = query.getParamNameValuePairs().values();
            assertTrue(values.contains("CANCELLED"));
            return values.containsAll(List.of("APPROVED","FINANCED","CLOSED")) ? List.of(approved) : List.of(approved,draft);
        }).when(headers).selectList(any());
        var key = new DemandLedger.Key(64L,"21");
        assertEquals(0, n("9.5").compareTo(ledger.balances(Set.of(74L),null,true).occupied(key)));
        var remaining = n("10").subtract(ledger.balances(Set.of(74L),null,true,true).occupied(key));
        assertEquals(0, n("2").compareTo(remaining));
        assertFalse(PurchaseReview.closeable(remaining, BigDecimal.ONE, false));
    }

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
