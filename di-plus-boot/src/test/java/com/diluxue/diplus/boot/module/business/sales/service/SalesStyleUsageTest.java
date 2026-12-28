package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 销售订单反查应使用可见规格，单据范围与命中条件在分页前生效。 */
class SalesStyleUsageTest {
    private final ResolvedDataScope self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of());

    @Test
    void skuLookupEnforcesStyleBrandAndSubItemVisibilityWithoutPickerLimit() throws IOException {
        var config = new Configuration();
        for (var path : List.of("product/item/ProductItemDao", "product/item/ProductSkuDao",
                "product/item/ProductCustomerPriceDao", "sales/SalesLineDao")) {
            var xml = "mapper/business/" + path + ".xml";
            try (var input = Resources.getResourceAsStream(xml)) {
                new XMLMapperBuilder(input, config, xml, config.getSqlFragments()).parse();
            }
        }
        // 只解析反查语句依赖的四个映射，款号删除校验等其余模块由整库测试覆盖。
        var stmt = config.getMappedStatement(SalesLineDao.class.getName() + ".usageSkus", false);
        var sql = stmt.getBoundSql(Map.of("scope", self, "visibility", new Visibility(self, false), "styleId", 42L))
                .getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("p.id = ?"));
        assertTrue(sql.contains("p.create_by = ?"));
        assertTrue(sql.contains("b.create_by = ?"));
        assertTrue(sql.contains("s.item_brand_id IS NULL OR b.id IS NOT NULL"));
        assertTrue(sql.contains("s.sub_item_code = ''"));
        assertFalse(sql.contains("LIMIT"));
    }

    @Test
    void orderFilterBindsEverySkuBeforeScopedPagination() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales"), SalesOrder.class);
        var orders = mock(SalesOrderDao.class);
        var lines = mock(SalesLineDao.class);
        var scopes = mock(DataScopeOperations.class);
        var resolver = mock(DataScopeResolver.class);
        var service = spy(new SalesService(orders, lines, null, scopes, resolver, null, null, null, null, null));
        doNothing().when(service).require("query");
        doReturn(true).when(service).authorized(anyString());
        when(resolver.resolve(PRODUCT_ITEM)).thenReturn(self);
        when(resolver.resolve(PRODUCT_BRAND)).thenReturn(self);
        when(lines.usageSkus(self, new Visibility(self, true), 42L)).thenReturn(List.of(901L, 902L));
        when(scopes.read(any(), eq(SALES_ORDER), any(), any())).thenAnswer(invocation -> {
            LambdaQueryWrapper<SalesOrder> q = invocation.getArgument(0);
            return q.eq(SalesOrder::getCreateBy, 8L);
        });
        when(orders.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<SalesOrder> page = invocation.getArgument(0);
            LambdaQueryWrapper<SalesOrder> q = invocation.getArgument(1);
            assertEquals(2, page.getCurrent());
            assertEquals(10, page.getSize());
            var sql = q.getSqlSegment();
            assertTrue(sql.contains("sl.order_id = sales_order.id"));
            assertTrue(sql.contains("sl.deleted = 0"));
            assertTrue(sql.contains("create_by"));
            assertFalse(sql.contains("901"));
            assertTrue(q.getParamNameValuePairs().values().containsAll(List.of(901L, 902L, 8L)));
            return page;
        });
        assertEquals(0, service.styleUsage(42L, 2, 10).total());
        verify(orders).selectPage(any(Page.class), any());
    }
}
