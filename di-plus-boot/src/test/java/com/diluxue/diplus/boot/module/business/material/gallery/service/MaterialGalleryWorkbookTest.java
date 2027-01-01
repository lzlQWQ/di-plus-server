package com.diluxue.diplus.boot.module.business.material.gallery.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.gallery.constant.MaterialGalleryFormat;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 独立创建纯内存演示工作簿，不读取任何历史图册或用户文件。
 * @author Codex
 * @since 2026/12/31
 */
class MaterialGalleryWorkbookTest {
    /** 以独立字节流模拟已绑定的私有原件。 */
    private static ByteArrayInputStream bytes(Workbook workbook) throws IOException {
        var out = new ByteArrayOutputStream();
        workbook.write(out);
        return new ByteArrayInputStream(out.toByteArray());
    }

    /** 兼容两种容器，保留可见单元格及其真实位置，不能显示隐藏行、列或工作表。 */
    @Test
    void visibleCellsOnly() throws IOException {
        for (var format : List.of(MaterialGalleryFormat.XLS, MaterialGalleryFormat.XLSX)) {
            try (Workbook book = format == MaterialGalleryFormat.XLS ? new HSSFWorkbook() : new XSSFWorkbook()) {
                var visible = book.createSheet("布样");
                var first = visible.createRow(0);
                first.createCell(0).setCellValue("棉布");
                first.createCell(1).setCellValue("隐藏列");
                first.createCell(2).setCellValue(3);
                visible.setColumnHidden(1, true);
                var hidden = visible.createRow(1);
                hidden.createCell(0).setCellValue("隐藏行");
                hidden.setZeroHeight(true);
                book.createSheet("备份").createRow(0).createCell(0).setCellValue("其他工作表");
                book.setSheetHidden(1, true);
                var preview = MaterialGalleryWorkbook.preview(bytes(book), format);
                assertFalse(preview.isTruncated());
                assertEquals(1, preview.getSheets().size());
                var sheet = preview.getSheets().getFirst();
                assertEquals("布样", sheet.getTitle());
                assertEquals(List.of("A", "C"), sheet.getColumns());
                assertEquals(List.of(1), sheet.getNumbers());
                assertEquals(List.of(List.of("棉布", "3")), sheet.getRows());
            }
        }
    }

    /** 不能通过改名、伪造内容或格式不匹配进入工作簿预览。 */
    @Test
    void requireContainerMatchesFormat() throws IOException {
        try (var book = new HSSFWorkbook()) {
            book.createSheet("演示");
            assertThrows(BusinessException.class, () -> MaterialGalleryWorkbook.preview(bytes(book), MaterialGalleryFormat.XLSX));
            assertThrows(BusinessException.class, () -> MaterialGalleryWorkbook.preview(bytes(book), MaterialGalleryFormat.JPG));
        }
        assertThrows(BusinessException.class, () -> MaterialGalleryWorkbook.preview(
                new ByteArrayInputStream(new byte[] {1, 2, 3}), MaterialGalleryFormat.XLS));
    }

    /** 超出预览范围的原单元格明确标记，不输出公式文本。 */
    @Test
    void boundedPreviewDoesNotEvaluateFormulas() throws IOException {
        try (var book = new XSSFWorkbook()) {
            var sheet = book.createSheet("演示");
            var first = sheet.createRow(0);
            first.createCell(0).setCellFormula("10+20");
            first.createCell(60).setCellValue("超出列数");
            for (int i = 1; i < 205; i++) sheet.createRow(i).createCell(0).setCellValue(i);
            var preview = MaterialGalleryWorkbook.preview(bytes(book), MaterialGalleryFormat.XLSX);
            assertTrue(preview.isTruncated());
            var shown = preview.getSheets().getFirst();
            assertEquals(200, shown.getRows().size());
            assertEquals(50, shown.getColumns().size());
            assertNotEquals("10+20", shown.getRows().getFirst().getFirst());
            assertNotEquals("30", shown.getRows().getFirst().getFirst());
        }
    }

    /** 只构造离线演示的外部链接声明，预览在原件内识别并拒绝，不发起请求。 */
    @Test
    void externalRelationshipIsNotAllowed() throws IOException {
        try (var book = new XSSFWorkbook()) {
            var cell = book.createSheet("演示").createRow(0).createCell(0);
            cell.setCellValue("演示链接");
            var link = book.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.invalid/");
            cell.setHyperlink(link);
            assertThrows(BusinessException.class, () -> MaterialGalleryWorkbook.preview(bytes(book), MaterialGalleryFormat.XLSX));
        }
    }
}
