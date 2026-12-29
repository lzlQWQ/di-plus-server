package com.diluxue.diplus.boot.module.business.product.item.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemMeasureImportDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

/** 技术表格权限、文件往返、行归属和差异合并。 */
class ProductItemMeasureExcelServiceTest {
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    private final ProductItemTechService tech = mock(ProductItemTechService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PageDesignService pages = mock(PageDesignService.class);
    private final ProductItemMeasureExcelService service =
            new ProductItemMeasureExcelService(tech, fields, VALIDATORS.getValidator(), pages);
    private final ProductItemTechVO detail = new ProductItemTechVO();

    @BeforeEach
    void initialData() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(tech.queryDetail(eq(15L), anyString())).thenReturn(detail);
        detail.setVersion(7);
        var first = new ProductItemTechVO.Row();
        first.setId(98000000000000123L);
        first.setName("衣长");
        first.setStyleSize("01");
        first.setMeasureUnit("cm");
        first.setMeasureValue(new BigDecimal("20.0000"));
        first.setRemark("已有");
        var second = new ProductItemTechVO.Row();
        second.setId(52L);
        detail.setRows(List.of(first, second));
    }

    @AfterAll
    static void closeValidator() {
        VALIDATORS.close();
    }

    /** 纠错请求模拟全部原始行。 */
    private ExcelImportRequestDTO<ProductItemMeasureImportDTO> request(ProductItemMeasureImportDTO... input) {
        var request = new ExcelImportRequestDTO<ProductItemMeasureImportDTO>();
        var rows = new ArrayList<ExcelImportRowDTO<ProductItemMeasureImportDTO>>();
        for (var value : input) {
            var row = new ExcelImportRowDTO<ProductItemMeasureImportDTO>();
            row.setRowNumber(rows.size() + 2);
            row.setData(value);
            rows.add(row);
        }
        request.setRows(rows);
        return request;
    }

    /** 原行四个定位列。 */
    private ProductItemMeasureImportDTO first() {
        var row = new ProductItemMeasureImportDTO();
        row.setGroup("grade");
        row.setItemId("15");
        row.setRowId("98000000000000123");
        row.setVersion("7");
        return row;
    }

    @Test
    void mergedPatchesKeepOmittedRowsAndDoNotRewriteUnchangedValues() {
        var existing = first();
        existing.setRemark("#清空#");
        existing.setMeasureValue("20");
        when(fields.canEdit("productItemTechGrade", "measureValue")).thenReturn(false);
        var fresh = new ProductItemMeasureImportDTO();
        fresh.setName("胸宽");
        fresh.setStyleSize("01");
        fresh.setMeasureUnit("in");
        fresh.setMeasureValue("22.1567");
        fresh.setStepOverride("-0.5");
        var result = service.importer(15L, "grade", 7).importRows(request(existing, fresh));
        assertEquals(2, result.getSavedCount());
        var capture = ArgumentCaptor.forClass(ProductItemTechUpdateDTO.class);
        verify(tech).update(eq(15L), eq("grade"), capture.capture());
        assertEquals(7, capture.getValue().getVersion());
        var rows = capture.getValue().getRows();
        assertEquals(3, rows.size());
        assertNull(rows.get(0).getMeasureValue());
        assertEquals(List.of("remark"), rows.get(0).getClearFields());
        assertEquals(52L, rows.get(1).getId());
        assertNull(rows.get(2).getId());
        assertEquals(new BigDecimal("22.1567"), rows.get(2).getMeasureValue());
        verify(pages).notifySuccess("productItem", "techGrade", List.of(15L));
    }

