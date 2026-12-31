package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.boot.module.business.mps.controller.admin.MpsExcelController;
import com.diluxue.diplus.boot.module.business.mps.controller.admin.MpsController;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Field;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Kind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Schema;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 验证生产制单导出中的独立配码、工序、动态人员与无权列，使用内存工作簿。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class MpsExcelTest {
    /** 覆盖许可的布尔值到中文文本的映射，隐藏许可后表头和数据均不得保留该列。 */
    @Test
    void cutAllowanceIsReadOnlyTextAndDisappearsWithFieldAccess() {
        // 两个状态均须显式映射，缺失键不能伪装成未允许。
        var docs = List.of(Map.<String,Object>of("cutAllowedFlag", true, "number", "ZD-01"),
                Map.<String,Object>of("cutAllowedFlag", false, "number", "ZD-02"),
                Map.<String,Object>of("number", "ZD-03"));
        var visible = MpsExcelVO.assemble(docs, List.of(), key -> true);
        assertEquals("是", visible.rows().get(0).get("cutAllowedFlag"));
        assertEquals("否", visible.rows().get(1).get("cutAllowedFlag"));
        assertFalse(visible.rows().get(2).containsKey("cutAllowedFlag"));
        // 拿到上游旧快照也按最新查看权组装。
        var hidden = MpsExcelVO.assemble(docs, List.of(), key -> !"cutAllowedFlag".equals(key));
        assertEquals(visible.columns().size() - 1, hidden.columns().size());
        assertTrue(hidden.rows().stream().noneMatch(row -> row.containsKey("cutAllowedFlag")));
    }

    /** 模拟含两名成员的动态人员原值或经预裁剪的数据，验证未预裁剪兜底整格隐藏与预裁剪省略键留空两条链路均不露姓名和主键。 */
    private static final Map<String, Object> ORDER = Map.of(
            "number", "ZD-Demo", "status", "APPROVED", "totalQuantity", "30.00000000",
            "extensions", Map.of("staff", List.of("91", "92")),
            "lines", List.of(Map.of("id", "001", "po", "0001", "quantity", "10",
                    "rowExtensions", Map.of("note", List.of("第一组"))),
                    Map.of("id", "002", "po", "0002", "quantity", "20",
                            "rowExtensions", Map.of("note", List.of("第二组")))),
            "steps", List.of(Map.of("operationName", "缝制", "price", "0.00000011",
                            "rowExtensions", Map.of("station", List.of("一号机"), "note", List.of("错误分组"))),
                    Map.of("operationName", "熨烫", "price", "5.00000000")));
    /** 动态单头人员和明细备注使用不同的作用域。 */
    private static final List<Visible> FIELDS = List.of(
            new Visible(new Field("staff", "跟单员", Kind.USERS, null, "date",
                    true, true, true, false, true), false, false, List.of(new Choice("91", "跟单甲", null))),
            new Visible(new Field("station", "机位", Kind.TEXT, null, "rows.steps",
                    true, true, true, false, true), false, false, List.of()),
            new Visible(new Field("note", "批次备注", Kind.TEXT, null, "rows.lines",
                    true, true, true, false, true), false, false, List.of()));

    /**
     * 重读真实工作簿，核对组装层收到未预裁剪人员原值时的整格兜底及各行权限精度；生产服务先经 design.fill 省略键时另见留空对照用例。
     *
     * 执行流程：步骤一 -> 组装含两名成员但目录仅授权一人的未预裁剪多人导出数据 -> 步骤二 -> 写入真实 Excel 并重新打开核对行数、标题及原生列
     * -> 步骤三 -> 验证组装兜底输出整格「不可见」而非部分姓名，不含任何姓名或内部主键，其余明细行绑定保持不变。
     *
     * @throws Exception 工作簿读写或断言失败时向上抛出
     */
    @Test
    void independentRowsAndDynamicColumnsSurviveDownload() throws Exception {
        // 两个子表均可导出，但工价、行主键不允许导出。
        var sheet = MpsExcelVO.assemble(List.of(ORDER), FIELDS, key -> !"price".equals(key));
        // 记录 Excel 下载响应以还原真实用户得到的文件。
        var response = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(response, "生产制单.xlsx", null, sheet.rows(), sheet.columns());
        // 验证表头和内容，避免只对中间对象做断言。
        try (var file = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            // 导出采用单工作表，不会将配码和工序相乘。
            var page = file.getSheetAt(0);
            // 通过标题定位列，撤销工价查看权时表头也应消失。
            var titles = new ArrayList<String>();
            page.getRow(0).forEach(cell -> titles.add(cell.getStringCellValue()));
            assertFalse(titles.contains("工价"));
            // 单据合计及人员只在首行显示一次，多人格含失权成员时不泄露部分姓名、人数或原始主键。
            assertEquals(4, page.getLastRowNum());
            assertEquals("已审核", page.getRow(1).getCell(titles.indexOf("状态")).getStringCellValue());
            assertEquals("30", page.getRow(1).getCell(titles.indexOf("总件数")).getStringCellValue());
            // 未预裁剪原值直达组装层时的兜底格文本必须严格等于整格不可见标记，不能夹带可见成员「跟单甲」。
            String staffCellText = page.getRow(1).getCell(titles.indexOf("单头 · 跟单员 [staff]")).getStringCellValue();
            assertEquals("不可见", staffCellText);
            assertFalse(staffCellText.contains("跟单甲"));
            assertFalse(staffCellText.contains("91") || staffCellText.contains("92"));
            // PO 原文和明细动态值绑定于其自身行，工序另行输出。
            assertEquals("0001", page.getRow(1).getCell(titles.indexOf("PO")).getStringCellValue());
            assertEquals("第二组", page.getRow(2).getCell(titles.indexOf("配码 · 批次备注 [note]")).getStringCellValue());
            assertEquals("缝制", page.getRow(3).getCell(titles.indexOf("工序名称")).getStringCellValue());
            assertEquals("一号机", page.getRow(3).getCell(titles.indexOf("工序 · 机位 [station]")).getStringCellValue());
            assertFalse(sheet.rows().get(2).containsKey("dynamic:note"));
            assertFalse(sheet.rows().getFirst().containsKey("dynamic:station"));
            assertEquals("工序", page.getRow(4).getCell(titles.indexOf("行类型")).getStringCellValue());
            // 如果制单总数量随每行重复出现，会导致 Excel 汇总翻倍。
            assertEquals(1L, sheet.rows().stream().filter(row -> row.containsKey("totalQuantity")).count());
        }
    }

    /**
     * 未预裁剪输入下，多人格全员在授权目录且姓名非空白时按原顺序导出全部姓名，任一姓名空白由组装兜底整格隐藏。
     *
     * 执行流程：步骤一 -> 构造包含 91、92 两名可见员工的目录并生成导出工作簿 -> 步骤二 -> 回读首行多人格验证按原值顺序输出两人姓名
     * -> 步骤三 -> 将其中一名员工姓名替换为空白后重新生成组装结果，验证兜底整格输出「不可见」且不泄露另一人姓名。
     *
     * @throws Exception 工作簿读写或断言失败时向上抛出
     */
    @Test
    void fullyVisibleMultiPersonExportsOrderedNamesAndBlankNameMasksWholeCell() throws Exception {
        // 跟单员动态字段定义，复用原单头字段配置
        Field staffField = new Field("staff", "跟单员", Kind.USERS, null, "date", true, true, true, false, true);
        // 两名成员均可见的完整授权目录，标签刻意与原值顺序不同以验证按值顺序输出
        List<Visible> fullFields = List.of(
                new Visible(staffField, false, false, List.of(new Choice("91", "跟单甲", null), new Choice("92", "跟单乙", null))),
                FIELDS.get(1), FIELDS.get(2));
        // 第一份导出结果应包含完整两名成员姓名
        var fullSheet = MpsExcelVO.assemble(List.of(ORDER), fullFields, key -> !"price".equals(key));
        assertEquals("跟单甲\n跟单乙", fullSheet.rows().getFirst().get("dynamic:staff"));
        // 记录全员可见场景的 Excel 下载响应
        var fullResponse = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(fullResponse, "生产制单.xlsx", null, fullSheet.rows(), fullSheet.columns());
        try (var file = new XSSFWorkbook(new ByteArrayInputStream(fullResponse.getContentAsByteArray()))) {
            // 导出工作表首个工作表页
            var page = file.getSheetAt(0);
            // 首行标题列表，用于按名称定位动态跟单员列
            var titles = new ArrayList<String>();
            page.getRow(0).forEach(cell -> titles.add(cell.getStringCellValue()));
            assertEquals("跟单甲\n跟单乙", page.getRow(1).getCell(titles.indexOf("单头 · 跟单员 [staff]")).getStringCellValue());
        }
        // 目录虽含两人但 92 姓名仅空白时，仍应整格隐藏而不只输出 91 的姓名
        List<Visible> blankFields = List.of(
                new Visible(staffField, false, false, List.of(new Choice("91", "跟单甲", null), new Choice("92", " ", null))),
                FIELDS.get(1), FIELDS.get(2));
        var blankSheet = MpsExcelVO.assemble(List.of(ORDER), blankFields, key -> !"price".equals(key));
        assertEquals("不可见", blankSheet.rows().getFirst().get("dynamic:staff"));
    }

    /**
     * 生产导出先经 design.fill/protectPeople 省略不可见人员键时，授权列头保留但单元格留空，不泄露姓名、人数或人员主键。
     *
     * 执行流程：步骤一 -> 构造模拟 protectPeople 删键后的 extensions 空 Map 并调用 assemble 组装 -> 步骤二 -> 写出真实 Excel 并重新打开
     * -> 步骤三 -> 验证人员动态键未进入行 Map、表头列仍在且对应 Excel 单元格为空，与预裁剪前不泄露部分姓名的兜底规则互不冲突。
     *
     * @throws Exception 工作簿读写或断言失败时向上抛出
     */
    @Test
    void precroppedInvisiblePeopleKeyExportsBlankWithoutNamesOrIds() throws Exception {
        // 模拟 PageDesignService.protectPeople 已从返回 Map 中移除 staff 键后的导出源数据，保留其他业务字段不变
        var precroppedOrder = new LinkedHashMap<String, Object>(ORDER);
        // 用空 extensions 覆盖含原始人员列表的 extensions，模拟上游整格省略键而非删除字段目录
        precroppedOrder.put("extensions", Map.of());
        // 组装导出数据并断言行 Map 中不存在 dynamic:staff 键
        var sheet = MpsExcelVO.assemble(List.of(precroppedOrder), FIELDS, key -> !"price".equals(key));
        assertFalse(sheet.rows().getFirst().containsKey("dynamic:staff"));
        // 写入真实工作簿响应以核对最终下载单元格为空
        var response = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(response, "生产制单.xlsx", null, sheet.rows(), sheet.columns());
        try (var file = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            // 读取首个工作表与标题定位授权人员列
            var page = file.getSheetAt(0);
            var titles = new ArrayList<String>();
            page.getRow(0).forEach(cell -> titles.add(cell.getStringCellValue()));
            int staffIndex = titles.indexOf("单头 · 跟单员 [staff]");
            // 人员列因字段目录仍有权而保留，但其数据单元格留空且不包含任何成员标识
            assertTrue(staffIndex >= 0);
            var cell = page.getRow(1).getCell(staffIndex);
            assertTrue(cell == null || cell.getStringCellValue().isEmpty());
        }
    }

    /** 不授权父组时不暴露明细数量，禁止用行类型或动态列绕开父组权限。 */
    @Test
    void deniedGroupsCannotDiscloseRows() {
        // 即使假设下级字段可见，上级未获授权时仍只能导出单头。
        var sheet = MpsExcelVO.assemble(List.of(ORDER), FIELDS, key -> !Set.of("lines", "steps").contains(key));
        assertEquals(1, sheet.rows().size());
        assertFalse(sheet.rows().getFirst().containsKey("dynamic:note"));
        assertFalse(sheet.rows().getFirst().containsKey("dynamic:station"));
        // 仅有明细组而无实际列时，直接拒绝生成文件。
        var denied = assertThrows(BusinessException.class,
                () -> MpsExcelVO.assemble(List.of(ORDER), List.of(), Set.of("lines", "steps")::contains));
        assertEquals(UserErrorCode.NO_PERMISSION, denied.getErrorCode());
    }

    /** 仅有工序与工价时，配码行不会产生空行，小数保留真实精度。 */
    @Test
    void pricesStayExactAndNoPlaceholderRowsAreAdded() {
        // 即使动态明细字段已独立可读，配码组无权也不能带出对应行。
        var sheet = MpsExcelVO.assemble(List.of(ORDER), FIELDS, Set.of("steps", "price")::contains);
        assertEquals("0.00000011", sheet.rows().getFirst().get("price"));
        assertEquals("5", sheet.rows().getLast().get("price"));
        assertEquals(2, sheet.rows().size());
    }

    /** 真实路由绑定与列表同名的动态筛选及来源，不要求指定页码，拒绝非法来源键。 */
    @Test
    void exportsReuseFiltersAndValidation() throws Exception {
        // 隔离数据库和身份上下文，仅验证下载请求绑定及响应。
        var service = mock(MpsService.class);
        // 与管理端相同的查询参数走 Spring 校验链。
        var mvc = MockMvcBuilders.standaloneSetup(new MpsExcelController(service, mock(ResponseUtil.class), mock(PageWorkbook.class), mock(MpsImporter.class))).build();
        // 一列可见即可生成下载文件。
        when(service.workbook(any())).thenReturn(MpsExcelVO.assemble(List.of(ORDER), List.of(), "number"::equals));
        // 动态条件和来源应完整传递到服务层，非法参数不得再次查询。
        mvc.perform(get("/admin/mps/order/exports").param("productionId", "42").param("extensionFilter", "[]")
                        .param("headerFilters[0].field", "productionNo").param("headerFilters[0].value", "SC-1")
                        .param("headerSort.field", "totalQuantity").param("headerSort.asc", "false"))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/mps/order/exports").param("productionId", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/admin/mps/order/exports").param("headerSort.field", "date")).andExpect(status().isBadRequest());
        verify(service).workbook(argThat(q -> q.getProductionId() == 42L && "[]".equals(q.getExtensionFilter())
                && q.getHeaderFilters().getFirst().getValue().equals("SC-1")
                && q.getHeaderSort().getField().equals("totalQuantity") && !q.getHeaderSort().getAsc()));
    }

    /** 表头、查询区和分页同时传递，非法页码不能进入服务层。 */
    @Test
    void listBindsHeaderFiltersAndRejectsInvalidPage() throws Exception {
        var service = mock(MpsService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new MpsController(service)).build();
        mvc.perform(get("/admin/mps/order/page").param("pageNum","2").param("pageSize","20")
                        .param("keyword","ZD").param("headerFilters[0].field","status")
                        .param("headerFilters[0].value","已结案").param("headerSort.field","productionNo")
                        .param("headerSort.asc","true"))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/mps/order/page").param("pageNum","0")).andExpect(status().isBadRequest());
        mvc.perform(get("/admin/mps/order/page").param("pageSize","501")).andExpect(status().isBadRequest());
        verify(service).page(argThat(q -> q.getPageNum() == 2L && q.getPageSize() == 20L && "ZD".equals(q.getKeyword())
                && q.getHeaderFilters().getFirst().getValue().equals("已结案")
                && q.getHeaderSort().getField().equals("productionNo") && q.getHeaderSort().getAsc()));
    }

    /** 按原行归属和单据版本回读已导出的明细，验证审核、撤权、换行及旧布局均不能导入。 */
    @Test
    void previewOnlyAcceptsAuthorizedCurrentDraftAndStableRows() throws Exception {
        // 模拟真实发布的配码动态列，第二个字段不在授权目录内。
        var editable = new Visible(FIELDS.getLast().field(), true, true, List.of());
        var schema = new Schema(7, List.of(editable), List.of(), null);
        // 用真实读写器，隔离目录及数据库访问。
        var records = mock(PageRecords.class);
        when(records.excel(PageModule.mpsOrder, false)).thenReturn(schema);
        when(records.excel(PageModule.mpsOrder, true)).thenReturn(schema);
        // 使用超出 JS 安全整数范围的主键，验证 Excel 行键不丢失精度。
        var line = new MpsLine();
        line.id = 9007199254740993L;
        line.lineRemark = "内部备注";
        line.rowExtensions = Map.of("note", List.of("第一组"), "private", List.of("未授权值"));
        // 原单在预览前后均不执行持久化。
        var order = new MpsOrder();
        order.id = 101L;
        order.version = 2;
        order.status = MpsService.DRAFT;
        order.lines = List.of(line);
        // 隔离制单及来源范围校验，只验证业务入口之后的工作簿契约。
        var service = mock(MpsService.class);
        when(service.rowWorkbook(order.id, "lines", false)).thenReturn(order);
        when(service.rowWorkbook(order.id, "lines", true)).thenReturn(order);
        // 使用实际 Controller 组装工作表。
        var controller = new MpsExcelController(service, mock(ResponseUtil.class), new PageWorkbook(records, mock(FieldAccess.class)), mock(MpsImporter.class));
        var response = new MockHttpServletResponse();
        controller.exportRowFields(order.id, "lines", response);
        // 无权动态值和原始备注不出现在任何工作表单元格。
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            book.getSheetAt(0).forEach(row -> row.forEach(cell -> {
                assertFalse(cell.toString().contains("未授权值"));
                assertFalse(cell.toString().contains("内部备注"));
            }));
        }
        // 原文件回传只产生授权列的预览补丁。
        var file = new MockMultipartFile("file", response.getContentAsByteArray());
        assertEquals(Map.of(line.id.toString(), Map.of("note", List.of("第一组"))),
                controller.previewRowFields(order.id, "lines", file).getData());
        // 同一行号被新行占用时拒绝旧工作簿。
        line.id++;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(order.id, "lines", file));
        line.id--;
        // 用户下载后发生其他编辑或已审核，禁止覆盖。
        order.version++;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(order.id, "lines", file));
        order.version--;
        order.status = MpsService.APPROVED;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(order.id, "lines", file));
        order.status = MpsService.DRAFT;
        // 列权限和布局独立复核，不信任原文件仍有授权。
        when(records.excel(PageModule.mpsOrder, true)).thenReturn(new Schema(8, List.of(editable), List.of(), null));
        assertThrows(BusinessException.class, () -> controller.previewRowFields(order.id, "lines", file));
        when(records.excel(PageModule.mpsOrder, true)).thenReturn(new Schema(7, FIELDS, List.of(), null));
        assertThrows(BusinessException.class, () -> controller.previewRowFields(order.id, "lines", file));
    }

    /** 相同档案工序出现多次时按稳定行键回填，换组或换键必须失败。 */
    @Test
    void stepWorkbookKeepsDuplicateOperationsSeparate() throws Exception {
        var fields = FIELDS.stream().map(v -> new Visible(v.field(), true, true, v.options())).toList();
        var schema = new Schema(7, fields, List.of(), null);
        var records = mock(PageRecords.class);
        when(records.excel(eq(PageModule.mpsOrder), anyBoolean())).thenReturn(schema);
        var first = new MpsStep();
        first.id = 9007199254740993L;
        first.operationId = 12L;
        first.rowExtensions = Map.of("station", List.of("一号机"), "note", List.of("错误分组"));
        var second = new MpsStep();
        second.id = first.id + 1;
        second.operationId = first.operationId;
        second.rowExtensions = Map.of("station", List.of("二号机"));
        var order = new MpsOrder();
        order.id = 77L;
        order.status = MpsService.DRAFT;
        order.version = 3;
        order.steps = List.of(first, second);
        var line = new MpsLine();
        line.id = first.id;
        order.lines = List.of(line);
        var service = mock(MpsService.class);
        when(service.rowWorkbook(eq(order.id), anyString(), anyBoolean())).thenReturn(order);
        var controller = new MpsExcelController(service, mock(ResponseUtil.class), new PageWorkbook(records, mock(FieldAccess.class)), mock(MpsImporter.class));
        var response = new MockHttpServletResponse();
        controller.exportRowFields(order.id, "steps", response);
        var file = new MockMultipartFile("file", response.getContentAsByteArray());
        // 工作表按行主键定位，预览时最新顺序不改变归属。
        order.steps = List.of(second, first);
        assertEquals(Map.of(first.id.toString(), Map.of("station", List.of("一号机")), second.id.toString(), second.rowExtensions),
                controller.previewRowFields(order.id, "steps", file).getData());
        assertThrows(BusinessException.class, () -> controller.previewRowFields(order.id, "lines", file));
        first.id += 2;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(order.id, "steps", file));
    }
}
