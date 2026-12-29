package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.selfin;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 成品入库历史展示按本次投影去重，后续请求和实时操作不得共用。 */
class StockReceiptProjectionTest {
    /** 两行引用同一交接单。查看、汇总合计和标签共一次查询，撤权后整组隐藏。 */
    @Test
    void projectionChecksDispatchOnceAndLoadsAgainAfterRevocation() {
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var refs = mock(StockReferences.class);
        when(refs.visible(eq(selfin), anyString())).thenReturn(true);
        when(refs.canSeeDimension(eq(selfin), any(), anyString())).thenReturn(true);
        when(refs.label(eq(selfin), anyString(), anyLong())).thenReturn("可见");
        var lines = mock(StockLineDao.class);
        var service = new StockService(null, lines, access, mock(PageDesignService.class),
                null, null, null, refs, null, null, null, null);
        var dispatch = mock(DispatchService.class);
        var beans = new StaticListableBeanFactory();
        beans.addBean("dispatch", dispatch);
        ReflectionTestUtils.setField(service, "dispatchJobs", beans.getBeanProvider(DispatchService.class));
        when(dispatch.receiptLabel(9L)).thenReturn("JJ-9").thenReturn(null);
        var doc = new StockDocument();
        doc.id = 8L;
        var one = new StockLine();
        var two = new StockLine();
        one.id = 1L;
        two.id = 2L;
        for (var line : List.of(one, two)) {
            line.documentId = doc.id;
            line.dispatchId = 9L;
            line.progressId = 10L;
            line.styleId = 11L;
            line.unit = "件";
        }
        when(lines.selectList(any())).thenReturn(List.of(one,two));
        List<StockVO> shown = ReflectionTestUtils.invokeMethod(service, "project", selfin, List.of(doc), true, false);
        var data = (List<?>) shown.getFirst().fields().get("lines");
        assertEquals(2, data.size());
        assertEquals("JJ-9", ((Map<?,?>) data.getFirst()).get("dispatchName"));
        verify(dispatch).receiptLabel(9L);
        List<StockVO> hidden = ReflectionTestUtils.invokeMethod(service, "project", selfin, List.of(doc), true, false);
        assertEquals(List.of(), hidden.getFirst().fields().get("lines"));
        verify(dispatch, times(2)).receiptLabel(9L);
    }

    /** 報工引用和原始行键合并去重，只有历史授权成功的原行才有标签。 */
    @Test
    void historyLoadsUnionOnceAndKeepsMissingRowsHidden() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "receipt-history"), SupplyRecord.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var supply = mock(SupplyDao.class);
        var scopes = mock(DataScopeOperations.class, org.mockito.AdditionalAnswers.returnsFirstArg());
        var refs = new StockReferences(fields, scopes, null, null, null, null, null, null, null, null, null, null,
                null, null, supply, null, null, null, null, null, null, null, null, null);
        var mps = mock(MpsService.class);
        ReflectionTestUtils.setField(refs, "mps", mps);
        when(mps.authorized(anyString())).thenReturn(true);
        var report = new SupplyRecord();
        report.id = 2L;
        report.mpsLineId = 5L;
        when(supply.selectList(any())).thenReturn(List.of(report));
        when(mps.historyLines(Set.of(5L,6L))).thenReturn(Map.of(5L, new MpsService.Source(3L, "ZD-3", 4L, List.of())));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var previous = RequestContextHolder.getRequestAttributes();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        RequestUtil.setRequestUser(user);
        try {
            var first = new StockLine();
            first.progressId = 2L;
            first.mpsLineId = 5L;
            var second = new StockLine();
            second.mpsLineId = 6L;
            refs.preload(selfin, List.of(), List.of(first,second));
            assertEquals("ZD-3", refs.label(selfin, "mpsLineId", 5L));
            assertNull(refs.label(selfin, "mpsLineId", 6L));
            assertNull(refs.label(selfin, "progressId", 2L));
            verify(mps).historyLines(Set.of(5L,6L));
            verify(mps, times(1)).historyLines(anySet());
        } finally {
            RequestUtil.remove();
            RequestContextHolder.setRequestAttributes(previous);
        }
    }
}
