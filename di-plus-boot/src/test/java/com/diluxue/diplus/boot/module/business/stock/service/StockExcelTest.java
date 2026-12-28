package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import jakarta.validation.Validation;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.otherin;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证字段裁剪、原文纠错、逐行扩展、跨页导出与同组只开一单。
 * @author Codex
 * @since 2026/12/28
 */
class StockExcelTest {
    private final StockService service = mock(StockService.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final StockExcelService writer = mock(StockExcelService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 独立导入器避免测试之间复用权限或关联结果。 */
    private StockImporter importer;

    /** 执行流程：准备授权的款号、仓库 -> 创建真实模板校验器。 */
    @BeforeEach
    void setUp() {
        when(service.authorized(any(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(design.schema(anyString())).thenReturn(new Schema(1, List.of(), List.of(), null));
        when(service.options(any(), eq("warehouseId"), eq("001"), isNull(), isNull()))
                .thenReturn(List.of(Map.of("label", "001 · 主仓", "value", "100")));
        when(service.options(any(), eq("styleId"), eq("K1"), isNull(), isNull()))
                .thenReturn(List.of(Map.of("label", "K1 · 款一", "value", "200")));
        when(service.options(any(), eq("lotId"), eq("L1"), isNull(), eq(100L)))
                .thenReturn(List.of(Map.of("label", "L1 · K1 · 款一", "value", "990011223344556677", "eventMark", "5")));
        importer = new StockImporter(Validation.buildDefaultValidatorFactory().getValidator(),
                service, writer, fields, design).forKind(otherin);
    }

    /** 执行流程：生成两条同组明细 -> 保留物理行号和含前导零的档案编码。 */
    private ExcelImportRequestDTO<StockImportDTO> request() {
        var input = new ExcelImportRequestDTO<StockImportDTO>();
        input.setRows(List.of(2, 9).stream().map(n -> {
            var row = new ExcelImportRowDTO<StockImportDTO>();
            row.setRowNumber(n);
            var data = new StockImportDTO();
            data.setGroupKey("A");
            data.setDate("2026-12-28");
            data.setWarehouseId("001");
            data.setStyleId("K1");
            data.setQuantity("0.00000011");
            row.setData(data);
            return row;
        }).toList());
        return input;
    }

    /** 执行流程：第一行动态值为零 -> 同一单据逐行保留动态列。 */
    @Test
    void groupRowsWithoutLosingExtensions() {
        var field = new Field("dyn_number", "克重", Kind.NUMBER, null, "rows.lines", true, false, true, true, true);
        when(design.schema(otherin.resource)).thenReturn(new Schema(1, List.of(new Visible(field, true, false, List.of())), List.of(), null));
        var input = request();
        input.getRows().getFirst().getData().setRowExtensions("克重|0");
        input.getRows().getLast().getData().setRowExtensions("克重|12.50");
        var result = importer.importRows(input);
        assertEquals(2, result.getSavedCount());
        verify(writer).saveAll(eq(otherin), argThat(batch -> batch.size() == 1
                && batch.getFirst().getValues().get("warehouseId").equals("100")
                && batch.getFirst().getLines().size() == 2
                && batch.getFirst().getLines().getFirst().getRowExtensions().get("dyn_number").equals(List.of("0"))
                && batch.getFirst().getLines().getLast().getRowExtensions().get("dyn_number").equals(List.of("12.5"))));
    }

    /** 执行流程：纠错请求伪造未授权单价 -> 拒绝整个批次。 */
    @Test
    void rejectHiddenCell() {
        when(fields.canEdit(otherin.resource + "Create", "price")).thenReturn(false);
        assertFalse(importer.editableColumns().stream().anyMatch(column -> column.field().equals("price")));
        var input = request();
        input.getRows().getFirst().getData().setPrice("0");
        assertThrows(BusinessException.class, () -> importer.importRows(input));
        verifyNoInteractions(writer);
    }

    /** 执行流程：两张反向调拨单 -> 建第一单前先整批预锁 -> 按用户的原顺序建单。 */
    @Test
    void lockAllWarehousesBeforeSavingAnyDocument() {
        var first = new StockUpdateDTO();
        first.put("warehouseId", "20");
        first.put("targetWarehouseId", "10");
        var second = new StockUpdateDTO();
        second.put("warehouseId", "10");
        second.put("targetWarehouseId", "20");
        var documents = List.of(first, second);
        var kind = StockKind.transfer;
        try (var session = mockStatic(RequestUtil.class)) {
            new StockExcelService(service, design).saveAll(kind, documents);
            session.verify(RequestUtil::verifyCurrentSession);
        }
        var order = inOrder(service);
        order.verify(service).require(kind, "import");
        order.verify(service).require(kind, "add");
        order.verify(service).lockImportWarehouses(kind, documents);
        order.verify(service).save(kind, first, true);
        order.verify(service).save(kind, second, true);
    }

    /** 执行流程：九类单据各下载真实模板 -> 填写一行 -> 从 XLSX 回读 -> 检查动态标题、仓库和条件必填。 */
    @ParameterizedTest
    @EnumSource(StockKind.class)
    void importWorkbookForEveryKind(StockKind kind) throws Exception {
        when(service.options(kind, "progressId", "PG-01", null, null))
                .thenReturn(List.of(Map.of("label", "PG-01", "value", "8100000000000011")));
        when(service.options(kind, "customerId", "C1", null, null))
                .thenReturn(List.of(Map.of("label", "C1 · 客户甲", "value", "400")));
        when(service.options(kind, "targetWarehouseId", "002", null, null))
                .thenReturn(List.of(Map.of("label", "002 · 目标仓", "value", "500")));
        when(service.options(kind, "targetBinId", "B1", null, 500L))
                .thenReturn(List.of(Map.of("label", "B1 · 目标库位", "value", "600")));
        importer.forKind(kind);
        var columns = importer.editableColumns();
        var response = new MockHttpServletResponse();
        importer.downloadTemplate(response);
        // 零、负数及十位小数分别采用合法业务场景。
        String quantity = switch (kind) {
            case count, safety -> "0";
            case adjust -> "-1.230";
            default -> "0.0000000001";
        };
        var values = Map.of("date", "2026-12-28", "warehouseId", "001 · 主仓", "targetWarehouseId", "002",
                "targetBinId", "B1", "reason", "核对", "styleId", "K1",
                kind == StockKind.selfin ? "progressId" : "lotId", kind == StockKind.selfin ? "PG-01" : "L1",
                "customerId", "C1", "quantity", quantity, "barcode", "00007");
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()));
                var output = new ByteArrayOutputStream()) {
            var sheet = book.getSheetAt(0);
            var row = sheet.createRow(1);
            for (int i = 0; i < columns.size(); i++) {
                var column = columns.get(i);
                assertEquals(column.title(), sheet.getRow(0).getCell(i).getStringCellValue());
                assertFalse(kind.derived.contains(column.field()));
                if (values.containsKey(column.field())) row.createCell(i).setCellValue(values.get(column.field()));
            }
            book.write(output);
            var file = new MockMultipartFile("file", "stock.xlsx", response.getContentType(), output.toByteArray());
            assertEquals(1, importer.importExcel(file).getSavedCount());
        }
        verify(writer).saveAll(eq(kind), argThat(documents -> {
            var line = documents.getFirst().getLines().getFirst().getValues();
            assertEquals(kind == StockKind.adjust ? "-1.23" : quantity, line.get("quantity"));
            assertEquals(kind == StockKind.count ? "5" : null, line.get("eventMark"));
            if (kind == StockKind.selfin) {
                assertEquals("8100000000000011", line.get("progressId"));
                assertFalse(line.containsKey("styleId"));
            }
            if (kind.lot()) assertEquals("990011223344556677", line.get("lotId"));
            if (kind == StockKind.transfer) assertEquals("600", line.get("targetBinId"));
            if (kind == StockKind.roll) assertEquals("00007", line.get("barcode"));
            return documents.size() == 1;
        }));
    }

    /** 执行流程：同一批号命中多个可见批次 -> 整批停止 -> 标记原始行号及冲突列。 */
    @Test
    void rejectAmbiguousAndConflictingRows() {
        var input = request();
        var kind = StockKind.otherout;
        when(service.options(kind, "lotId", "A", null, 100L))
                .thenReturn(List.of(Map.of("label", "A · 款一", "value", "1"), Map.of("label", "A · 款二", "value", "2")));
        when(service.options(kind, "lotId", "A · 款二", null, 100L))
                .thenReturn(List.of(Map.of("label", "A · 款二", "lotName", "A", "value", "2")));
        input.getRows().forEach(row -> row.getData().setStyleId(null));
        input.getRows().getFirst().getData().setLotId("A · 款二");
        input.getRows().getLast().getData().setLotId("A");
        input.getRows().getLast().getData().setRemark("同组差异");
        input.getRows().getLast().getData().setQuantity("-1");
        var result = importer.forKind(kind).importRows(input);
        assertEquals(0, result.getSavedCount());
        assertEquals(2, result.getRows().size());
        assertTrue(result.getRows().getFirst().getInvalidFields().isEmpty());
        assertEquals(9, result.getRows().getLast().getRowNumber());
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("lotId", "groupKey", "remark", "quantity")));
        verifyNoInteractions(writer);
    }

