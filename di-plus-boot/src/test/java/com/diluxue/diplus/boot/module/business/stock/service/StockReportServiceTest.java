package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Query;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao.Safety;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 库存报表按仓库及档案授权裁剪、按期间结存、按安全库存预警。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class StockReportServiceTest {
    private final StockReportSources sources = mock(StockReportSources.class);
    private final StockLots lots = mock(StockLots.class);
    private final StockReportDao dao = mock(StockReportDao.class);
    private final StockReportService service = new StockReportService(sources, lots, dao);
    private static final Safety LIMIT = new Safety(123L, 2L, 1L, null, 9L, "件", BigDecimal.TEN, BigDecimal.valueOf(15));

    /** 每项测试显式设置可见商品与返回字段，未授权商品不会进入集合。 */
    private void visible(StockReportKind kind, Set<String> keys) {
        when(sources.access(eq(kind), anyBoolean())).thenReturn(keys);
        when(sources.warehouses(null)).thenReturn(Map.of(1L, "一号仓"));
        when(sources.items(eq(kind), eq(keys), anySet())).thenReturn(Map.of(new Product(null, 9L),
                new Item("成品", "SC-01", "套装", keys)));
    }

    /** 模拟同一仓库不同批次，含一个预占。 */
    private static Lot lot(long id, String value) {
        var lot = new Lot();
        lot.id = id;
        lot.styleId = 9L;
        lot.warehouseId = 1L;
        lot.unit = "件";
        lot.color = "蓝色";
        lot.size = "L";
        lot.po = "线上";
        lot.batch = "LOT-" + id;
        lot.balance = new BigDecimal(value);
        lot.available = lot.balance.subtract(BigDecimal.ONE);
        return lot;
    }

    /** 列表和下钻用完全相同的筛选。 */
    private static Query filter(String keyword, Long group) {
        return new Query(1, 20, keyword, null, null, null, null, null, null, false, null, null, null, group);
    }

    /** 数量精度、异尺码/异仓分组、伪造分组和不可见商品。 */
    @Test
    void groupsThenDrillsOnlyVisibleMembers() {
        var keys = Set.of("itemCode", "unit", "size", "batch", "balance", "available", "reserved");
        visible(summary, keys);
        var other = lot(4, "7");
        other.size = "M";
        var hidden = lot(5, "77");
        hidden.styleId = 99L;
        var outside = lot(6, "88");
        outside.warehouseId = 2L;
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(2, "2.00000011"), lot(1, "5"), other, hidden, outside));

        var page = service.page(summary, filter(null, null));
        assertEquals(2, page.total());
        var first = page.list().getFirst();
        assertEquals("1", first.id);
        assertNull(first.batch);
        assertEquals(new BigDecimal("7.00000011"), first.balance);
        assertEquals(new BigDecimal("5.00000011"), first.available);
        assertEquals(new BigDecimal("2.00000000"), first.reserved);
        assertEquals(2, service.page(summary, filter(null, 1L)).total());
        assertEquals(0, service.page(summary, filter(null, 5L)).total());
        assertEquals(0, service.page(summary, filter("LOT-2", 1L)).total());
        assertEquals(0, service.page(summary, filter("蓝色", null)).total());
    }

    /** 同一商品没有库存也须预警，边界值不误报，无状态权时默认展示全部。 */
    @Test
    void warningsIncludeProductsWithoutLotsAndRespectVisibility() {
        visible(warning, Set.copyOf(warning.columns));
        when(sources.safety(Set.of(1L))).thenReturn(List.of(LIMIT));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of());
        var result = service.page(warning, filter(null, null)).list().getFirst();
        assertEquals("低于下限", result.warningStatus);
        assertEquals(BigDecimal.ZERO, result.available);
        assertEquals("123", result.id);
        assertEquals(0, service.page(warning, filter(null, 123L)).total());
        assertEquals("正常", StockReportService.warningStatus(BigDecimal.TEN, LIMIT));
        assertEquals("正常", StockReportService.warningStatus(BigDecimal.valueOf(15), LIMIT));
        assertEquals("高于上限", StockReportService.warningStatus(BigDecimal.valueOf(16), LIMIT));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1, "11")));
        assertEquals(0, service.page(warning, filter(null, null)).total());
        visible(warning, Set.of("itemCode", "available"));
        var row = service.page(warning, filter(null, null)).list().getFirst();
        assertNull(row.warningStatus);
        assertNull(row.lowerQuantity);
        assertNull(row.balance);
    }

    /** 无商品权限或无仓库权限时，导出及流水不能通过批次键读取。 */
    @Test
    void disallowsOutOfScopeEventsAndEmptyWarehouseQueries() {
        visible(finished, Set.of("itemName", "eventTime"));
        when(sources.warehouses(null)).thenReturn(Map.of());
        assertTrue(service.export(finished, filter(null, null)).rows().isEmpty());
        verifyNoInteractions(lots);
        when(lots.byIds(List.of(1L), false)).thenReturn(List.of(lot(1, "2")));
        assertThrows(BusinessException.class, () -> service.events(finished, 1L, 1, 10, null, null));
        verifyNoInteractions(dao);
    }

    /** 期间报表只统计截止日已有流水的批次，流水数量授权与日期条件独立。 */
    @Test
    void reportPeriodAndEventPermissions() {
        var keys = Set.of("itemName", "opening", "closing", "eventTime", "actionName");
        visible(report, keys);
        var start = LocalDate.of(2026, 12, 1);
        var end = LocalDate.of(2026, 12, 31);
        var after = end.plusDays(1).atStartOfDay();
        var query = new Query(1, 20, null, null, null, null, null, null, null, true, null, start, end, null);
        var a = lot(1, "15");
        when(lots.list(Set.of(1L), true)).thenReturn(List.of(a, lot(2, "19")));
        var period = new StockReportVO();
        period.id = "1";
        period.opening = BigDecimal.ONE;
        period.inbound = BigDecimal.TEN;
        period.closing = BigDecimal.valueOf(11);
        when(dao.periods(List.of(1L, 2L), start.atStartOfDay(), after)).thenReturn(List.of(period));
        var row = service.page(report, query).list().getFirst();
        assertEquals(BigDecimal.ONE, row.opening);
        assertEquals(BigDecimal.valueOf(11), row.closing);
        assertNull(row.inbound);
        assertNull(row.balance);

        when(lots.byIds(List.of(1L), true)).thenReturn(List.of(a));
        when(sources.warehouses(1L)).thenReturn(Map.of(1L, "一号仓"));
        var event = new StockReportVO.Event();
        event.delta = BigDecimal.ONE;
        event.runningBalance = BigDecimal.TEN;
        event.actionName = "库存入库";
        when(dao.events(1L, start.atStartOfDay(), after, 10L, 10)).thenReturn(List.of(event));
        var result = service.events(report, 1L, 2, 10, start, end).list().getFirst();
        assertEquals("库存入库", result.actionName);
        assertNull(result.runningBalance);
        assertNull(result.delta);
        assertThrows(BusinessException.class, () -> StockReportService.window(end, start, keys));
        assertThrows(BusinessException.class, () -> StockReportService.window(start, end, Set.of()));
    }

    /** 导出按当前层级选列；隐藏值既不能输出也不能用来筛选。 */
    @Test
    void exportUsesVisibleColumnsAndPreservesSignificantDecimals() {
        visible(finished, Set.of("itemName", "balance"));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1, "1000.00000000"), lot(2, "0.00000011")));
        assertTrue(service.export(finished, filter("LOT", null)).rows().isEmpty());
        var sheet = service.export(finished, filter(null, null));
        assertEquals(List.of("itemName", "balance"), sheet.columns());
        assertEquals("1000", StockReportExcelVO.of(sheet.rows().getFirst()).balance());
        assertEquals("0.00000011", StockReportExcelVO.of(sheet.rows().getLast()).balance());
        assertThrows(BusinessException.class, () -> StockReportService.validate(summary, filter("X", null), Set.of("balance")));
        for (var kind : values()) {
            assertFalse(StockReportService.columns(kind, false, Set.copyOf(kind.columns)).contains("id"));
        }
    }

    /** 调用权与查看独立，缺一项来源字段不得通过库龄、占用或状态推知被隐藏的原值。 */
    @Test
    void exportAndSourceDependenciesAreEnforced() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var real = new StockReportSources(fields, null, null, null, null, null, null, null, dao, null);
        try (var grants = mockStatic(StockService.class)) {
            grants.when(() -> StockService.granted(anyString())).thenReturn(true);
            grants.when(() -> StockService.granted(finished.permission + "export")).thenReturn(false);
            assertThrows(BusinessException.class, () -> real.access(finished, true));
            when(fields.canView("stockFinished", "lastInboundTime")).thenReturn(false);
            when(fields.canView("stockFinished", "balance")).thenReturn(false);
            when(fields.canView("basicLocation", "code")).thenReturn(false);
            var visible = real.access(finished, false);
            assertFalse(visible.contains("ageDays"));
            assertFalse(visible.contains("binName"));
            assertFalse(visible.contains("reserved"));
            assertTrue(visible.contains("available"));
            when(fields.canView("stockSafety", "quantity")).thenReturn(false);
            var warningKeys = real.access(warning, false);
            assertFalse(warningKeys.contains("lowerQuantity"));
            assertFalse(warningKeys.contains("warningStatus"));
            assertTrue(warningKeys.contains("upperQuantity"));
            when(fields.canView("basicWarehouse", "name")).thenReturn(false);
            assertThrows(BusinessException.class, () -> real.access(summary, false));
        }
    }

    /** 日期统计仅对当前页的授权批次查询，不为完整列表逐行回表。 */
    @Test
    void datesAreFetchedInBatchForCurrentPageOnly() {
        visible(finished, Set.of("batch", "lastInboundTime", "ageDays"));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1, "1"), lot(2, "2")));
        var dates = new StockReportVO();
        dates.id = "2";
        dates.ageDays = "15";
        dates.lastInboundTime = "2026-01-01 09:23:10";
        dates.lastOutboundTime = "2026-01-02 13:00:00";
        when(dao.ages(eq(List.of(2L)), any(LocalDate.class))).thenReturn(List.of(dates));
        var query = new Query(2, 1, null, null, null, null, null, null, null, false, null, null, null, null);
        var page = service.page(finished, query);
        assertEquals(2, page.total());
        assertEquals("15", page.list().getFirst().ageDays);
        assertNull(page.list().getFirst().lastOutboundTime);
        verify(dao, times(1)).ages(anyCollection(), any(LocalDate.class));
    }

    /** 导出流水复核批次、来源及独立操作权，只返回获准的列。 */
    @Test
    void eventWorkbookExcludesIdsAndUnauthorizedBalance() {
        visible(summary, Set.of("itemCode", "actionName", "delta"));
        when(lots.byIds(List.of(1L), false)).thenReturn(List.of(lot(1, "3")));
        when(sources.warehouses(1L)).thenReturn(Map.of(1L, "一号仓"));
        var event = new StockReportVO.Event();
        event.id = "999";
        event.delta = new BigDecimal("-0.00000011");
        event.actionName = "库存出库";
        event.runningBalance = BigDecimal.ONE;
        when(dao.events(1L, null, null, 0L, 1_048_575)).thenReturn(List.of(event));
        var sheet = service.exportEvents(summary, 1L, null, null);
        verify(sources).access(summary, true);
        assertEquals(List.of("actionName", "delta"), sheet.columns());
        assertNull(sheet.rows().getFirst().runningBalance);
        var columns = StockReportExcelVO.eventColumns(sheet.columns(), sheet.rows());
        assertEquals(List.of("-0.00000011"), columns.getLast().values());
        assertThrows(IllegalArgumentException.class, () -> StockReportExcelVO.eventColumns(List.of("id"), sheet.rows()));
    }

    /** 来源隐藏的指标不能生成空白商品行、误判异常或占用工作簿列。 */
    @Test
    void restrictedSourcesDoNotLeakEmptyRowsOrImplyAlerts() {
        visible(summary, Set.of("balance"));
        when(sources.items(eq(summary), anySet(), anySet())).thenReturn(Map.of(new Product(null, 9L),
                new Item("成品", "SC-01", "套装", Set.of())));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1, "12")));
        assertEquals(0, service.page(summary, filter(null, null)).total());
        assertTrue(service.export(summary, filter(null, null)).rows().isEmpty());

        visible(warning, Set.copyOf(warning.columns));
        when(sources.safety(Set.of(1L))).thenReturn(List.of(LIMIT));
        when(sources.items(eq(warning), anySet(), anySet())).thenReturn(Map.of(new Product(null, 9L),
                new Item("成品", "SC-01", "套装", Set.of("itemCode"))));
        assertEquals(0, service.page(warning, filter(null, null)).total());
        var all = new Query(1, 20, null, null, null, null, null, null, null, false, "全部", null, null, null);
        var sheet = service.export(warning, all);
        assertEquals(List.of("itemCode"), sheet.columns());
        assertEquals("SC-01", sheet.rows().getFirst().itemCode);
        assertNull(sheet.rows().getFirst().warningStatus);
    }

    /** 接口文本必须与导出一致，保留极小量及负数，不能出现 0E-10。 */
    @Test
    void responseKeepsPlainDecimalQuantities() {
        var mapper = new ObjectMapper();
        var row = new StockReportVO();
        row.reserved = new BigDecimal("0E-10");
        row.available = new BigDecimal("1000.0000000000");
        assertEquals("0", mapper.valueToTree(row).path("reserved").textValue());
        assertEquals("1000", mapper.valueToTree(row).path("available").textValue());
        var event = new StockReportVO.Event();
        event.delta = new BigDecimal("-1.1E-7");
        assertEquals("-0.00000011", mapper.valueToTree(event).path("delta").textValue());
    }
}
