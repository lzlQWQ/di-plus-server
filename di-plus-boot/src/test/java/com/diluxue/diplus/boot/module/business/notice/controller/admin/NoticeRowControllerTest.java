package com.diluxue.diplus.boot.module.business.notice.controller.admin;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 仅模拟权限目录和业务取数，使用真实工作簿验证领料通知行键、版本及受限字段隔离。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class NoticeRowControllerTest {
    /**
     * 执行流程：准备带不可见字段的草稿 -> 导出并读取真实文件 -> 预览补丁 -> 拒绝换行、旧版本和撤权。
     * @throws IOException 下载流或工作簿读取失败
     */
    @Test
    void importIsBoundToSavedRowsAndCurrentPermissions() throws IOException {
        // 测试仅授予一个可修改的动态列。
        var field = new PageDesignService.Field("ext_101", "领料标记", PageDesignService.Kind.TEXT, null,
                "rows.lines", true, true, true, false, true);
        // 实际导入与导出按当前目录独立核验。
        var schema = new PageDesignService.Schema(7,
                List.of(new PageDesignService.Visible(field, true, true, List.of())), List.of(), null);
        // 工作簿复用正式读写逻辑，不自行拼装 Excel 文件。
        var records = mock(PageRecords.class);
        when(records.excel(PageModule.noticeFabric, false)).thenReturn(schema);
        when(records.excel(PageModule.noticeFabric, true)).thenReturn(schema);
        // 明细包含业务原文与未授权动态值，均不得作为识别信息输出。
        var line = new NoticeLine();
        line.id = 9007199254740993L;
        line.lineRemark = "不应显示的行备注";
        line.rowExtensions = Map.of("ext_101", List.of("第一组"), "ext_102", List.of("未授权值"));
        // 已保存草稿及其并发版本。
        var document = new NoticeDocument();
        document.id = 10001L;
        document.status = "DRAFT";
        document.version = 9;
        document.lines = List.of(line);
        // 由同一入口区分只读导出和写入预览，切换后仍读当前行键。
        var service = mock(NoticeService.class);
        when(service.workbook(NoticeKind.fabric, document.id, false)).thenReturn(document);
        when(service.workbook(NoticeKind.fabric, document.id, true)).thenReturn(document);
        // 控制器输出只能来自通用动态列工作簿。
        var controller = new NoticeRowController(service, new PageWorkbook(records, mock(FieldAccess.class)));
        // 核实固定列以外只有一列可见，长行键以文本保存。
        var response = new MockHttpServletResponse();
        controller.exportRowFields(NoticeKind.fabric, document.id, "lines", response);
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            // 检查第一条明细与识别列，禁用原始行备注或授权外扩展。
            var row = book.getSheetAt(0).getRow(1);
            assertEquals(8, row.getLastCellNum());
            assertEquals(line.id.toString(), row.getCell(5).getStringCellValue());
            assertEquals("1", row.getCell(6).getStringCellValue());
            assertEquals("第一组", row.getCell(7).getStringCellValue());
        }
        // 原单不落库，返回仅含授权列的行补丁。
        var file = new MockMultipartFile("file", "rows.xlsx", response.getContentType(), response.getContentAsByteArray());
        assertEquals(Map.of(line.id.toString(), Map.of("ext_101", List.of("第一组"))),
                controller.previewRowFields(NoticeKind.fabric, document.id, "lines", file).getData());
        // 模拟旧文件指向另一行、旧版本、已审核或无编辑权限，每种情况必须整体失败。
        // 即使另一个入口恰有同键、同版本行，也不允许跨面辅料导入。
        when(records.excel(PageModule.noticeAccessory, true)).thenReturn(schema);
        when(service.workbook(NoticeKind.accessory, document.id, true)).thenReturn(document);
        assertThrows(BusinessException.class, () -> controller.previewRowFields(NoticeKind.accessory, document.id, "lines", file));
        // 非通知明细组不得借此维护系统生成的配库行。
        assertThrows(BusinessException.class, () -> controller.previewRowFields(NoticeKind.fabric, document.id, "allocations", file));
        line.id++;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(NoticeKind.fabric, document.id, "lines", file));
        line.id--;
        document.version++;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(NoticeKind.fabric, document.id, "lines", file));
        document.version--;
        document.status = "APPROVED";
        assertThrows(BusinessException.class, () -> controller.previewRowFields(NoticeKind.fabric, document.id, "lines", file));
        document.status = "DRAFT";
        when(records.excel(PageModule.noticeFabric, true)).thenReturn(new PageDesignService.Schema(7,
                List.of(new PageDesignService.Visible(field, true, false, List.of())), List.of(), null));
        assertThrows(BusinessException.class, () -> controller.previewRowFields(NoticeKind.fabric, document.id, "lines", file));
    }
}