    /** 执行流程：同一批次按单据盘点、同一卷号跨单登记 -> 拒绝重复 -> 返回纠错定位。 */
    @ParameterizedTest
    @EnumSource(value = StockKind.class, names = {"count", "roll"})
    void rejectRepeatedSources(StockKind kind) {
        var input = request();
        input.getRows().forEach(row -> {
            var data = row.getData();
            data.setStyleId(null);
            data.setLotId("L1");
            if (kind == StockKind.roll) {
                data.setGroupKey(null);
                data.setBarcode("001");
            }
        });
        var result = importer.forKind(kind).importRows(input);
        assertEquals(0, result.getSavedCount());
        assertTrue(result.getRows().getLast().getInvalidFields().contains(kind == StockKind.count ? "lotId" : "barcode"));
        verifyNoInteractions(writer);
    }

    /** 执行流程：成品误填规格、物料误填尺码 -> 按实际商品类型返回行列。 */
    @Test
    void rejectWrongProductDimensions() {
        when(service.options(otherin, "materialId", "ML", null, null))
                .thenReturn(List.of(Map.of("label", "ML · 布料", "value", "401")));
        var input = request();
        input.getRows().getFirst().getData().setSpec("门幅");
        var last = input.getRows().getLast().getData();
        last.setStyleId(null);
        last.setMaterialId("ML");
        last.setSize("S");
        var result = importer.importRows(input);
        assertTrue(result.getRows().getFirst().getInvalidFields().contains("spec"));
        assertTrue(result.getRows().getLast().getInvalidFields().contains("size"));
        verifyNoInteractions(writer);
    }

