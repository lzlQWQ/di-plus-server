package com.diluxue.diplus.boot.module.business.product.item.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao.ArchiveKey;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 规格来源按真实归属、类别、状态及独立授权批量读取。验证无键、不授权和开放调用均不可补值。
 *
 * @author Codex
 * @since 2026/12/30
 */
class SkuArchiveReferencesTest {
    /** 只准读取当前用户创建的标准档案，检验 SQL 使用的别名。 */
    private static final ResolvedDataScope OWN = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 113L, List.of());
    private static final ResolvedDataScope ITEM = OWN.withProductStage(ResolvedDataScope.ProductStage.DESIGN);
    private final ProductSkuDao dao = mock(ProductSkuDao.class);
    private final DataScopeResolver scopes = mock(DataScopeResolver.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final SkuArchiveReferences service = new SkuArchiveReferences(dao, scopes, fields);

    /** 初始化当前可见字段 -> 分别赋予三种来源独立范围。 */
    @BeforeEach
    void allow() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(scopes.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(ITEM);
        when(scopes.resolve(DataScopeTypeEnum.PRODUCT_COLOR)).thenReturn(OWN);
        when(scopes.resolve(DataScopeTypeEnum.PRODUCT_SIZE)).thenReturn(OWN);
        when(scopes.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(OWN);
    }

    /** 清理本次应用调用身份 -> 还原线程路由上下文。 */
    @AfterEach
    void clearAccount() {
        RequestUtil.setRequestUser(null);
    }

    /** 候选没有规格键 -> 三个维度采用各自款内键，手工行及重名不反查。 */
    @Test
    void candidatesDistinguishOverlappingLocalIds() {
        var row = new ProductBarcodeVO();
        row.setItemColorId(1L);
        row.setItemSizeId(1L);
        row.setItemBrandId(1L);
        row.setSizeName("S");
        var manual = new ProductBarcodeVO();
        manual.setSizeName("S");
        manual.setItemSizeId(9L);
        // 模拟手工尺码没有标准键，另三个档案主键与款内键均不同。
        when(dao.archiveKeys(PageModule.productColor, false, List.of(1L), OWN, ITEM)).thenReturn(List.of(new ArchiveKey(1L, 31L)));
        when(dao.archiveKeys(PageModule.productSize, false, List.of(1L, 9L), OWN, ITEM)).thenReturn(List.of(new ArchiveKey(1L, 32L)));
        when(dao.archiveKeys(PageModule.productBrand, false, List.of(1L), OWN, ITEM)).thenReturn(List.of(new ArchiveKey(1L, 33L)));
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            permissions.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            service.barcodes(List.of(row, manual));
        }
        assertEquals(31L, row.getColorId());
        assertEquals(32L, row.getSizeId());
        assertEquals(33L, row.getBrandId());
        assertNull(manual.getSizeId());
        assertNull(row.getId());
        assertEquals(1L, row.getItemSizeId());
    }

    /** 客户价与打印行按规格定位 -> 仅返回双方均获准查看的标准键。 */
    @Test
    void customerPriceAndLabelUseSkuInsteadOfTheirOwnPrimaryKeys() {
        var price = new ProductCustomerPriceVO();
        price.setId(91L);
        price.setSkuId(81L);
        var line = new ProductLabelVO.Line();
        line.setId(99L);
        line.setSkuId(81L);
        when(dao.archiveKeys(PageModule.productColor, true, List.of(81L), OWN, ITEM)).thenReturn(List.of(new ArchiveKey(81L, 31L)));
        when(dao.archiveKeys(PageModule.productSize, true, List.of(81L), OWN, ITEM)).thenReturn(List.of(new ArchiveKey(81L, 32L)));
        when(fields.canView("productCustomerPrice", "colorName")).thenReturn(false);
        when(fields.canView("productPrice", "itemBrandId")).thenReturn(false);
        when(fields.canView("productLabelLine", "sizeName")).thenReturn(false);
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            permissions.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            service.customerPrices(List.of(price));
            service.labelLines(List.of(line));
        }
        assertNull(price.getColorId());
        assertNull(price.getBrandId());
        assertEquals(32L, price.getSizeId());
        assertNull(line.getSizeId());
        assertEquals(31L, line.getColorId());
        verify(dao).archiveKeys(PageModule.productColor, true, List.of(81L), OWN, ITEM);
        verify(dao).archiveKeys(PageModule.productSize, true, List.of(81L), OWN, ITEM);
        verifyNoMoreInteractions(dao);
    }

    /** 缺失来源操作权、目标明细字段、原字段或属于应用调用时 -> 禁止额外查询。 */
    @Test
    void failsClosedOnSourceAndTargetPermissionsAndOpenAccounts() {
        var price = new ProductPriceVO();
        price.setItemSizeId(21L);
        price.setItemColorId(31L);
        price.setItemBrandId(41L);
        when(fields.canView("productItem", "sizes")).thenReturn(false);
        when(fields.canView("productBrand", "name")).thenReturn(false);
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            permissions.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            permissions.when(() -> StpAdminUtil.hasPermission("product:color:query")).thenReturn(false);
            service.prices(List.of(price));
            // 已授权原业务的外部应用不能随页面字段显示获得额外键。
            RequestUtil.setOpenAccount(12L);
            permissions.when(() -> StpAdminUtil.hasPermission("product:color:query")).thenReturn(true);
            service.prices(List.of(price));
            assertNull(price.getColorId());
        }
        verifyNoInteractions(dao, scopes);
    }

    /** 多行引用同一款色 -> 按去重后的键分批 -> 末批仍可正确映射。 */
    @Test
    void oneRequestPerBoundedBatch() {
        // 第 502 行复用首行来源，第二批只能查询一个新主键。
        var rows = LongStream.rangeClosed(1, 502).mapToObj(id -> {
            var row = new ProductPriceVO();
            row.setItemColorId(id == 502 ? 1L : id);
            return row;
        }).toList();
        when(dao.archiveKeys(PageModule.productColor, false, List.of(501L), OWN, ITEM))
                .thenReturn(List.of(new ArchiveKey(501L, 987L)));
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            permissions.when(() -> StpAdminUtil.hasPermission("product:color:query")).thenReturn(true);
            service.prices(rows);
        }
        assertEquals(987L, rows.get(500).getColorId());
        verify(dao, times(2)).archiveKeys(eq(PageModule.productColor), eq(false), anyList(), eq(OWN), eq(ITEM));
        verifyNoMoreInteractions(dao);
    }

    /** 解析正式映射 -> 校验所有关联、范围、类型、组别和空集合分支，不连接数据库。 */
    @Test
    void mappedQueriesValidateOwnershipAndActiveSources() throws IOException {
        var config = new MybatisConfiguration();
        for (var path : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/product/item/ProductSkuDao.xml")) {
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        var statement = config.getMappedStatement(ProductSkuDao.class.getName() + ".archiveKeys", false);
        for (var origin : List.of(PageModule.productColor, PageModule.productSize, PageModule.productBrand)) {
            var sql = statement.getBoundSql(Map.of("ids", List.of(1L, 2L), "source", origin, "bySku", true, "scope", OWN, "itemScope", ITEM))
                    .getSql().replaceAll("\\s+", " ");
            assertTrue(sql.contains("h.design_flag = 1") && !sql.contains("p.design_flag"), sql);
            assertTrue(sql.contains("s.item_id = h.id") && sql.contains("p.create_by = ?"), sql);
            assertTrue(sql.contains("r.deleted = 0") && sql.contains("p.deleted = 0") && sql.contains("p.disabled_flag = 0"), sql);
            assertTrue(sql.contains("s.id IN") && !sql.contains("FOR UPDATE"), sql);
            switch (origin) {
                case productColor -> assertTrue(sql.contains("p.id = r.color_id") && sql.contains("d.category_type = 2")
                        && sql.contains("p.approved_flag = 1"));
                case productSize -> assertTrue(sql.contains("p.id = r.size_id") && sql.contains("p.group_id = g.id")
                        && sql.contains("g.id = h.size_group_id"));
                case productBrand -> assertTrue(sql.contains("p.id = r.brand_id") && !sql.contains("r.disabled_flag"));
                default -> fail();
            }
            // 尚无规格的候选只按款内键查找，禁止按名称或顺序补位。
            var local = statement.getBoundSql(Map.of("ids", List.of(7L), "source", origin, "bySku", false, "scope", OWN)).getSql();
            assertTrue(local.contains("1 = 0"), local);
            assertTrue(local.contains("r.id") && !local.contains("product_sku"), local);
        }
        var empty = statement.getBoundSql(Map.of("ids", List.of(), "source", PageModule.productColor, "bySku", false, "scope", OWN)).getSql();
        assertTrue(empty.contains("WHERE 1 = 0"));
        var unrelated = statement.getBoundSql(Map.of("ids", List.of(1L), "source", PageModule.productLabel, "bySku", true, "scope", OWN, "itemScope", ITEM)).getSql();
        assertTrue(unrelated.contains("WHERE 1 = 0"));
    }
}
