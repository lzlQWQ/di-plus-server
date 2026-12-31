package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeImportDTO;
import com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonMappingException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 面辅料领料通知模板、首传、全量纠错与导出。授权、来源和最终写入用独立替身以免写开发库。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class NoticeExcelTest {

    /** 用真实 Jakarta 校验器覆盖框架参数约束。 */
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    /** 默认测试面料入口，辅料另测。 */
    private static final NoticeKind KIND = NoticeKind.fabric;
    /** 页码刻意不从第一页开始，以便验证完整导出。 */
    private static final NoticeController.Query QUERY = new NoticeController.Query(8, 10, "MO", null, "plan", 71L, "[]", null, null, 11L);
    private final NoticeService service = mock(NoticeService.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignService design = mock(PageDesignService.class);
    /** 每个测试独立构造请求级导入器。 */
    private NoticeImporter importer;

    /** 完成全部测试 -> 释放校验器。 */
    @AfterAll
    static void release() {
        // 测试进程内不再使用此校验器。
        VALIDATORS.close();
    }

    /** 设定当前入口查看与新增权 -> 模拟受控来源服务 -> 装配真实 Excel 解析器。 */
    @BeforeEach
    void setUp() {
        // 默认允许面料入口，按用例覆盖特定字段。
        when(service.authorized(eq(KIND), anyString())).thenReturn(true);
        when(access.canEdit(eq("noticeFabricCreate"), anyString())).thenReturn(true);
        when(design.schema(KIND.resource)).thenReturn(new Schema(1, List.of(), List.of(), null));
        // 文本反查选项，生产订单和需求键都超出 JS 的安全整数范围。
        when(service.options(eq(KIND), any())).thenAnswer(call -> {
            // 仅按本次明确选择的来源提供候选。
            var q = call.getArgument(1, NoticeController.OptionQuery.class);
            return switch (q.field()) {
                case "sourceId" -> List.of(Map.of("value", "9007199254740993", "label", "MO01"));
                case "warehouseId" -> List.of(Map.of("value", "71", "label", "面料仓"));
                case "demand" -> List.of(Map.of("value", "9007199254740993/4/2", "label", "MO01 · 第1行 · 用料1", "remaining", "5"),
                        Map.of("value", "9007199254740993/5/2", "label", "MO01 · 第1行 · 用料2", "remaining", "30"));
                default -> List.of();
            };
        });
        // 与生产入口一致，每个请求独立绑定路径枚举。
        importer = new NoticeImporter(VALIDATORS.getValidator(), service, access, design).forKind(KIND);
    }

    /** 独立领料导入只认完整标签，逐仓反查原用料键，避免同款跨仓错误复用。 */
    @Test
    void independentDemandLooksUpTheAuthorizedWarehouse() {
        var input = request();
        input.getRows().getFirst().getData().setSourceType("款号 BOM");
        doReturn(List.of(Map.of("value", "style/82/0", "label", "MO01 · 第1行 · 用料1", "remaining", "5"),
                Map.of("value", "style/83/2", "label", "MO01 · 第1行 · 用料2", "remaining", "30")))
                .when(service).options(eq(KIND), argThat(q -> q != null && "demand".equals(q.field())
                        && "style".equals(q.sourceType()) && Long.valueOf(71).equals(q.warehouseId())));
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).importBatch(eq(KIND), argThat(batch -> batch.size() == 1
                && "style".equals(batch.getFirst().getValues().get("sourceType"))
                && "style/82/0".equals(batch.getFirst().getLines().getFirst().getValues().get("demand"))
                && "style/83/2".equals(batch.getFirst().getLines().getLast().getValues().get("demand"))));
    }

    /** 模拟两个不连续的物理行 -> 准备同组两条不同需求。 */
    private ExcelImportRequestDTO<NoticeImportDTO> request() {
        // 空白行不参与合单。
        var input = new ExcelImportRequestDTO<NoticeImportDTO>();
        input.setRows(List.of(2, 8).stream().map(number -> {
            // 只有第一行提供单头。
            var data = new NoticeImportDTO();
            data.setGroupKey("001");
            if (number == 2) {
                data.setDate("2026-12-28");
                data.setDueDate("2026-12-29");
                data.setSourceType("生产订单");
                data.setSourceId("MO01");
                data.setWarehouseId("面料仓");
                data.setRemark("示例备注");
            }
            // 每行单独关联，测试小数保真。
            data.setDemand("MO01 · 第1行 · 用料" + (number == 2 ? "1" : "2"));
            data.setQuantity(number == 2 ? "0.00000011" : "12.35000000");
            // 物理行号用于精确定位错误。
            var row = new ExcelImportRowDTO<NoticeImportDTO>();
            row.setData(data);
            row.setRowNumber(number);
            return row;
        }).toList());
        return input;
    }

    /** 下载真实模板 -> 按授权标题填写 -> 上传原文件 -> 校验同组合单、数量和来源。 */
    @Test
    void workbookRoundTripPreservesGroupingAndBusinessKeys() throws Exception {
        // 用下载响应验证真实 Excel 内容。
        var response = new MockHttpServletResponse();
        importer.downloadTemplate(response);
        // 纠错列必须与下载模板一致。
        var columns = importer.editableColumns();
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()));
             var bytes = new ByteArrayOutputStream()) {
            // 在数据页插入通知明细。
            var sheet = workbook.getSheetAt(0);
            for (var item : request().getRows()) {
                // 使用用户看到的原始物理行。
                var row = sheet.createRow(item.getRowNumber() - 1);
                // 按纠错列的字段名反射输入原文。
                var raw = new BeanWrapperImpl(item.getData());
                for (int i = 0; i < columns.size(); i++) {
                    // 每列先核对标题再填值。
                    var column = columns.get(i);
                    assertEquals(column.title(), sheet.getRow(0).getCell(i).getStringCellValue());
                    row.createCell(i).setCellValue((String) raw.getPropertyValue(column.field()));
                }
            }
            // 重新上传填好的模板。
            workbook.write(bytes);
            var result = importer.importExcel(new MockMultipartFile("file", "notice.xlsx", null, bytes.toByteArray()));
            // 行数按工作表统计，保存按分组合并。
            assertEquals(2, result.getSavedCount());
            assertEquals("12.35000000", result.getRows().getLast().getData().getQuantity());
            verify(service).importBatch(eq(KIND), argThat(batch -> batch.size() == 1
                    && "9007199254740993".equals(batch.getFirst().getValues().get("sourceId"))
                    && batch.getFirst().getLines().size() == 2
                    && "0.00000011".equals(batch.getFirst().getLines().getFirst().getValues().get("quantity"))
                    && batch.getFirst().getLines().getLast().getValues().equals(Map.of("demand", "9007199254740993/5/2", "quantity", "12.35"))));
            // 同一来源只查询一次明细候选。
            verify(service).options(KIND, new NoticeController.OptionQuery("demand", "plan", 9007199254740993L, null, null, null, null, null));
        }
    }

    /** 混入非法日期、冲突单头、越界需求和数量 -> 保留原始行号 -> 整批零写入。 */
    @Test
    void errorsRemainCorrectableAndWholeWorkbookIsRejected() {
        // 同批次两条不合法数据必须都可修复。
        var input = request();
        input.getRows().getFirst().getData().setDueDate("2026-12-27");
        input.getRows().getLast().getData().setDate("2026-12-30");
        input.getRows().getLast().getData().setDemand("9007199254740993/4/2");
        input.getRows().getLast().getData().setQuantity("0.000000001");
        // 不能按猜测的主键匹配受控来源。
        var result = importer.importRows(input);
        assertEquals(2, result.getInvalidCount());
        assertEquals(8, result.getRows().getLast().getRowNumber());
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("date", "demand", "quantity", "groupKey")));
        verify(service, never()).importBatch(any(), anyList());
    }

    /** 跨组共用同一需求 -> 累计量超限则整批退回 -> 修正至边界后分单写入。 */
    @Test
    void repeatedDemandAcrossGroupsIsCheckedBeforeSaving() {
        // 首行与第二条数据合计 5.00000011，单独每行均合法。
        var input = request();
        var second = input.getRows().getLast().getData();
        second.setDate("2026-12-29");
        second.setSourceType("plan");
        second.setSourceId("MO01");
        second.setWarehouseId("面料仓");
        second.setDemand("MO01 · 第1行 · 用料1");
        second.setQuantity("5");
        second.setGroupKey("002");
        // 超量精确定位最后一行，前一单也不能先保存。
        var result = importer.importRows(input);
        assertEquals(1, result.getInvalidCount());
        assertTrue(result.getRows().getLast().getInvalidFields().contains("quantity"));
        verify(service, never()).importBatch(any(), anyList());
        // 回调最后一行后正好用完上限。
        second.setQuantity("4.99999989");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).importBatch(eq(KIND), argThat(batch -> batch.size() == 2));
    }

    /** 同一来源两次匹配 -> 不自动取首行 -> 未授权余量时禁止模板。 */
    @Test
    void duplicateSelectionAndRevokedSourceRightsAreRejected() {
        // 任一重名来源均须阻止导入，不通过错误信息透露其他单号。
        doReturn(List.of(Map.of("value", "1", "label", "MO01"), Map.of("value", "2", "label", "MO01")))
                .when(service).options(eq(KIND), argThat(q -> q != null && "sourceId".equals(q.field())));
        assertEquals(1, importer.importRows(request()).getInvalidCount());
        // 可见需求但不可见余量也不能通过导入试探限额。
        when(service.authorized(KIND, "remaining")).thenReturn(false);
        assertThrows(BusinessException.class, importer::editableColumns);
        verify(service, never()).importBatch(any(), anyList());
    }

    /** 撤销可填字段 -> 拒绝旧模板 -> 校验面料和辅料入口独立。 */
    @Test
    void revokedFieldsAndWrongModuleAreDenied() {
        // 新增权独立于修改和查看。
        when(access.canEdit("noticeFabricCreate", "remark")).thenReturn(false);
        assertFalse(importer.editableColumns().stream().anyMatch(c -> "remark".equals(c.field())));
        assertThrows(BusinessException.class, () -> importer.importRows(request()));
        // 状态不能夹带，换入口必须重建授权。
        assertThrows(JsonMappingException.class,
                () -> new ObjectMapper().readValue("{\"status\":\"APPROVED\"}", NoticeImportDTO.class));
        assertThrows(BusinessException.class, () -> importer.forKind(NoticeKind.accessory).editableColumns());
        verify(service).require(NoticeKind.accessory, "import");
        verify(service, never()).importBatch(any(), anyList());
    }

    /** 限定动态列新增权 -> 隐藏列与空必填被拒 -> 修正后保留逐行独立值。 */
    @Test
    void dynamicLinesUseOnlyCreateGrants() {
        // 同一明细组配置新增可填和仅修改可填两列。
        var field = new Field("dyn_units", "件数", Kind.NUMBER, null, "rows.lines", true, false, true, true, true);
        var hidden = new Field("dyn_note", "内部", Kind.TEXT, null, "rows.lines", true, false, true, false, true);
        when(design.schema(KIND.resource)).thenReturn(new Schema(1, List.of(new Visible(field, true, false, List.of()),
                new Visible(hidden, false, true, List.of())), List.of(), null));
        // 未授权项不能写入，另一行缺少必填项也应被拒。
        var input = request();
        input.getRows().getFirst().getData().setRowExtensions("内部|文本");
        assertEquals(2, importer.importRows(input).getInvalidCount());
        verify(service, never()).importBatch(any(), anyList());
        // 全量重传保留 0 和小数。
        input.getRows().getFirst().getData().setRowExtensions("件数|0");
        input.getRows().getLast().getData().setRowExtensions("dyn_units|12.5");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).importBatch(eq(KIND), argThat(batch -> batch.getFirst().getLines().getFirst().getRowExtensions().get("dyn_units").equals(List.of("0"))
                && batch.getFirst().getLines().getLast().getRowExtensions().get("dyn_units").equals(List.of("12.5"))));
    }

    /** 输出真实文件 -> 重读状态、批次和精度 -> 核对无权标签、人员标识均未输出。 */
    @Test
    void exportsAuthorizedLabelsWithoutMultiplyingQuantityByLots() throws Exception {
        // 模拟两批库存只对应一条领料明细，来源标签因撤权而缺失。
        var order = new NoticeVO(Map.of("id", "1", "sourceType", "plan", "status", "ALLOCATED", "sourceId", "11", "createBy", "91",
                "lines", List.of(Map.of("id", "2", "quantity", "1000.00000000", "demandLabel", "MO01 · 第1行 · 用料1")),
                "allocations", List.of(Map.of("lineId", "2", "lotIdLabel", "红一", "allocatedQuantity", "0.00000011"),
                        Map.of("lineId", "2", "lotIdLabel", "红二", "allocatedQuantity", "999.99999989"))));
        // 同时核实分页重置和动态筛选保留。
        var query = QUERY.exportPage(8);
        var filter = new PageParam.HeaderFilter();
        filter.setField("sourceIdLabel");
        filter.setValue("MO");
        var sort = new PageParam.HeaderSort();
        sort.setField("totalQuantity");
        sort.setAsc(false);
        query.setHeaderFilters(List.of(filter));
        query.setHeaderSort(sort);
        when(service.exportPage(eq(KIND), argThat(q -> q.getPageNum() == 1 && q.getSourceId() == 11L
                && "[]".equals(q.getExtensionFilter()) && List.of(filter).equals(q.getHeaderFilters()) && sort.equals(q.getHeaderSort()))))
                .thenReturn(new NoticeVO.Listing(1, List.of(order)));
        // 真实下载输出，与正式控制器共用组件。
        var data = importer.export(query);
        var response = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(response, "面料领料通知.xlsx", null, data.rows(), data.columns());
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            // 按中文标题验证行，不依赖前端二次格式化。
            var sheet = workbook.getSheetAt(0);
            var titles = new ArrayList<String>();
            sheet.getRow(0).forEach(cell -> titles.add(cell.getStringCellValue()));
            assertEquals(1, sheet.getLastRowNum());
            assertEquals("已配库", sheet.getRow(1).getCell(titles.indexOf("状态")).getStringCellValue());
            assertEquals("", sheet.getRow(1).getCell(titles.indexOf("来源单号")).getStringCellValue());
            assertEquals("", sheet.getRow(1).getCell(titles.indexOf("创建人")).getStringCellValue());
            assertEquals("1000", sheet.getRow(1).getCell(titles.indexOf("通知数量")).getStringCellValue());
            assertEquals("红一\n红二", sheet.getRow(1).getCell(titles.indexOf("配库批次")).getStringCellValue());
            assertEquals("0.00000011\n999.99999989", sheet.getRow(1).getCell(titles.indexOf("配库数量")).getStringCellValue());
        }
    }

    /** 禁止导出明细 -> 从第一页开始跨页取数 -> 再次读取出现重复记录时拒绝输出。 */
    @Test
    void exportChecksGroupingGrantsAndRejectsConcurrentPageDrift() {
        // 即使上游仍有明细，权限不足时不能通过行数或标题还原。
        when(service.authorized(KIND, "lines")).thenReturn(false);
        var first = new NoticeVO.Listing(2, List.of(new NoticeVO(Map.of("id", "1", "number", "N1",
                "lines", List.of(Map.of("id", "2"), Map.of("id", "3"))))));
        var second = new NoticeVO.Listing(2, List.of(new NoticeVO(Map.of("id", "4", "number", "N2"))));
        when(service.exportPage(eq(KIND), any())).thenReturn(first, second, first, first);
        // 正常导出两单，每单一行；第二次遇到重复记录必须阻断。
        var rows = importer.export(QUERY).rows();
        assertEquals(2, rows.size());
        assertFalse(rows.getFirst().containsKey("quantity"));
        assertFalse(rows.getFirst().containsKey("lotId"));
        assertThrows(BusinessException.class, () -> importer.export(QUERY));
    }
}
