package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionWorkbookVO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;

class PageWorkbookTest {
    private Visible field(Kind kind) {
        return new Visible(new Field("ext_1","渠道",kind,"channel","record",true,true,true,false,true),true,true,
                List.of(new PageDesignDao.Choice("1","线下","A"),new PageDesignDao.Choice("2","线下","B")));
    }

    @Test void roundTripsDictionaryAndRejectsAmbiguousLabels() {
        var f=field(Kind.MULTI);
        assertEquals(List.of("1","2"),PageWorkbook.parse(f,PageWorkbook.display(f,List.of("1","2")),2));
        assertThrows(BusinessException.class,()->PageWorkbook.parse(f,"线下",2));
        assertThrows(BusinessException.class,()->PageWorkbook.parse(f,"A\nA",2));
    }

    /** 分别渲染只读报表与原工作簿 -> 核对失效选项、人员范围及回填指令转义。 */
    @Test void reportsHideUnavailableOptionKeysAndPreserveWorkbookSyntax() {
        // 同名的可见选项保留业务编码和选择顺序，夹在其间的失效键仅显示状态。
        var dictionary = field(Kind.MULTI);
        var selected = List.of("2", "9007199254740993", "1");
        assertEquals("线下 [B]\n已停用\n线下 [A]", PageWorkbook.reportText(dictionary, selected));
        assertEquals("线下 [B]\n已停用 [9007199254740993]\n线下 [A]", PageWorkbook.display(dictionary, selected));
        // 只读报表不允许根据空白名称继续回显编码。
        var blank = new Visible(dictionary.field(), false, false, List.of(new PageDesignDao.Choice("3", "  ", "旧编码")));
        assertEquals("已停用", PageWorkbook.reportText(blank, List.of("3")));
        assertEquals("不可见", PageWorkbook.reportText(field(Kind.USER), List.of("9007199254740993")));
        // 井号只在允许回填的工作簿中转义，空值和零分别保留。
        assertEquals("#清空", PageWorkbook.reportText(field(Kind.TEXT), List.of("#清空")));
        assertEquals("##清空", PageWorkbook.display(field(Kind.TEXT), List.of("#清空")));
        assertEquals("0", PageWorkbook.reportText(field(Kind.NUMBER), List.of("0")));
        assertEquals("", PageWorkbook.reportText(dictionary, null));
        assertEquals("", PageWorkbook.reportText(dictionary, List.of()));
    }

    /** 两条失效字典值按只读标签排序 -> 相同失效标识保持原序，不能借排序推测原键。 */
    @Test void unavailableOptionIdsCannotAffectReportSortOrder() {
        // 原键的字典序和输入顺序相反，且两条记录都没有可用标签。
        var records = new java.util.ArrayList<>(List.of("9007199254740993", "3"));
        var schema = new Schema(1, List.of(field(Kind.SINGLE)), List.of(), null);
        PageWorkbook.sortRows(records, schema, "ext_1", true, id -> Map.of("ext_1", List.of(id)));
        assertEquals(List.of("9007199254740993", "3"), records);
    }

    @Test void personnelOnlyMatchUniqueVisibleNames() {
        var f=new Visible(new Field("ext_2","跟单员",Kind.USERS,null,"record",true,true,true,false,true),true,true,
                List.of(new PageDesignDao.Choice("51","甲","51"),new PageDesignDao.Choice("52","乙","52")));
        assertEquals("甲\n乙",PageWorkbook.display(f,List.of("51","52")));
        assertEquals(List.of("51","52"),PageWorkbook.parse(f,"甲\n乙",2));
        assertThrows(BusinessException.class,()->PageWorkbook.parse(f,"51",2));
        assertThrows(BusinessException.class,()->PageWorkbook.parse(f,"乙 [52]",2));
        assertThrows(BusinessException.class,()->PageWorkbook.parse(field(Kind.USER),"线下",2));
    }

    @Test void clearIsExplicitAndEscapedInExport() {
        var f=field(Kind.TEXT);
        assertEquals(List.of(),PageWorkbook.parse(f,"#清空",2));
        assertEquals(List.of("#清空"),PageWorkbook.parse(f,PageWorkbook.display(f,List.of("#清空")),2));
        assertEquals(List.of("0.00000011"),PageWorkbook.parse(field(Kind.NUMBER),"0.000000110",2));
    }

    /** 使用真实工作簿核对明细主键、组别、版本、动态值及识别列的查看权。 */
    @Test void inspectionWorkbookMatchesByKeyAndChecksGroupAndVersion() throws Exception {
        var records = mock(PageRecords.class);
        var access = mock(FieldAccess.class);
        var workbook = new PageWorkbook(records, access);
        var module = PageModule.supplyFabricQuality;
        var grade = new Visible(new Field("ext_3", "等级", Kind.TEXT, null, "rows.flaws",
                true, true, true, false, true), true, true, List.of());
        var mill = new Visible(new Field("ext_4", "织厂", Kind.TEXT, null, "rows.rolls",
                true, true, true, false, true), true, true, List.of());
        var schema = new Schema(2, List.of(grade, mill), List.of(), null);
        when(records.excel(module, false)).thenReturn(schema);
        when(records.excel(module, true)).thenReturn(schema);
        when(access.canView(module.source, "flawName")).thenReturn(true);
        var document = new InspectionWorkbookVO();
        document.setId(41L);
        document.setStatus("DRAFT");
        document.setVersion(6);
        var roll = new InspectionDetailEntity.Roll("隐藏卷号", "5", "0");
        roll.setId(40L);
        document.setRolls(List.of(roll));
        var flaw = new InspectionDetailEntity.Flaw("隐藏卷号", "断纱", null, null, "1", null);
        flaw.setId(9007199254740993L);
        flaw.setRowExtensions(Map.of("ext_3", List.of("A")));
        document.setFlaws(List.of(flaw));
        var response = new MockHttpServletResponse();
        workbook.exportRows(module, "flaws", document, 6, response);
        var bytes = new ByteArrayOutputStream();
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var row = book.getSheetAt(0).getRow(1);
            assertEquals("9007199254740993", row.getCell(5).getStringCellValue());
            assertEquals("1 · 断纱", row.getCell(6).getStringCellValue());
            assertEquals("A", row.getCell(7).getStringCellValue());
            // 原导出使用 inlineStr，重建单元格以模拟 Excel 修改后写回的共享字符串。
            row.removeCell(row.getCell(7));
            row.createCell(7).setCellValue("B");
            book.write(bytes);
        }
        var file = new MockMultipartFile("file", bytes.toByteArray());
        assertEquals(Map.of("9007199254740993", Map.of("ext_3", List.of("B"))),
                workbook.previewRows(module, "flaws", document, 6, file));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "flaws", document, 7, file));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "rolls", document, 6, file));
        flaw.setId(null);
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "flaws", document, 6, file));
    }

    @Test void sourcesHaveNoIndependentStorage() {
        for (PageModule m:PageModule.values()) {
            var source=PageModule.valueOf(m.source);
            assertFalse(source.projection());
            assertEquals(source.table,m.table);
            assertEquals(source.scope(),m.scope());
            assertEquals(source.kind,m.kind);
        }
    }
}
