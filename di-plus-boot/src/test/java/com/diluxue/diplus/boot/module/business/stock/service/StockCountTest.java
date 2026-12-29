package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockCountController.Selection;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockCountImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Validation;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.count;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 条件取批、盘点流程与工作簿的独立回归。
 * @author DiPlus
 * @since 2026/12/29
 */
class StockCountTest {
    private final StockService service = mock(StockService.class);
    private final StockReferences references = mock(StockReferences.class);
    private final FieldAccess fields = mock(FieldAccess.class);

    /** 两码共用一单，原码顺序不同于查询顺序 -> 按码还原 -> 任一失权、重复或错仓整批失败。 */
    @Test
    void batchScansKeepCodeOrderAndRequireAllAuthorizedLots() {
        // 单独运行本组时也具备真实主从表的列映射。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "scan-preview");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
        // 原单和批次分别裁剪，先放行操作再模拟来源与目标列撤权。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var documents = mock(StockDocumentDao.class);
            var lines = mock(StockLineDao.class);
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            when(references.visible(any(), anyString())).thenReturn(true);
            when(references.canSeeWarehouse(11L)).thenReturn(true);
            var stock = new StockService(documents, lines, fields, null, mock(DataScopeOperations.class), resolver,
                    null, references, null, null, null, null);
            // 故意反序返回批次，数字仅差前导零，不能按数值合并。
            var receipt = new StockDocument();
            receipt.id = 20L;
            var first = new StockLine();
            first.id = 30L;
            first.documentId = receipt.id;
            first.barcode = "1";
            var second = new StockLine();
            second.id = 31L;
            second.documentId = receipt.id;
            second.barcode = "01";
            when(documents.selectList(any())).thenReturn(List.of(receipt));
            when(lines.selectList(any())).thenReturn(List.of(first, second));
            var one = Map.<String, Object>of("value", "30", "eventMark", "21");
            var two = Map.<String, Object>of("value", "31", "eventMark", "22");
            var ids = Set.of(30L, 31L);
            when(references.inboundOptions(count, 11L, ids)).thenReturn(List.of(one, two));
            var batch = new StockUpdateDTO.ScanBatch(11L, List.of(" 01 ", "1"));
            assertEquals(List.of(List.of(new StockVO(two)), List.of(new StockVO(one))), stock.previewScans(count, batch, false));
            verify(lines).selectList(any());
            verify(references).inboundOptions(count, 11L, ids);
            // 调拨审批须锁定原单，并成批复核每个码与实际批次的对应关系。
            when(documents.lock(20L)).thenReturn(20L);
            when(references.inboundOptions(StockKind.transfer, 11L, ids)).thenReturn(List.of(one, two));
            receipt.warehouseId = 11L;
            var move = new StockLine();
            move.lotId = first.id;
            move.scanCode = first.barcode;
            var another = new StockLine();
            another.lotId = second.id;
            another.scanCode = second.barcode;
            var moves = List.of(move, another);
            ReflectionTestUtils.invokeMethod(stock, "transferRights", receipt, moves, "approve");
            verify(references).inboundOptions(StockKind.transfer, 11L, ids);
            move.scanCode = second.barcode;
            another.scanCode = first.barcode;
            assertThrows(BusinessException.class, () ->
                    ReflectionTestUtils.invokeMethod(stock, "transferRights", receipt, moves, "approve"));
            // 只能读取一个批次时不返回部分行。
            when(references.inboundOptions(count, 11L, ids)).thenReturn(List.of(one));
            assertThrows(BusinessException.class, () -> stock.previewScans(count, batch, false));
            assertThrows(BusinessException.class, () -> stock.previewScans(count,
                    new StockUpdateDTO.ScanBatch(11L, List.of("01", " 01")), false));
            assertThrows(BusinessException.class, () -> stock.previewScans(count,
                    new StockUpdateDTO.ScanBatch(12L, List.of("1")), false));
            // 无来源条码权、无框号权、无调拨来源码权不得通过批量接口取批。
            when(fields.canView(anyString(), eq("barcode"))).thenReturn(false);
            assertThrows(BusinessException.class, () -> stock.previewScans(count, batch, false));
            when(fields.canView(anyString(), eq("frameCode"))).thenReturn(false);
            assertThrows(BusinessException.class, () -> stock.previewScans(count, batch, true));
            when(fields.canView(anyString(), eq("scanCode"))).thenReturn(false);
            assertThrows(BusinessException.class, () -> stock.previewScans(StockKind.transfer, batch, false));
            verify(documents, never()).frameOwner(anyString());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 保留框顺序和零库存行 -> 框间重批、合计超限或单次过多时拒绝整个预览。 */
    @Test
    void batchFramesRespectGroupOrderAndRowLimits() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 仅替代已核验的框内批次，仓库、预览行数及分组仍由实际服务核对。
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            when(references.visible(any(), anyString())).thenReturn(true);
            when(references.canSeeWarehouse(11L)).thenReturn(true);
            var stock = spy(new StockService(null, null, fields, null, null, resolver,
                    null, references, null, null, null, null));
            var batch = new StockUpdateDTO.ScanBatch(11L, List.of("F1", "F2"));
            var zero = Map.<String, Object>of("value", "0", "balance", "0");
            var next = Map.<String, Object>of("value", "1", "balance", "2");
            doReturn(List.of(zero)).when(stock).frameLots(count, 11L, "F1");
            doReturn(List.of(next)).when(stock).frameLots(count, 11L, "F2");
            assertEquals(List.of(List.of(new StockVO(zero)), List.of(new StockVO(next))), stock.previewScans(count, batch, true));
            doReturn(List.of(zero, next)).when(stock).frameLots(count, 11L, "F2");
            assertThrows(BusinessException.class, () -> stock.previewScans(count, batch, true));
            // 第二框已有 500 个批次，不能截断后把两个框送入同一张盘点单。
            var full = IntStream.rangeClosed(1, 500).mapToObj(i -> Map.<String, Object>of("value", Integer.toString(i))).toList();
            doReturn(full).when(stock).frameLots(count, 11L, "F2");
            assertThrows(BusinessException.class, () -> stock.previewScans(count, batch, true));
            var codes = IntStream.rangeClosed(1, 51).mapToObj(i -> "F" + i).toList();
            assertThrows(BusinessException.class, () -> stock.previewScans(count, new StockUpdateDTO.ScanBatch(11L, codes), true));
            verify(stock, times(3)).frameLots(count, 11L, "F1");
        } finally {
            RequestUtil.remove();
        }
    }

    @Test
    void selectionUsesOnlyProjectedDimensions() {
        var selection = new Selection(12L, "布", "fabric", "A-1", "黑", null);
        var row = Map.<String, Object>of("label", "Z · 黑布", "materialType", "fabric", "binName", "A-1", "color", "黑");
        assertTrue(StockService.countMatches(selection, row));
        assertFalse(StockService.countMatches(selection, Map.of("label", "Z · 黑布", "materialType", "fabric", "binName", "A-1")));
        assertFalse(StockService.countMatches(new Selection(12L, null, "finished", null, null, null), row));
        assertTrue(StockService.countMatches(new Selection(12L, null, null, null, null, null), row));
    }

    @Test
    void submittedCountCannotPostOrDeleteBeforeReview() {
        assertEquals("SUBMITTED", StockService.next(count, "DRAFT", "submit"));
        assertEquals("APPROVED", StockService.next(count, "SUBMITTED", "approve"));
        assertEquals("DRAFT", StockService.next(count, "SUBMITTED", "withdraw"));
        for (var action : List.of("submit", "post", "void", "delete", "reverse")) {
            assertThrows(BusinessException.class, () -> StockService.next(count, "SUBMITTED", action));
        }
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.transfer, "DRAFT", "submit"));
    }

    @Test
    void submittedShortagesRemainReservedAndBlockUpstreamReversal() throws Exception {
        // 盘亏预占、批次可用量、反向保护与占用明细必须同步纳入已提交状态。
        for (var file : List.of("supply/SupplyDao", "stock/StockLotDao", "stock/FinishedLotDao")) {
            try (var input = Objects.requireNonNull(getClass().getResourceAsStream("/mapper/business/" + file + ".xml"))) {
                var sql = new String(input.readAllBytes(), StandardCharsets.UTF_8).replaceAll("\\s+", "");
                assertTrue(sql.contains("d.statusIN('DRAFT','SUBMITTED','APPROVED')"), file);
                if (file.endsWith("SupplyDao")) {
                    assertTrue(sql.contains("d.statusIN('DRAFT','SUBMITTED','APPROVED','POSTED')"));
                    assertTrue(sql.contains("l.lot_id=r.idANDl.deleted=0ANDd.statusIN('DRAFT','SUBMITTED','APPROVED')"));
                }
                if (file.endsWith("FinishedLotDao")) {
                    assertTrue(sql.substring(sql.indexOf("id=\"pending\"")).contains("d.statusIN('DRAFT','SUBMITTED','APPROVED')"));
                }
            }
        }
    }

    private StockCountImporter importer() {
        when(service.authorized(eq(count), anyString())).thenReturn(true);
        when(fields.canEdit(eq("stockCount"), anyString())).thenReturn(true);
        var doc = new StockDocument();
        doc.id = 8L;
        doc.number = "PD01";
        doc.version = 1;
        var line = new StockLine();
        line.id = 31L;
        line.quantity = BigDecimal.TEN;
        line.lotId = 3L;
        doc.lines = List.of(line);
        when(service.workbook(count, doc.id, true)).thenReturn(doc);
        when(references.canSeeDimension(count, line, "quantity")).thenReturn(true);
        when(references.label(count, "lotId", 3L)).thenReturn("0001");
        return new StockCountImporter(Validation.buildDefaultValidatorFactory().getValidator(), service, fields, references)
                .forDocument(doc.id);
    }

    private ExcelImportRequestDTO<StockCountImportDTO> request(String version, String quantity) {
        var item = new StockCountImportDTO();
        item.setLot("0001");
        item.setNumber("PD01");
        item.setVersion(version);
        item.setRowKey("R31");
        item.setQuantity(quantity);
        var row = new ExcelImportRowDTO<StockCountImportDTO>();
        row.setRowNumber(2);
        row.setData(item);
        var request = new ExcelImportRequestDTO<StockCountImportDTO>();
        request.setRows(List.of(row));
        return request;
    }

    @Test
    void writeBackOnlyChangesQuantityAndKeepsOriginalRowKey() {
        var result = importer().importRows(request("1", "0"));
        assertEquals(1, result.getSavedCount());
        var input = ArgumentCaptor.forClass(StockUpdateDTO.class);
        verify(service).save(eq(count), input.capture(), eq(false));
        assertEquals(1, input.getValue().getVersion());
        var line = input.getValue().getLines().getFirst();
        assertEquals(31L, line.getId());
        assertEquals(Map.of("quantity", "0"), line.getValues());
    }

    @Test
    void invalidVersionOrQuantityCannotWrite() {
        var handler = importer();
        assertThrows(BusinessException.class, () -> handler.importRows(request("2", "0")));
        assertEquals(0, handler.importRows(request("1", "-1")).getSavedCount());
        when(fields.canEdit("stockCount", "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> handler.importRows(request("1", "0")));
        verify(service, never()).save(any(), any(), anyBoolean());
    }

    @Test
    void workbookDoesNotInventBusinessValues() throws Exception {
        var handler = importer();
        when(service.countSheet(8L, true)).thenReturn(new StockVO(Map.of("number", "PD01", "version", 1,
                "lines", List.of(Map.of("id", "31", "lotName", "0001", "quantity", "0.0000000001")))));
        var sheet = handler.template(8L);
        assertEquals("R31", sheet.rows().getFirst().get("rowKey"));
        assertEquals("0001", sheet.rows().getFirst().get("lot"));
        assertEquals("0.0000000001", sheet.rows().getFirst().get("quantity"));
        assertEquals(5, sheet.columns().size());
        var response = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(response, "盘点实盘工作簿.xlsx", null, sheet.rows(), sheet.columns());
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()));
             var bytes = new ByteArrayOutputStream()) {
            var data = book.getSheetAt(0).getRow(1);
            assertEquals("0001", data.getCell(3).getStringCellValue());
            data.getCell(4).setCellValue("0");
            book.write(bytes);
            var file = new MockMultipartFile("file", "count.xlsx", response.getContentType(), bytes.toByteArray());
            assertEquals(1, handler.importExcel(file).getSavedCount());
        }
    }
}
