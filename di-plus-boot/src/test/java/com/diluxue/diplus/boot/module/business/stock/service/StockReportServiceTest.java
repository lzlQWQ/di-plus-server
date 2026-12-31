package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.domain.PageParam.HeaderFilter;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderSort;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.FinishedLotController.SkcQuery;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Query;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao.Safety;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportFields;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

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
    private final com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes notes =
            mock(com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes.class);
    private final StockReportService service = new StockReportService(sources, lots, dao, notes);
    private static final Safety LIMIT = new Safety(123L, 2L, 1L, null, 9L, "件", BigDecimal.TEN, BigDecimal.valueOf(15), null, null, null);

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
        return new Query(1, 20, keyword, null, null, null, null, null, null, false, null, null, null, group, null, null, null);
    }

    /** 执行流程：同批查询制单和库位 -> 检查真实单头及缺失标签 -> 开放请求和撤权后不恢复关联键。 */
    @Test
    void referencesFollowVisibleLabelsAndNeverUseExecutionLineAsOrder() {
        // 两批共用制单行，第二批缺少同仓库位标签。
        var a = lot(1L, "3");
        // 缺失库位标签不能由批次的原始库位键还原。
        var b = lot(2L, "4");
        a.binId = 81L;
        b.binId = 82L;
        a.mpsLineId = b.mpsLineId = 91L;
        // 行键和制单头键刻意不同，并覆盖超出浏览器精确整数范围的值。
        visible(finished, Set.of("warehouseName", "itemCode", "binName", "mpsNo"));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(a, b));
        when(sources.bins(anyList())).thenReturn(Map.of(1L, "A-1"));
        when(sources.mpsOrders(Set.of(91L))).thenReturn(Map.of(91L,
                new MpsService.Source(9007199254740993L, "ZD-1", 3L, List.of())));
        try {
            // 管理端批量回显，并验证同一制单只查一次。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var rows = service.page(finished, filter(null, null)).list();
            assertEquals("1", rows.getFirst().warehouseId);
            assertEquals("81", rows.getFirst().binId);
            assertNull(rows.getLast().binId);
            assertEquals("9007199254740993", rows.getFirst().mpsId);
            assertEquals("ZD-1", rows.getLast().mpsNo);
            verify(sources).mpsOrders(Set.of(91L));
            // 开放请求仍可读取原有编号和标签，新增键完全省略。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            var json = new ObjectMapper().valueToTree(service.page(finished, filter(null, null)).list().getFirst());
            assertEquals("ZD-1", json.path("mpsNo").asText());
            assertFalse(json.has("warehouseId") || json.has("binId") || json.has("mpsId"));
            // 隐藏目标字段后，即使来源仍有值也不回填。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            visible(finished, Set.of("itemCode"));
            var hidden = service.page(finished, filter(null, null)).list().getFirst();
            assertNull(hidden.warehouseId);
            assertNull(hidden.binId);
            assertNull(hidden.mpsId);
        } finally {
            // 清理现场，避免复用线程时继承管理端身份。
            RequestUtil.remove();
        }
    }

    /** 执行流程：无实存时核对预警主行 -> 复核单头号查看权 -> 撤回安全线上限查看权。 */
    @Test
    void warningUsesApprovedDocumentOnlyWhenRuleAndHeadAreVisible() {
        // 规则键 123、单头键 2、仓库键 1 互不等价。
        var keys = new HashSet<>(warning.columns);
        visible(warning, keys);
        when(sources.safety(Set.of(1L))).thenReturn(List.of(LIMIT));
        when(sources.canReferenceSafety()).thenReturn(true, false, true);
        try {
            // 即使无库存也应使用规则本身的仓库和单头。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var row = service.page(warning, filter(null, null)).list().getFirst();
            assertEquals("123", row.id);
            assertEquals("1", row.warehouseId);
            assertEquals("2", row.safetyId);
            // 规则单号或任一安全线缺权均不输出关联单头。
            assertNull(service.page(warning, filter(null, null)).list().getFirst().safetyId);
            keys.remove("upperQuantity");
            assertNull(service.page(warning, filter(null, null)).list().getFirst().safetyId);
        } finally {
            // 不向后续用例遗留管理端上下文。
            RequestUtil.remove();
        }
    }

    /** 执行流程：同款不同批次及库位汇总 -> 验证主档零值 -> 排除首批专有属性和开放平台新增值。 */
    @Test
    void skcCarriesAuthorizedStyleExtensionsOnly() {
        // SKU 及批次明细仍由原入口按批复核。
        var origins = mock(FinishedLotService.class);
        ReflectionTestUtils.setField(service, "finishedLots", origins);
        when(origins.origins(anyList(), eq(true))).thenReturn(Set.of(1L, 2L));
        // 两批同仓同款同色单位相同，主档零值必须保留。
        var keys = Set.copyOf(finished.columns);
        visible(finished, keys);
        var ext = Map.of("productItem_ext_88", "0");
        when(sources.items(eq(finished), eq(keys), anySet())).thenReturn(
                Map.of(new Product(null, 9L), new Item("成品", "SC-01", "套装", keys, ext)));
        when(sources.archiveFields(finished, null, keys, false)).thenReturn(Map.of("productItem_ext_88", archiveNumber()));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1L, "3"), lot(2L, "4")));
        try (var permissions = mockStatic(StockService.class)) {
            // 入口需独立操作权。
            permissions.when(() -> StockService.granted("stock:finished:skc")).thenReturn(true);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var row = service.skc(filter(null, null), false, new SkcQuery(null, null)).list().getFirst();
            assertEquals("1", row.warehouseId);
            assertEquals(ext, row.extensions);
            assertEquals(new BigDecimal("7"), row.balance);
            assertNull(row.batch);
            assertNull(row.size);
            assertNull(row.binId);
            assertNull(row.mpsId);
            // 网关即使进入管理端转发路径，也不能额外取得汇总扩展。
            RequestUtil.setOpenAccount(7L);
            var external = service.skc(filter(null, null), false, new SkcQuery(null, null)).list().getFirst();
            assertNull(external.extensions);
            assertNull(external.warehouseId);
        } finally {
            // 清理开放平台及管理端入口。
            RequestUtil.remove();
        }
    }

    /** 两种专用台账均先验证原单范围，再按建批来源字段裁剪筛选、明细和导出。 */
    @Test
    void dedicatedReportsRespectOriginScopeAndFields() {
        var inventory = mock(StockReferences.class);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "inventorySources", inventory);
        for (var kind : List.of(tool, consume)) {
            var keys = Set.of("warehouseName", "itemCode", "itemName", "batch", "balance", "color", "binName", "spec");
            when(sources.access(eq(kind), anyBoolean())).thenReturn(keys);
            when(sources.warehouses(null)).thenReturn(Map.of(1L, "一号仓"));
            when(sources.items(eq(kind), eq(keys), anySet())).thenReturn(Map.of(new Product(7L, null),
                    new Item("辅料", "GJ-01", "样品", keys)));
            // 同仓另一部门入库行不得参与汇总，授权行的颜色及库位不能从筛选与导出恢复。
            var allowed = lot(10L, "3");
            allowed.styleId = null;
            allowed.materialId = 7L;
            allowed.spec = "小号";
            allowed.hiddenSourceFields = Set.of("color", "binId");
            var denied = lot(20L, "5");
            denied.styleId = null;
            denied.materialId = 7L;
            var candidates = List.of(allowed, denied);
            when(lots.dedicated(kind, Set.of(1L), null, false)).thenReturn(candidates);
            when(inventory.dedicatedSources(kind, candidates)).thenReturn(List.of(allowed));
            var color = new Query(1, 20, null, null, null, "蓝色", null, null,
                    null, false, null, null, null, null, null, null, null);
            assertEquals(0L, service.page(kind, color).total());
            var exported = service.export(kind, filter(null, 10L));
            assertFalse(exported.columns().contains("color"));
            assertFalse(exported.columns().contains("binName"));
            assertEquals(1, exported.rows().size());
            assertEquals("小号", exported.rows().getFirst().spec);
            assertNull(exported.rows().getFirst().color);
            assertEquals("3", exported.rows().getFirst().balance.toString());
        }
        verifyNoInteractions(notes);
    }

    /** 专用库存页面已经通过建批、真实物料与仓库可见性检查。 */
    private Lot dedicatedBatch(StockReportKind kind, Set<String> keys, StockService movements) {
        var inventory = mock(StockReferences.class);
        ReflectionTestUtils.setField(service, "inventorySources", inventory);
        ReflectionTestUtils.setField(service, "movementDocuments", movements);
        var batch = lot(10L, "3");
        batch.styleId = null;
        batch.materialId = 7L;
        batch.origin = "stock";
        batch.originKind = kind == tool ? "toolin" : "consumein";
        batch.originId = 80L;
        var candidates = List.of(batch);
        when(lots.dedicated(kind, null, List.of(10L), false)).thenReturn(candidates);
        when(inventory.dedicatedSources(kind, candidates)).thenReturn(candidates);
        when(sources.access(eq(kind), anyBoolean())).thenReturn(keys);
        when(sources.warehouses(1L)).thenReturn(Map.of(1L, "一号仓"));
        when(sources.items(eq(kind), eq(keys), anySet())).thenReturn(Map.of(new Product(7L, null),
                new Item("辅料", "GJ-01", "样品", keys)));
        return batch;
    }

    /** 同秒原单与冲销的数值主键超过前端精确整数范围，不能用浮点数或时间代替主键。 */
    private StockReportVO.Event dedicatedEvent(long id, String action, String delta) {
        var event = new StockReportVO.Event();
        event.id = Long.toString(id);
        event.actionName = action;
        event.delta = new BigDecimal(delta);
        event.eventTime = "2026-12-31 00:00:00";
        return event;
    }

    /** 专账仅按本页流水关联原单。同一行冲销复用单号，其他专账、断链或越页候选均不能串入。 */
    @Test
    void dedicatedPageUsesEventKeysAndNeverPublishesInternalSourceIds() throws Exception {
        var movements = mock(StockService.class);
        var keys = Set.of("warehouseName", "itemCode", "itemName", "batch", "actionName", "delta", "eventTime");
        var batch = dedicatedBatch(tool, keys, movements);
        var first = 9_007_199_254_740_992L;
        var events = List.of(dedicatedEvent(first + 2, "工具盘盈", "1"),
                dedicatedEvent(first + 1, "工具调出冲销", "2.50"), dedicatedEvent(first, "工具调出", "-2.50"));
        when(dao.eventCount(10L, null, null)).thenReturn(13L);
        when(dao.events(10L, null, null, 3L, 3)).thenReturn(events);
        when(dao.dedicatedSources(10L, 7L, Set.of(first, first + 1, first + 2))).thenReturn(List.of(
                new StockReportDao.DedicatedSource(first, 91L, "tooltransfer"),
                new StockReportDao.DedicatedSource(first + 1, 91L, "tooltransfer"),
                new StockReportDao.DedicatedSource(first + 2, 92L, "consumecount"),
                new StockReportDao.DedicatedSource(first + 3, 93L, "toolout")));
        when(movements.dedicatedMovementNumbers(StockKind.tooltransfer, batch, List.of(91L)))
                .thenReturn(Map.of(91L, "工具调拨单 · 00012"));
        try {
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var result = service.events(tool, 10L, 2, 3, null, null, null);
            assertEquals(13L, result.total());
            assertNull(result.list().getFirst().movementSource);
            assertEquals("工具调拨单 · 00012", result.list().get(1).movementSource);
            assertEquals("工具调拨单 · 00012", result.list().getLast().movementSource);
            assertEquals("工具调出冲销", result.list().get(1).actionName);
            assertEquals(new BigDecimal("-2.50"), result.list().getLast().delta);
            var json = new ObjectMapper().writeValueAsString(result);
            assertFalse(json.contains("recordId") || json.contains("sourceKind") || json.contains("originId"));
            verify(movements).dedicatedMovementNumbers(StockKind.tooltransfer, batch, List.of(91L));
            verifyNoMoreInteractions(movements);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 开放接口、应用代办、导出及任一关键列撤权时不反查，也不复用上次标签。 */
    @Test
    void dedicatedLabelsRequireManagementAndVisibleDimensions() throws Exception {
        var movements = mock(StockService.class);
        var keys = new HashSet<>(Set.of("warehouseName", "itemCode", "itemName", "batch", "actionName", "delta"));
        dedicatedBatch(consume, keys, movements);
        var event = dedicatedEvent(37L, "易耗品入库", "1");
        event.movementSource = "失效的标签";
        when(dao.eventCount(10L, null, null)).thenReturn(1L);
        when(dao.events(eq(10L), isNull(), isNull(), eq(0L), anyInt())).thenReturn(List.of(event));
        try {
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            var open = service.events(consume, 10L, 1, 10, null, null, null);
            assertFalse(new ObjectMapper().writeValueAsString(open).contains("movementSource"));
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var exported = service.exportEvents(consume, 10L, null, null, null);
            assertNull(exported.rows().getFirst().movementSource);
            assertEquals(List.of("actionName", "delta"), exported.columns());
            keys.remove("batch");
            var limited = service.events(consume, 10L, 1, 10, null, null, null).list().getFirst();
            assertNull(limited.movementSource);
            assertEquals("易耗品入库", limited.actionName);
            keys.add("batch");
            RequestUtil.setOpenAccount(7L);
            assertNull(service.events(consume, 10L, 1, 10, null, null, null).list().getFirst().movementSource);
            verify(dao, never()).dedicatedSources(any(), any(), any());
            verifyNoInteractions(movements);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 分组和批次分别复核。任何串仓、串组或预警来源不符的请求均不可写入。 */
    @Test
    void independentNotesCheckActualBatchAndGroup() {
        var keys = Set.of("warehouseName", "itemCode", "itemName", "batch", "balance", "size");
        visible(summary, keys);
        visible(finished, keys);
        visible(warning, keys);
        var data = Map.of("ext_88", List.of("待核对"));
        var body = new com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Note(3L, 1L, 0, data);
        assertThrows(BusinessException.class, () -> service.saveNote(finished, body));
        var first = lot(1L, "7");
        var selected = lot(3L, "2");
        when(lots.byIds(Set.of(1L, 3L), false)).thenReturn(List.of(first, selected));
        first.warehouseId = 2L;
        assertThrows(BusinessException.class, () -> service.saveNote(summary, body));
        first.warehouseId = 1L;
        first.size = "M";
        assertThrows(BusinessException.class, () -> service.saveNote(summary, body));
        when(lots.byIds(Set.of(3L), false)).thenReturn(List.of(selected));
        assertThrows(BusinessException.class, () -> service.saveNote(warning, body));
        verifyNoInteractions(notes);
        first.size = "L";
        service.saveNote(summary, body);
        verify(notes).save("stockSummaryNote", "3", 0, data);
        doThrow(new BusinessException("无仓库操作权")).when(sources).requireNoteWarehouse(1L);
        assertThrows(BusinessException.class, () -> service.saveNote(summary, body));
        verifyNoMoreInteractions(notes);
    }

    /** 批量编辑逐行保留版本，校验所有仓库后按稳定顺序写入。 */
    @Test
    void batchChangesRequireAllLotsAndIndividualVersions() {
        var keys = Set.of("warehouseName", "itemCode", "itemName", "batch");
        visible(finished, keys);
        visible(summary, keys);
        var create = Map.of("ext_88", List.of("新批次"));
        var modify = Map.of("ext_89", List.of("更新"));
        var change = new com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Change(1L, 2, modify);
        var body = new com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Note(
                3L, null, 0, create, List.of(change));
        var duplicate = new com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Note(
                1L, null, 0, create, List.of(change));
        assertThrows(BusinessException.class, () -> service.saveNote(summary, body));
        assertThrows(BusinessException.class, () -> service.saveNote(finished, duplicate));
        var first = lot(1L, "7");
        var third = lot(3L, "2");
        when(lots.byIds(Set.of(1L, 3L), false)).thenReturn(List.of(first), List.of(third, first));
        assertThrows(BusinessException.class, () -> service.saveNote(finished, body));
        third.warehouseId = 2L;
        doThrow(new BusinessException("无仓库操作权")).when(sources).requireNoteWarehouse(2L);
        assertThrows(BusinessException.class, () -> service.saveNote(finished, body));
        verifyNoInteractions(notes);
        third.warehouseId = 1L;
        service.saveNote(finished, body);
        var order = inOrder(notes);
        order.verify(notes).save("stockFinishedNote", "1", 2, modify);
        order.verify(notes).save("stockFinishedNote", "3", 0, create);
    }

    /** 汇总主行和导出不带最小批次的独立备注。 */
    @Test
    void summaryNotesAppearOnlyOnDrilledLots() {
        visible(summary, Set.of("warehouseName", "itemCode", "itemName", "batch", "balance"));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1L, "1"), lot(2L, "2")));
        assertNull(service.page(summary, filter(null, null)).list().getFirst().note);
        assertTrue(service.export(summary, filter(null, null)).noteColumns().isEmpty());
        verifyNoInteractions(notes);
        var value = new com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes.Value(1,
                Map.of("ext_88", List.of("已核对")));
        when(notes.read("stockSummaryNote", List.of("1", "2"))).thenReturn(Map.of("2", value));
        assertEquals(value, service.page(summary, filter(null, 1L)).list().getLast().note);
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

    /** 预警主表、下钻与字段撤权按同一条规则校验，不因其他颜色库存充足而漏掉缺口。 */
    @Test
    void warningColorGovernsBothTotalsAndDrill() {
        visible(warning, Set.copyOf(warning.columns));
        var blue = new Safety(123L, 2L, 1L, null, 9L, "件", BigDecimal.TEN, null, "蓝色", null, null);
        when(sources.safety(Set.of(1L))).thenReturn(List.of(blue));
        var red = lot(2, "20");
        red.color = "红色";
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1, "5"), red));
        var row = service.page(warning, filter(null, null)).list().getFirst();
        assertEquals("蓝色", row.color);
        assertEquals(BigDecimal.valueOf(4), row.available);
        assertEquals("低于下限", row.warningStatus);
        var batches = service.page(warning, filter(null, 123L));
        assertEquals(1, batches.total());
        assertEquals("1", batches.list().getFirst().id);
        visible(warning, Set.of("itemCode", "available"));
        assertEquals(0, service.page(warning, filter(null, null)).total());
        assertEquals(0, service.page(warning, filter(null, 123L)).total());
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
        assertThrows(BusinessException.class, () -> service.events(finished, 1L, 1, 10, null, null, null));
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
        var query = new Query(1, 20, null, null, null, null, null, null, null, true, null, start, end, null, null, null, null);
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
        var result = service.events(report, 1L, 2, 10, start, end, null).list().getFirst();
        assertEquals("库存入库", result.actionName);
        assertNull(result.runningBalance);
        assertNull(result.delta);
        assertThrows(BusinessException.class, () -> StockReportService.window(report, end, start, null, keys));
        assertThrows(BusinessException.class, () -> StockReportService.window(report, start, end, null, Set.of()));
    }

    /** 只从过账流水取截止余额。当前实存不同，后建批次在截止前没有事件。 */
    @Test
    void asOfSecondAppliesToListLotsEventsAndAllExports() {
        visible(report, Set.of("itemName", "closing", "eventTime", "runningBalance"));
        var day = LocalDate.of(2026, 12, 29);
        var from = day.atStartOfDay();
        var until = day.atTime(16, 30, 1);
        var lot = lot(1, "90");
        when(lots.list(Set.of(1L), true)).thenReturn(List.of(lot, lot(2, "15")));
        var period = new StockReportVO();
        period.id = "1";
        period.closing = new BigDecimal("4.12345678");
        when(dao.periods(List.of(1L, 2L), from, until)).thenReturn(List.of(period));
        for (Long groupKey : Arrays.asList(null, 1L)) {
            var q = new Query(1, 20, null, null, null, null, null, null, null, false,
                    null, day, day, groupKey, null, null, null, null, null, null, null, null, "16:30:00");
            var page = service.page(report, q);
            assertEquals(1, page.total());
            assertEquals(period.closing, page.list().getFirst().closing);
            assertEquals(period.closing, service.export(report, q).rows().getFirst().closing);
        }
        when(lots.byIds(List.of(1L), true)).thenReturn(List.of(lot));
        when(sources.warehouses(1L)).thenReturn(Map.of(1L, "一号仓"));
        when(dao.eventCount(1L, from, until)).thenReturn(1L);
        var event = new StockReportVO.Event();
        event.runningBalance = period.closing;
        when(dao.events(eq(1L), eq(from), eq(until), eq(0L), anyInt())).thenReturn(List.of(event));
        var events = service.events(report, 1L, 1, 20, day, day, "16:30:00");
        assertEquals(1, events.total());
        assertEquals(period.closing, events.list().getFirst().runningBalance);
        assertEquals(period.closing, service.exportEvents(report, 1L, day, day, "16:30:00").rows().getFirst().runningBalance);
    }

    /** 零点、跨日和数据库最大日期都使用开上界。无日期、无权限和非收发存入口不能附带时刻。 */
    @Test
    void asOfWindowBoundariesAndPermissions() {
        var keys = Set.of("eventTime");
        var day = LocalDate.of(2026, 12, 31);
        assertEquals(day.atStartOfDay().plusSeconds(1), StockReportService.window(report, null, day, "00:00:00", keys).end());
        assertEquals(StockReportService.window(report, day, day, null, keys),
                StockReportService.window(report, day, day, "23:59:59", keys));
        var max = LocalDate.of(9999, 12, 31);
        assertNull(StockReportService.window(report, null, max, "23:59:59", keys).end());
        assertEquals(max.atTime(23, 59, 59), StockReportService.window(report, null, max, "23:59:58", keys).end());
        assertThrows(BusinessException.class, () -> StockReportService.window(report, day, null, "12:00:00", keys));
        assertThrows(BusinessException.class, () -> StockReportService.window(report, day, day, "12:00:00", Set.of()));
        assertThrows(BusinessException.class, () -> StockReportService.window(summary, day, day, "12:00:00", keys));
        try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            for (var time : List.of("24:00:00", "16:60:00", "12:30:60", "12:00", "00:00:00.123")) {
                assertFalse(factory.getValidator().validateValue(Query.class, "endTime", time).isEmpty());
            }
        }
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
        var real = new StockReportSources(fields, null, null, null, null, null, null, null, dao, null, mock(StockSkuCatalog.class));
        var mps = mock(com.diluxue.diplus.boot.module.business.mps.service.MpsService.class);
        org.springframework.test.util.ReflectionTestUtils.setField(real, "mps", mps);
        try (var grants = mockStatic(StockService.class)) {
            grants.when(() -> StockService.granted(anyString())).thenReturn(true);
            grants.when(() -> StockService.granted(finished.permission + "export")).thenReturn(false);
            assertThrows(BusinessException.class, () -> real.access(finished, true));
            when(fields.canView("stockFinished", "lastInboundTime")).thenReturn(false);
            when(fields.canView("stockFinished", "balance")).thenReturn(false);
            when(fields.canView("basicLocation", "code")).thenReturn(false);
            when(fields.canView("productItem", "colors")).thenReturn(false);
            assertThrows(BusinessException.class,
                    () -> real.requireHeaderAccess(finished, null, Set.of("color"), Set.of("color")));
            assertThrows(BusinessException.class,
                    () -> real.requireHeaderAccess(report, "成品", Set.of("closing"), Set.of("closing")));
            real.requireHeaderAccess(report, "成品", Set.of("itemCode"), Set.of("itemCode"));
            var visible = real.access(finished, false);
            assertFalse(visible.contains("mpsNo"));
            when(mps.authorized(anyString())).thenReturn(true);
            assertTrue(real.access(finished, false).contains("mpsNo"));
            when(fields.canView("stockFinished", "mpsNo")).thenReturn(false);
            assertFalse(real.access(finished, false).contains("mpsNo"));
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
        var query = new Query(2, 1, null, null, null, null, null, null, null, false, null, null, null, null, null, null, null);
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
        var sheet = service.exportEvents(summary, 1L, null, null, null);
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
        var all = new Query(1, 20, null, null, null, null, null, null, null, false, "全部", null, null, null, null, null, null);
        var sheet = service.export(warning, all);
        assertEquals(List.of("itemCode"), sheet.columns());
        assertEquals("SC-01", sheet.rows().getFirst().itemCode);
        assertNull(sheet.rows().getFirst().warningStatus);
    }

    /** 四种报表分别登记只读列，具体权限同时依赖来源与成品台账。 */
    @Test
    void skuFieldPermissionsAreReadOnlyAndRequireBothSources() {
        var registry = new FieldAccess(StockReportFields.Finished.class, StockReportFields.Report.class,
                StockReportFields.Summary.class, StockReportFields.Warning.class,
                StockReportFields.Tool.class, StockReportFields.Consume.class);
        for (var kind : StockReportKind.values()) {
            for (var key : StockReportSources.SKU_KEYS) {
                // 工具和易耗品没有成品规格，权限目录不得授予无效字段。
                if (kind.materialKind() != null) assertFalse(kind.columns.contains(key)
                        || registry.catalog().stream().anyMatch(field -> field.resourceCode().equals(kind.resource)
                        && field.fieldCode().equals(key)));
                else assertFalse(registry.definition(kind.resource, key).editable());
            }
        }
        var fields = mock(FieldAccess.class);
        var catalog = mock(StockSkuCatalog.class);
        var real = new StockReportSources(fields, null, null, null, null, null, null, null, dao, null, catalog);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("stockFinished", "subItemCode")).thenReturn(false);
        when(fields.canView("stockSummary", "skuId")).thenReturn(false);
        when(catalog.canRead(anyString())).thenReturn(true);
        when(catalog.canRead("brandName")).thenReturn(false);
        try (var grants = mockStatic(StockService.class)) {
            grants.when(() -> StockService.granted(anyString())).thenReturn(true);
            var keys = real.access(summary, true);
            assertFalse(keys.contains("brandName"));
            assertFalse(keys.contains("subItemCode"));
            assertFalse(keys.contains("skuId"));
            assertTrue(keys.contains("subItemName"));
            grants.when(() -> StockService.granted(finished.permission + "query")).thenReturn(false);
            assertTrue(Collections.disjoint(real.access(summary, false), StockReportSources.SKU_KEYS));
        }
    }

    /** 同款色码的不同品牌和子款拆账，旧批次不从现存款号反推。 */
    @Test
    void groupsByAuthorizedSkuAndFiltersBeforeDrillingOrExport() {
        visible(summary, Set.copyOf(summary.columns));
        var first = lot(1, "10");
        var same = lot(2, "3");
        var other = lot(3, "6");
        var legacy = lot(4, "5");
        first.skuId = same.skuId = 9007199254740993L;
        other.skuId = 202L;
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(first, same, other, legacy));
        when(sources.skus(anyList(), anyMap())).thenReturn(Map.of(
                first.skuId, new StockSkuCatalog.Entry(first.skuId, 9L, "春山", "A01", "短款", "蓝色", "L"),
                other.skuId, new StockSkuCatalog.Entry(other.skuId, 9L, "星河", "B01", "长款", "蓝色", "L")));
        var page = service.page(summary, filter(null, null));
        assertEquals(3, page.total());
        var a = page.list().getFirst();
        assertEquals("9007199254740993", a.skuId);
        assertEquals("春山", a.brandName);
        assertEquals(new BigDecimal("13"), a.balance);
        assertNull(page.list().getLast().skuId);
        assertNull(page.list().getLast().brandName);
        assertEquals(2, service.page(summary, filter("a01", 1L)).total());
        assertEquals(0, service.page(summary, filter("星河", 1L)).total());

        // 独立条件按交集匹配；导出业务文字，定位主键不进入工作簿。
        var query = new Query(1, 20, null, null, null, null, null, null, null, false,
                null, null, null, null, "春", "a01", "短");
        var sheet = service.export(summary, query);
        assertEquals(1, sheet.rows().size());
        assertFalse(sheet.columns().contains("skuId"));
        var columns = StockReportExcelVO.columns(sheet.columns(), sheet.rows().stream().map(StockReportExcelVO::of).toList());
        assertEquals(List.of("短款"), columns.stream().filter(c -> c.title().equals("子款名")).findFirst().orElseThrow().values());
        assertThrows(BusinessException.class, () -> StockReportService.validate(warning, query, Set.copyOf(warning.columns)));
    }

    /** 裁剪后不允许通过关键词、独立条件、分组条数、导出表头或 API 恢复不可见字段。 */
    @Test
    void hiddenSkuDimensionsCannotBeInferredFromGroupingOrSearch() {
        visible(summary, Set.of("balance", "itemCode"));
        var a = lot(1, "3");
        var b = lot(2, "6");
        a.skuId = 201L;
        b.skuId = 202L;
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(a, b));
        when(sources.skus(anyList(), anyMap())).thenReturn(Map.of(
                201L, new StockSkuCatalog.Entry(201L, 9L, "春山", "A01", "短款", "蓝色", "L"),
                202L, new StockSkuCatalog.Entry(202L, 9L, "星河", "B01", "长款", "蓝色", "L")));
        var sheet = service.export(summary, filter(null, null));
        assertEquals(List.of("itemCode", "balance"), sheet.columns());
        assertEquals(1, sheet.rows().size());
        var row = sheet.rows().getFirst();
        assertEquals(new BigDecimal("9"), row.balance);
        assertNull(row.skuId);
        assertNull(row.brandName);
        assertNull(row.subItemCode);
        assertNull(row.subItemName);
        assertEquals(0, service.page(summary, filter("春山", null)).total());
        var query = new Query(1, 20, null, null, null, null, null, null, null, false,
                null, null, null, null, null, null, "短");
        assertThrows(BusinessException.class, () -> service.page(summary, query));
    }

    /** 品牌范围外和错款的批次均不得进入预警、历史流水、期间数量和任意直接钻取。 */
    @Test
    void inaccessibleSkuSuppressesPartialWarningsAndDirectEvents() {
        var denied = lot(1, "99");
        denied.skuId = 301L;
        var mismatched = lot(2, "66");
        mismatched.skuId = 302L;
        var stock = List.of(denied, mismatched, lot(3, "2"));
        when(lots.list(Set.of(1L), false)).thenReturn(stock);
        when(lots.list(Set.of(1L), true)).thenReturn(stock);
        when(sources.skus(anyList(), anyMap())).thenReturn(Map.of(302L,
                new StockSkuCatalog.Entry(302L, 99L, "春山", "A01", "短款", "蓝色", "L")));
        visible(finished, Set.of("itemName", "balance", "eventTime"));
        assertEquals(1, service.page(finished, filter(null, null)).total());
        when(lots.byIds(List.of(1L), false)).thenReturn(List.of(denied));
        when(sources.warehouses(1L)).thenReturn(Map.of(1L, "一号仓"));
        assertThrows(BusinessException.class, () -> service.exportEvents(finished, 1L, null, null, null));
        visible(warning, Set.copyOf(warning.columns));
        when(sources.safety(Set.of(1L))).thenReturn(List.of(LIMIT));
        assertEquals(0, service.page(warning, filter(null, null)).total());
        verifyNoInteractions(dao);
        visible(report, Set.of("itemName", "closing"));
        service.page(report, filter(null, null));
        verify(dao).periods(List.of(3L), null, null);
    }

    /** 复核来源权限，按已授权款号集合去重分批查询，未分账历史批次不触发目录查询。 */
    @Test
    void catalogReadsAreBoundedAndRequireSourceAccess() {
        var catalog = mock(StockSkuCatalog.class);
        var real = new StockReportSources(null, null, null, null, null, null, null, null, dao, null, catalog);
        var items = Map.of(new Product(null, 9L), new Item("成品", "SC", "套装", Set.of("brandName")));
        assertTrue(real.skus(List.of(lot(1, "3")), items).isEmpty());
        verifyNoInteractions(catalog);
        var batches = new ArrayList<Lot>();
        for (long id = 1; id <= 1001; id++) {
            var batch = lot(id, "3");
            batch.skuId = id;
            batches.add(batch);
        }
        batches.add(batches.getFirst());
        assertTrue(real.skus(batches, items).isEmpty());
        verify(catalog, never()).labels(anyCollection());
        when(catalog.allowed()).thenReturn(true);
        real.skus(batches, items);
        verify(catalog).labels(argThat(ids -> ids.size() == 1000));
        verify(catalog).labels(List.of(1001L));
    }

    /** 每页一行，验证整组筛选与跨页降序。 */
    private static Query header(int page, String key, String value, String sort, Long group) {
        var filter = new HeaderFilter();
        filter.setField(key);
        filter.setValue(value);
        var order = new HeaderSort();
        order.setField(sort);
        order.setAsc(false);
        return new Query(page, 1, null, null, null, null, null, null, null, null,
                null, null, null, group, null, null, null, List.of(filter), order);
    }

    /** 每批都不含数字 12，合计恰好为 12。筛选不改变组内占用，导出复用完整次序。 */
    @Test
    void headersUseVisibleGroupAmountsBeforePaginationAndExport() {
        visible(summary, Set.of("itemCode", "balance", "available", "reserved", "size", "batch"));
        var small = lot(1, "2");
        small.size = "S";
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(small, lot(2, "7"), lot(3, "5")));
        var query = header(1, "itemCode", "sc-", "balance", null);
        var first = service.page(summary, query);
        assertEquals(2, first.total());
        assertEquals("2", first.list().getFirst().id);
        assertEquals("1", service.page(summary, header(2, "itemCode", "sc-", "balance", null)).list().getFirst().id);
        assertEquals(List.of("2", "1"), service.export(summary, query).rows().stream().map(r -> r.id).toList());
        var row = service.page(summary, header(1, "balance", "12", "available", null)).list().getFirst();
        assertEquals(row.balance, row.reserved.add(row.available));
        assertEquals(BigDecimal.TEN, row.available);
        assertEquals(1, service.page(summary, header(1, "batch", "lot-3", "available", 2L)).total());
    }

    /** 模拟已发布的主档数值字段，用于检查不同资源的同码字段及撤权。 */
    static Visible archiveNumber() {
        return new Visible(new PageDesignService.Field("ext_88", "等级", PageDesignService.Kind.NUMBER,
                null, "record", true, true, true, false, true), false, false, List.of());
    }

    /** 汇总只带唯一商品值，筛选与完整导出复用同一次序，目标字段撤权时空页也拒绝。 */
    @Test
    void archiveSortPrecedesPagingAndDoesNotChangeTheGroup() {
        var keys = Set.of("category", "itemCode", "itemName", "balance");
        visible(summary, keys);
        var key = "productItem_ext_88";
        var fields = Map.of(key, archiveNumber());
        when(sources.archiveFields(summary, null, keys, false)).thenReturn(fields);
        when(sources.items(eq(summary), eq(keys), anySet())).thenReturn(Map.of(
                new Product(null, 9L), new Item("成品", "A", "外套", keys, Map.of(key, "2")),
                new Product(null, 10L), new Item("成品", "B", "衬衫", keys, Map.of(key, "10")),
                new Product(null, 11L), new Item("成品", "C", "裤子", keys)));
        var large = lot(3, "4");
        large.styleId = 10L;
        var empty = lot(4, "8");
        empty.styleId = 11L;
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1, "2"), lot(2, "7"), large, empty));
        var first = service.page(summary, header(1, "category", "成品", key, null));
        assertEquals(3, first.total());
        assertEquals("款号 · 等级", first.extensionColumns().getFirst().title());
        assertEquals("B", first.list().getFirst().itemCode);
        var selected = service.page(summary, header(1, key, "2", key, null));
        assertEquals(1, selected.total());
        assertEquals(new BigDecimal("9"), selected.list().getFirst().balance);
        var all = service.export(summary, header(2, "category", "成品", key, null));
        assertEquals(List.of("10", "2", ""), StockReportExcelVO.withArchives(List.of(), all.extensionColumns(),
                all.rows(), r -> r.extensions).getFirst().values());
        when(sources.archiveFields(summary, null, keys, false)).thenReturn(Map.of());
        when(sources.warehouses(null)).thenReturn(Map.of());
        assertThrows(BusinessException.class, () -> service.export(summary, header(1, key, "2", key, null)));
    }

    /** 同一编号在不同档案中不能相互覆盖，双来源或缺少查看权的主键不参与批量读取。 */
    @Test
    void archiveLookupBatchesAndKeepsOnlyAuthorizedMasterFields() {
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var design = mock(PageDesignService.class);
        var supply = mock(com.diluxue.diplus.boot.module.business.supply.service.SupplyService.class);
        when(supply.canReadLots()).thenReturn(true);
        var real = new StockReportSources(access, null, null, null, null, null, null, null, dao, supply, null);
        org.springframework.test.util.ReflectionTestUtils.setField(real, "design", design);
        var keys = Set.of("category", "itemCode", "itemName");
        var child = new Visible(new PageDesignService.Field("ext_89", "颜色说明", PageDesignService.Kind.TEXT,
                null, "rows.colors", true, true, true, false, true), false, false, List.of());
        when(design.schema(anyString())).thenReturn(new PageDesignService.Schema(2, List.of(archiveNumber(), child), List.of(), null));
        doAnswer(call -> {
            List<PageDesignService.Row> rows = call.getArgument(1);
            assertEquals(1, rows.size());
            assertEquals(7L, rows.getFirst().getId());
            rows.getFirst().setExtensions(Map.of("ext_88", List.of("productItem".equals(call.getArgument(0)) ? "0" : "9"),
                    "ext_89", List.of("明细说明")));
            return null;
        }).when(design).fill(anyString(), anyList());
        try (var grants = mockStatic(StockService.class)) {
            grants.when(() -> StockService.granted(anyString())).thenReturn(true);
            grants.when(() -> StockService.granted("material:accessory:query")).thenReturn(false);
            var columns = real.archiveFields(warning, null, keys, false);
            assertEquals(Set.of("productItem_ext_88", "materialItem_ext_88"), columns.keySet());
            var style = new Item("成品", "A", "外套", keys);
            var material = new Item("面料", "B", "棉布", keys);
            var ambiguous = new Item("成品", "C", "双来源", keys);
            real.fillArchives(Map.of(new Product(null, 7L), style, new Product(7L, null), material,
                    new Product(9L, 9L), ambiguous, new Product(3L, null), new Item("面料", "D", "隐藏", Set.of())), columns);
            assertEquals(Map.of("productItem_ext_88", "0"), style.extensions());
            assertEquals(Map.of("materialItem_ext_88", "9"), material.extensions());
            assertTrue(ambiguous.extensions().isEmpty());
            verify(design, times(2)).fill(anyString(), anyList());
            when(access.canView("stockSafety", "styleId")).thenReturn(false);
            assertTrue(real.archiveFields(warning, "成品", keys, false).isEmpty());
            assertTrue(real.archiveFields(summary, null, Set.of("itemName", "itemCode"), false).isEmpty());
        }
    }

    /** 批量回填已授权的库存档案值 -> 失效字典只展示状态，文本保留井号。 */
    @Test
    void archiveDisplayKeepsTextAndHidesUnresolvedDictionaryKeys() {
        // 复用档案读取路径，只替换原档授权后的数据提供方。
        var design = mock(PageDesignService.class);
        var real = new StockReportSources(null, null, null, null, null, null, null, null, dao, null, null);
        ReflectionTestUtils.setField(real, "design", design);
        // 同一档案下已停用的分类、普通文本和没有查看权的原档值。
        var category = new Visible(new PageDesignService.Field("ext_91", "分类", PageDesignService.Kind.SINGLE,
                "category", "record", true, true, true, false, true), false, false, List.of());
        var note = new Visible(new PageDesignService.Field("ext_92", "标注", PageDesignService.Kind.TEXT,
                null, "record", true, true, true, false, true), false, false, List.of());
        doAnswer(call -> {
            // 模拟原档数据，未加入报表列的字段不应进入最终展示。
            List<PageDesignService.Row> rows = call.getArgument(1);
            rows.getFirst().setExtensions(Map.of("ext_91", List.of("9007199254740993"), "ext_92", List.of("#原样"),
                    "ext_93", List.of("未公开字段")));
            return null;
        }).when(design).fill(eq("productItem"), anyList());
        // 按已授权商品主键回填，不把批次键带入报表动态值。
        var item = new Item("成品", "A", "外套", Set.of("itemCode", "itemName"));
        real.fillArchives(Map.of(new Product(null, 7L), item), Map.of("productItem_ext_91", category, "productItem_ext_92", note));
        assertEquals(Map.of("productItem_ext_91", "已停用", "productItem_ext_92", "#原样"), item.extensions());
    }

    /** 库位与库龄也要完整回填后再分页，不能按字符串把 9 排在 100 前面。 */
    @Test
    void finishedLoadsDelayedFieldsBeforeFilteringAndSorting() {
        visible(finished, Set.of("itemCode", "binName", "ageDays", "lastInboundTime"));
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(lot(1, "3"), lot(2, "4"), lot(3, "8")));
        when(sources.bins(anyList())).thenReturn(Map.of(1L, "东 A", 2L, "东 B", 3L, "西 A"));
        var first = new StockReportVO();
        first.id = "1";
        first.ageDays = "9";
        var second = new StockReportVO();
        second.id = "2";
        second.ageDays = "100";
        when(dao.ages(anyList(), any())).thenReturn(List.of(first, second));
        var query = header(1, "binName", "东", "ageDays", null);
        assertEquals("2", service.page(finished, query).list().getFirst().id);
        assertEquals(List.of("2", "1"), service.export(finished, query).rows().stream().map(r -> r.id).toList());
    }

    /** 两批期间收发合并后再按期末筛选。授权范围以外的来源不进入合计。 */
    @Test
    void periodHeaderKeepsTheOpeningAndMovementEquation() {
        visible(report, Set.of("itemCode", "opening", "inbound", "outbound", "closing"));
        when(lots.list(Set.of(1L), true)).thenReturn(List.of(lot(1, "3"), lot(2, "5")));
        var periods = List.of("1", "2").stream().map(id -> {
            var row = new StockReportVO();
            row.id = id;
            row.opening = new BigDecimal("1.00000001");
            row.inbound = BigDecimal.TEN;
            row.outbound = BigDecimal.ONE;
            row.closing = new BigDecimal("10.00000001");
            return row;
        }).toList();
        when(dao.periods(List.of(1L, 2L), null, null)).thenReturn(periods);
        var query = header(1, "closing", "20.00000002", "inbound", null);
        var row = service.page(report, query).list().getFirst();
        assertEquals(row.opening.add(row.inbound).subtract(row.outbound), row.closing);
        assertEquals(row.closing, service.export(report, query).rows().getFirst().closing);
    }

    /** 无数据也必须拒绝隐藏列、批次专属列、主键和伪造字段。 */
    @Test
    void rejectsForbiddenReportHeadersOnListAndExport() {
        visible(summary, Set.of("itemCode", "batch", "skuId"));
        for (var key : List.of("available", "batch", "skuId", "id", "eventTime", "itemCode desc")) {
            assertThrows(BusinessException.class, () -> service.page(summary, header(1, key, "1", "itemCode", null)));
            assertThrows(BusinessException.class, () -> service.export(summary, header(1, "itemCode", "1", key, null)));
        }
        verifyNoInteractions(lots, dao);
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
