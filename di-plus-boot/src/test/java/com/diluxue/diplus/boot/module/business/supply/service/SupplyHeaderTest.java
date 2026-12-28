package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.supply.controller.admin.SupplyController;
import com.diluxue.diplus.boot.module.business.supply.controller.admin.DeliveryExcelController;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import com.diluxue.diplus.boot.module.system.openapi.OpenRoutes;
import com.diluxue.diplus.boot.module.system.openapi.OpenSpecification;
import org.springframework.mock.web.MockServletContext;
import org.springframework.objenesis.SpringObjenesis;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.ServletRequestDataBinder;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 供给表头协议及按显示值分页的隔离回归。
 * @author Codex
 * @since 2026/12/28
 */
class SupplyHeaderTest {
    /** 注册实体映射，检查生成的查询条件，不连接业务库。 */
    @BeforeAll
    static void init() {
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "supply");
        builder.setCurrentNamespace("supplyHeaderTest");
        TableInfoHelper.initTableInfo(builder, SupplyRecord.class);
    }

    /** 模拟页面发送的 GET 数组参数和单列排序。 */
    private static SupplyQueryDTO query(String column, String value, String sort, boolean asc) {
        var request = new MockHttpServletRequest();
        request.addParameter("headerFilters[0].field", column);
        request.addParameter("headerFilters[0].value", value);
        request.addParameter("headerSort.field", sort);
        request.addParameter("headerSort.asc", String.valueOf(asc));
        var query = new SupplyQueryDTO();
        var binder = new ServletRequestDataBinder(query);
        binder.bind(request);
        assertFalse(binder.getBindingResult().hasErrors());
        return query;
    }

    /** 凭证科目按名称筛选 -> 类别优先排序 -> 保留同值的默认次序和按字面查找的通配符。 */
    @Test
    void subjectUsesBoundTermsAndStableOrder() {
        var filter = query("name", "预_付%", "category", false);
        var wrapper = Wrappers.lambdaQuery(SupplyRecord.class);
        assertNull(filter.applyHeaders(wrapper, k -> List.of("category", "name").contains(k), SupplyKind.Subject.inputs));
        wrapper.orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        var sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("name LIKE") && sql.contains("category DESC,create_time DESC,id DESC"), sql);
        assertFalse(sql.contains("预"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%预\\_付\\%%"));
    }

    /** 伪造未知列、无查看权的排序、重复条件都不能被忽略。 */
    @Test
    void rejectsHiddenAndInvalidColumns() {
        for (var filter : List.of(query("departmentId", "1", "number", true),
                query("name", "a", "price", true), query("name", "a", "id desc", false))) {
            assertThrows(BusinessException.class, () -> filter.applyHeaders(Wrappers.lambdaQuery(SupplyRecord.class),
                    k -> !"price".equals(k), SupplyKind.Subject.inputs));
        }
        var repeated = query("name", "税", "name", false);
        repeated.getHeaderFilters().add(repeated.getHeaderFilters().getFirst());
        assertThrows(BusinessException.class, () -> repeated.applyHeaders(Wrappers.lambdaQuery(SupplyRecord.class),
                k -> true, SupplyKind.Subject.inputs));
    }

    /** 隐藏标签不能由主键回退 -> 只在匹配集合内按数值排序 -> 跨页保留同值次序。 */
    @Test
    void inventoryUsesOnlyVisibleLabelsAndNumericBalances() {
        var rows = List.of(new SupplyRecord(), new SupplyRecord(), new SupplyRecord(), new SupplyRecord());
        var values = List.<Map<String,Object>>of(Map.of("materialId", "101", "balance", "1"),
                Map.of("materialIdLabel", "101 · 棉", "balance", "10"),
                Map.of("materialIdLabel", "101 · 涤", "balance", "2"),
                Map.of("materialIdLabel", "101 · 麻", "balance", "2"));
        var filter = query("materialId", "101", "balance", true);
        var projection = filter.applyHeaders(Wrappers.lambdaQuery(SupplyRecord.class), k -> true, List.of("batch"));
        var first = SupplyService.displayedPage(new Page<>(1, 2), projection, rows, values);
        assertEquals(3, first.getTotal());
        assertSame(rows.get(2), first.getRecords().getFirst());
        assertSame(rows.get(3), first.getRecords().getLast());
        var next = SupplyService.displayedPage(new Page<>(2, 2), projection, rows, values);
        assertSame(rows.get(1), next.getRecords().getFirst());
        assertTrue(SupplyService.displayedPage(new Page<>(3, 2), projection, rows, values).getRecords().isEmpty());
    }

    /** 送货导出可多次使用同一组条件，采购明细标签不能误用采购行主键。 */
    @Test
    void mixedFiltersRetainExportConditions() {
        var query = query("status", "已审核", "purchaseId", false);
        for (int i = 0; i < 2; i++) {
            var wrapper = Wrappers.lambdaQuery(SupplyRecord.class);
            var projected = query.applyHeaders(wrapper, key -> true, SupplyKind.FabricDelivery.inputs);
            assertTrue(wrapper.getSqlSegment().contains("已审核"));
            assertFalse(wrapper.getSqlSegment().contains("purchase_id"));
            assertEquals("purchaseId", projected.getHeaderSort().getField());
            assertEquals(1, query.getHeaderFilters().size());
            assertTrue(projected.getHeaderFilters().isEmpty());
        }
    }

    /** 与统一分页拦截器同口径识别普通列表和库存台账。 */
    @Test
    void bothEndpointsDeclarePagination() {
        for (var name : List.of("queryPage", "queryInventory")) {
            var method = Arrays.stream(SupplyController.class.getDeclaredMethods())
                    .filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
            assertTrue(Arrays.stream(method.getParameterTypes()).anyMatch(PageParam.class::isAssignableFrom));
            assertEquals(PageResult.class, ResolvableType.forMethodReturnType(method).getGeneric(0).resolve());
        }
    }

    /** 仅登记两组实际供给控制器 -> 验证开放平台的表头键、分页必填和台账专属条件。 */
    @Test
    void openApiUsesIndexedHeadersAndRespectsPageBoundaries() throws Exception {
        try (var context = new StaticWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            var beans = new SpringObjenesis();
            for (var controller : List.of(SupplyController.class, DeliveryExcelController.class)) {
                context.getBeanFactory().registerSingleton(controller.getName(), beans.newInstance(controller));
            }
            context.refresh();
            var mvc = new RequestMappingHandlerMapping();
            mvc.setApplicationContext(context);
            mvc.afterPropertiesSet();
            var routes = new OpenRoutes(mvc);
            routes.afterSingletonsInstantiated();
            var config = mock(ConfigService.class);
            when(config.pageSettings()).thenReturn(new PageSettings(20, List.of(20, 50)));
            var docs = new OpenSpecification(routes, config);
            for (var key : List.of("Subject/page", "Inbound/inventory", "FabricDelivery/exports", "FabricQuality/statistics")) {
                String path = "/openapi/supply/" + key;
                var paths = (Map<?,?>) docs.document("GET " + path).get("paths");
                var operation = (Map<?,?>) ((Map<?,?>) paths.get(path)).get("get");
                var parameters = ((List<?>) operation.get("parameters")).stream().map(p -> (Map<?,?>) p).toList();
                var names = parameters.stream().map(p -> p.get("name")).toList();
                assertTrue(names.containsAll(List.of("headerFilters[0].field", "headerFilters[0].value",
                        "headerSort.field", "headerSort.asc", "extensionFilter", "pageNum", "pageSize")), key);
                if (key.endsWith("inventory")) {
                    assertTrue(names.containsAll(List.of("warehouseId", "id", "keyword")));
                    assertFalse(names.contains("status"));
                }
                parameters.stream().filter(p -> "pageSize".equals(p.get("name"))).forEach(p ->
                        assertEquals(key.endsWith("page") || key.endsWith("inventory"), p.get("required"), key));
            }
        }
    }
}
