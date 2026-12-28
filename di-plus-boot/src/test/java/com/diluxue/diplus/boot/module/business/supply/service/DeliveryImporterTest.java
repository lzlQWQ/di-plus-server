package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryImportDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.DeliveryExcelVO.Column;
import com.diluxue.diplus.boot.module.business.supply.service.DeliveryWorkbookService.Source;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 送货导入按当前字段权限和来源重新检查，文件、纠错请求共用相同校验。
 * @author Codex
 * @since 2026/12/28
 */
class DeliveryImporterTest {
    private final SupplyKind kind = SupplyKind.FabricDelivery;
    private final FieldAccess access = mock(FieldAccess.class);
    private final DeliveryWorkbookService workbook = mock(DeliveryWorkbookService.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final ValidatorFactory validator = Validation.buildDefaultValidatorFactory();
    private DeliveryImporter importer;

    @BeforeEach
    void prepare() {
        importer = new DeliveryImporter(validator.getValidator(), workbook, access, design).forKind(kind);
        when(design.schema(kind.resource)).thenReturn(new PageDesignService.Schema(1, List.of(), List.of(), null, List.of()));
        when(access.canView(eq(kind.resource), anyString())).thenReturn(true);
        when(access.canEdit(eq(kind.resource + "Create"), anyString())).thenReturn(true);
        var source = new Source("TEST-01", 12);
        when(workbook.purchases(kind, Set.of(source))).thenReturn(Map.of(source, 987654321012345678L));
    }

    @AfterEach
    void close() {
        validator.close();
    }

    private static ExcelImportRowDTO<DeliveryImportDTO> row(int n) {
        var data = new DeliveryImportDTO();
        data.setBizDate("2026-12-28");
        data.setPurchaseNo("TEST-01");
        data.setLineNo("12");
        data.setBatch("001");
        data.setQuantity("0.0000000001");
        var row = new ExcelImportRowDTO<DeliveryImportDTO>();
        row.setData(data);
        row.setRowNumber(n);
        return row;
    }

    @SafeVarargs
    private static ExcelImportRequestDTO<DeliveryImportDTO> request(ExcelImportRowDTO<DeliveryImportDTO>... rows) {
        var input = new ExcelImportRequestDTO<DeliveryImportDTO>();
        input.setRows(List.of(rows));
        return input;
    }

    @Test
    void rejectsOtherKindsAndMissingMandatoryRights() {
        assertThrows(BusinessException.class, () -> importer.forKind(SupplyKind.Receipt));
        when(access.canEdit(kind.resource + "Create", "purchaseId")).thenReturn(false);
        assertThrows(BusinessException.class, importer::editableColumns);
    }

    @Test
    void rechecksHiddenFieldsOnCorrections() {
        when(access.canEdit(kind.resource + "Create", "netWeight")).thenReturn(false);
        assertFalse(importer.editableColumns().stream().map(Column::field).toList().contains("netWeight"));
        var invalid = row(2);
        invalid.getData().setNetWeight("0.1");
        assertThrows(BusinessException.class, () -> importer.importRows(request(invalid)));
        verify(workbook, never()).save(any(), any());
    }

    @Test
    void preservesPrecisionAndMapsOnlyAuthorizedSource() {
        var result = importer.importRows(request(row(2)));
        assertEquals(1, result.getSavedCount());
        verify(workbook).save(kind, List.of(new SupplyService.Command(null, null,
                Map.of("bizDate", "2026-12-28", "quantity", "0.0000000001", "purchaseId", "987654321012345678", "batch", "001"),
                Map.of())));
    }

    @Test
    void refusesWholeBatchAndLocatesBadCells() {
        var invalid = row(3);
        invalid.getData().setNetWeight("9");
        invalid.getData().setGrossWeight("8");
        invalid.getData().setQuantity("0.00000000001");
        invalid.getData().setDueDate("2026-12-27");
        var result = importer.importRows(request(row(2), invalid));
        assertEquals(0, result.getSavedCount());
        assertEquals(1, result.getInvalidCount());
        assertEquals(List.of("quantity", "dueDate", "grossWeight", "netWeight"), result.getRows().getLast().getInvalidFields());
        verify(workbook, never()).save(any(), any());
    }

    @Test
    void missingSourcesNeverReachSave() {
        var invalid = row(4);
        invalid.getData().setPurchaseNo("UNKNOWN");
        var result = importer.importRows(request(invalid));
        assertEquals(List.of("purchaseNo", "lineNo"), result.getRows().getFirst().getInvalidFields());
        verify(workbook, never()).save(any(), any());
    }

    @Test
    void templateAndFileImportUseTheSameAuthorizedColumns() throws Exception {
        when(access.canView(kind.resource, "netWeight")).thenReturn(false);
        var template = new MockHttpServletResponse();
        importer.downloadTemplate(template);
        try (var sheetFile = new XSSFWorkbook(new ByteArrayInputStream(template.getContentAsByteArray()));
             var bytes = new ByteArrayOutputStream()) {
            var sheet = sheetFile.getSheetAt(0);
            var columns = importer.editableColumns();
            assertEquals(10, sheet.getRow(0).getLastCellNum());
            assertFalse(columns.stream().map(Column::field).toList().contains("netWeight"));
            var data = sheet.createRow(1);
            var cells = List.of("2026-12-28", "TEST-01", "12", "001", "0.0000000001");
            for (int i = 0; i < cells.size(); i++) data.createCell(i).setCellValue(cells.get(i));
            sheetFile.write(bytes);
            var file = new MockMultipartFile("file", "送货.xlsx", null, bytes.toByteArray());
            assertEquals(1, importer.importExcel(file).getSavedCount());
        }
    }

    @Test
    void appliesInspectionRollLengthLimit() {
        var valid = row(2);
        var invalid = row(3);
        valid.getData().setRollNumber("a".repeat(64));
        invalid.getData().setRollNumber("b".repeat(65));
        var result = importer.importRows(request(valid, invalid));
        assertEquals(1, result.getInvalidCount());
        assertTrue(result.getRows().getFirst().getInvalidFields().isEmpty());
        assertEquals(List.of("rollNumber"), result.getRows().getLast().getInvalidFields());
        verify(workbook, never()).save(any(), any());
    }

    @Test
    void detectsDuplicateRollsOnBothRows() {
        var first = row(2);
        var next = row(3);
        first.getData().setRollNumber("abc");
        next.getData().setRollNumber("ABC");
        var result = importer.importRows(request(first, next));
        assertEquals(2, result.getInvalidCount());
        result.getRows().forEach(row -> assertEquals(List.of("rollNumber"), row.getInvalidFields()));
        verify(workbook, never()).save(any(), any());
    }

    @Test
    void neverExportsInternalReferenceIds() {
        assertEquals("", DeliveryWorkbookService.text(Map.of("purchaseId", "987654321012345678"), "purchaseId"));
        assertEquals("款式布料", DeliveryWorkbookService.text(Map.of("materialId", "9", "materialIdLabel", "款式布料"), "materialId"));
        assertEquals("已审核", DeliveryWorkbookService.text(Map.of("status", "APPROVED"), "status"));
    }
}
