package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionWorkbookVO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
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

    /**
     * 使用新目录渲染旧的多人快照，报表、排序和工作簿均不能泄露部分姓名。
     *
     * 执行流程：步骤一 -> 构造含正常姓名与空白姓名选项的 USERS 可见列 -> 步骤二 -> 对缺项或含空白姓名成员的单元格断言展示与报表均返回不可见
     * -> 步骤三 -> 核对全员可见时保持原选择顺序，且排序遇到整格隐藏行时保持原行序不泄露成员顺序。
     *
     * @throws AssertionError 出现部分姓名、成员顺序或人数泄漏时断言失败
     */
    @Test void mixedPeopleAreHiddenAsOneCell() {
        // 多人跟单员动态字段定义，非明细锚点且允许列表展示与筛选
        var field = new Field("ext_2", "跟单员", Kind.USERS, null, "record", true, true, true, false, true);
        // 当前授权人员目录：1、2 姓名正常，3 在目录中但姓名仅含空白字符
        var people = new Visible(field, true, false, List.of(new PageDesignDao.Choice("1", "甲", "甲"),
                new PageDesignDao.Choice("2", "乙", "乙"), new PageDesignDao.Choice("3", "  ", "旧编码")));
        // 覆盖目录外失权成员 4 在末尾或中间、以及目录内空白姓名成员 3 三类缺项组合
        for (var ids : List.of(List.of("1", "4"), List.of("4", "2", "1"), List.of("1", "3"))) {
            assertEquals("不可见", PageWorkbook.display(people, ids));
            assertEquals("不可见", PageWorkbook.reportText(people, ids));
        }
        assertEquals("乙\n甲", PageWorkbook.reportText(people, List.of("2", "1")));
        // 两行原值首项顺序不同但都含失权成员 4，排序键同为整格不可见标记后必须保持输入顺序
        var rows = new ArrayList<>(List.of("2", "1"));
        PageWorkbook.sortRows(rows, new Schema(1, List.of(people), List.of(), null), "ext_2", true,
                id -> Map.of("ext_2", List.of(id, "4")));
        assertEquals(List.of("2", "1"), rows);
    }

    /**
     * 隐藏成员主键不参与报表排序，且单选人员与普通字典口径不受多人整格隐藏规则影响。
     *
     * 执行流程：步骤一 -> 构造两条隐藏成员标识字典序相反的多人值并双向排序，验证同标记下稳定保序
     * -> 步骤二 -> 分别核对单选 USER 与普通多选字典的展示、报表文本和回填解析行为保持原契约。
     *
     * @throws AssertionError 隐藏主键影响排序或单选、字典行为被多人规则改变时断言失败
     */
    @Test void hiddenPeopleIdsDoNotOrderRowsAndSingleOrDictKeepContract() {
        // 多人列仅含可见选项 1，成员 4 为当前不可见成员
        var multi = new Visible(new Field("ext_2", "跟单员", Kind.USERS, null, "record", true, true, true, false, true),
                true, true, List.of(new PageDesignDao.Choice("1", "甲", "甲")));
        // 第一组行顺序：值以 4 开头在前，值含 1 在后，若泄露隐藏主键会按 1 排前
        var rows = new ArrayList<>(List.of("r4", "r14"));
        // 报表排序只取每行对应字段的原值映射
        Function<String, Map<String, List<String>>> values = row ->
                Map.of("ext_2", "r4".equals(row) ? List.of("4") : List.of("1", "4"));
        PageWorkbook.sortRows(rows, new Schema(1, List.of(multi), List.of(), null), "ext_2", true, values);
        assertEquals(List.of("r4", "r14"), rows);
        PageWorkbook.sortRows(rows, new Schema(1, List.of(multi), List.of(), null), "ext_2", false, values);
        assertEquals(List.of("r4", "r14"), rows);
        // 全员可见的多人工作簿显示同样按原值顺序拼接姓名，而不是目录顺序
        assertEquals("乙\n甲", PageWorkbook.display(
                new Visible(multi.field(), true, true, List.of(new PageDesignDao.Choice("1", "甲", "甲"),
                        new PageDesignDao.Choice("2", "乙", "乙"))), List.of("2", "1")));
        // 单选 USER 命中授权姓名仍只返回姓名，未命中仍只返回整格不可见
        var single = new Visible(new Field("ext_3", "负责人", Kind.USER, null, "record", true, true, true, false, true),
                true, true, List.of(new PageDesignDao.Choice("1", "张三", "1")));
        assertEquals("张三", PageWorkbook.display(single, List.of("1")));
        assertEquals("不可见", PageWorkbook.display(single, List.of("9")));
        // 普通字典多选失效项仍按原规则显示标签加编码与停用提示，不整格变为不可见
        assertEquals("线下 [A]\n已停用 [9]", PageWorkbook.display(field(Kind.MULTI), List.of("1", "9")));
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
