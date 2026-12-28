package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderFilter;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderSort;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.ServletRequestDataBinder;

import static org.junit.jupiter.api.Assertions.*;

/** 库存单据表头筛选与排序，覆盖 GET 绑定、来源撤权、跨批比较与伪造条件。 */
class StockHeadersTest {
    /** 列表和导出均接收标准表头参数，保留查询字符串中的中文和排序方向。 */
    @Test
    void bindListAndExportQuery() {
        var request = new MockHttpServletRequest();
        request.addParameter("pageNum", "2");
        request.addParameter("pageSize", "20");
        request.addParameter("headerFilters[0].field", "customerName");
        request.addParameter("headerFilters[0].value", "星河");
        request.addParameter("headerSort.field", "totalAmount");
        request.addParameter("headerSort.asc", "false");
        var binder = new ServletRequestDataBinder(null);
        binder.setTargetType(ResolvableType.forClass(Query.class));
        binder.construct(request);
        binder.bind(request);
        assertFalse(binder.getBindingResult().hasErrors(), binder.getBindingResult().toString());
        var query = (Query) binder.getTarget();
        assertNotNull(query);
        assertEquals("星河", query.headerFilters().getFirst().getValue());
        assertEquals("customerName", query.headerFilters().getFirst().getField());
        assertEquals("totalAmount", query.headerSort().getField());
        assertFalse(query.headerSort().getAsc());
    }

    /** 生成与前端一致的表头输入。 */
    private static HeaderFilter filter(String field, String value) {
        var result = new HeaderFilter();
        result.setField(field);
        result.setValue(value);
        return result;
    }

    /** 以第一页一条数据模拟大结果集分页。 */
    private static Query query(String sortKey, HeaderFilter... filters) {
        var sort = new HeaderSort();
        sort.setField(sortKey);
        sort.setAsc(false);
        return new Query(1, 1, null, null, null, null, null, null, List.of(filters), sort);
    }

    /** 普通列使用参数绑定，关联展示列在字段裁剪后过滤，跨批数值排序保持同值顺序及空值末位。 */
    @Test
    void applyDirectFiltersAndRankAllAuthorizedBatches() {
        var setup = new MapperBuilderAssistant(new MybatisConfiguration(), "stock-header");
        TableInfoHelper.initTableInfo(setup, StockDocument.class);
        var wrapper = Wrappers.lambdaQuery(StockDocument.class);
        var input = query("totalAmount", filter("number", "A%_"), filter("status", "已审核"), filter("customerName", "星河"));
        var projection = StockHeaders.apply(StockKind.sale, input, wrapper, field -> true);
        assertTrue(wrapper.getSqlSegment().contains("number LIKE"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%A\\%\\_%"));
        assertEquals(3, input.headerFilters().size());
        assertNotNull(projection);
        projection.collect(List.of(
                new StockVO(Map.of("id", "1", "status", "APPROVED", "customerName", "星河", "totalAmount", "2")),
                new StockVO(Map.of("id", "2", "status", "APPROVED", "customerId", "星河", "totalAmount", "33")),
                new StockVO(Map.of("id", "3", "status", "APPROVED", "customerName", "星河店"))));
        projection.collect(List.of(
                new StockVO(Map.of("id", "4", "status", "APPROVED", "customerName", "星河", "totalAmount", "10")),
                new StockVO(Map.of("id", "5", "status", "DRAFT", "customerName", "星河", "totalAmount", "88")),
                new StockVO(Map.of("id", "6", "status", "APPROVED", "customerName", "星河", "totalAmount", "10.0"))));
        assertEquals(List.of(4L, 6L, 1L, 3L), projection.orderedIds());
        var plain = Wrappers.lambdaQuery(StockDocument.class);
        assertNull(StockHeaders.apply(StockKind.sale, query("date", filter("remark", "加急")), plain, field -> true));
        assertTrue(plain.getSqlSegment().contains("biz_date DESC"));
    }

    /** 不支持的列、原始关联主键、隐藏价格与单位、越权名称及重复条件均不能参与查排。 */
    @Test
    void rejectHiddenAndInapplicableFieldsBeforeReadingRows() {
        var wrapper = Wrappers.lambdaQuery(StockDocument.class);
        for (var key : List.of("customerId", "targetWarehouseName", "totalAmount", "number DESC", "reason")) {
            assertThrows(BusinessException.class, () -> StockHeaders.apply(StockKind.selfin, query(key), wrapper, field -> true));
        }
        var label = filter("warehouseName", "主仓");
        assertThrows(BusinessException.class, () -> StockHeaders.apply(StockKind.sale, query("number", label, label),
                wrapper, field -> true));
        assertThrows(BusinessException.class, () -> StockHeaders.apply(StockKind.sale, query("number", label),
                wrapper, field -> !field.equals("warehouseId")));
        assertThrows(BusinessException.class, () -> StockHeaders.apply(StockKind.sale, query("totalQuantity"),
                wrapper, field -> !field.equals("unit")));
        assertThrows(BusinessException.class, () -> StockHeaders.apply(StockKind.sale, query("totalAmount"),
                wrapper, field -> !field.equals("totalAmount")));
    }
}
