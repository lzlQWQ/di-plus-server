package com.diluxue.diplus.boot.module.business.sales.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesQueryDTO;
import com.diluxue.diplus.boot.module.business.sales.controller.admin.SalesExcelController;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesImportDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 销售订单模板、首传、全量纠错与导出。授权、来源和最终写入用独立替身以免写开发库。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class SalesExcelTest {
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    private final SalesService service = mock(SalesService.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final SalesQueryDTO query = new SalesQueryDTO();
    private SalesImporter importer;

    /** 执行流程：完成全部测试 -> 释放校验器。 */
    @AfterAll
    static void release() {
        VALIDATORS.close();
    }

    /** 执行流程：构建当前用户授权及来源 -> 装配真实导入器。 */
    @BeforeEach
    void setUp() {
        when(service.authorized(anyString())).thenReturn(true);
        when(access.canEdit(eq("salesOrderCreate"), anyString())).thenReturn(true);
        when(design.schema("salesOrder")).thenReturn(new Schema(1, List.of(), List.of(), null));
        when(service.importReference("customerId", "甲公司")).thenReturn("9007199254740993");
        when(service.importReference("skuId", "000100")).thenReturn("9007199254740995");
        importer = new SalesImporter(VALIDATORS.getValidator(), service, access, design);
    }

    /** 执行流程：准备两行共用单头 -> 第二行省略重复资料。 */
    private ExcelImportRequestDTO<SalesImportDTO> request() {
        var input = new ExcelImportRequestDTO<SalesImportDTO>();
        input.setRows(List.of(2, 8).stream().map(n -> {
            var data = new SalesImportDTO();
            data.setGroupKey("001");
            if (n == 2) {
                data.setDate("2026-12-28");
                data.setDueDate("2027-01-02");
                data.setCustomerId("甲公司");
                data.setShop("自营");
            }
            data.setPo(n == 2 ? "01" : "02");
            data.setSkuId("000100");
            data.setQuantity("0.00000011");
            data.setPrice(n == 2 ? "0" : "12.35000000");
            var row = new ExcelImportRowDTO<SalesImportDTO>();
            row.setData(data);
            row.setRowNumber(n);
            return row;
        }).toList());
        return input;
    }

    /** 执行流程：下载模板 -> 回填有效数据 -> 校验原文、来源精度及整单保存。 */
    @Test
    void templateRoundTripRetainsIdentifiersAndDecimalPrecision() throws Exception {
        var response = new MockHttpServletResponse();
        importer.downloadTemplate(response);
        var columns = importer.editableColumns();
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()));
             var bytes = new ByteArrayOutputStream()) {
            var sheet = workbook.getSheetAt(0);
            for (var item : request().getRows()) {
                var row = sheet.createRow(item.getRowNumber() - 1);
                var raw = new BeanWrapperImpl(item.getData());
                for (int i = 0; i < columns.size(); i++) {
                    var column = columns.get(i);
                    assertEquals(column.title(), sheet.getRow(0).getCell(i).getStringCellValue());
                    row.createCell(i).setCellValue((String) raw.getPropertyValue(column.field()));
                }
            }
            workbook.write(bytes);
            var result = importer.importExcel(new MockMultipartFile("file", "sales.xlsx", null, bytes.toByteArray()));
            assertEquals(2, result.getSavedCount());
            assertEquals("000100", result.getRows().getLast().getData().getSkuId());
            assertEquals("12.35000000", result.getRows().getLast().getData().getPrice());
            verify(service).importBatch(argThat(batch -> batch.size() == 1
                    && "9007199254740993".equals(batch.getFirst().getValues().get("customerId"))
                    && batch.getFirst().getLines().size() == 2
                    && "0".equals(batch.getFirst().getLines().getFirst().getValues().get("price"))
                    && batch.getFirst().getLines().getLast().getValues().equals(Map.of("skuId", "9007199254740995",
                    "price", "12.35", "quantity", "0.00000011", "po", "02"))));
            verify(service).importReference("skuId", "000100");
        }
    }

    /** 执行流程：模拟错误日期、来源、数量、价格及组内冲突 -> 核对原行定位及整批零写入。 */
    @Test
    void invalidGroupReturnsEveryOriginalRowAndRejectsHiddenIds() {
        var input = request();
        input.getRows().getFirst().getData().setDate("2026-02-29");
        var last = input.getRows().getLast().getData();
        last.setShop("另一店铺");
        last.setSkuId("9007199254740995");
        last.setPrice("-0.1");
        last.setQuantity("0");
        var result = importer.importRows(input);
        assertEquals(2, result.getInvalidCount());
        assertEquals(8, result.getRows().getLast().getRowNumber());
        assertTrue(result.getRows().getFirst().getInvalidFields().contains("date"));
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("groupKey", "shop", "price", "quantity", "skuId")));
        verify(service, never()).importBatch(anyList());
    }

    /** 执行流程：分组号留空 -> 单头必须各自完整 -> 校验后逐行建单。 */
    @Test
    void blankGroupCreatesSeparateDraftsAndMissingHeadsCannotBorrow() {
        var input = request();
        input.getRows().forEach(row -> row.getData().setGroupKey(""));
        var result = importer.importRows(input);
        assertEquals(1, result.getInvalidCount());
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("date", "dueDate", "customerId")));
        var data = input.getRows().getLast().getData();
        data.setDate("2026-12-28");
        data.setDueDate("2026-12-28");
        data.setCustomerId("甲公司");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).importBatch(argThat(batch -> batch.size() == 2 && batch.getFirst() != batch.getLast()));
    }

    /** 执行流程：两行分别合法但合计超限 -> 整组纠错 -> 改价后整批提交。 */
    @Test
    void oversizedGroupIsCorrectableBeforePersistence() {
        var input = request();
        for (var row : input.getRows()) {
            row.getData().setQuantity("10000000000000");
            row.getData().setPrice("5000000000000");
        }
        var result = importer.importRows(input);
        assertEquals(2, result.getInvalidCount());
        assertTrue(result.getRows().stream().allMatch(row -> row.getInvalidFields().containsAll(List.of("price", "quantity", "groupKey"))));
        verify(service, never()).importBatch(anyList());
        input.getRows().getLast().getData().setPrice("4999999999999");
        assertEquals(2, importer.importRows(input).getSavedCount());
    }

    /** 执行流程：交期倒挂及超精度 -> 拒绝写入并保留输入原文，供整批重传。 */
    @Test
    void invalidDateOrderAndExcessiveScaleRemainEditable() {
        var input = request();
        input.getRows().getFirst().getData().setDueDate("2026-12-27");
        input.getRows().getLast().getData().setQuantity("0.000000001");
        input.getRows().getLast().getData().setPrice("1e9");
        var result = importer.importRows(input);
        assertEquals(2, result.getInvalidCount());
        assertTrue(result.getRows().getFirst().getInvalidFields().containsAll(List.of("date", "dueDate")));
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("quantity", "price")));
        assertEquals("1e9", result.getRows().getLast().getData().getPrice());
        verify(service, never()).importBatch(anyList());
    }

    /** 执行流程：下载后撤销新增授权 -> 拒绝旧列和只读属性 -> 关联未授权禁止模板。 */
    @Test
    void revokedPermissionsAndUnknownCorrectionPropertiesFailClosed() {
        assertTrue(importer.editableColumns().stream().anyMatch(c -> "shop".equals(c.field())));
        when(access.canEdit("salesOrderCreate", "shop")).thenReturn(false);
        assertFalse(importer.editableColumns().stream().anyMatch(c -> "shop".equals(c.field())));
        assertThrows(BusinessException.class, () -> importer.importRows(request()));
        assertThrows(com.fasterxml.jackson.databind.JsonMappingException.class,
                () -> new ObjectMapper().readValue("{\"status\":\"APPROVED\"}", SalesImportDTO.class));
        when(service.authorized("barcode")).thenReturn(false);
        assertThrows(BusinessException.class, importer::editableColumns);
        verify(service, never()).importBatch(anyList());
        verify(service, atLeastOnce()).require("query");
        verify(service, atLeastOnce()).require("import");
        verify(service, atLeastOnce()).require("add");
    }

    /** 执行流程：撤销单价填写 -> 模板省略该列 -> 拒绝显式提交，空值由业务服务处理。 */
    @Test
    void priceMayBeOmittedButNeverForgedWithoutPermission() {
        when(access.canEdit("salesOrderCreate", "price")).thenReturn(false);
        assertFalse(importer.editableColumns().stream().anyMatch(c -> "price".equals(c.field())));
        var input = request();
        assertThrows(BusinessException.class, () -> importer.importRows(input));
        input.getRows().forEach(row -> row.getData().setPrice(null));
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).importBatch(argThat(batch -> batch.getFirst().getLines().stream()
                .noneMatch(line -> line.getValues().containsKey("price"))));
    }

    /** 执行流程：仅允许写入明细数字 -> 拒绝未授权列名 -> 更正后单独保留每行值。 */
    @Test
    void dynamicColumnsObeyGroupAndCreateRights() {
        var field = new Field("dyn_units", "件数", Kind.NUMBER, null, "rows.lines", true, false, true, true, true);
        var hidden = new Field("dyn_note", "内部", Kind.TEXT, null, "rows.lines", true, false, true, false, true);
        when(design.schema("salesOrder")).thenReturn(new Schema(1, List.of(new Visible(field, true, false, List.of()),
                new Visible(hidden, false, true, List.of())), List.of(), null));
        var input = request();
        input.getRows().getFirst().getData().setRowExtensions("内部|文本");
        assertEquals(2, importer.importRows(input).getInvalidCount());
        verify(service, never()).importBatch(anyList());
        input.getRows().getFirst().getData().setRowExtensions("件数|0");
        input.getRows().getLast().getData().setRowExtensions("dyn_units|12.5");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).importBatch(argThat(batch -> batch.getFirst().getLines().getFirst().getRowExtensions().get("dyn_units").equals(List.of("0"))
                && batch.getFirst().getLines().getLast().getRowExtensions().get("dyn_units").equals(List.of("12.5"))));
    }

    /** 执行流程：单头选人不能传主键或多姓名 -> 合单保留选中人员 -> 导出不可见人员时不返回主键。 */
    @Test
    void dynamicStaffMustUseVisibleNamesAndCannotLeakRawIds() {
        var staff = new Field("dyn_staff", "跟单员", Kind.USER, null, "date", true, true, true, true, true);
        var people = List.of(new Choice("91", "甲员工", null), new Choice("92", "乙员工", null));
        when(design.schema("salesOrder")).thenReturn(new Schema(1, List.of(new Visible(staff, true, false, people)), List.of(), null));
        var input = request();
        var head = input.getRows().getFirst().getData();
        head.setExtensions("跟单员|91");
        assertEquals(1, importer.importRows(input).getInvalidCount());
        head.setExtensions("跟单员|甲员工\\n乙员工");
        assertEquals(1, importer.importRows(input).getInvalidCount());
        verify(service, never()).importBatch(anyList());
        head.setExtensions("跟单员|甲员工");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).importBatch(argThat(batch -> batch.getFirst().getExtensions().get("dyn_staff").equals(List.of("91"))));
        when(service.export(query)).thenReturn(List.of(Map.of("status", "CLOSED", "extensions", Map.of("dyn_staff", List.of("99")))));
        var row = importer.export(query).rows().getFirst();
        assertEquals("不可见", row.get("dynamic:dyn_staff"));
        assertEquals("已结案", row.get("status"));
    }

    /** 执行流程：不带页码请求导出 -> 核实动态筛选传入 -> 非法条件拒绝。 */
    @Test
    void exportUsesValidatedBusinessFiltersWithoutRequiringPageNumber() throws Exception {
        var beans = new StaticListableBeanFactory(Map.of("salesImporter", importer));
        var controller = new SalesExcelController(beans.getBeanProvider(SalesImporter.class), mock(ResponseUtil.class),
                service, mock(PageWorkbook.class));
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        when(service.export(any())).thenReturn(List.of(Map.of("number", "XS01")));
        mvc.perform(get("/admin/sales/order/exports").param("keyword", "XS").param("extensionFilter", "[]")
                .param("headerFilters[0].field", "shop").param("headerFilters[0].value", "店铺")
                .param("headerSort.field", "totalAmount").param("headerSort.asc", "false")).andExpect(status().isOk());
        mvc.perform(get("/admin/sales/order/exports").param("customerId", "-1")).andExpect(status().isBadRequest());
        verify(service).export(argThat(q -> "XS".equals(q.getKeyword()) && "[]".equals(q.getExtensionFilter())
                && "shop".equals(q.getHeaderFilters().getFirst().getField())
                && "店铺".equals(q.getHeaderFilters().getFirst().getValue())
                && "totalAmount".equals(q.getHeaderSort().getField()) && !q.getHeaderSort().getAsc()));
    }

    /** 执行流程：真实路由下载并回传工作簿 -> 核对两个同规格行的补丁 -> 拒绝跨单、重复、撤权及过期文件。 */
    @Test
    void rowWorkbookPreservesLongKeysAndOnlyPreviewsEditableValues() throws Exception {
        // 读取原单时返回两条同规格明细，主键超过浏览器安全整数上限。
        var document = new SalesOrder();
        document.id = 91L;
        document.version = 3;
        document.status = "DRAFT";
        document.lines = List.of(new SalesLine(), new SalesLine());
        for (int i = 0; i < document.lines.size(); i++) {
            // 两行分别验证数值零和空白保留。
            var line = document.lines.get(i);
            line.id = 9007199254740993L + i;
            line.skuId = 42L;
            line.rowExtensions = Map.of("dyn_qty", List.of(i == 0 ? "0" : "0.00000011"));
        }
        // 来源检查在销售服务测试中独立验证，工作簿解析及导出使用公共实现。
        when(service.rowWorkbook(eq(91L), anyString(), anyBoolean())).thenReturn(document);
        var records = mock(PageRecords.class);
        var field = new Field("dyn_qty", "配货系数", Kind.NUMBER, null, "rows.lines", true, true, true, false, true);
        var schema = new Schema(7, List.of(new Visible(field, true, true, List.of())), List.of(), null);
        when(records.excel(eq(PageModule.salesOrder), anyBoolean())).thenReturn(schema);
        var beans = new StaticListableBeanFactory(Map.of("salesImporter", importer));
        var controller = new SalesExcelController(beans.getBeanProvider(SalesImporter.class), mock(ResponseUtil.class),
                service, new PageWorkbook(records, access));
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        // 与前端公共组件保持同一组相对路径与 section 值。
        var path = "/admin/sales/order/91/row-fields/";
        var bytes = mvc.perform(get(path + "export").param("section", "lines")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        var file = new MockMultipartFile("file", "sales.xlsx", null, bytes);
        var response = mvc.perform(multipart(path + "import").file(file).param("section", "lines"))
                .andExpect(status().isOk()).andReturn().getResponse();
        var mapper = new ObjectMapper();
        var preview = mapper.readTree(response.getContentAsByteArray()).path("data");
        assertEquals("0", preview.path("9007199254740993").path("dyn_qty").get(0).asText());
        assertEquals("0.00000011", preview.path("9007199254740994").path("dyn_qty").get(0).asText());
        // 同一文件在读取时若行键、状态、布局或授权变化，不能回填到当前草稿。
        document.lines.getFirst().id = 51L;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(91L, "lines", file));
        document.lines.getFirst().id = document.lines.getLast().id;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(91L, "lines", file));
        document.lines.getFirst().id = 9007199254740993L;
        document.status = "APPROVED";
        assertThrows(BusinessException.class, () -> controller.previewRowFields(91L, "lines", file));
        document.status = "DRAFT";
        document.version++;
        assertThrows(BusinessException.class, () -> controller.previewRowFields(91L, "lines", file));
        document.version--;
        when(records.excel(PageModule.salesOrder, true)).thenReturn(new Schema(8, schema.fields(), List.of(), null));
        assertThrows(BusinessException.class, () -> controller.previewRowFields(91L, "lines", file));
        when(records.excel(PageModule.salesOrder, true)).thenReturn(new Schema(7,
                List.of(new Visible(field, false, false, List.of())), List.of(), null));
        assertThrows(BusinessException.class, () -> controller.previewRowFields(91L, "lines", file));
        verify(service, never()).save(any(), anyBoolean());
        verify(service, never()).importBatch(anyList());
    }

    /** 执行流程：导出两行 -> 重读实际文件，验证无权价格不出现且数量精确。 */
    @Test
    void exportedWorkbookUsesReadableLabelsAndAuthorizedColumnsOnly() throws Exception {
        when(service.authorized("price")).thenReturn(false);
        when(service.export(query)).thenReturn(List.of(Map.of("status", "DRAFT", "customerId", "10", "lines", List.of(
                Map.of("skuId", "22", "quantity", "0.00000011", "price", "123.45"), Map.of("quantity", "1000.00000000")))));
        var sheet = importer.export(query);
        var response = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(response, "销售订单.xlsx", null, sheet.rows(), sheet.columns());
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var page = workbook.getSheetAt(0);
            var titles = new ArrayList<String>();
            page.getRow(0).forEach(cell -> titles.add(cell.getStringCellValue()));
            assertFalse(titles.contains("销售单价"));
            assertEquals(2, page.getLastRowNum());
            assertEquals("草稿", page.getRow(1).getCell(titles.indexOf("状态")).getStringCellValue());
            assertEquals("", page.getRow(1).getCell(titles.indexOf("客户名称")).getStringCellValue());
            assertEquals("", page.getRow(1).getCell(titles.indexOf("规格条码")).getStringCellValue());
            assertEquals("0.00000011", page.getRow(1).getCell(titles.indexOf("订单数量")).getStringCellValue());
            assertEquals("1000", page.getRow(2).getCell(titles.indexOf("订单数量")).getStringCellValue());
        }
    }

    /** 执行流程：限制明细组 -> 不暴露重复行数 -> 恢复后检查容量拦截。 */
    @Test
    void hiddenLineGroupNeverLeaksLineCount() {
        when(service.authorized("lines")).thenReturn(false);
        when(service.export(query)).thenReturn(List.of(Map.of("number", "XS", "lines", Collections.nCopies(1_048_576, Map.of("price", "1")))));
        var sheet = importer.export(query);
        assertEquals(1, sheet.rows().size());
        assertFalse(sheet.rows().getFirst().containsKey("price"));
        verify(service).require("export");
        when(service.authorized("lines")).thenReturn(true);
        assertThrows(BusinessException.class, () -> importer.export(query));
    }
}
