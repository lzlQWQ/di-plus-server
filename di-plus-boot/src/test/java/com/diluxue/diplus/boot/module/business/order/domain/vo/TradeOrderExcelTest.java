package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderImportDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderImporter;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import jakarta.validation.Validation;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TradeOrderExcelTest {
    private final TradeOrderService service = mock(TradeOrderService.class);
    private final OrderReferences refs = mock(OrderReferences.class);
    private final FieldAccess fields = mock(FieldAccess.class);

    private TradeOrderImporter importer(jakarta.validation.Validator validator) {
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(refs.importParties()).thenReturn(Map.of("样例单位", 1L));
        when(refs.importItems(anySet())).thenReturn(Map.of("A001", 2L));
        return new TradeOrderImporter(validator, service, fields, refs);
    }

    @Test
    void acceptsOriginalThirteenColumnWorkbook() throws Exception {
        var titles = List.of("分组号", "开单日期", "交货日期", "供应商或客户名称", "外部单号", "物料编码或款号",
                "规格", "颜色", "尺码", "单位", "数量", "单价", "明细备注");
        var values = List.of("G", "2026-12-20", "2026-12-30", "样例单位", "订单", "A001",
                "平纹", "蓝色", "L", "米", "100", "0.00000011", "旧版");
        try (var factory = Validation.buildDefaultValidatorFactory(); var workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            var row = sheet.createRow(1);
            for (int i = 0; i < titles.size(); i++) {
                header.createCell(i).setCellValue(titles.get(i));
                row.createCell(i).setCellValue(values.get(i));
            }
            var data = new ByteArrayOutputStream();
            workbook.write(data);
            var file = new MockMultipartFile("file", "old.xlsx", "application/octet-stream", data.toByteArray());
            assertEquals(1, importer(factory.getValidator()).importExcel(file).getSavedCount());
            verify(service).saveImported(argThat(batch -> batch.size() == 1
                    && "0.00000011".equals(batch.getFirst().getLines().getFirst().getPrice().toPlainString())));
        }
    }

    private ExcelImportRowDTO<TradeOrderImportDTO> line(int n, String size, String due) {
        var data = new TradeOrderImportDTO();
        data.setOrderDate("2026-12-20");
        data.setDeliveryDate("2026-12-30");
        data.setPartyId("样例单位");
        data.setItemId("A001");
        data.setQuantity("2");
        data.setGroupKey("G");
        data.setColor("蓝色");
        data.setSizeName(size);
        data.setDueDate(due);
        var row = new ExcelImportRowDTO<TradeOrderImportDTO>();
        row.setRowNumber(n);
        row.setData(data);
        return row;
    }

    @Test
    void productionPreservesEveryPoSizeAndDateButRejectsUnauthorizedFields() {
        try (var factory = Validation.buildDefaultValidatorFactory(); var kind = mockStatic(OrderKind.class)) {
            kind.when(OrderKind::current).thenReturn(OrderKind.PRODUCTION_ORDER);
            var importer = importer(factory.getValidator());
            var request = new ExcelImportRequestDTO<TradeOrderImportDTO>();
            request.setRows(List.of(line(2, "S", "2026-12-27"), line(3, "M", "2026-12-28"), line(4, "M", "2026-12-29")));
            request.getRows().forEach(row -> {
                row.getData().setPo("PO-1");
                // PDF 和工作簿都允许同一 PO 的英文颜色与客户色名不同。
                row.getData().setColorNameEn("Navy Blue");
                row.getData().setCustomerColor("海蓝");
                row.getData().setCycleDays("12");
                row.getData().setShipDate("2026-12-31");
            });
            assertEquals(3, importer.importRows(request).getSavedCount());
            verify(service).saveImported(argThat(batch -> batch.size() == 1 && batch.getFirst().getLines().size() == 3
                    && "Navy Blue".equals(batch.getFirst().getLines().getFirst().getColorNameEn())
                    && "海蓝".equals(batch.getFirst().getLines().getFirst().getCustomerColor())
                    && batch.getFirst().getCycleDays() == 12 && "PO-1".equals(batch.getFirst().getLines().getLast().getPo())));
            // 检查原始重传数据未被列裁剪绕过，恢复后继续核对其余字段。
            when(fields.canEdit("fabricPurchaseLineCreate", "colorNameEn")).thenReturn(false);
            assertThrows(BusinessException.class, () -> importer.importRows(request));
            when(fields.canEdit("fabricPurchaseLineCreate", "colorNameEn")).thenReturn(true);
            request.getRows().getLast().getData().setPurchaseWave("采购专用");
            assertThrows(BusinessException.class, () -> importer.importRows(request));
            request.getRows().getLast().getData().setPurchaseWave(null);
            when(fields.canEdit("fabricPurchaseLineCreate", "po")).thenReturn(false);
            assertThrows(BusinessException.class, () -> importer.importRows(request));
        }
    }

    @Test
    void purchaseImportsHistoricalCombinationWithoutAttachingPrivateOrder() {
        try (var factory = Validation.buildDefaultValidatorFactory(); var kind = mockStatic(OrderKind.class)) {
            kind.when(OrderKind::current).thenReturn(OrderKind.FABRIC_PURCHASE);
            var importer = importer(factory.getValidator());
            var request = new ExcelImportRequestDTO<TradeOrderImportDTO>();
            var row = line(2, "M", "2026-12-28");
            var data = row.getData();
            data.setPo("A,B;".repeat(100));
            data.setProductionNo("历史生产单号");
            data.setPaymentStages("多期");
            data.setOrderQty("25.5");
            data.setSingleQty("0.00000011");
            request.setRows(List.of(row));
            assertEquals(1, importer.importRows(request).getSavedCount());
            verify(service).saveImported(argThat(batch -> {
                var item = batch.getFirst().getLines().getFirst();
                return "多期".equals(batch.getFirst().getPaymentStages()) && item.getSourceOrderId() == null
                        && item.getPo().equals(data.getPo()) && item.getSingleQty().equals(new BigDecimal("0.00000011"));
            }));
            when(fields.canEdit("fabricPurchaseLineCreate", "orderQty")).thenReturn(false);
            assertThrows(BusinessException.class, () -> importer.importRows(request));
        }
    }

    @Test
    void purchaseReportsRowErrorsWithoutSavingOrMixingDocuments() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var importer = importer(factory.getValidator());
            var request = new ExcelImportRequestDTO<TradeOrderImportDTO>();
            var row = line(3, "M", "2026-12-19");
            row.getData().setActualTaxRate("101");
            row.getData().setUnitRate("-1");
            row.getData().setSupplierQty("1.123456789");
            request.setRows(List.of(line(2, "M", "2026-12-29"), row));
            var result = importer.importRows(request);
            assertEquals(0, result.getSavedCount());
            assertTrue(result.getRows().getLast().getInvalidFields()
                    .containsAll(List.of("dueDate", "groupKey", "actualTaxRate", "unitRate", "supplierQty")));
            verify(service, never()).saveImported(anyList());
        }
    }

    @Test
    void exportsAllLinesWithDistinctHeaderAndLineTransportAndBusinessColumns() {
        when(fields.canView("fabricPurchase", "lines")).thenReturn(true);
        var row = new TradeOrderVO();
        row.setTransportName("空运");
        var line = new OrderLineVO();
        line.setPo("PO-1");
        // 导出应与客户色名分别取值。
        line.setColorNameEn("Navy Blue");
        line.setTransportName("汽运");
        line.setDueDate(LocalDate.of(2026, 12, 24));
        line.setQuantity(new BigDecimal("6.00000000"));
        row.setLines(List.of(line, line));
        var list = TradeOrderExcelVO.flatten(List.of(row), fields);
        assertEquals(2, list.size());
        assertEquals("6", list.getFirst().getQuantity());
        assertEquals("Navy Blue", list.getFirst().getColorNameEn());
        assertEquals("空运", list.getFirst().getTransportName());
        assertEquals("汽运", list.getFirst().getLineTransportName());
        var production = TradeOrderExcelVO.columnKeys(OrderKind.PRODUCTION_ORDER, fields);
        assertTrue(production.containsAll(List.of("po", "lineTransportName", "salesmanName", "merchandiserName")));
        assertFalse(production.contains("purchaseWave"));
        var purchase = TradeOrderExcelVO.columnKeys(OrderKind.ACCESSORY_PURCHASE, fields);
        assertTrue(purchase.containsAll(List.of("po", "paymentStages", "plannedQty", "orderQty", "mateSource")));
        assertFalse(purchase.contains("sourceOrderId"));
        assertFalse(purchase.contains("periodName"));
        // 生产订单有英文色列，采购与申购不得复用该列。
        assertTrue(production.contains("colorNameEn"));
        assertFalse(purchase.contains("colorNameEn"));
        assertTrue(production.containsAll(List.of("periodName", "plannedOfflineDate", "orderClass", "sizeUnit")));
        assertFalse(production.contains("orderQty"));
        assertTrue(purchase.containsAll(List.of("supplierColorCode", "unitRate", "purchaseWave")));
        when(fields.canView("fabricPurchase", "lines")).thenReturn(false);
        assertFalse(TradeOrderExcelVO.columnKeys(OrderKind.FABRIC_PURCHASE, fields).contains("quantity"));
        var purchaseHeader = new TradeOrderEntity();
        purchaseHeader.setWave("仅生产");
        assertThrows(BusinessException.class, () -> OrderRules.checkColumns(purchaseHeader, List.of(), false));
    }

    /** 无供应商申购 -> 核验申购类型 -> 拒绝未经授权的导入及文本伪造来源。 */
    @Test
    void requisitionRequiresCreateRightsAndTrustedSource() {
        try (var factory = Validation.buildDefaultValidatorFactory(); var kind = mockStatic(OrderKind.class)) {
            // 申请部门可以先提需求，再由采购部门选定供应商。
            kind.when(OrderKind::current).thenReturn(OrderKind.FABRIC_REQUISITION);
            var importer = importer(factory.getValidator());
            var request = new ExcelImportRequestDTO<TradeOrderImportDTO>();
            var row = line(2, "M", "2026-12-28");
            row.getData().setRequestType("独立申购");
            row.getData().setPartyId(null);
            request.setRows(List.of(row));
            when(fields.canEdit("fabricPurchaseCreate", "partyId")).thenReturn(false);
            assertEquals(1, importer.importRows(request).getSavedCount());
            verify(refs, never()).importParties();
            verify(service).saveImported(argThat(batch -> batch.size() == 1 && batch.getFirst().getPartyId() == null
                    && "INDEPENDENT".equals(batch.getFirst().getRequestType())));
            // 订单申购必须从计划或生产单选单。
            row.getData().setRequestType("ORDER");
            row.getData().setProductionNo("DEMO");
            var invalid = importer.importRows(request);
            assertEquals(0, invalid.getSavedCount());
            assertTrue(invalid.getRows().getFirst().getInvalidFields().contains("requestType"));
            // 纠错提交不能夹带采购结算字段，也不能绕过申购类型新增权。
            row.getData().setRequestType("补料申购");
            row.getData().setPayType("订金");
            assertThrows(BusinessException.class, () -> importer.importRows(request));
            row.getData().setPayType(null);
            when(fields.canEdit("fabricPurchaseCreate", "requestType")).thenReturn(false);
            assertThrows(BusinessException.class, () -> importer.importRows(request));
        }
    }

    /** 验证导出列 -> 检查申购状态名和已转量。 */
    @Test
    void exportsOnlyApplicableRequisitionColumnsAndBalances() {
        when(fields.canView("fabricPurchase", "lines")).thenReturn(true);
        var columns = TradeOrderExcelVO.columnKeys(OrderKind.ACCESSORY_REQUISITION, fields);
        assertTrue(columns.containsAll(List.of("requestType", "purchasedQuantity", "factoryName")));
        assertTrue(columns.containsAll(List.of("financeAt", "financeByName", "suggestedSupplierName")));
        assertFalse(columns.contains("terms") || columns.contains("requisitionNo"));
        var purchase = TradeOrderExcelVO.columnKeys(OrderKind.FABRIC_PURCHASE, fields);
        assertTrue(purchase.contains("requisitionNo"));
        assertFalse(purchase.contains("requestType") || purchase.contains("purchasedQuantity"));
        var header = new TradeOrderVO();
        header.setStatus("APPROVED");
        header.setRequestType("SUPPLEMENT");
        var detail = new OrderLineVO();
        detail.setPurchasedQuantity(new BigDecimal("3.50000000"));
        header.setLines(List.of(detail));
        var exported = TradeOrderExcelVO.flatten(List.of(header), fields).getFirst();
        assertEquals("已审核", exported.getStatus());
        assertEquals("补料申购", exported.getRequestType());
        assertEquals("3.5", exported.getPurchasedQuantity());
    }

    /** 加工单号仅出现在采购明细 -> 缺来源权限时清空 -> 获取权限后导出单号。 */
    @Test
    void processingNumberBelongsOnlyToVisiblePurchaseSources() {
        // 即便能查看明细也不能向申购和生产订单扩散加工来源。
        when(fields.canView("fabricPurchase", "lines")).thenReturn(true);
        assertFalse(TradeOrderExcelVO.columnKeys(OrderKind.PRODUCTION_ORDER, fields).contains("processingNo"));
        assertFalse(TradeOrderExcelVO.columnKeys(OrderKind.FABRIC_REQUISITION, fields).contains("processingNo"));
        assertTrue(TradeOrderExcelVO.columnKeys(OrderKind.ACCESSORY_PURCHASE, fields).contains("processingNo"));
        // 模拟服务返回可见的来源标签，导出仍需本地字段查看权。
        var detail = new OrderLineVO();
        detail.setProcessingNo("JG-DEMO-01");
        var header = new TradeOrderVO();
        header.setLines(List.of(detail));
        when(fields.canView("fabricPurchaseLine", "processingLineId")).thenReturn(false);
        assertNull(TradeOrderExcelVO.flatten(List.of(header), fields).getFirst().getProcessingNo());
        when(fields.canView("fabricPurchaseLine", "processingLineId")).thenReturn(true);
        assertEquals("JG-DEMO-01", TradeOrderExcelVO.flatten(List.of(header), fields).getFirst().getProcessingNo());
    }

    /** 复核两个申购资源 -> 核验计算字段只读 -> 确认独立审核、结案和恢复路径。 */
    @Test
    void separatesRequisitionPermissionsAndAllowsOptionalFinancialApproval() {
        var registry = MvcConfig.fieldAccess();
        for (var kind : List.of(OrderKind.FABRIC_REQUISITION, OrderKind.ACCESSORY_REQUISITION)) {
            assertTrue(registry.definition(kind.resource, "requestType").editable());
            assertTrue(registry.definition(kind.resource + "Create", "requestType").editable());
            assertTrue(registry.definition(kind.resource + "LineCreate", "quantity").editable());
            assertFalse(registry.definition(kind.resource + "Line", "purchasedQuantity").editable());
            assertNull(registry.definition(kind.resource + "LineCreate", "purchasedQuantity"));
            assertEquals("APPROVED", OrderRules.next(kind, "DRAFT", "approve"));
            assertEquals("CLOSED", OrderRules.next(kind, "APPROVED", "close"));
            assertEquals("APPROVED", OrderRules.next(kind, "CLOSED", "reopen"));
            assertEquals("DRAFT", OrderRules.next(kind, "CANCELLED", "restore"));
            assertTrue(registry.definition(kind.resource + "Line", "suggestedSupplierId").editable());
            assertTrue(registry.definition(kind.resource + "LineCreate", "suggestedSupplierId").editable());
            assertEquals("SUBMITTED", OrderRules.next(kind, "DRAFT", "submit"));
            assertEquals("DRAFT", OrderRules.next(kind, "SUBMITTED", "withdraw"));
            assertEquals("APPROVED", OrderRules.next(kind, "SUBMITTED", "approve"));
            assertEquals("FINANCED", OrderRules.next(kind, "APPROVED", "finance"));
            assertEquals("APPROVED", OrderRules.next(kind, "FINANCED", "unfinance"));
            assertEquals("CLOSED", OrderRules.next(kind, "FINANCED", "close"));
            assertThrows(BusinessException.class, () -> OrderRules.next(kind, "FINANCED", "unapprove"));
            assertThrows(BusinessException.class, () -> OrderRules.next(kind, "DRAFT", "close"));
        }
        assertEquals("FINANCED", OrderRules.next(OrderKind.FABRIC_PURCHASE, "CLOSED", "reopen"));
        assertThrows(BusinessException.class, () -> OrderRules.next(OrderKind.FABRIC_PURCHASE, "APPROVED", "close"));
    }

    /** 订单申购必须精确关联 -> 独立申购不能挂生产行 -> 采购不能伪装成补料。 */
    @Test
    void validatesRequisitionSourceAndExcludesSettlement() {
        var header = new TradeOrderEntity();
        var line = new OrderLineEntity();
        var kind = OrderKind.ACCESSORY_REQUISITION;
        var rows = List.of(line);
        header.setRequestType("ORDER");
        assertThrows(BusinessException.class, () -> OrderRules.checkRequest(kind, header, rows));
        line.setSourceOrderId(23L);
        line.setSourceOrderVersion(0);
        line.setSourceLineIds(List.of("25"));
        assertThrows(BusinessException.class, () -> OrderRules.checkRequest(kind, header, rows));
        line.setSourceBomId(24L);
        OrderRules.checkRequest(kind, header, rows);
        assertThrows(BusinessException.class, () -> OrderRules.checkRequest(kind, header, List.of(line, new OrderLineEntity())));
        header.setRequestType("INDEPENDENT");
        assertThrows(BusinessException.class, () -> OrderRules.checkRequest(kind, header, rows));
        header.setRequestType("SUPPLEMENT");
        OrderRules.checkRequest(kind, header, rows);
        assertThrows(BusinessException.class, () -> OrderRules.checkRequest(OrderKind.ACCESSORY_PURCHASE, header, rows));
        header.setPaymentStages("单期");
        assertThrows(BusinessException.class, () -> OrderRules.checkRequest(kind, header, rows));
    }
}
