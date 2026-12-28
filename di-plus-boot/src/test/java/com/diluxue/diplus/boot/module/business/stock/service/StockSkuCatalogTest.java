package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.stock.dao.StockSkuDao;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 按规格分账与未知来源兼容。
 * @author DiPlus
 * @since 2026/12/28
 */
class StockSkuCatalogTest {
    /** 加载实际 SQL -> 未带制单的独立款选择不含内建子件 -> 写入仅按规格与所属套装成对放行。 */
    @Test
    void embeddedSkuRequiresExactAllocationAndOwner() throws Exception {
        var config = new Configuration();
        for (var file : List.of("product/item/ProductItemDao.xml", "product/item/ProductSkuDao.xml",
                "product/item/ProductCustomerPriceDao.xml", "stock/StockSkuDao.xml")) {
            String path = "mapper/business/" + file;
            try (var stream = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
            }
        }
        // 限定解析本次查询，不触发款号档案中无关的跨模块引用。
        var query = config.getMappedStatement(StockSkuDao.class.getName() + ".list", false);
        var input = new HashMap<String, Object>();
        input.put("scope", new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 55L, List.of()));
        input.put("visibility", new Visibility(null, true));
        input.put("active", true);
        input.put("style", 15L);
        var ordinary = query.getBoundSql(input).getSql();
        assertTrue(ordinary.contains("p.owner_set_id IS NULL"));
        assertFalse(ordinary.contains("l.child_sku_id"));
        input.put("ids", List.of(911L));
        input.put("embedded", true);
        input.put("lock", true);
        // 锁定没有制单配码时，即使调用方错误要求内建款也必须拒绝。
        assertTrue(query.getBoundSql(input).getSql().contains("AND 1=0"));
        input.put("owners", Map.of(911L, 23L));
        var locked = query.getBoundSql(input);
        assertTrue(locked.getSql().contains("l.child_sku_id=s.id"));
        assertTrue(locked.getSql().contains("(s.id,p.owner_set_id) IN"));
        assertTrue(locked.getSql().contains("FOR SHARE"));
        // 所属套装和子件均应用本人范围，另绑定规格、套装对及实际查询主键。
        assertEquals(2, locked.getParameterMappings().stream().filter(p -> "scope.userId".equals(p.getProperty())).count());
        assertEquals(5, locked.getParameterMappings().size());
        var styles = config.getMappedStatement(StockSkuDao.class.getName() + ".embeddedStyles", false);
        assertTrue(styles.getBoundSql(input).getSql().contains("l.set_item_id=p.owner_set_id"));
        // 仅完整已审条码可定位内建子件，不能把内建款放回普通选款入口。
        input.remove("style");
        input.remove("ids");
        input.remove("owners");
        input.put("lock", false);
        input.put("barcode", "00071");
        var scanned = query.getBoundSql(input).getSql();
        assertTrue(scanned.contains("l.child_sku_id=s.id"));
        assertTrue(scanned.contains("s.barcode_approved_flag=1"));
        assertFalse(scanned.contains("FOR SHARE"));
    }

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