    /** 校验客户裁剪号 -> 保留前导零和尺寸原文 -> 来源失权后拒绝重提。 */
    @Test
    void customerImportPreservesTextAndChecksSourceAndRequiredFields() {
        // 模拟客户发来的含分数且未标单位的尺寸值。
        var row = new ProductItemMeasureImportDTO();
        row.setPersonName("测试");
        row.setName("腰围");
        row.setSizeText("32 1/4");
        var importer = service.importer(15L, "customer", 7);
        assertEquals(1, importer.importRows(request(row)).getInvalidCount());
        verify(tech, never()).update(any(), any(), any());
        row.setInternalCutNo("0001");
        assertEquals(1, importer.importRows(request(row)).getSavedCount());
        var capture = ArgumentCaptor.forClass(ProductItemTechUpdateDTO.class);
        verify(tech).update(eq(15L), eq("customer"), capture.capture());
        var added = capture.getValue().getRows().getLast();
        assertEquals("0001", added.getInternalCutNo());
        assertEquals("32 1/4", added.getSizeText());
        verify(pages).notifySuccess("productItem", "techCustomer", List.of(15L));
        when(fields.canView("productItem", "measurements")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.importer(15L, "customer", 7));
    }

    @Test
    void changingUnitsInOriginalRowsRequiresExplicitConversionOutsideExcel() {
        for (var group : List.of("grade", "fitting")) {
            var existing = first();
            existing.setGroup(group);
            existing.setMeasureUnit("in");
            var importer = service.importer(15L, group, 7);
            for (String size : List.of("", "20", "7.874")) {
                existing.setMeasureValue(size);
                var rejected = importer.importRows(request(existing));
                assertEquals(1, rejected.getInvalidCount());
                assertEquals(List.of("measureUnit"), rejected.getRows().getFirst().getInvalidFields());
            }
        }
        verify(tech, never()).update(any(), any(), any());
        verifyNoInteractions(pages);
    }

    @Test
    void staleOwnershipAndApprovalBlockImport() {
        assertThrows(BusinessException.class, () -> service.importer(15L, "grade", 6));
        assertThrows(BusinessException.class, () -> service.importer(15L, "pack", 7));
        var existing = first();
        var importer = service.importer(15L, "grade", 7);
        assertEquals(1, importer.importRows(request(existing, existing)).getInvalidCount());
        existing.setVersion("6");
        assertEquals(1, importer.importRows(request(existing)).getInvalidCount());
        existing.setVersion("7");
        existing.setItemId("12");
        assertEquals(1, importer.importRows(request(existing)).getInvalidCount());
        detail.setApprovedFlag(true);
        assertThrows(BusinessException.class, () -> service.importer(15L, "grade", 7));
        verify(tech, never()).update(any(), any(), any());
        verifyNoInteractions(pages);
    }

    @Test
    void unauthorizedSourceAndEditCannotBeSubmittedViaCorrection() {
        when(fields.canView("productItem", "sizes")).thenReturn(false);
        var existing = first();
        existing.setStyleSize("02");
        assertThrows(BusinessException.class, () -> service.importer(15L, "grade", 7).importRows(request(existing)));
        existing.setStyleSize(null);
        existing.setMeasureValue("20.11");
        when(fields.canEdit("productItemTechGrade", "measureValue")).thenReturn(false);
        assertEquals(1, service.importer(15L, "grade", 7).importRows(request(existing)).getInvalidCount());
        var fresh = new ProductItemMeasureImportDTO();
        fresh.setPersonName("示例");
        fresh.setMeasureValue("22");
        fresh.setMeasureUnit("cm");
        fresh.setName("肩宽");
        when(fields.canEdit("productItemTechFittingCreate", "personName")).thenReturn(false);
        assertEquals(1, service.importer(15L, "fitting", 7).importRows(request(fresh)).getInvalidCount());
        verify(tech, never()).update(any(), any(), any());
    }

