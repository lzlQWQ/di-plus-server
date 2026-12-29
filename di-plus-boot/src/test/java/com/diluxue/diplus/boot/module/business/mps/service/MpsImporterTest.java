package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsImportDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 内存模板往返和逐行修正。禁止使用共享库的订单或客户数据。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
class MpsImporterTest {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private final FieldAccess fields = mock(FieldAccess.class);
    private final MpsService service = mock(MpsService.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final MpsImporter importer = new MpsImporter(FACTORY.getValidator(), service, fields, design);
    private final OrderLineEntity line = new OrderLineEntity();

    @AfterAll static void release() {
        FACTORY.close();
    }

    @BeforeEach void setup() {
        var order = new TradeOrderEntity();
        order.setId(10L);
        order.setOrderNo("00001");
        order.setVersion(7);
        line.setId(22L);
        line.setOrderId(10L);
        line.setItemId(77L);
        line.setItemCode("K1");
        line.setPo("PO1");
        line.setColor("藏青");
        line.setSizeName("M");
        line.setQuantity(BigDecimal.TEN);
        var operation = new ProcessOperationEntity();
        operation.setId(9L);
        operation.setCode("S1");
        when(service.authorized(anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(service.importOrders(anySet())).thenReturn(List.of(order));
        when(service.importLines(anyList())).thenReturn(List.of(line));
        when(service.importSteps(anySet())).thenReturn(List.of(operation));
        when(design.schema("mpsOrder")).thenReturn(new PageDesignService.Schema(1, List.of(), List.of(), null, List.of()));
    }

    @Test void workbookPreservesLeadingZerosAndBindsLiveSourceAndZeroPrice() throws Exception {
        var response = new MockHttpServletResponse();
        importer.downloadTemplate(response);
        var content = new ByteArrayOutputStream();
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(7, sheet.getRow(0).getLastCellNum());
            var row = sheet.createRow(1);
            var values = List.of("00001", "2026-12-29", "2027-01-02", "测试", "K1|PO1|藏青|M|2|标记", "S1|0|检查");
            for (int i = 0; i < values.size(); i++) row.createCell(i).setCellValue(values.get(i));
            workbook.write(content);
        }
        var file = new MockMultipartFile("file", "test.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content.toByteArray());
        var result = importer.importExcel(file);
        assertEquals(1, result.getSavedCount(), () -> result.getRows().getFirst().getValidationFailureReasons().toString());
        verify(service, times(2)).requireImport();
        verify(service).importBatch(argThat(rows -> rows.size() == 1 && rows.getFirst().productionId() == 10L
                && rows.getFirst().productionVersion() == 7 && rows.getFirst().lines().getFirst().productionLineId() == 22L
                && rows.getFirst().steps().getFirst().operationId() == 9L && rows.getFirst().steps().getFirst().price().signum() == 0));
    }

    private static ExcelImportRowDTO<MpsImportDTO> row(int number, String details) {
        var input = new MpsImportDTO();
        input.setProductionNo("00001");
        input.setDate("2026-12-29");
        input.setDueDate("2027-01-02");
        input.setLines(details);
        var row = new ExcelImportRowDTO<MpsImportDTO>();
        row.setData(input);
        row.setRowNumber(number);
        return row;
    }

    @Test void duplicateDetailsMarkBothRowsAndPreventPartialSave() {
        var request = new ExcelImportRequestDTO<MpsImportDTO>();
        request.setRows(List.of(row(2, "K1|PO1|藏青|M|1"), row(4, "K1|PO1|藏青|M|2")));
        var result = importer.importRows(request);
        assertEquals(2, result.getInvalidCount());
        assertEquals(0, result.getSavedCount());
        verify(service, never()).importBatch(anyList());
    }

    @Test void rechecksHiddenPricesAndRejectsUnknownDynamicFieldsAndExcess() {
        when(fields.canEdit("mpsOrderCreate", "price")).thenReturn(false);
        var request = new ExcelImportRequestDTO<MpsImportDTO>();
        var input = row(2, "K1|PO1|藏青|M|11");
        input.getData().setSteps("S1|0");
        input.getData().setExtensions("隐私字段|示例");
        request.setRows(List.of(input));
        var result = importer.importRows(request);
        assertTrue(result.getRows().getFirst().getInvalidFields().containsAll(List.of("lines", "steps", "extensions")));
        assertEquals(0, result.getSavedCount());
        verify(service, never()).importBatch(anyList());
    }

    @Test void noArbitraryMatchForAmbiguousProductionLine() {
        when(service.importLines(anyList())).thenReturn(List.of(line, line));
        var request = new ExcelImportRequestDTO<MpsImportDTO>();
        request.setRows(List.of(row(2, "K1|PO1|藏青|M|2")));
        assertEquals(1, importer.importRows(request).getInvalidCount());
        verify(service, never()).importBatch(anyList());
    }
}
