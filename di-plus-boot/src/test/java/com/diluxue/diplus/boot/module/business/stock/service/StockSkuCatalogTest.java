package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 按规格分账与未知来源兼容。
 * @author DiPlus
 * @since 2026/12/28
 */
class StockSkuCatalogTest {
    @Test
    void scanDistinguishesBrandsAndNeverGuessesLegacyStock() {
        Map<String, Object> old = Map.of("styleId", "99", "color", "蓝", "size", "M");
        assertTrue(StockReferences.matchesScan(old, 7L, true, 99L, "蓝", "M"));
        assertFalse(StockReferences.matchesScan(old, 7L, false, 99L, "蓝", "M"));
        assertTrue(StockReferences.matchesScan(Map.of("skuId", "7"), 7L, false, 99L, "蓝", "M"));
        assertFalse(StockReferences.matchesScan(Map.of("skuId", "8"), 7L, true, 99L, "蓝", "M"));
    }

    @Test
    void outboundLabelsRespectLedgerColumnPermissions() {
        var fields = org.mockito.Mockito.mock(com.diluxue.diplus.base.common.permission.FieldAccess.class);
        var refs = new StockReferences(fields, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null);
        var entry = new StockSkuCatalog.Entry(7L, 99L, "品牌", "A", "子款", "蓝", "M");
        assertEquals("蓝 · M", refs.skuLabel(StockKind.sale, entry));
        org.mockito.Mockito.when(fields.canView("stockFinished", "subItemName")).thenReturn(true);
        assertEquals("子款 · 蓝 · M", refs.skuLabel(StockKind.sale, entry));
    }

    @Test
    void validatesStyleAndEnteredDimensionsBeforePosting() {
        var entry = new StockSkuCatalog.Entry(7L, 99L, "品牌", "A", null, "蓝", "M");
        var allowed = Map.of(7L, entry);
        assertEquals("品牌 · A · 蓝 · M", entry.label());
        StockSkuCatalog.verify(allowed, 7L, 99L, "蓝", "M");
        StockSkuCatalog.verify(allowed, 7L, 99L, null, null);
        assertThrows(BusinessException.class, () -> StockSkuCatalog.verify(allowed, 7L, 88L, "蓝", "M"));
        assertThrows(BusinessException.class, () -> StockSkuCatalog.verify(allowed, 7L, 99L, "红", "M"));
        assertThrows(BusinessException.class, () -> StockSkuCatalog.verify(allowed, 7L, 99L, "蓝", "S"));
        assertThrows(BusinessException.class, () -> StockSkuCatalog.verify(allowed, 8L, 99L, "蓝", "M"));
    }
}
