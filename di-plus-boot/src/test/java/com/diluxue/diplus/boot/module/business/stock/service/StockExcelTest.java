package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderFilter;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderSort;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import jakarta.validation.Validation;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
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

    /** 执行流程：用旧标签和带编码的新标签导入同款 -> 重名旧标签或不完整编码均整批拒绝。 */
    @Test
    void stockSkuImportAcceptsOnlyUniqueCompleteNames() {
        // 同一业务规格允许完整旧标签与完整新标签，写入时仍使用真实规格键。
        var sku = Map.<String, Object>of("label", "藏青 · S · 00071", "skuName", "藏青 · S", "value", "781");
        var another = Map.<String, Object>of("label", "藏青 · S · 00072", "skuName", "藏青 · S", "value", "782");
        when(service.options(otherin, "skuId", "藏青 · S", 200L, null)).thenReturn(List.of(sku));
        when(service.options(otherin, "skuId", "藏青 · S · 00071", 200L, null)).thenReturn(List.of(sku));
        var input = request();
        input.getRows().getFirst().getData().setSkuId("藏青 · S");
        input.getRows().getLast().getData().setSkuId("藏青 · S · 00071");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(writer).saveAll(eq(otherin), argThat(batch -> batch.getFirst().getLines().stream()
                .allMatch(line -> "781".equals(line.getValues().get("skuId")))));
        // 修改后重新导入，标签对应两个选项或只有码值均不可代替完整匹配。
        clearInvocations(writer);
        // 公共导入入口每次请求获取独立的原型实例，防止沿用上一工作簿的匹配。
        importer = new StockImporter(Validation.buildDefaultValidatorFactory().getValidator(),
                service, writer, fields, design).forKind(otherin);
        when(service.options(otherin, "skuId", "藏青 · S", 200L, null)).thenReturn(List.of(sku, another));
        importer.forKind(otherin).importRows(input);
        verifyNoInteractions(writer);
        when(service.options(otherin, "skuId", "00071", 200L, null)).thenReturn(List.of(sku));
        input.getRows().getFirst().getData().setSkuId("00071");
        importer.forKind(otherin).importRows(input);
        verifyNoInteractions(writer);
    }

    /** 子款报工导入 -> 只依据授权的唯一规格带入，拒绝其他同色同码的规格。 */
    @Test
    void importChildProgressUsesOnlyTheAssignedSku() {
        var kind = StockKind.selfin;
        when(service.options(kind, "progressId", "BG-01", null, null)).thenReturn(List.of(Map.of(
                "label", "BG-01", "value", "307", "styleId", "309", "skuId", "9007199254740999", "skuName", "甲 · 红 · M")));
        importer.forKind(kind);
        var input = request();
        for (var row : input.getRows()) {
            row.getData().setStyleId(null);
            row.getData().setProgressId("BG-01");
        }
        input.getRows().getLast().getData().setSkuId("乙 · 红 · M");
        importer.importRows(input);
        verifyNoInteractions(writer);
        input.getRows().getLast().getData().setSkuId("甲 · 红 · M");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(writer).saveAll(eq(kind), argThat(batch -> batch.getFirst().getLines().stream()
                .allMatch(line -> "9007199254740999".equals(line.getValues().get("skuId")))));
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

    /** 执行流程：各单据下载真实模板 -> 填写一行 -> 从 XLSX 回读 -> 检查动态标题、仓库和条件必填。 */
    @ParameterizedTest
    @EnumSource(StockKind.class)
    void importWorkbookForEveryKind(StockKind kind) throws Exception {
        when(service.options(kind, "progressId", "PG-01", null, null))
                .thenReturn(List.of(Map.of("label", "PG-01", "value", "8100000000000011")));
        when(service.options(kind, "customerId", "C1", null, null))
                .thenReturn(List.of(Map.of("label", "C1 · 客户甲", "value", "400")));
        // 退厂批次限于同一加工厂，客户退货的来源按客户和原仓同时限定。
        when(service.options(kind, "factoryId", "F1", null, null))
                .thenReturn(List.of(Map.of("label", "F1 · 加工厂甲", "value", "401")));
        when(service.options(kind, "lotId", "L1", 401L, 100L))
                .thenReturn(List.of(Map.of("label", "L1 · K1", "value", "990011223344556678")));
        when(service.options(kind, "sourceLineId", "KS01#1", 400L, 100L))
                .thenReturn(List.of(Map.of("label", "KS01#1 · K1", "sourceLineName", "KS01#1",
                        "value", "910011223344556677")));
        when(service.options(kind, "targetWarehouseId", "002", null, null))
                .thenReturn(List.of(Map.of("label", "002 · 目标仓", "value", "500")));
        // 工具、易耗品入库按各自授权的物料编码导入，工作簿不允许填写款号。
        if (kind.dedicatedLedger() != null && kind.receipt()) {
            when(service.options(kind, "materialId", "00031", null, null))
                    .thenReturn(List.of(Map.of("label", "00031 · " + kind.dedicatedLedger().materialKind(), "value", "9007199254740999")));
        }
        when(service.options(kind, "targetBinId", "B1", null, 500L))
                .thenReturn(List.of(Map.of("label", "B1 · 目标库位", "value", "600")));
        importer.forKind(kind);
        var columns = importer.editableColumns();
        var response = new MockHttpServletResponse();
        importer.downloadTemplate(response);
        // 零、负数及十位小数分别采用合法业务场景。
        String quantity = switch (kind) {
            case count, toolcount, consumecount, safety -> "0";
            case adjust -> "-1.230";
            default -> "0.0000000001";
        };
        // 每类模板只写入本单据实际开放的列，不提交只读派生值。
        var values = new HashMap<>(Map.of("date", "2026-12-28", "warehouseId", "001 · 主仓", "targetWarehouseId", "002",
                "targetBinId", "B1", "reason", "核对", "styleId", "K1",
                kind == StockKind.selfin ? "progressId" : "lotId", kind == StockKind.selfin ? "PG-01" : "L1",
                "customerId", "C1", "quantity", quantity, "barcode", "00007"));
        // 加工厂和来源单行都按可见业务编码填写。
        values.put("factoryId", "F1");
        if (kind.dedicatedLedger() != null && kind.receipt()) values.put("materialId", "00031");
        if (kind == StockKind.salereturn) values.put("sourceLineId", "KS01#1");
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
            assertEquals(kind.stocktake() ? "5" : null, line.get("eventMark"));
            if (kind.dedicatedLedger() != null && kind.receipt()) {
                assertEquals("9007199254740999", line.get("materialId"));
                assertFalse(line.containsKey("styleId"));
            }
            if (kind == StockKind.selfin) {
                assertEquals("8100000000000011", line.get("progressId"));
                assertFalse(line.containsKey("styleId"));
            }
            // 客户退货不传批次和价格，退厂则必须使用指定加工厂的批次。
            if (kind == StockKind.salereturn) {
                assertEquals("910011223344556677", line.get("sourceLineId"));
                assertFalse(line.containsKey("lotId") || line.containsKey("price"));
            } else if (kind == StockKind.factoryreject) {
                assertEquals("401", documents.getFirst().getValues().get("factoryId"));
                assertEquals("990011223344556678", line.get("lotId"));
            } else if (kind.lot()) {
                assertEquals("990011223344556677", line.get("lotId"));
            }
            if (kind.warehouseTransfer()) {
                assertEquals("500", documents.getFirst().getValues().get("targetWarehouseId"));
                assertEquals("600", line.get("targetBinId"));
            }
            if (kind == StockKind.roll) assertEquals("00007", line.get("barcode"));
            return documents.size() == 1;
        }));
    }

    /** 成品条码保留前导零，跨多个批次时整组退回，显式单批才允许创建。 */
    @Test
    void explicitBarcodeMustIdentifyExactlyOneLot() {
        var kind = StockKind.allocate;
        var input = request();
        input.getRows().forEach(row -> {
            row.getData().setStyleId(null);
            row.getData().setCustomerId("C1");
            row.getData().setLotId("条码:00071");
        });
        when(service.options(kind, "customerId", "C1", null, null))
                .thenReturn(List.of(Map.of("label", "C1 · 客户甲", "value", "400")));
        var query = new Lookup(null, null, 100L, null, null, "00071");
        when(service.options(kind, "lotId", query))
                .thenThrow(new BusinessException(UserErrorCode.PARAM_ERROR, "该条码无法唯一对应库存规格，请改用完整批次标签选择"));
        importer.forKind(kind);
        assertTrue(importer.importRows(input).getRows().getFirst().getInvalidFields().contains("lotId"));
        verifyNoInteractions(writer);
        // 即使规格唯一，实际批次仍须唯一。
        doReturn(List.of(Map.of("value", "1"), Map.of("value", "2"))).when(service).options(kind, "lotId", query);
        importer.forKind(kind);
        assertTrue(importer.importRows(input).getRows().getFirst().getInvalidFields().contains("lotId"));
        verifyNoInteractions(writer);
        // 每次导入独立缓存，不能沿用前一次的选项。
        when(service.options(kind, "lotId", query)).thenReturn(List.of(Map.of("value", "2")));
        importer = new StockImporter(Validation.buildDefaultValidatorFactory().getValidator(),
                service, writer, fields, design).forKind(kind);
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(writer).saveAll(eq(kind), argThat(docs -> docs.getFirst().getLines().stream()
                .allMatch(line -> "2".equals(line.getValues().get("lotId")))));
    }

    /** 历史批号恰好等于显式条码时，禁止在未请求条码权限的情况下静默扣错批次。 */
    @Test
    void ambiguousBarcodeRequiresFullBatchLabel() {
        var kind = StockKind.allocate;
        var input = request();
        input.getRows().forEach(row -> {
            row.getData().setStyleId(null);
            row.getData().setCustomerId("C1");
            row.getData().setLotId("条码:00071");
        });
        when(service.options(kind, "customerId", "C1", null, null))
                .thenReturn(List.of(Map.of("label", "C1 · 客户甲", "value", "400")));
        String label = "条码:00071 · K1 · 款一";
        var batch = Map.<String, Object>of("lotName", "条码:00071", "value", "11", "label", label);
        when(service.options(kind, "lotId", "条码:00071", null, 100L)).thenReturn(List.of(batch));
        when(service.options(kind, "lotId", label, null, 100L)).thenReturn(List.of(batch));
        importer.forKind(kind);
        assertTrue(importer.importRows(input).getRows().getFirst().getInvalidFields().contains("lotId"));
        verifyNoInteractions(writer);
        // 有批次查询权的人可以按明确的完整标签选批，不能将条码前缀当作另一种授权入口。
        input.getRows().forEach(row -> row.getData().setLotId(label));
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service, never()).options(eq(kind), eq("lotId"), any(Lookup.class));
        verify(writer).saveAll(eq(kind), argThat(docs -> docs.getFirst().getLines().stream()
                .allMatch(line -> "11".equals(line.getValues().get("lotId")))));
    }

    /** 执行流程：未授转单时拒绝伪造来源 -> 授权后核验配货行与原批号 -> 原批不一致时返回行级错误。 */
    @Test
    void saleReferencesOnlyItsAllocatedBatch() {
        // 同一客户同一配货行允许分行承接，但不能改选其他批次。
        var input = request();
        input.getRows().forEach(row -> {
            // 模拟按模板填写配货行，删除不属于销售模板的原始款号。
            var data = row.getData();
            data.setStyleId(null);
            data.setCustomerId("C1");
            data.setSourceLineId("KD01#2");
            data.setLotId("L1");
        });
        // 单独授予销售导入权限时，配货行不进入模板或纠错入口。
        var kind = StockKind.sale;
        importer.forKind(kind);
        assertTrue(importer.editableColumns().stream().noneMatch(c -> "sourceLineId".equals(c.field())));
        assertThrows(BusinessException.class, () -> importer.importRows(input));
        // 转单授权只在本测试中生效。
        var grants = new UserPermission();
        grants.setPermissionList(List.of(kind.permission + "transfer"));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            // 与普通批次同名，但销售只能接入该配货行专属的批次主键。
            when(service.options(kind, "customerId", "C1", null, null))
                    .thenReturn(List.of(Map.of("label", "C1 · 客户甲", "value", "400")));
            when(service.options(kind, "sourceLineId", "KD01#2", 400L, 100L))
                    .thenReturn(List.of(Map.of("label", "KD01#2 · 款一", "sourceLineName", "KD01#2",
                            "value", "910011223344556677", "lotName", "L1", "lotId", "910011223344556678")));
            // 先验证第二行误填批号时不会局部建单。
            input.getRows().getLast().getData().setLotId("L2");
            var invalid = importer.importRows(input);
            assertTrue(invalid.getRows().getLast().getInvalidFields().contains("lotId"));
            verifyNoInteractions(writer);
            // 更正后整批使用同一配货行和批次，不能再次按普通可用库存查找批次。
            input.getRows().getLast().getData().setLotId("L1");
            assertEquals(2, importer.importRows(input).getSavedCount());
            verify(writer).saveAll(eq(kind), argThat(docs -> docs.getFirst().getLines().stream()
                    .allMatch(line -> "910011223344556677".equals(line.getValues().get("sourceLineId"))
                            && "910011223344556678".equals(line.getValues().get("lotId")))));
            verify(service, never()).options(eq(kind), eq("lotId"), any(), any(), any());
        } finally {
            // 清理当前线程，不能使后续测试自动获得销售承接权。
            RequestUtil.setPermissionSource(null);
        }
    }

    /** 执行流程：两家客户填写相同原单 -> 各自查询授权来源 -> 第二家无权时拒绝全批保存。 */
    @Test
    void returnLookupDoesNotCrossCustomers() {
        // 退货只按同一仓库、客户、销售行的完整条件查询。
        var kind = StockKind.salereturn;
        var input = request();
        input.getRows().forEach(row -> {
            // 每行独立成单，避免触发同组单头差异错误。
            var data = row.getData();
            data.setStyleId(null);
            data.setGroupKey(null);
            data.setCustomerId(row.getRowNumber() == 2 ? "C1" : "C2");
            data.setSourceLineId("KS01#3");
        });
        // 第一家可见原单，第二家没有任何可退行。
        when(service.options(kind, "customerId", "C1", null, null))
                .thenReturn(List.of(Map.of("label", "C1 · 客户甲", "value", "400")));
        when(service.options(kind, "customerId", "C2", null, null))
                .thenReturn(List.of(Map.of("label", "C2 · 客户乙", "value", "401")));
        when(service.options(kind, "sourceLineId", "KS01#3", 400L, 100L))
                .thenReturn(List.of(Map.of("label", "KS01#3 · 款一", "sourceLineName", "KS01#3", "value", "42")));
        // 核对客户隔离和真实物理行号。
        var result = importer.forKind(kind).importRows(input);
        assertTrue(result.getRows().getFirst().getInvalidFields().isEmpty());
        assertTrue(result.getRows().getLast().getInvalidFields().contains("sourceLineId"));
        verify(service).require(kind, "transfer");
        verify(service).options(kind, "sourceLineId", "KS01#3", 401L, 100L);
        verifyNoInteractions(writer);
    }

    /** 执行流程：两张退货单引用同一销售行 -> 逐行都合法而累计超额 -> 拦截整批并定位数量列。 */
    @Test
    void returnDemandSpansGroups() {
        // 原销售行小数余量按十进制核算，两个分组各退一部分。
        var kind = StockKind.salereturn;
        var input = request();
        input.getRows().forEach(row -> {
            // 分组号留空时每一行独立建单。
            var data = row.getData();
            data.setStyleId(null);
            data.setGroupKey(null);
            data.setCustomerId("C1");
            data.setSourceLineId("KS01#2");
            data.setQuantity("0.1000000001");
        });
        // 客户和来源仅有一个合法候选。
        when(service.options(kind, "customerId", "C1", null, null))
                .thenReturn(List.of(Map.of("label", "C1 · 客户甲", "value", "400")));
        when(service.options(kind, "sourceLineId", "KS01#2", 400L, 100L))
                .thenReturn(List.of(Map.of("sourceLineName", "KS01#2", "value", "42", "available", "0.2000000001")));
        // 第二行使整批恰好多退最小精度单位，第一行也不能写入。
        var result = importer.forKind(kind).importRows(input);
        assertTrue(result.getRows().getFirst().getInvalidFields().isEmpty());
        assertTrue(result.getRows().getLast().getInvalidFields().contains("quantity"));
        verifyNoInteractions(writer);
    }

    /** 执行流程：退货单上伪造价格被拒绝 -> 导出仅保留原单标签、原批号和有权金额。 */
    @Test
    void returnPriceIsReadOnlyButIncludedInAuthorizedTotals() {
        // 纠错接口不能绕过只读规则。
        var kind = StockKind.salereturn;
        var input = request();
        input.getRows().forEach(row -> row.getData().setStyleId(null));
        input.getRows().getFirst().getData().setPrice("1");
        assertThrows(BusinessException.class, () -> importer.forKind(kind).importRows(input));
        verifyNoInteractions(writer);
        // 导出使用来源名称，不能泄露来源行、批次或单据主键。
        var record = new StockVO(Map.of("id", "1", "totalAmount", "10.0000", "lines", List.of(Map.of(
                "sourceLineId", "201", "sourceLineName", "KS01#3", "lotId", "301", "lotName", "B-01",
                "price", "5.00", "quantity", "2", "amount", "10.00"))));
        when(service.exportPage(eq(kind), any(), anyList())).thenReturn(new StockVO.Listing(1, List.of(record)));
        // 金额合计不依赖单价的可编辑性。
        var sheet = new StockExcelService(service, design).export(kind, new Query(1, 20, null, null, null, null, null, null));
        var row = sheet.rows().getFirst();
        assertEquals("KS01#3", row.get("sourceLineId"));
        assertEquals("B-01", row.get("lotId"));
        assertEquals("10", row.get("totalAmount"));
        assertEquals("5", row.get("price"));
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
    @EnumSource(value = StockKind.class, names = {"count", "toolcount", "consumecount", "roll"})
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
        assertTrue(result.getRows().getLast().getInvalidFields().contains(kind.stocktake() ? "lotId" : "barcode"));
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
        when(service.exportPage(eq(otherin), any(), anyList())).thenReturn(new StockVO.Listing(2, List.of(record)),
                new StockVO.Listing(2, List.of(new StockVO(Map.of("id", "2", "warehouseId", "99887766")))));
        var filter = new HeaderFilter();
        filter.setField("status");
        filter.setValue("草稿");
        var sort = new HeaderSort();
        sort.setField("warehouseName");
        sort.setAsc(false);
        var query = new Query(4, 20, "K1", "DRAFT", 100L, null, null, "{}", List.of(filter), sort);
        var result = new StockExcelService(service, design).export(otherin, query);
        assertEquals(2, result.rows().size());
        assertEquals("甲", result.rows().getFirst().get("warehouseId"));
        assertEquals("", result.rows().getLast().get("warehouseId"));
        assertFalse(result.rows().getFirst().containsKey("price"));
        verify(service).exportPage(eq(otherin), eq(new Query(2, 500, "K1", "DRAFT", 100L, null, null,
                "{}", List.of(filter), sort)), anyList());
    }

    /** 执行流程：盘点导出保留授权账面数 -> 排除技术字段、实时结存、未授权差异和内部主键。 */
    @Test
    void exportOnlyPermittedCountFields() {
        var kind = StockKind.count;
        when(service.authorized(kind, "difference")).thenReturn(false);
        var record = new StockVO(Map.of("id", "1", "lines", List.of(Map.of(
                "lotId", "1", "lotName", "A · 款一", "eventMark", "123", "balance", "9.00",
                "available", "8.00", "bookQuantity", "10.0", "difference", "-1.200"))));
        when(service.exportPage(eq(kind), any(), anyList())).thenReturn(new StockVO.Listing(1, List.of(record)));
        var sheet = new StockExcelService(service, design).export(kind, new Query(1, 20, null, null, null, null, null, null));
        var row = sheet.rows().getFirst();
        assertEquals("10", row.get("bookQuantity"));
        assertEquals("A · 款一", row.get("lotId"));
        assertTrue(List.of("id", "eventMark", "balance", "available", "difference", "totalAmount").stream()
                .noneMatch(row::containsKey));
    }
}
