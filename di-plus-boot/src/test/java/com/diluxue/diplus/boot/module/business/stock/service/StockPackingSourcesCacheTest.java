package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentMatchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.selfin;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 无库核验成品入库装箱来源批读对同一交接标签的批内缓存与跨请求不复用。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class StockPackingSourcesCacheTest {

    /**
     * 验证非锁定只读来源核验缓存共享交接结果（含空标签），且跨请求重新核验不沿用旧缓存。
     *
     * 执行流程：步骤一 -> 构造两单 5 行共享两个交接键的来源数据并走真实 packingSources 非锁分支 -> 步骤二 -> 核对只按不同交接键各查一次且两单全过
     * -> 步骤三 -> 再调一次核缓存不复用到下一请求 -> 最后令其中一键标签不可见，核对缓存空结果仍只查一次且含该键的单据整单剔除。
     *
     * @throws Exception 断言或反射初始化失败时向上抛出
     */
    @Test
    void nonLockPackingSourcesCachesSharedAndEmptyLabelsOnlyWithinOneBatch() throws Exception {
        // 初始化库存单据与明细实体表元数据，供真实 LambdaQueryWrapper 条件构造解析列名
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "packing-cache-test");
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
        TableInfoHelper.initTableInfo(assistant, StockLine.class);

        // 字段权限与数据范围协作者：本用例聚焦交接标签调用次数，字段与范围全部放行但保留真实来源行核验
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.query(any(LambdaQueryWrapper.class), any(DataScopeTypeEnum.class),
                ArgumentMatchers.<SFunction<StockDocument, Long>>any(), ArgumentMatchers.<SFunction<StockDocument, Long>>any()))
                .thenAnswer(call -> call.getArgument(0));
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any(DataScopeTypeEnum.class)))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of(), null, List.of()));
        var documents = mock(StockDocumentDao.class);
        var linesDao = mock(StockLineDao.class);
        var references = mock(StockReferences.class);
        when(references.visible(any(), anyString())).thenReturn(true);
        when(references.label(any(), anyString(), any())).thenReturn("SRC");
        when(references.canSeeDimension(any(), any(), anyString())).thenReturn(true);
        when(references.canSeeLot(any(), anyLong())).thenReturn(true);

        // 真实 StockService 并注入交接服务 ObjectProvider，记录 receiptLabel 的精确调用次数
        var service = new StockService(documents, linesDao, fields, mock(PageDesignService.class),
                scopes, resolver, null, references, null, null, null, null);
        var dispatch = mock(DispatchService.class);
        when(dispatch.receiptLabel(7001L)).thenReturn("JJ-1");
        when(dispatch.receiptLabel(7002L)).thenReturn("JJ-2");
        @SuppressWarnings("unchecked")
        ObjectProvider<DispatchService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(dispatch);
        ReflectionTestUtils.setField(service, "dispatchJobs", provider);

        // 两笔原单：第一笔 3 行共用交接 7001，第二笔 2 行共用交接 7002，每单内部单位一致
        var docA = head(101L);
        var docB = head(102L);
        when(documents.selectList(any())).thenReturn(List.of(docA, docB));
        var rows = new ArrayList<StockLine>();
        for (int i = 0; i < 3; i++) rows.add(line(101L, 7001L, 1000L + i));
        for (int i = 0; i < 2; i++) rows.add(line(102L, 7002L, 2000L + i));
        when(linesDao.selectList(any())).thenReturn(rows);

        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var previous = RequestContextHolder.getRequestAttributes();
        RequestContextHolder.resetRequestAttributes();
        try (var auth = mockStatic(RequestUtil.class); var menu = mockStatic(StpAdminUtil.class)) {
            auth.when(RequestUtil::getRequestUser).thenReturn(user);
            menu.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);

            // 首次非锁批读：5 行只触发 2 次不同交接标签查询，两张原单均通过来源核验
            List<StockDocument> first = service.packingSources(selfin, List.of(101L, 102L), false);
            assertEquals(2, first.size(), "docInvocations=" + mockingDetails(documents).getInvocations().size()
                    + " lineInvocations=" + mockingDetails(linesDao).getInvocations().size()
                    + " labelInvocations=" + mockingDetails(references).getInvocations().size()
                    + " dispatchInvocations=" + mockingDetails(dispatch).getInvocations().size());
            verify(dispatch, times(1)).receiptLabel(7001L);
            verify(dispatch, times(1)).receiptLabel(7002L);

            // 第二次批读必须重新查询：不得把上一请求的交接结果跨请求缓存复用
            service.packingSources(selfin, List.of(101L, 102L), false);
            verify(dispatch, times(2)).receiptLabel(7001L);
            verify(dispatch, times(2)).receiptLabel(7002L);

            // 7002 标签为空（含失权或交接来源不可见）时其所属单据整单剔除，空结果同样只查一次不重复放大
            clearInvocations(dispatch);
            when(dispatch.receiptLabel(7002L)).thenReturn((String) null);
            List<StockDocument> filtered = service.packingSources(selfin, List.of(101L, 102L), false);
            assertEquals(1, filtered.size());
            assertEquals(101L, filtered.getFirst().id);
            verify(dispatch, times(1)).receiptLabel(7001L);
            verify(dispatch, times(1)).receiptLabel(7002L);
        } finally {
            RequestContextHolder.setRequestAttributes(previous);
        }
    }

    /** 构造指定主键的自制成品入库草稿单头。 */
    private static StockDocument head(Long id) {
        // 单头对象仅填充来源核验需要的字段
        var doc = new StockDocument();
        // 设置主键、类别、编号与仓库归属
        doc.id = id;
        doc.kind = selfin.name();
        doc.number = "RK-" + id;
        doc.warehouseId = 33L;
        return doc;
    }

    /** 构造指定单据、交接与主键的单单位入库明细行。 */
    private static StockLine line(Long documentId, Long dispatchId, Long id) {
        // 明细对象设置稳定主键、来源键、数量单位和批次定位键
        var row = new StockLine();
        // 写入归属与外部键，保持 salesLineId/mpsLineId/sourceLineId 为空以隔离其它来源分支
        row.id = id;
        row.documentId = documentId;
        row.dispatchId = dispatchId;
        row.progressId = 12L;
        row.styleId = 11L;
        row.skuId = 17L;
        row.lotId = 99L;
        row.quantity = BigDecimal.ONE;
        row.unit = "件";
        return row;
    }
}