    @Test
    void decimalsAndComputedColumnsAreValidatedForEachGroup() {
        var row = first();
        row.setMeasureValue("1.11111");
        row.setPositiveError("-1");
        row.setMeasureUnit("mm");
        var result = service.importer(15L, "grade", 7).importRows(request(row));
        assertEquals(List.of("measureUnit", "measureValue", "positiveError"), result.getRows().getFirst().getInvalidFields());
        var fill = first();
        fill.setGroup("fill");
        fill.setFillWeight("1");
        assertEquals(1, service.importer(15L, "fill", 7).importRows(request(fill)).getInvalidCount());
        verify(tech, never()).update(any(), any(), any());
    }

    /** 导出受限客户尺寸工作簿 -> 修改客户原文 -> 完整导入并确认只回写可见差异。 */
    @Test
    void customerWorkbookRetainsTextAndDoesNotExposeHiddenSex() throws Exception {
        // 使用真实 xlsx 编解码，工号及内部裁剪号不应丢失前导零。
        var row = detail.getRows().getFirst();
        row.setInternalCutNo("0001");
        row.setPersonCode("0008");
        row.setPersonName("测试");
        row.setSex("保密");
        row.setSizeText("02 1/2");
        detail.setRows(List.of(row));
        when(fields.canView("productItemTechCustomer", "sex")).thenReturn(false);
        var response = new MockHttpServletResponse();
        try (var session = mockStatic(RequestUtil.class)) {
            service.exportExcel(15L, "customer", response);
        }
        // 检查列投影，将旧单元格替换为客户提供的新值。
        var out = new ByteArrayOutputStream();
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var sheet = book.getSheetAt(0);
            assertEquals(15, sheet.getRow(0).getLastCellNum());
            assertEquals("0008", sheet.getRow(1).getCell(5).getStringCellValue());
            assertEquals("0001", sheet.getRow(1).getCell(7).getStringCellValue());
            assertEquals("配置", sheet.getRow(0).getCell(11).getStringCellValue());
            assertEquals("02 1/2", sheet.getRow(1).getCell(13).getStringCellValue());
            sheet.getRow(1).removeCell(sheet.getRow(1).getCell(13));
            sheet.getRow(1).createCell(13).setCellValue("02 3/4");
            book.write(out);
        }
        // 校验工作簿回传及写入授权投影。
        var file = new MockMultipartFile("file", "customer.xlsx", null, out.toByteArray());
        assertEquals(1, service.importer(15L, "customer", 7).importExcel(file).getSavedCount());
        verify(tech).update(eq(15L), eq("customer"), argThat(input -> {
            var patch = input.getRows().getFirst();
            return "02 3/4".equals(patch.getSizeText()) && patch.getSex() == null && patch.getPersonCode() == null;
        }));
    }

    @Test
    void realXlsxRoundTripKeepsLargeKeysAndOmitsHiddenColumns() throws Exception {
        when(fields.canView("productItemTechGrade", "remark")).thenReturn(false);
        var response = new MockHttpServletResponse();
        try (var session = mockStatic(RequestUtil.class)) {
            service.exportExcel(15L, "grade", response);
        }
        var out = new ByteArrayOutputStream();
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var sheet = book.getSheetAt(0);
            assertEquals(16, sheet.getRow(0).getLastCellNum());
            assertEquals("98000000000000123", sheet.getRow(1).getCell(3).getStringCellValue());
            assertEquals("01", sheet.getRow(1).getCell(5).getStringCellValue());
            // 原导出为 inlineStr，POI 直接覆盖会同时保留旧字符串，替换整个单元格模拟 Excel 修改。
            sheet.getRow(1).removeCell(sheet.getRow(1).getCell(7));
            sheet.getRow(1).createCell(7).setCellValue("22.1234");
            book.write(out);
        }
        var file = new MockMultipartFile("file", "grade.xlsx", null, out.toByteArray());
        var result = service.importer(15L, "grade", 7).importExcel(file);
        assertEquals(2, result.getSavedCount(), result.toString());
        verify(tech).update(eq(15L), eq("grade"), argThat(input ->
                new BigDecimal("22.1234").equals(input.getRows().getFirst().getMeasureValue())));
    }
}
