package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController.Query;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.ServletRequestDataBinder;
import java.util.stream.LongStream;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 主单审批、资格、联合来源键及精度边界。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class NoticeServiceTest {
    /** 独立领用的真实来源和版本必须一起持久化，切换来源后清空原有语义。 */
    @Test
    void independentSourcesDoNotBorrowOrderKeysOrAutomation() {
        var doc = new NoticeDocument();
        doc.sourceType = "stock";
        doc.sourceId = doc.warehouseId = 17L;
        var line = new NoticeLine();
        for (String key : List.of("12", "17/12/0", "style/12/0", "stock/00/1", "stock/9/-1",
                "stock/9223372036854775808/1", "stock/12/2147483648")) {
            assertThrows(BusinessException.class, () -> NoticeService.bind(doc, line, key));
        }
        NoticeService.bind(doc, line, "stock/9007199254740993/0");
        assertEquals(9007199254740993L, line.stockLotId);
        assertEquals("stock/9007199254740993/0", NoticeService.demandKey(doc, line));
        line.sourceBatch = "批次甲";
        doc.sourceType = "style";
        NoticeService.bind(doc, line, "style/7/2");
        assertEquals(7L, line.itemMaterialId);
        assertEquals(2, line.sourceRevision);
        assertNull(line.sourceBatch);
        assertNull(line.stockLotId);
        assertEquals("style/7/2", NoticeService.demandKey(doc, line));
        doc.sourceType = "plan";
        NoticeService.bind(doc, line, "17/8/9");
        assertNull(line.itemMaterialId);
        assertNull(line.sourceRevision);
        for (String action : List.of("autoAllot", "autoIssue", "forceOut", "forceReview", "split", "countResidue")) {
            assertThrows(BusinessException.class, () -> NoticeService.checkIndependentAction(action));
        }
        for (String action : List.of("approve", "unapprove", "allocate", "release", "transfer", "void", "delete")) {
            assertDoesNotThrow(() -> NoticeService.checkIndependentAction(action));
        }
    }

    /** 按实际 GET 参数绑定，过滤中文状态和来源，同时使用数量数值排序。 */
    @Test
    void bindsHeadersAndRejectsUnknownDuplicateOrHiddenColumns() {
        if (TableInfoHelper.getTableInfo(NoticeDocument.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "notice"), NoticeDocument.class);
        }
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = new NoticeService(null, null, null, null, null, null, fields, null, null, null, null, null, null);
        var request = new MockHttpServletRequest();
        request.addParameter("pageNum", "1");
        request.addParameter("pageSize", "20");
        request.addParameter("headerFilters[0].field", "status");
        request.addParameter("headerFilters[0].value", "已配库");
        request.addParameter("headerFilters[1].field", "sourceType");
        request.addParameter("headerFilters[1].value", "生产%订单");
        request.addParameter("headerSort.field", "totalQuantity");
        request.addParameter("headerSort.asc", "false");
        var input = new Query();
        var binder = new ServletRequestDataBinder(input);
        binder.bind(request);
        assertFalse(binder.getBindingResult().hasErrors());
        var query = Wrappers.lambdaQuery(NoticeDocument.class);
        assertNull(service.applyHeaders(NoticeKind.fabric, input, query));
        var sql = query.getSqlSegment();
        assertTrue(sql.contains("已配库") && sql.contains("物料加工") && sql.contains("total_quantity DESC"));
        assertFalse(sql.contains("生产%订单"));
        assertTrue(query.getParamNameValuePairs().containsValue("%生产\\%订单%"));
        when(fields.canView("noticeFabric", "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.applyHeaders(NoticeKind.fabric, input, query));
        input.getHeaderSort().setField("sourceId");
        assertThrows(BusinessException.class, () -> service.applyHeaders(NoticeKind.accessory, input, query));
        input.getHeaderSort().setField("remark");
        input.getHeaderFilters().getLast().setField("status");
        assertThrows(BusinessException.class, () -> service.applyHeaders(NoticeKind.accessory, input, query));
    }

    /** 最后一批可见制单排在前页。无标签的内部编号不能参与筛选。 */
    @Test
    void filtersVisibleSourceLabelsAcrossBatchesBeforePaging() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("noticeAccessory","warehouseId")).thenReturn(false);
            var scopes = mock(DataScopeOperations.class, call -> call.getArgument(0));
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
            var docs = mock(NoticeDao.class);
            var sources = mock(NoticeSource.class);
            var service = new NoticeService(docs, null, sources, null, scopes, resolver, fields,
                    mock(PageDesignService.class), null, null, null, null, null);
            var rows = LongStream.rangeClosed(1, 501).mapToObj(i -> {
                var doc = new NoticeDocument();
                doc.id = i;
                doc.kind = "accessory";
                doc.sourceType = "plan";
                doc.sourceId = 123L;
                doc.mpsId = i;
                return doc;
            }).toList();
            when(docs.selectPage(any(), any())).thenReturn(new Page<NoticeDocument>().setRecords(rows.subList(0,500)))
                    .thenReturn(new Page<NoticeDocument>().setRecords(rows.subList(500,501)));
            when(docs.selectList(any())).thenReturn(List.of(rows.getLast()));
            when(sources.headers(eq(NoticeKind.accessory), anyList())).thenReturn(Map.of(
                    1L, new NoticeSource.Source("MO-123", "ZD-2", Map.of()),
                    501L, new NoticeSource.Source("MO-123", "ZD-1", Map.of())));
            var input = new Query(1, 1, null, null, null, null, null, null, null, null);
            var filter = new PageParam.HeaderFilter();
            filter.setField("sourceIdLabel");
            filter.setValue("123");
            var sort = new PageParam.HeaderSort();
            sort.setField("mpsIdLabel");
            sort.setAsc(true);
            input.setHeaderFilters(List.of(filter));
            input.setHeaderSort(sort);
            var result = service.page(NoticeKind.accessory, input);
            assertEquals(2, result.total());
            assertEquals("501", result.list().getFirst().fields().get("id"));
            verify(sources).requireHeaderAccess(NoticeKind.accessory, true);
            verify(docs, times(2)).selectPage(any(), any());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 不可穿透审核，也不可将已转单的配库再转一次。 */
    @Test
    void requireApprovalAndSingleTransfer() {
        assertThrows(BusinessException.class,()->NoticeService.next("DRAFT","allocate"));
        var approved=NoticeService.next("DRAFT","approve");
        assertEquals("DRAFT",NoticeService.next(approved,"unapprove"));
        var allocated=NoticeService.next(approved,"allocate");
        assertEquals(approved,NoticeService.next(allocated,"release"));
        assertEquals("VOID",NoticeService.next(allocated,"void"));
        var transferred=NoticeService.next(allocated,"transfer");
        assertEquals("TRANSFERRED",transferred);
        for (String action:List.of("allocate","release","transfer","delete","post","reverse")) {
            assertThrows(BusinessException.class,()->NoticeService.next(transferred,action));
        }
    }

    /** 数量只收非零十进制文本，不以浮点数截断。 */
    @Test
    void respectPrecisionAndDates() {
        assertEquals(new BigDecimal("0.00000001"),NoticeService.parse("quantity","0.00000001"));
        for (String value:List.of("-1","0","0.000000001","1e2","10000000000000000")) {
            assertThrows(BusinessException.class,()->NoticeService.parse("quantity",value));
        }
        assertThrows(BusinessException.class,()->NoticeService.parse("date","2026-02-29"));
        assertThrows(BusinessException.class,()->NoticeService.parse("sourceType","issue"));
    }

    /** 生产行必须属于当前计划，外协行不能混用组合键。 */
    @Test
    void protectCompositeSourceIdentity() {
        var doc=new NoticeDocument();
        doc.sourceId=21L;
        doc.sourceType="plan";
        var row=new NoticeLine();
        for (String key:List.of("22/30/31","31","21/30/31/32","21/30/0","21/00/3")) {
            assertThrows(BusinessException.class,()->NoticeService.bind(doc,row,key));
        }
        NoticeService.bind(doc,row,"21/30/31");
        assertEquals("21/30/31",NoticeService.demandKey(doc,row));
        doc.sourceType="process";
        assertThrows(BusinessException.class,()->NoticeService.bind(doc,row,"21/30/31"));
        NoticeService.bind(doc,row,"40");
        assertEquals("40",NoticeService.demandKey(doc,row));
        assertNull(row.bomId);
        assertNull(row.styleLineId);
    }

    /** 同一来源不得重复占量或拆行绕过上限。 */
    @Test
    void enforceDemandLimitAndUniqueness() {
        var doc=new NoticeDocument();
        doc.sourceType="material";
        var row=new NoticeLine();
        row.sourceLineId=91L;
        row.quantity=new BigDecimal("3");
        var demand=new NoticeSource.Demand("91","第 1 行",11L,"布",null,null,"米",new BigDecimal("2.5"));
        var source=new NoticeSource.Source("A",null,Map.of("91",demand));
        doc.lines=List.of(row);
        assertThrows(BusinessException.class,()->NoticeService.validateLines(doc,source));
        row.quantity=demand.remaining();
        NoticeService.validateLines(doc,source);
        assertEquals(11L,row.materialId);
        assertEquals(demand.remaining(),doc.totalQuantity);
        doc.lines=List.of(row,row);
        assertThrows(BusinessException.class,()->NoticeService.validateLines(doc,source));
    }
}
