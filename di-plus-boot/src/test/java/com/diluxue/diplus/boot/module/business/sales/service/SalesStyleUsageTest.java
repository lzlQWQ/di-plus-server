package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesQueryDTO;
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
    private final ResolvedDataScope self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of())
            .withProductStage(ResolvedDataScope.ProductStage.FORMAL);

    /** 加载规格可见性片段 -> 供销售列表及款号反查共用的实际 Mapper 解析。 */
    private Configuration salesMapper() throws IOException {
        var config = new Configuration();
        for (var xml : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/product/item/ProductSkuDao.xml", "mapper/business/product/item/ProductCustomerPriceDao.xml",
                "mapper/business/sales/SalesLineDao.xml", "mapper/business/sales/SalesOrderDao.xml")) {
            try (var input = Resources.getResourceAsStream(xml)) {
                new XMLMapperBuilder(input, config, xml, config.getSqlFragments()).parse();
            }
        }
        return config;
    }

    /** 组装表头 -> 复核销售、品牌及款号范围 -> 检查参数绑定、稳定排序、越权与重复条件。 */
    @Test
    void headerQueryUsesDisplayedCustomerAndScopedTotals() throws IOException {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales"), SalesOrder.class);
        // 启用本线程的权限表，避免影响其他模块或并行测试。
        var access = mock(FieldAccess.class);
        doCallRealMethod().when(access).activate();
        when(access.canView(eq("salesOrder"), anyString())).thenReturn(true);
        var dto = new SalesQueryDTO();
        var customer = new PageParam.HeaderFilter();
        customer.setField("customerName");
        customer.setValue("直营%_");
        var state = new PageParam.HeaderFilter();
        state.setField("status");
        state.setValue("已审核");
        var sort = new PageParam.HeaderSort();
        sort.setField("totalAmount");
        sort.setAsc(false);
        dto.setHeaderFilters(List.of(customer, state));
        dto.setHeaderSort(sort);
        try (var ignored = access.activate()) {
            // 条件前置，合计按原数值比较，同值按销售单创建时间和主键降序。
            var wrapper = Wrappers.lambdaQuery(SalesOrder.class).eq(SalesOrder::getCreateBy, 9L);
            dto.applyHeaders(wrapper);
            wrapper.orderByDesc(SalesOrder::getCreateTime, SalesOrder::getId);
            var stmt = salesMapper().getMappedStatement(SalesOrderDao.class.getName() + ".selectScopedPage", false);
            var sql = stmt.getBoundSql(Map.of("scope", self, "visibility", new Visibility(self, false, false, null), "ew", wrapper))
                    .getSql().replaceAll("\\s+", " ");
            assertTrue(sql.contains("a.name FROM customer_archive") && sql.contains("a.deleted=0"));
            assertTrue(sql.contains("CASE status WHEN 'DRAFT' THEN '草稿'"));
            assertTrue(sql.contains("sl.order_id=so.id") && sql.contains("p.create_by = ?") && sql.contains("b.create_by = ?"));
            assertTrue(sql.contains("s.sub_item_code = ''"));
            assertTrue(sql.contains("ORDER BY IF(all_lines_visible, total_amount, NULL) DESC,create_time DESC,id DESC"), sql);
            assertFalse(sql.contains("直营"));
            assertTrue(wrapper.getParamNameValuePairs().containsValue("%直营\\%\\_%"));
            // 别名必须核对原客户授权，旧筛选、非法属性与重复字段整次拒绝。
            when(access.canView("salesOrder", "customerId")).thenReturn(false);
            assertThrows(BusinessException.class, dto::requestedHeaders);
            dto.setHeaderFilters(List.of(state, state));
            assertThrows(BusinessException.class, dto::requestedHeaders);
            dto.setHeaderFilters(List.of(state));
            sort.setField("total_amount");
            assertThrows(BusinessException.class, dto::requestedHeaders);
        }
    }

    @Test
    void skuLookupEnforcesStyleBrandAndSubItemVisibilityWithoutPickerLimit() throws IOException {
        var config = salesMapper();
        // 只解析反查语句依赖的映射，款号删除校验等其余模块由整库测试覆盖。
        var stmt = config.getMappedStatement(SalesLineDao.class.getName() + ".usageSkus", false);
        var sql = stmt.getBoundSql(Map.of("scope", self, "visibility", new Visibility(self, false, false, null), "styleId", 42L))
                .getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("p.id = ?"));
        assertTrue(sql.contains("p.design_flag = 0"), sql);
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
        var service = spy(new SalesService(null, orders, lines, null, scopes, resolver, null, null, null, null, null, null, null, null));
        doNothing().when(service).require("query");
        doReturn(true).when(service).authorized(anyString());
        when(resolver.resolve(PRODUCT_ITEM)).thenReturn(self);
        when(resolver.resolve(PRODUCT_BRAND)).thenReturn(self);
        when(lines.usageSkus(self, new Visibility(self, true, false, null), 42L)).thenReturn(List.of(901L, 902L));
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
        var query = new SalesQueryDTO();
        query.setPageNum(2L);
        query.setPageSize(10L);
        assertEquals(0, service.styleUsage(42L, query).total());
        verify(orders).selectPage(any(Page.class), any());
    }
}
