package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderFilter;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderSort;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationController;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.OutsideController;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.ServletRequestDataBinder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 外协列表与台账共用表头协议，覆盖 Spring GET 参数、字段授权与显示值匹配。 */
class CooperationHeadersTest {
    /** GET 请求使用与 Axios 及下载接口一致的索引形式。 */
    private static <T> T bind(Class<T> type) {
        var request = new MockHttpServletRequest();
        request.addParameter("pageNum", "2");
        request.addParameter("pageSize", "20");
        if (type == CooperationController.Query.class) request.addParameter("processId", "9007199254740993");
        request.addParameter("headerFilters[0].field", "factoryName");
        request.addParameter("headerFilters[0].value", "星云");
        request.addParameter("headerSort.field", "number");
        request.addParameter("headerSort.asc", "false");
        var binder = new ServletRequestDataBinder(null);
        binder.setTargetType(ResolvableType.forClass(type));
        binder.construct(request);
        binder.bind(request);
        assertFalse(binder.getBindingResult().hasErrors(), binder.getBindingResult().toString());
        return type.cast(binder.getTarget());
    }

    @Test void headerParametersBindOnBothListAndExportModels() {
        var doc = bind(CooperationController.Query.class);
        var outside = bind(OutsideController.Query.class);
        assertEquals(9007199254740993L, doc.processId());
        assertEquals("星云", doc.headerFilters().getFirst().getValue());
        assertEquals("factoryName", doc.headerFilters().getFirst().getField());
        assertEquals("number", doc.headerSort().getField());
        assertFalse(doc.headerSort().getAsc());
        assertEquals(doc.headerFilters(), outside.headerFilters());
        assertEquals(doc.headerSort(), outside.headerSort());
    }

