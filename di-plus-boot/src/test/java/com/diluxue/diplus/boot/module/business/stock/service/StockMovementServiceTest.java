package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.query.StockMovementQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO.SourceColumn;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import java.util.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StockMovementServiceTest {
    private final Map<List<Object>, StockVO> groups = new LinkedHashMap<>();
    private final StockMovementQueryDTO query = new StockMovementQueryDTO();
    private final Set<String> keys = Set.of("warehouseName", "status", "styleName", "unit", "quantity", "amount", "pendingOut");

    private void add(String warehouse, String style, String unit, String status, String qty, String amount) {
        query.setKind(StockKind.sale);
        query.setMode("item");
        Map<String, Object> head = Map.of("warehouseId", warehouse, "warehouseName", "同名仓库", "status", status);
        Map<String, Object> line = new LinkedHashMap<>(Map.of("styleId", style, "styleName", "同名款", "unit", unit, "quantity", qty));
        if (amount != null) line.put("amount", amount);
        StockMovementService.collect(groups, query, head, line, StockMovementService.project(head, line, keys));
    }

    @Test
    void filtersReservationRelabelsBeforeCountingAndSupportsSubmittedCounts() throws NoSuchFieldException {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "movement"), StockDocument.class);
        for (var state : List.of("DRAFT", "APPROVED", "POSTED", "VOID")) {
            var input = new Query(1, 20, null, state, null, null, null, null);
            var filter = StockService.movementFilter(Wrappers.lambdaQuery(StockDocument.class), StockKind.transfer, input);
            assertTrue(filter.getSqlSegment().contains("reservation_hold_id IS NULL"));
            assertFalse(filter.getSqlSegment().contains("target_warehouse_id"));
        }
        var pattern = StockMovementQueryDTO.class.getDeclaredField("status").getAnnotation(jakarta.validation.constraints.Pattern.class);
        assertTrue("SUBMITTED".matches(pattern.regexp()));
        var count = StockService.movementFilter(Wrappers.lambdaQuery(StockDocument.class), StockKind.count,
                new Query(1, 20, null, "SUBMITTED", null, null, null, null));
        assertFalse(count.getSqlSegment().contains("reservation_hold_id"));
        assertTrue(count.getParamNameValuePairs().containsValue("SUBMITTED"));
    }

    @Test
    void separatesWarehousesStylesUnitsAndStates() {
        add("1", "10", "米", "APPROVED", "0.12", "0");
        add("1", "10", "米", "APPROVED", "0.00000001", null);
        add("1", "10", "件", "APPROVED", "1", "2");
        add("2", "10", "米", "APPROVED", "1", "2");
        add("1", "11", "米", "APPROVED", "1", "2");
        add("1", "10", "米", "POSTED", "1", "2");
        var rows = groups.values().stream().map(StockVO::fields).toList();
        assertEquals(5, rows.size());
        assertEquals("0.12000001", rows.getFirst().get("pendingOut"));
        assertEquals("0", rows.getLast().get("pendingOut"));
        assertFalse(rows.getFirst().containsKey("amount"));
        assertFalse(rows.getFirst().containsKey("warehouseId"));
        assertFalse(rows.getFirst().containsKey("styleId"));
    }

    @Test
    void countsEachUnpostedLineOnceAndNeverCountsClosedOrVoided() {
        for (var state : List.of("DRAFT", "APPROVED", "CLOSED", "VOID", "POSTED")) {
            var row = StockMovementService.project(Map.of("status", state), Map.of("quantity", "2.3", "price", "30"),
                    Set.of("pendingIn", "pendingOut"));
            var expected = Set.of("DRAFT", "APPROVED").contains(state) ? "2.3" : "0";
            assertEquals(Map.of("pendingIn", expected, "pendingOut", expected), row);
        }
    }

    @Test
    void inaccessibleFieldCannotBeUsedAsKeywordOrGroup() {
        query.setKeyword("10");
        add("1", "10", "件", "POSTED", "10", "10");
        assertTrue(groups.isEmpty());
        query.setKeyword(null);
        StockMovementService.collect(groups, query, Map.of(), Map.of(),
                new HashMap<>(Map.of("warehouseName", "总仓", "unit", "件", "quantity", "2", "status", "已过账")));
        assertTrue(groups.isEmpty());
    }

    @Test
    void verifiesSourcePermissionsAndCountsPackagingOncePerDocument() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var source = mock(StockService.class);
            var packing = mock(PackingService.class);
            var access = mock(FieldAccess.class);
            var service = new StockMovementService(source, packing, access, mock(PageDesignService.class));
            query.setKind(StockKind.sale);
            query.setMode("document");
            query.setPageNum(1L);
            query.setPageSize(1L);
            when(source.authorized(eq(StockKind.sale), anyString())).thenReturn(true);
            when(access.canView(anyString(), anyString())).thenReturn(true);
            var first = new StockVO(Map.of("id", "11", "number", "C1", "warehouseId", "3", "warehouseName", "甲仓",
                    "status", "DRAFT", "lines", List.of(Map.of("id", "13", "quantity", "2", "unit", "件"),
                    Map.of("id", "14", "quantity", "3", "unit", "件"))));
            var second = new StockVO(Map.of("id", "12", "number", "C2", "warehouseId", "3", "warehouseName", "甲仓",
                    "status", "POSTED", "lines", List.of(Map.of("id", "15", "quantity", "4", "unit", "件"))));
            when(source.movementPage(eq(StockKind.sale), any())).thenReturn(new StockVO.Listing(2, List.of(first, second)));
            when(packing.remaining(StockKind.sale, List.of(11L, 12L))).thenReturn(Map.of(11L, 2));
            var result = service.page(query);
            assertEquals(2, result.total());
            assertEquals(1, result.list().size());
            assertEquals("5", result.list().getFirst().fields().get("pendingOut"));
            assertEquals("2", result.list().getFirst().fields().get("pendingPack"));
            var sheet = service.export(query);
            verify(source).require(StockKind.sale, "export");
            assertEquals(2, sheet.rows().size());
            assertEquals("", sheet.rows().getLast().get("pendingPack"));
            assertFalse(sheet.rows().getFirst().containsKey("id"));
            when(access.canView("stockPacking", "packed")).thenReturn(false);
            assertFalse(service.page(query).list().getFirst().fields().containsKey("pendingPack"));
            var filter = new PageParam.HeaderFilter();
            filter.setField("pendingPack");
            filter.setValue("2");
            query.setHeaderFilters(List.of(filter));
            assertThrows(BusinessException.class, () -> service.page(query));
        } finally {
            RequestUtil.setRequestUser(null);
        }
    }

    @Test
    void partialAllocationsAreNotCountedTwiceAndHiddenOnIncompleteSources() {
        var cells = new LinkedHashMap<String, Object>();
        var line = Map.of("quantity", "6.3");
        StockMovementService.allocation(cells, line, null);
        assertFalse(cells.containsKey("unassigned"));
        StockMovementService.allocation(cells, line, new java.math.BigDecimal("4.2"));
        assertEquals("2.1", cells.get("unassigned"));
        StockMovementService.allocation(cells, line, new java.math.BigDecimal("6.3"));
        assertEquals("0", cells.get("unassigned"));
    }

    @Test
    void filtersAfterAggregationAndSortsDecimalNumbers() {
        add("1", "10", "件", "POSTED", "1", null);
        add("1", "10", "件", "POSTED", "1", null);
        add("1", "11", "件", "POSTED", "10", null);
        var rows = new ArrayList<>(groups.values());
        var sort = new PageParam.HeaderSort();
        sort.setField("quantity");
        sort.setAsc(false);
        query.setHeaderSort(sort);
        var columns = List.of(new SourceColumn("quantity", "数量", true, true));
        StockMovementService.apply(rows, query, columns);
        assertEquals("10", rows.getFirst().fields().get("quantity"));
        var filter = new PageParam.HeaderFilter();
        filter.setField("quantity");
        filter.setValue("2");
        query.setHeaderFilters(List.of(filter));
        StockMovementService.apply(rows, query, columns);
        assertEquals(1, rows.size());
        assertEquals("2", rows.getFirst().fields().get("quantity"));
    }
}
