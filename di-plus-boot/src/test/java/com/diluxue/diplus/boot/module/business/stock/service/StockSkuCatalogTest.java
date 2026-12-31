package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.stock.dao.StockSkuDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 按规格分账与未知来源兼容。
 * @author DiPlus
 * @since 2026/12/28
 */
class StockSkuCatalogTest {
    /** 执行流程：按来源加载实际 Mapper -> 返回用于检查授权与投影的配置。 */
    private Configuration mappers() throws Exception {
        // 不连接数据源，只解析生产 XML 的分支和参数。
        var config = new Configuration();
        for (var path : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/product/item/ProductSkuDao.xml", "mapper/business/product/item/ProductCustomerPriceDao.xml",
                "mapper/business/stock/StockSkuDao.xml")) {
            try (var stream = Resources.getResourceAsStream(path)) {
                // 共享款号、品牌范围和启用状态片段，避免复制 SQL 造成测试漂移。
                new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
            }
        }
        return config;
    }

    /** 执行流程：绑定有限授权 -> 检查投影、排序与来源范围 -> 逐列开启后核对完整码优先。 */
    @Test
    void optionsQueryLimitsProjectionAndOrderingToAuthorizedCodes() throws Exception {
        // 使用真实产品查询，禁止库存另行拼装款号或品牌范围。
        var query = mappers().getMappedStatement(ProductCustomerPriceDao.class.getName() + ".queryStockOptions", false);
        // 当前账号只能访问本人创建的款号和品牌。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 55L, List.of());
        var input = new HashMap<String, Object>();
        input.put("scope", scope.withProductStage(ResolvedDataScope.ProductStage.FORMAL));
        input.put("visibility", new Visibility(scope, false));
        input.put("style", 15L);
        input.put("keyword", "00071");
        input.put("columns", Set.of());
        // 无权时编码不参与筛选、返回或排序，子款号不为空的规格也不参与选择。
        var denied = query.getBoundSql(input);
        assertFalse(denied.getSql().contains("s.barcode"));
        assertFalse(denied.getSql().contains("s.external_barcode"));
        assertFalse(denied.getSql().contains("s.sub_item_name"));
        assertTrue(denied.getSql().contains("s.sub_item_code = ''"));
        assertTrue(denied.getSql().contains("p.owner_set_id IS NULL"));
        assertTrue(denied.getSql().contains("s.disabled_flag = 0"));
        assertTrue(denied.getSql().contains("p.id = ?"));
        assertTrue(denied.getSql().contains("p.design_flag = 0"));
        assertFalse(denied.getSql().contains("b.design_flag"));
        assertTrue(denied.getSql().contains("b.create_by = ?"));
        assertTrue(denied.getParameterMappings().stream().anyMatch(p -> "scope.userId".equals(p.getProperty())));
        assertEquals(2, denied.getParameterMappings().stream().filter(p -> "keyword".equals(p.getProperty())).count());
        // 单独开启外部码时只有该列可改变排序。
        input.put("columns", Set.of("externalBarcode"));
        var external = query.getBoundSql(input).getSql();
        assertTrue(external.contains("CASE WHEN s.external_barcode = ?"));
        assertFalse(external.contains("s.barcode"));
        // 主条码和外部码均可见时先比较主码，再保留同码的全部候选。
        input.put("columns", Set.of("barcode", "externalBarcode", "subItemName"));
        var full = query.getBoundSql(input).getSql();
        assertTrue(full.contains("s.sub_item_name"));
        assertTrue(full.contains("CASE WHEN s.barcode = ?"));
        assertTrue(full.indexOf("CASE WHEN s.barcode") < full.indexOf("CASE WHEN s.external_barcode"));
        assertFalse(full.contains("00071"));
    }

    /** 执行流程：构建超百条候选 -> 按授权编码检索 -> 检查撤权、去重、历史标签和隐藏主键。 */
    @Test
    void findsAuthorizedCodesBeyondFirstHundredWithoutLeakingOtherColumns() {
        // 模拟款号和品牌均可见的库存操作者，单独调整来源字段权限。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var scopes = mock(DataScopeResolver.class);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 55L, List.of());
        when(scopes.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(scopes.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(scope);
        // 只有指定款号有数据，禁止以其他款号反查原规格。
        var products = mock(ProductCustomerPriceDao.class);
        var catalog = new StockSkuCatalog(null, fields, scopes, products);
        var rows = new ArrayList<ProductBarcodeVO>();
        for (long id = 1; id <= 101; ++id) {
            // 第 101 条带真实业务码及超过 JavaScript 安全范围的内部主键。
            var sku = new ProductBarcodeVO();
            sku.setItemCode("KH-001");
            sku.setId(id == 101 ? 9007199254740999L : id);
            sku.setColorName("藏青");
            sku.setSizeName(id == 101 ? "S" : "M");
            sku.setBarcode(id == 101 ? "DEMO-O16-SKU-S" : "SKU-" + id);
            sku.setExternalBarcode(id == 101 ? "001AB" : sku.getBarcode());
            rows.add(sku);
        }
        when(products.queryStockOptions(eq(15L), eq(scope), eq(new Visibility(scope, true)), anySet(), any()))
                .thenReturn(rows);
        try (var permission = mockStatic(StpAdminUtil.class)) {
            // 不具备条码查询权时不读取候选。
            permission.when(() -> StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            assertTrue(catalog.options(15L, "S").isEmpty());
            permission.when(() -> StpAdminUtil.hasPermission("product:barcode:query")).thenReturn(true);
            // 查询桩要求本人品牌范围，必须取得品牌操作权才能解析到该范围。
            permission.when(() -> StpAdminUtil.hasPermission("product:brand:query")).thenReturn(true);
            assertTrue(catalog.options(null, "S").isEmpty());
            verifyNoInteractions(products);
            // 过滤后才截断。长主键始终是内部字符串，重复码值只显示一次。
            var first = catalog.options(15L, null);
            assertEquals(100, first.size());
            assertEquals("藏青 · M · SKU-1", first.getFirst().get("label"));
            var selected = catalog.options(15L, "  demo-o16-sku-s  ");
            assertEquals(1, selected.size());
            assertEquals("藏青 · S · DEMO-O16-SKU-S · 001AB", selected.getFirst().get("label"));
            assertEquals("藏青 · S", selected.getFirst().get("skuName"));
            assertEquals("9007199254740999", selected.getFirst().get("value"));
            assertEquals(selected, catalog.options(15L, "001AB"));
            assertEquals(selected, catalog.options(15L, "藏青 · S"));
            assertEquals(first, catalog.options(15L, "KH-001"));
            assertTrue(catalog.options(15L, "9007199254740999").isEmpty());
            assertTrue(catalog.options(16L, "001AB").isEmpty());
            // 即便下游意外填入隐藏字段，撤权后也不能从标签或关键字推断其值。
            when(fields.canView("productBarcode", "barcode")).thenReturn(false);
            assertTrue(catalog.options(15L, "DEMO-O16-SKU-S").isEmpty());
            assertEquals("藏青 · S · 001AB", catalog.options(15L, "001AB").getFirst().get("label"));
            when(fields.canView("productBarcode", "externalBarcode")).thenReturn(false);
            assertTrue(catalog.options(15L, "001AB").isEmpty());
            assertEquals("藏青 · S", catalog.options(15L, "藏青 · S").getFirst().get("label"));
            when(fields.canView("productItem", "skus")).thenReturn(false);
            assertTrue(catalog.options(15L, null).isEmpty());
        }
    }

    /** 加载实际 SQL -> 未带制单的独立款选择不含内建子件 -> 写入仅按规格与所属套装成对放行。 */
    @Test
    void embeddedSkuRequiresExactAllocationAndOwner() throws Exception {
        var config = mappers();
        // 限定解析本次查询，不触发款号档案中无关的跨模块引用。
        var query = config.getMappedStatement(StockSkuDao.class.getName() + ".list", false);
        var input = new HashMap<String, Object>();
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 55L, List.of());
        input.put("scope", scope.withProductStage(ResolvedDataScope.ProductStage.DESIGN));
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
        // 外层规格及制单所指的套装必须同时满足阶段和锁定条件。
        assertEquals(2, locked.getSql().split("FOR SHARE", -1).length - 1);
        assertEquals(2, locked.getSql().split("p[.]design_flag = 1", -1).length - 1);
        // 所属套装和子件均应用本人范围，另绑定规格、套装对及实际查询主键。
        assertEquals(2, locked.getParameterMappings().stream().filter(p -> "scope.userId".equals(p.getProperty())).count());
        // 限定内层锁范围还要再绑定一次制单中的套装键。
        assertEquals(6, locked.getParameterMappings().size());
        var styles = config.getMappedStatement(StockSkuDao.class.getName() + ".embeddedStyles", false);
        var embedded = styles.getBoundSql(input).getSql();
        assertTrue(embedded.contains("l.set_item_id=p.owner_set_id"));
        assertEquals(2, embedded.split("p[.]design_flag = 1", -1).length - 1);
        assertFalse(embedded.contains("FOR SHARE"));
        // 阶段未解析时，即使有本人权限，主款和子款仍须各自拒绝。
        input.put("scope", scope);
        assertEquals(2, styles.getBoundSql(input).getSql().split("1 = 0", -1).length - 1);
        input.put("scope", scope.withProductStage(ResolvedDataScope.ProductStage.DESIGN));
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
