package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesClosingTransferVO;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.allocate;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.transfer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 本次结案来源逐组核验，不能因缺一行或一个库的权限而返回不完整的恢复范围。 */
class StockClosingTransfersTest {
    private final StockDocumentDao documents = mock(StockDocumentDao.class);
    private final StockLineDao lines = mock(StockLineDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final StockReferences refs = mock(StockReferences.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class, org.mockito.AdditionalAnswers.returnsFirstArg());
    private final StockService service = new StockService(documents, lines, fields, null, scopes, resolver, null,
            refs, null, null, null, null);
    private final Map<Long, StockService.ClosingSource> sources = new LinkedHashMap<>();
    private final StockDocument origin = new StockDocument();
    private final StockDocument target = new StockDocument();
    private final StockLine first = line(40L, 501L, 12L, 5);
    private final StockLine second = line(40L, 502L, 11L, 4);
    private final StockLine moved = line(50L, 601L, null, 3);
    private final UserPermission user = new UserPermission();

    @BeforeAll
    static void initializeWrappers() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "sales-closing-transfer");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
    }

    @BeforeEach
    void setup() {
        user.setPermissionList(List.of("stock:transfer:query", "stock:allocate:query", "basic:warehouse:query"));
        RequestUtil.setPermissionSource(() -> user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(refs.visible(any(), anyString())).thenReturn(true);
        when(refs.label(any(), anyString(), anyLong())).thenReturn("可见");
        when(refs.canSeeLot(any(), anyLong())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,
                99L, List.of(), null, List.of(7L, 8L)));
        origin.id = 40L;
        origin.number = "PH";
        origin.kind = allocate.name();
        origin.status = "CLOSED";
        origin.warehouseId = 7L;
        origin.customerId = 6L;
        origin.version = 4;
        origin.allocationTransferId = 50L;
        target.id = 50L;
        target.number = "DB";
        target.kind = transfer.name();
        target.warehouseId = 7L;
        target.targetWarehouseId = 8L;
        target.status = "DRAFT";
        target.version = 0;
        target.allocationOriginId = origin.id;
        moved.allocationLineId = first.id;
        sources.put(12L, new StockService.ClosingSource(31L, "A"));
        sources.put(11L, new StockService.ClosingSource(31L, "A"));
        when(documents.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<StockDocument> query = call.getArgument(0);
            var sql = query.getSqlSegment();
            assertTrue(sql.contains("warehouse_id") && !sql.contains("FOR UPDATE"));
            if (query.getParamNameValuePairs().containsValue("transfer")) {
                assertTrue(sql.contains("target_warehouse_id"));
                return List.of(target);
            }
            assertTrue(query.getParamNameValuePairs().containsValue("allocate"));
            return List.of(origin);
        });
        when(lines.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<StockLine> query = call.getArgument(0);
            assertFalse(query.getSqlSegment().contains("FOR UPDATE"));
            if (query.getParamNameValuePairs().containsValue(40L)) return List.of(first, second);
            assertTrue(query.getParamNameValuePairs().containsValue(50L));
            return List.of(moved);
        });
        when(lines.sourceUsed(anyCollection(), isNull())).thenReturn(List.of(used(501L, 2), used(502L, 4)));
    }

    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    private static StockLine line(Long document, Long id, Long salesId, int amount) {
        var row = new StockLine();
        row.id = id;
        row.documentId = document;
        row.salesLineId = salesId;
        row.quantity = BigDecimal.valueOf(amount);
        row.lotId = 202L;
        row.skuId = 31L;
        row.po = "A";
        return row;
    }

    private static StockLine used(long id, int amount) {
        var row = new StockLine();
        row.sourceLineId = id;
        row.quantity = BigDecimal.valueOf(amount);
        return row;
    }

    private List<SalesClosingTransferVO> result() {
        return service.salesClosingTransfers(6L, 3, Map.of(50L, sources));
    }

    @Test
    void fullyShippedSaleLineIsIncludedAndReadOnlyQueriesUseBothWarehouseScopes() {
        var calls = new ArrayList<String>();
        RequestUtil.setOpenAccount(70L);
        RequestUtil.setSessionVerifier(() -> {});
        RequestUtil.setOpenRouteVerifier(calls::add);
        assertEquals(List.of(new SalesClosingTransferVO(3, List.of("12", "11"), "40", "PH", 4,
                "50", "DB", "DRAFT", 0)), result());
        assertEquals(List.of("GET /openapi/stock/allocate/{id}", "GET /openapi/stock/transfer/{id}"), calls);
        verify(scopes).read(any(), eq(transfer.scope), any(), any());
        verify(scopes).read(any(), eq(allocate.scope), any(), any());
        verify(documents, times(2)).selectList(any());
        verify(lines, times(2)).selectList(any());
        verify(lines).sourceUsed(anyCollection(), isNull());
        verifyNoMoreInteractions(documents, lines);
    }

    @Test
    void handledStatesRemainTraceableUntilSalesRowsAreReopened() {
        for (var status : List.of("DRAFT", "APPROVED", "POSTED", "VOID")) {
            target.status = status;
            target.version++;
            var row = result().getFirst();
            assertEquals(status, row.transferStatus());
            assertEquals(target.version, row.transferVersion());
        }
        target.status = "UNKNOWN";
        assertTrue(result().isEmpty());
        assertTrue(service.salesClosingTransfers(6L, 4, Map.of()).isEmpty());
    }

    @Test
    void unrelatedCustomerWarehousesStatusAndBrokenReverseKeysNeverMatch() {
        origin.customerId = 61L;
        assertTrue(result().isEmpty());
        origin.customerId = 6L;
        target.targetWarehouseId = 7L;
        assertTrue(result().isEmpty());
        target.targetWarehouseId = 8L;
        target.warehouseId = 80L;
        assertTrue(result().isEmpty());
        target.warehouseId = 7L;
        target.allocationOriginId = null;
        assertTrue(result().isEmpty());
        target.allocationOriginId = 40L;
        origin.allocationTransferId = 51L;
        assertTrue(result().isEmpty());
        origin.allocationTransferId = 50L;
        origin.status = "POSTED";
        assertTrue(result().isEmpty());
        verifyNoInteractions(lines);
    }

    @Test
    void incompleteSourceSameLotWrongLineQuantityOrSkuSuppressesEntireRecord() {
        sources.remove(11L);
        assertTrue(result().isEmpty());
        sources.put(11L, new StockService.ClosingSource(31L, "A"));
        moved.allocationLineId = second.id;
        assertTrue(result().isEmpty());
        moved.allocationLineId = first.id;
        moved.lotId = 203L;
        assertTrue(result().isEmpty());
        moved.lotId = 202L;
        moved.quantity = BigDecimal.valueOf(2);
        assertTrue(result().isEmpty());
        moved.quantity = BigDecimal.valueOf(3);
        moved.skuId = 32L;
        assertTrue(result().isEmpty());
        moved.skuId = 31L;
        second.po = "B";
        assertTrue(result().isEmpty());
        second.po = "A";
        when(lines.sourceUsed(anyCollection(), isNull())).thenReturn(List.of(used(501L, 2)));
        assertTrue(result().isEmpty());
    }

    @Test
    void hiddenSalesLineLotOrWarehouseDoesNotDiscloseThePublicHalfOfAPair() {
        when(refs.label(allocate, "salesLineId", 11L)).thenReturn(null);
        assertTrue(result().isEmpty());
        when(refs.label(allocate, "salesLineId", 11L)).thenReturn("可见");
        when(refs.canSeeLot(transfer, 202L)).thenReturn(false);
        assertTrue(result().isEmpty());
        when(refs.canSeeLot(transfer, 202L)).thenReturn(true);
        when(refs.label(transfer, "targetWarehouseId", 8L)).thenReturn(null);
        assertTrue(result().isEmpty());
    }

    @Test
    void noDataStillChecksDownstreamFieldMenuAndOpenRouteGrants() {
        when(fields.canView(transfer.resource, "targetWarehouseId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.salesClosingTransfers(6L, 3, Map.of()));
        when(fields.canView(transfer.resource, "targetWarehouseId")).thenReturn(true);
        when(fields.canView(allocate.resource, "salesLineId")).thenReturn(false);
        assertThrows(BusinessException.class, this::result);
        when(fields.canView(allocate.resource, "salesLineId")).thenReturn(true);
        user.setPermissionList(List.of("stock:allocate:query", "basic:warehouse:query"));
        assertThrows(BusinessException.class, this::result);
        RequestUtil.setOpenAccount(51L);
        assertThrows(BusinessException.class, this::result);
        verifyNoInteractions(documents, lines);
    }
}