    /** 执行流程：安全库存两类商品同时填写且上限低于下限 -> 禁止整单写入。 */
    @Test
    void validateProductAndBounds() {
        when(service.options(StockKind.safety, "materialId", "ML", null, null))
                .thenReturn(List.of(Map.of("label", "ML · 布料", "value", "401")));
        var input = request();
        input.getRows().getLast().getData().setMaterialId("ML");
        input.getRows().getLast().getData().setUpperQuantity("0");
        var result = importer.forKind(StockKind.safety).importRows(input);
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("materialId", "styleId", "upperQuantity")));
        verifyNoInteractions(writer);
    }

    /** 执行流程：跨页导出 -> 保留原筛选 -> 禁止隐藏明细及仓库主键进入工作簿。 */
    @Test
    void exportAllFilteredPagesWithLabelsOnly() {
        when(service.authorized(otherin, "lines")).thenReturn(false);
        var record = new StockVO(Map.of("id", "1", "warehouseId", "1122334455", "warehouseName", "甲",
                "lines", List.of(Map.of("price", "999"), Map.of("price", "111"))));
        when(service.exportPage(eq(otherin), any())).thenReturn(new StockVO.Listing(2, List.of(record)),
                new StockVO.Listing(2, List.of(new StockVO(Map.of("id", "2", "warehouseId", "99887766")))));
        var query = new Query(4, 20, "K1", "DRAFT", 100L, null, null, "{}");
        var result = new StockExcelService(service, design).export(otherin, query);
        assertEquals(2, result.rows().size());
        assertEquals("甲", result.rows().getFirst().get("warehouseId"));
        assertEquals("", result.rows().getLast().get("warehouseId"));
        assertFalse(result.rows().getFirst().containsKey("price"));
        verify(service).exportPage(otherin, new Query(2, 500, "K1", "DRAFT", 100L, null, null, "{}"));
    }

    /** 执行流程：盘点导出保留授权账面数 -> 排除技术字段、实时结存、未授权差异和内部主键。 */
    @Test
    void exportOnlyPermittedCountFields() {
        var kind = StockKind.count;
        when(service.authorized(kind, "difference")).thenReturn(false);
        var record = new StockVO(Map.of("id", "1", "lines", List.of(Map.of(
                "lotId", "1", "lotName", "A · 款一", "eventMark", "123", "balance", "9.00",
                "available", "8.00", "bookQuantity", "10.0", "difference", "-1.200"))));
        when(service.exportPage(eq(kind), any())).thenReturn(new StockVO.Listing(1, List.of(record)));
        var sheet = new StockExcelService(service, design).export(kind, new Query(1, 20, null, null, null, null, null, null));
        var row = sheet.rows().getFirst();
        assertEquals("10", row.get("bookQuantity"));
        assertEquals("A · 款一", row.get("lotId"));
        assertTrue(List.of("id", "eventMark", "balance", "available", "difference", "totalAmount").stream()
                .noneMatch(row::containsKey));
    }
}
