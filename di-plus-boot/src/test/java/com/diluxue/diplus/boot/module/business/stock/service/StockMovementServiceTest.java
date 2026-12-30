package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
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

    /** 执行流程：模拟已核权调拨行 -> 检查各模式的唯一引用 -> 撤回两端授权并核对开放和导出隔离。 */
    @Test
    void referencesFollowVisibleDimensionsAndNeverReachExportsOrOpenApi() {
        // 使用真实入口和查询投影，只替换底层数据及角色目录。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var source = mock(StockService.class);
        var access = mock(FieldAccess.class);
        var design = mock(PageDesignService.class);
        var service = new StockMovementService(source, mock(PackingService.class), access, design);
        // 两次汇总都保留仓库，只有商品汇总保留款号，货品规格和库位限明细。
        var line = Map.ofEntries(Map.entry("id", "17"), Map.entry("quantity", "2"), Map.entry("unit", "件"),
                Map.entry("styleId", "9007199254740993"), Map.entry("styleName", "甲款"),
                Map.entry("skuId", "4"), Map.entry("skuName", "甲款·蓝"),
                Map.entry("binId", "5"), Map.entry("binName", "货架"),
                Map.entry("targetBinId", "6"), Map.entry("targetBinName", "货架"),
                Map.entry("lotId", "7"), Map.entry("lotName", "原批"),
                Map.entry("rowExtensions", Map.of("ext_91", List.of("9007199254740995"))));
        // 同名仓库和库位不能按名称合并或互换。
        var doc = new StockVO(Map.of("id", "11", "number", "T1", "status", "POSTED", "warehouseName", "同名仓",
                "warehouseId", "1", "targetWarehouseName", "同名仓", "targetWarehouseId", "2", "lines", List.of(line),
                "extensions", Map.of("ext_92", List.of("#原样"))));
        // 明细模式分别取单头文本和已失效的行字典选项，汇总模式不能任取一行的来源值。
        var category = new PageDesignService.Visible(new PageDesignService.Field("ext_91", "分类", PageDesignService.Kind.SINGLE,
                "category", "rows.lines", true, true, true, false, true), false, false, List.of());
        var note = new PageDesignService.Visible(new PageDesignService.Field("ext_92", "标注", PageDesignService.Kind.TEXT,
                null, "record", true, true, true, false, true), false, false, List.of());
        // 模拟原单按批次读取和公司授权设计。
        when(source.movementPage(eq(StockKind.transfer), any())).thenReturn(new StockVO.Listing(1, List.of(doc)));
        when(source.authorized(eq(StockKind.transfer), anyString())).thenReturn(true);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(design.schema(StockKind.transfer.resource)).thenReturn(new PageDesignService.Schema(1, List.of(category, note), List.of(), null));
        // 先核对管理端三种维度的主键及记录身份。
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            query.setKind(StockKind.transfer);
            query.setPageNum(1L);
            query.setPageSize(20L);
            for (var mode : List.of("detail", "document", "item")) {
                // 各模式沿用原列目录，关联键不进入表头。
                query.setMode(mode);
                var page = service.page(query);
                var row = page.list().getFirst().fields();
                assertEquals("1", row.get("warehouseId"));
                assertEquals("2", row.get("targetWarehouseId"));
                assertEquals("document".equals(mode) ? null : "9007199254740993", row.get("styleId"));
                assertEquals("detail".equals(mode) ? "17" : "g0", row.get("id"));
                assertEquals("detail".equals(mode) ? "4" : null, row.get("skuId"));
                assertEquals("detail".equals(mode) ? "5" : null, row.get("binId"));
                assertEquals("detail".equals(mode) ? "6" : null, row.get("targetBinId"));
                assertEquals("detail".equals(mode) ? "已停用" : null, row.get("transfer_ext_91"));
                assertEquals("detail".equals(mode) ? "#原样" : null, row.get("transfer_ext_92"));
                assertFalse(row.containsKey("lotId"));
                assertTrue(page.columns().stream().noneMatch(column -> column.key().endsWith("Id")));
            }
            // 报表名称权或库存原单键撤销任一，均须省略对应关联。
            query.setMode("detail");
            when(access.canView("stockMovement", "skuName")).thenReturn(false);
            when(source.authorized(StockKind.transfer, "styleId")).thenReturn(false);
            var restricted = service.page(query).list().getFirst().fields();
            assertFalse(restricted.containsKey("skuId"));
            assertFalse(restricted.containsKey("styleId"));
            // 即使管理员导出或被开放应用代办，原返回均不得新增引用键。
            var exported = service.export(query).rows().getFirst();
            assertTrue(exported.keySet().stream().noneMatch(key -> key.endsWith("Id")));
            assertEquals("已停用", exported.get("transfer_ext_91"));
            assertEquals("#原样", exported.get("transfer_ext_92"));
            RequestUtil.setOpenAccount(3L);
            assertFalse(service.page(query).list().getFirst().fields().containsKey("warehouseId"));
            RequestUtil.setOpenAccount(null);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            assertFalse(service.page(query).list().getFirst().fields().containsKey("warehouseId"));
        } finally {
            // 清理线程入口，避免其他测试误用后台授权。
            RequestUtil.remove();
        }
    }

    /** 执行流程：按原单投影配对 -> 识别两类物料 -> 缺失类别、空标签、错层主键和来源行不回显。 */
    @Test
    void materialReferencesRequireExplicitArchiveAndPairedVisibleLabels() {
        // 单头、明细分别提供真实键，另放一个错层键以验证不会串用。
        Map<String, Object> head = Map.of("customerId", "1", "customerName", "客商", "factoryId", "2",
                "factoryName", "工厂", "binId", "3", "binName", "库位");
        // 报工单使用单头键，来源行即使有标签也不能当作原单键。
        var line = new HashMap<>(Map.of("materialName", "布料", "materialId", "4", "progressName", "报工",
                "progressId", "5", "sourceLineId", "6", "sourceLineName", "来源行", "skuName", " ", "skuId", "7"));
        for (var type : List.of("fabric", "accessory", "unknown", "")) {
            // 缺少有效分类时保持原有物料名称，不能猜测所属档案。
            if (type.isEmpty()) line.remove("materialType");
            else line.put("materialType", type);
            var cells = StockMovementService.project(head, line, Set.of("customerName", "factoryName", "materialName",
                    "binName", "progressName", "sourceLineName", "skuName"));
            StockMovementService.appendReferences(cells, head, line);
            // 验证业务分类和主键总是成对出现，其他独立引用不受影响。
            boolean known = "fabric".equals(type) || "accessory".equals(type);
            assertEquals(known ? "4" : null, cells.get("materialId"));
            assertEquals(known ? type : null, cells.get("materialType"));
            assertEquals("1", cells.get("customerId"));
            assertEquals("2", cells.get("factoryId"));
            assertEquals("5", cells.get("progressId"));
            assertFalse(cells.containsKey("binId"));
            assertFalse(cells.containsKey("skuId"));
            assertFalse(cells.containsKey("sourceLineId"));
        }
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
