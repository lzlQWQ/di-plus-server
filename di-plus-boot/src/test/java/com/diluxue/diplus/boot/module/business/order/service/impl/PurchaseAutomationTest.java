package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static org.junit.jupiter.api.Assertions.*;

class PurchaseAutomationTest {
    /** 手工转单不自动取得自动执行权，面辅两类也不能互用。 */
    @Test
    void automaticTransferRequiresSeparateGrant() {
        for (var kind : List.of(FABRIC_REQUISITION, ACCESSORY_REQUISITION)) {
            var prefix = PurchaseAutomation.prefix(kind);
            var grants = new java.util.HashSet<>(List.of(prefix + "query", prefix + "approve", prefix + "transfer"));
            assertFalse(PurchaseAutomation.canGenerate(kind, grants::contains));
            grants.add(prefix + "autoPurchase");
            assertTrue(PurchaseAutomation.canGenerate(kind, grants::contains));
            assertFalse(PurchaseAutomation.canGenerate(kind.accessory() ? FABRIC_REQUISITION : ACCESSORY_REQUISITION, grants::contains));
            grants.remove(prefix + "transfer");
            assertFalse(PurchaseAutomation.canGenerate(kind, grants::contains));
        }
    }

    /** 角色只能看到高价报价时拒绝审核，不能让收缩数据范围提高允许单价。 */
    @Test
    void partialRoleCannotDiscardLowerQuote() {
        assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,
                () -> PurchaseReview.requireCompleteQuotes(1, 2));
        assertDoesNotThrow(() -> PurchaseReview.requireCompleteQuotes(2, 2));
        assertDoesNotThrow(() -> PurchaseReview.requireCompleteQuotes(0, 0));
    }
    /** 采购草稿创建后再走审核异常，必须把生产来源、申购及线程入口上下文原样恢复。 */
    @Test
    void nestedPurchaseFailureRestoresContext() {
        var original = OrderKind.current();
        PRODUCTION_ORDER.withTarget(() -> {
            assertThrows(IllegalStateException.class, () -> ACCESSORY_REQUISITION.withTarget(() -> {
                assertEquals(ACCESSORY_REQUISITION, OrderKind.current());
                return ACCESSORY_PURCHASE.withTarget(() -> {
                    assertEquals(ACCESSORY_PURCHASE, OrderKind.current());
                    throw new IllegalStateException("审批失败");
                });
            }));
            assertEquals(PRODUCTION_ORDER, OrderKind.current());
            return null;
        });
        assertSame(original, OrderKind.current());
    }

    /** 小数余量正边界以及单据单独勾选的优先级。 */
    @Test
    void strictRemainderAndDisabledCompanyThreshold() {
        var threshold = new BigDecimal("1.0000");
        assertFalse(PurchaseReview.closeable(BigDecimal.ONE, threshold, false));
        assertFalse(PurchaseReview.closeable(BigDecimal.TEN, threshold, false));
        assertFalse(PurchaseReview.closeable(BigDecimal.ZERO, threshold, true));
        assertFalse(PurchaseReview.closeable(BigDecimal.ONE, BigDecimal.ZERO, false));
        assertTrue(PurchaseReview.closeable(new BigDecimal("0.99999999"), threshold, false));
        assertTrue(PurchaseReview.closeable(BigDecimal.TEN, BigDecimal.ZERO, true));
    }

    /** 只有正数用料价或成本价生效。禁止以浮点误差放行超价。 */
    @Test
    void positiveLimitAndExactDecimals() {
        var price = new BigDecimal("1.00000001");
        assertTrue(PurchaseReview.exceeds(price, BigDecimal.ONE));
        assertFalse(PurchaseReview.exceeds(price, new BigDecimal("1.000000010")));
        assertFalse(PurchaseReview.exceeds(price, null));
        assertFalse(PurchaseReview.exceeds(price, BigDecimal.ZERO));
        assertFalse(PurchaseReview.exceeds(null, BigDecimal.ONE));
    }

    /** 同款不同订单或规格不串价。订单报价优先，其次款号。缺少报价的款号按零控制。 */
    @Test
    void productionQuoteBeforeStyleWithExactSpec() {
        var key = new PurchaseReview.QuoteKey(1L, "A");
        var other = new PurchaseReview.QuoteKey(1L, "B");
        var docs = List.of(quote(1L, 8L, 15L), quote(2L, 8L, 15L), quote(3L, 8L, null));
        var values = Map.of(1L, Map.of(key, BigDecimal.TEN), 2L, Map.of(key, BigDecimal.valueOf(8)),
                3L, Map.of(key, BigDecimal.ONE, other, BigDecimal.ONE));
        assertEquals(BigDecimal.valueOf(8), PurchaseReview.quoteLimit(15L,8L,key,docs,values));
        assertNull(PurchaseReview.quoteLimit(15L,8L,other,docs,values));
        assertEquals(BigDecimal.ONE, PurchaseReview.quoteLimit(20L,8L,key,docs,values));
        assertEquals(BigDecimal.ZERO, PurchaseReview.quoteLimit(20L,8L,other,docs,values));
        assertEquals(BigDecimal.ZERO, PurchaseReview.quoteLimit(20L,9L,key,docs,values));
    }

    private static SampleDocument quote(Long id, Long style, Long production) {
        var doc = new SampleDocument();
        doc.id = id;
        doc.styleId = style;
        doc.productionOrderId = production;
        return doc;
    }
}
