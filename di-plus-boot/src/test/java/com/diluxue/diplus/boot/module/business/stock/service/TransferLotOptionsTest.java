package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.transfer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 只用内存对象和查询包装器验证调拨原单选批，禁止按同批号或原调拨数量补账。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class TransferLotOptionsTest {
    private final StockDocument head = new StockDocument();
    private final StockLine row = new StockLine();
    private final StockDocumentDao heads = mock(StockDocumentDao.class);
    private final StockLineDao lines = mock(StockLineDao.class);
    private final StockReferences refs = mock(StockReferences.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private StockService service;

    /** 原调出仓 1，原调入仓 2，两个批号即使相同也必须按实际键定位。 */
    @BeforeEach
    void prepare() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "material-transfer-options");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
        var scopes = mock(DataScopeOperations.class, org.mockito.AdditionalAnswers.returnsFirstArg());
        service = new StockService(heads, lines, fields, null, scopes, resolver, null, refs, null, null, null, null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(refs.canSeeWarehouse(anyLong())).thenReturn(true);
        when(refs.visible(any(), anyString())).thenReturn(true);
        when(refs.canSeeLot(any(), anyLong())).thenReturn(true);
        head.id = 100L;
        head.number = "DB-0001";
        head.version = 3;
        head.warehouseId = 1L;
        head.targetWarehouseId = 2L;
        row.id = 101L;
        row.documentId = head.id;
        row.lotId = 99L;
        row.materialId = 62L;
        row.binId = 11L;
        row.targetBinId = 21L;
        when(lines.selectList(any())).thenReturn(List.of(row));
    }

    /** 清除当前测试使用的接口入口、用户和授权来源。 */
    @AfterEach
    void finish() {
        RequestUtil.remove();
    }

    /** 手工构造完整单号查询，不叠加任何扫码或销售来源。 */
    private Lookup query(String side) {
        return new Lookup(" DB-0001 ", null, "IN".equals(side) ? 2L : 1L, null, null, null, null, null, side);
    }

    /** 新批和原批在同一仓时仍按方向区分。原批拆成多行不会重复计入，调入批保持逐行身份。 */
    @Test
    void usesOnlyTheCorrectSideOfEachLine() {
        head.targetWarehouseId = head.warehouseId;
        var from = new StockLots.Lot();
        from.id = row.lotId;
        from.materialId = row.materialId;
        from.warehouseId = head.warehouseId;
        from.binId = row.binId;
        from.batch = "B01";
        var into = new StockLots.Lot();
        into.id = row.id;
        into.origin = "stock";
        into.originKind = "transfer";
        into.originId = head.id;
        into.materialId = row.materialId;
        into.warehouseId = head.targetWarehouseId;
        into.binId = row.targetBinId;
        into.batch = from.batch;
        var more = new StockLine();
        more.documentId = head.id;
        more.lotId = from.id;
        more.id = 102L;
        more.materialId = from.materialId;
        more.binId = row.binId;
        var rows = List.of(row, more);
        var lots = List.of(from, into);
        assertEquals(List.of(from), StockReferences.transferCandidates(head, rows, false, lots));
        assertEquals(List.of(into), StockReferences.transferCandidates(head, rows, true, lots));
        // 主键冲突、错原单、错仓、错规格及历史跨单关联均不可用。
        assertTrue(StockReferences.transferCandidates(head, rows, true, List.of(into, into)).isEmpty());
        into.originId = 22L;
        assertTrue(StockReferences.transferCandidates(head, rows, true, lots).isEmpty());
        into.originId = head.id;
        into.warehouseId = 3L;
        assertTrue(StockReferences.transferCandidates(head, rows, true, lots).isEmpty());
        from.skuId = 5L;
        assertTrue(StockReferences.transferCandidates(head, rows, false, lots).isEmpty());
        from.skuId = null;
        more.documentId = 87L;
        assertTrue(StockReferences.transferCandidates(head, rows, false, lots).isEmpty());
    }

    /** 只按原单号、业务类型、已过账状态与当前仓定位，预留重标无对应实物批。 */
    @Test
    void selectsOnlyPostedPhysicalTransfersByExactNumber() {
        doAnswer(call -> {
            LambdaQueryWrapper<StockDocument> query = call.getArgument(0);
            var sql = query.getSqlSegment();
            assertTrue(sql.contains("kind =") && sql.contains("status =") && sql.contains("number ="));
            assertTrue(sql.contains("reservation_hold_id IS NULL") && !sql.contains("LIKE"));
            var values = query.getParamNameValuePairs().values();
            assertTrue(values.contains("POSTED") && values.contains(head.number) && values.contains(transfer.name()));
            if (values.contains(head.targetWarehouseId)) assertTrue(sql.contains("target_warehouse_id ="));
            else assertTrue(values.contains(head.warehouseId) && sql.contains("warehouse_id ="));
            return List.of(head);
        }).when(heads).selectList(any());
        var result = List.of(Map.<String, Object>of("value", row.id.toString()));
        when(refs.transferOptions(head, List.of(row), true)).thenReturn(result);
        assertEquals(result, service.options(transfer, "lotId", query("IN")));
        service.options(transfer, "lotId", query("OUT"));
        verify(refs).transferOptions(head, List.of(row), false);
        when(refs.canSeeLot(transfer, row.lotId)).thenReturn(false);
        assertTrue(service.options(transfer, "lotId", query("IN")).isEmpty());
        verify(refs, times(1)).transferOptions(head, List.of(row), true);
    }

    /** 历史重号、大小写被数据库宽松匹配及原仓无权均不返回候选。 */
    @Test
    void rejectsAmbiguousMissingOrRestrictedSources() {
        when(heads.selectList(any())).thenReturn(List.of(head, head)).thenReturn(List.of(head));
        assertTrue(service.options(transfer, "lotId", query("IN")).isEmpty());
        head.number = "db-0001";
        assertTrue(service.options(transfer, "lotId", query("IN")).isEmpty());
        head.number = "DB-0001";
        when(refs.canSeeWarehouse(head.warehouseId)).thenReturn(false);
        assertTrue(service.options(transfer, "lotId", query("IN")).isEmpty());
        verifyNoInteractions(lines);
    }

    /** 拒绝其他入口、混用参数、隐藏字段和无写权访问，不能回退为普通选项。 */
    @Test
    void rejectsUnauthorizedOrMixedQueriesBeforeReadingDocuments() {
        assertThrows(BusinessException.class, () -> service.options(StockKind.count, "lotId", query("OUT")));
        assertThrows(BusinessException.class, () -> service.options(transfer, "binId", query("IN")));
        assertThrows(BusinessException.class, () -> service.options(transfer, "lotId", query("BAD")));
        var mixed = new Lookup(head.number, null, 1L, null, null, "100", null, null, "OUT");
        assertThrows(BusinessException.class, () -> service.options(transfer, "lotId", mixed));
        when(fields.canView(transfer.resource, "number")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.options(transfer, "lotId", query("IN")));
        when(fields.canView(transfer.resource, "number")).thenReturn(true);
        when(fields.canEdit(anyString(), eq("lines"))).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.options(transfer, "lotId", query("IN")));
        when(fields.canEdit(anyString(), eq("lines"))).thenReturn(true);
        RequestUtil.setInterfaceEntry(null);
        assertThrows(BusinessException.class, () -> service.options(transfer, "lotId", query("IN")));
        verifyNoInteractions(heads, lines);
    }
}
