package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockCountController.Selection;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockCountImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import jakarta.validation.Validation;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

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
