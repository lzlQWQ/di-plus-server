package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAdjustmentService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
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

/** 仅模拟权限目录和业务取数，使用真实工作簿验证行键、版本和未授权字段隔离。 */
class CooperationRowControllerTest {
    /** 已审原单仅能导入已生效的调整行，以稳定主键定位，不能回写合同内容。 */
    @Test
    void approvedAdjustmentSheetUsesTextKeys() throws IOException {
        var records = mock(PageRecords.class);
        var adjustment = mock(CooperationAdjustmentService.class);
        var controller = new CooperationRowController(mock(CooperationService.class),
                new PageWorkbook(records, mock(FieldAccess.class)), adjustment);
        var document = new CooperationDocument();
        document.id = 15L;
        document.version = 6;
        document.status = "APPROVED";
        Long rowId = 9007199254740993L;
        var patch = Map.of("ext_12", List.of("标志"));
        document.adjustmentTerms = List.of(new com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO
                .Installment(null, null, null, rowId, patch));
        document.adjustmentCrafts = List.of(new com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO
                .Craft(null, null, rowId, patch));
        for (var group : List.of("adjustmentTerms", "adjustmentCrafts")) {
            var field = new PageDesignService.Field("ext_12", "收款标志", PageDesignService.Kind.TEXT, null,
                    "rows." + group, true, true, true, false, true);
            var schema = new PageDesignService.Schema(1,
                    List.of(new PageDesignService.Visible(field, true, true, List.of())), List.of(), null);
            when(records.excel(eq(PageModule.cooperationMaterial), anyBoolean())).thenReturn(schema);
            when(adjustment.workbook(eq(CooperationKind.material), eq(15L), eq(group), anyBoolean())).thenReturn(document);
            var response = new MockHttpServletResponse();
            controller.exportRowFields(CooperationKind.material, 15L, group, response);
            var file = new MockMultipartFile("file", "rows.xlsx", response.getContentType(), response.getContentAsByteArray());
            assertEquals(Map.of(rowId.toString(), patch),
                    controller.previewRowFields(CooperationKind.material, 15L, group, file).getData());
            document.version++;
            assertThrows(BusinessException.class, () -> controller.previewRowFields(CooperationKind.material, 15L, group, file));
        }
    }

    /**
     * 执行流程：准备带不可见字段的草稿 -> 导出并读取真实文件 -> 预览补丁 -> 拒绝换行、旧版本和撤权。
     * @throws IOException 下载流或工作簿读取失败
     */
    @Test
    void importIsBoundToSavedRowsAndCurrentPermissions() throws IOException {
        // 测试仅授予一个可修改的动态列。
        var field = new PageDesignService.Field("ext_101", "车间标记", PageDesignService.Kind.TEXT, null,
                "rows.lines", true, true, true, false, true);
        // 实际导入与导出按当前目录独立核验。
        var schema = new PageDesignService.Schema(7,
                List.of(new PageDesignService.Visible(field, true, true, List.of())), List.of(), null);
        // 工作簿复用正式读写逻辑，不自行拼装 Excel 文件。
        var records = mock(PageRecords.class);
        when(records.excel(PageModule.cooperationProcess, false)).thenReturn(schema);
        when(records.excel(PageModule.cooperationProcess, true)).thenReturn(schema);
        // 明细包含业务原文与未授权动态值，均不得作为识别信息输出。
        var line = new CooperationLine();
        line.id = 9007199254740993L;
        line.lineRemark = "不应显示的行备注";
        line.rowExtensions = Map.of("ext_101", List.of("第一组"), "ext_102", List.of("未授权值"));
        // 已保存草稿及其并发版本。
        var document = new CooperationDocument();
        document.id = 10001L;
        document.status = "DRAFT";
        document.version = 9;
        document.lines = List.of(line);
        // 由同一入口区分只读导出和写入预览，切换后仍读当前行键。
        var service = mock(CooperationService.class);
        when(service.workbook(CooperationKind.process, document.id, false)).thenReturn(document);
        when(service.workbook(CooperationKind.process, document.id, true)).thenReturn(document);
        // 控制器输出只能来自通用动态列工作簿。
        var controller = new CooperationRowController(service, new PageWorkbook(records, mock(FieldAccess.class)),
                mock(CooperationAdjustmentService.class));
        // 核实固定列以外只有一列可见，长行键以文本保存。
        var response = new MockHttpServletResponse();
        controller.exportRowFields(CooperationKind.process, document.id, "lines", response);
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
                controller.previewRowFields(CooperationKind.process, document.id, "lines", file).getData());
        // 模拟旧文件指向另一行、旧版本、已审核或无编辑权限，每种情况必须整体失败。
        line.id++;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(CooperationKind.process, document.id, "lines", file));
        line.id--;
        document.version++;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(CooperationKind.process, document.id, "lines", file));
        document.version--;
        document.status = "APPROVED";
        assertThrows(BusinessException.class, () -> controller.previewRowFields(CooperationKind.process, document.id, "lines", file));
        document.status = "DRAFT";
        when(records.excel(PageModule.cooperationProcess, true)).thenReturn(new PageDesignService.Schema(7,
                List.of(new PageDesignService.Visible(field, true, false, List.of())), List.of(), null));
        assertThrows(BusinessException.class, () -> controller.previewRowFields(CooperationKind.process, document.id, "lines", file));
    }
}