    @Test void queryUsesVisibleDisplayValuesAndOnlyRegisteredDirectColumns() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "cooperation-header");
        TableInfoHelper.initTableInfo(assistant, CooperationDocument.class);
        var number = new HeaderFilter();
        number.setField("number");
        number.setValue("%_");
        var label = new HeaderFilter();
        label.setField("factoryName");
        label.setValue("星云");
        var sort = new HeaderSort();
        sort.setField("totalAmount");
        sort.setAsc(false);
        var wrapper = Wrappers.lambdaQuery(CooperationDocument.class);
        var projected = new CooperationHeaders(List.of(number, label), sort, key -> true).apply(wrapper);
        var sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("number LIKE") && sql.contains("total_amount DESC"), sql);
        assertFalse(sql.contains("factory"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%\\%\\_%"));
        assertNull(projected.getHeaderSort());
        assertTrue(projected.matches(key -> CooperationService.headerValue(Map.of("factoryName", "星云工厂"), key)));
        assertFalse(projected.matches(key -> CooperationService.headerValue(Map.of("factoryId", "星云"), key)));
        assertEquals("已审核 调整待审", CooperationService.headerValue(Map.of("status", "APPROVED", "adjustmentStatus", "PENDING"), "status"));
    }

    @Test void rejectRawIdDuplicateWrongDocumentAndUnauthorizedField() {
        var filter = new HeaderFilter();
        filter.setField("factoryId");
        filter.setValue("1");
        assertThrows(BusinessException.class, () -> new CooperationHeaders(List.of(filter), null, key -> true));
        filter.setField("factoryName");
        assertThrows(BusinessException.class, () -> new CooperationHeaders(List.of(filter, filter), null, key -> true));
        var service = mock(CooperationService.class, CALLS_REAL_METHODS);
        doReturn(true).when(service).authorized(CooperationKind.process, "factoryId");
        assertTrue(service.headerVisible(CooperationKind.process, "factoryName"));
        assertFalse(service.headerVisible(CooperationKind.buy, "factoryName"));
        doReturn(false).when(service).authorized(CooperationKind.process, "factoryId");
        assertThrows(BusinessException.class, () -> new CooperationHeaders(List.of(filter), null,
                key -> service.headerVisible(CooperationKind.process, key)));
    }

    /** 查询范围、业务类型字段和真实工序共同筛选，普通列表保持原行为。 */
    @Test
    void filtersOnlyVisibleProcessTypesBeforePagination() {
        var fields = mock(FieldAccess.class);
        var service = mock(CooperationService.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "fields", fields);
        var kind = CooperationKind.process;
        var query = Wrappers.lambdaQuery(CooperationDocument.class);
        service.filterProcess(kind, query, null);
        assertTrue(query.getSqlSegment().isEmpty());
        assertThrows(BusinessException.class, () -> service.filterProcess(kind, query, "ANY"));
        doReturn(true).when(service).authorized(kind, "processId");
        assertThrows(BusinessException.class, () -> service.filterProcess(CooperationKind.buy, query, "ANY"));
        assertThrows(BusinessException.class, () -> service.filterProcess(kind, query, "OTHER"));
        assertThrows(BusinessException.class, () -> service.filterProcess(kind, query, "EMBROIDERY"));
        service.filterProcess(kind, query, "ANY");
        var ordinary = query.getSqlSegment();
        assertTrue(ordinary.contains("o.id = cooperation_document.process_id") && ordinary.contains("o.deleted = 0"));
        assertFalse(ordinary.contains("business_type"));
        when(fields.canView("processOutsource", "businessType")).thenReturn(true);
        var embroidery = Wrappers.lambdaQuery(CooperationDocument.class);
        service.filterProcess(kind, embroidery, "EMBROIDERY");
        assertTrue(embroidery.getSqlSegment().contains("o.business_type = "));
        assertTrue(embroidery.getParamNameValuePairs().containsValue(2));
    }

    /** 工价候选按原单头和来源授权复核工序，且在数据库分页前精确限制工序、加工厂与审核状态。 */
    @Test
    void priceSourceRequiresVisibleProcessAndCombinesExactFiltersBeforePaging() {
        var kind = CooperationKind.process;
        var docs = mock(CooperationDocumentDao.class);
        var refs = mock(CooperationReferences.class);
        var service = mock(CooperationService.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "documents", docs);
        ReflectionTestUtils.setField(service, "references", refs);
        doNothing().when(service).require(any(), eq("query"));
        doReturn(false).when(service).authorized(kind, "processId");
        var input = new CooperationController.Query(2, 20, null, "APPROVED", null, null, null, 25L, null,
                null, null, null, null, null, null, 9007199254740993L);
        assertThrows(BusinessException.class, () -> service.page(CooperationKind.buy, input));
        assertThrows(BusinessException.class, () -> service.page(kind, input));
        verifyNoInteractions(refs);
        doReturn(true).when(service).authorized(kind, "processId");
        assertThrows(BusinessException.class, () -> service.page(kind, input));
        verifyNoInteractions(docs);

        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "price-source"), CooperationDocument.class);
        when(refs.label(kind, "processId", input.processId())).thenReturn("绣花");
        when(refs.label(kind, "factoryId", input.factoryId())).thenReturn("甲厂");
        doReturn(true).when(service).authorized(kind, "factoryId");
        doReturn(true).when(service).authorized(kind, "status");
        doAnswer(call -> call.getArgument(1)).when(service).scoped(eq(kind), any(), eq(true));
        when(docs.selectPage(any(), any())).thenAnswer(call -> {
            Page<CooperationDocument> page = call.getArgument(0);
            LambdaQueryWrapper<CooperationDocument> wrapper = call.getArgument(1);
            var sql = wrapper.getSqlSegment();
            assertTrue(sql.contains("process_id =") && sql.contains("factory_id =") && sql.contains("status ="), sql);
            assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(input.processId(), 25L, "APPROVED")));
            assertEquals(2, page.getCurrent());
            return page.setTotal(20);
        });
        assertEquals(20, service.page(kind, input).total());
    }

    /** 第二段的可见供应商应排到首位，其他没有标签的关联不能按主键命中。 */
    @Test void supplierSortAndFilterRunAcrossBatchesBeforePagination() {
        var kind = CooperationKind.buy;
        var docs = mock(CooperationDocumentDao.class);
        var refs = mock(CooperationReferences.class);
        var service = mock(CooperationService.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "documents", docs);
        ReflectionTestUtils.setField(service, "references", refs);
        ReflectionTestUtils.setField(service, "design", mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "allocation", mock(CooperationAllocation.class));
        doNothing().when(service).require(kind, "query");
        doAnswer(call -> call.getArgument(1)).when(service).scoped(eq(kind), any(), eq(true));
        doAnswer(call -> "supplierId".equals(call.getArgument(1))).when(service).authorized(eq(kind), anyString());
        when(refs.label(kind, "supplierId", 1L)).thenReturn("Z厂");
        when(refs.label(kind, "supplierId", 501L)).thenReturn("A厂");
        var data = LongStream.rangeClosed(1, 501).mapToObj(id -> {
            var document = new CooperationDocument();
            document.id = id;
            document.supplierId = id;
            return document;
        }).toList();
        when(docs.selectPage(any(), any())).thenAnswer(call -> {
            Page<CooperationDocument> page = call.getArgument(0);
            return page.setRecords(page.getCurrent() == 1 ? data.subList(0, 500) : data.subList(500, 501));
        });
        var filter = new HeaderFilter();
        filter.setField("supplierName");
        filter.setValue("厂");
        var sort = new HeaderSort();
        sort.setField("supplierName");
        sort.setAsc(true);
        var input = new CooperationController.Query(1, 1, null, null, null, null, null, null, null, null, null, null,
                List.of(filter), sort);
        var result = service.page(kind, input);
        assertEquals(2, result.total());
        assertEquals("A厂", result.list().getFirst().fields().get("supplierName"));
        filter.setValue("399");
        assertEquals(0, service.page(kind, input).total());
    }
}
