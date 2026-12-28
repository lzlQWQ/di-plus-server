package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.finance.controller.admin.FinanceExcelController;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceImportDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.Collections;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 财务导入与导出契约，覆盖六个入口、金额方向、重复来源、合单和已授权投影。
 * @author Codex
 * @since 2026/12/28
 */
class FinanceExcelTest {
    /** 模拟业务分批回调 -> 每次只交付当前单头及有权行。 */
    private void exportDocument(FinanceKind kind, Map<String, Object> header) {
        // 不用实际查询，确保工作簿消费同样的裁剪后数据。
        doAnswer(call -> {
            Consumer<Map<String, Object>> consume = call.getArgument(2);
            consume.accept(header);
            return null;
        }).when(service).exportRows(eq(kind), any(), any());
    }

    /** 单头可见行已超工作簿容量 -> 在遍历明细和输出文件前拒绝。 */
    @Test
    void rejectsOversizedSheetBeforeWritingRows() {
        // 固定复用同一单元，无需实际分配百万个明细实例。
        exportDocument(advance, Map.of("lines", Collections.nCopies(1_048_576, Map.of("amount", "1"))));
        assertThrows(BusinessException.class, () -> importer.forKind(advance).export(new FinanceQueryDTO()));
    }

    /** 整个测试套件复用公共验证器，完成后释放。 */
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    /** 记录整批保存收到的准备对象，不依赖数据库。 */
    private final FinanceService service = mock(FinanceService.class);
    /** 模拟当前可选往来档案。 */
    private final FinanceSources sources = mock(FinanceSources.class);
    /** 用于区分查看与新增。 */
    private final FieldAccess access = mock(FieldAccess.class);
    /** 提供当前动态字段授权。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 每个用例独立初始化工作簿。 */
    private FinanceImporter importer;

    /** 执行流程：所有模板和重传用例结束 -> 释放校验器资源。 */
    @AfterAll
    static void closeValidators() {
        // 不保留本套件的校验元数据。
        VALIDATORS.close();
    }

    /** 执行流程：准备有效来源和默认授权 -> 初始化真实导入校验器。 */
    @BeforeEach
    void setUp() {
        // 默认可见和可写，权限用例单独收紧。
        when(service.authorized(any(), anyString())).thenReturn(true);
        when(access.canEdit(anyString(), anyString())).thenReturn(true);
        when(design.schema(anyString())).thenReturn(new Schema(1, List.of(), List.of(), null));
        // 长整型标识必须通过可见标签唯一反查，不能转为浮点数。
        when(sources.importOptions(any(), eq("partnerId"), anyString())).thenReturn(List.of(new SelectOptionVO(9007199254740993L, "001 · 甲")));
        when(sources.importOptions(any(), eq("currencyId"), isNull())).thenReturn(List.of(new SelectOptionVO(2L, "CNY · 人民币")));
        when(sources.importOptions(any(), eq("subjectId"), isNull())).thenReturn(List.of(new SelectOptionVO(3L, "01 · 货款")));
        when(sources.importOptions(any(), eq("accountId"), isNull())).thenReturn(List.of(new SelectOptionVO(4L, "主账户")));
        // 公共协议执行实际逐行校验。
        importer = new FinanceImporter(VALIDATORS.getValidator(), service, sources, access, design);
    }

    /** 执行流程：准备同组两行 -> 按所属入口填入必要的账户和原因。 */
    private ExcelImportRequestDTO<FinanceImportDTO> request(FinanceKind kind) {
        // 真实重传保留不连续的原始行号。
        var input = new ExcelImportRequestDTO<FinanceImportDTO>();
        input.setRows(List.of(2, 8).stream().map(number -> {
            // 模拟用户从模板复制档案标签。
            var data = new FinanceImportDTO();
            data.setGroupKey("001");
            data.setDate("2026-12-28");
            data.setPartnerType(kind.payable ? "供应商" : "客户");
            data.setPartnerId("001 · 甲");
            data.setCurrencyId("CNY · 人民币");
            data.setExchangeRate("1.000000");
            data.setSubjectId("01 · 货款");
            data.setAmount("100.01");
            if (kind.linked()) {
                data.setSourceType(kind.sourceTypes().getFirst());
                data.setSourceId("DEMO" + number);
                var origin = new com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceVO.Origin(
                        data.getSourceType(), number.toString(), data.getSourceId(), 2, "100.01", "100.01");
                when(service.importOrigin(eq(kind), eq(data.getSourceType()), eq(data.getSourceId()), any())).thenReturn(origin);
            }
            if (kind.hasAccount()) data.setAccountId("主账户");
            if (kind.required.contains("reason")) data.setReason("补差");
            // 包装为公共行协议。
            var row = new ExcelImportRowDTO<FinanceImportDTO>();
            row.setRowNumber(number);
            row.setData(data);
            return row;
        }).toList());
        return input;
    }

    /** 执行流程：下载真实模板 -> 用纠错列写入两条同组行 -> 读取 xlsx 并验证回传结果。 */
    @Test
    void templateAndFirstUploadShareTheSameColumns() throws Exception {
        // 模拟浏览器下载，验证每列表头与纠错组件一致。
        var response = new MockHttpServletResponse();
        importer.forKind(payableopening).downloadTemplate(response);
        var columns = importer.editableColumns();
        // 打开实际下载的文件，按原始文本填写财务数据。
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()));
             var bytes = new ByteArrayOutputStream()) {
            // 公共导入器只解析第一张工作表。
            var sheet = workbook.getSheetAt(0);
            for (var item : request(payableopening).getRows()) {
                // 原文行号包含中间空行。
                var row = sheet.createRow(item.getRowNumber() - 1);
                var raw = new BeanWrapperImpl(item.getData());
                for (int index = 0; index < columns.size(); index++) {
                    // 校验完整标题文字和顺序，不按列位置猜测属性。
                    var column = columns.get(index);
                    assertEquals(column.title(), sheet.getRow(0).getCell(index).getStringCellValue());
                    row.createCell(index).setCellValue((String) raw.getPropertyValue(column.field()));
                }
            }
            // 用实际文件字节执行公共首传入口，跳过空行但保留精度。
            workbook.write(bytes);
            var result = importer.importExcel(new MockMultipartFile("file", "opening.xlsx", null, bytes.toByteArray()));
            assertEquals(2, result.getSavedCount());
            verify(service).saveImported(eq(payableopening), argThat(batch -> batch.size() == 1
                    && "100.01".equals(batch.getFirst().getLines().getLast().getValues().get("amount"))));
        }
    }

    /** 付款模板不能与预收、收款混用账户标签。 */
    @Test
    void payoutLabelsUsePaymentDirection() {
        for (var kind : List.of(payout, prepayment)) {
            var columns = importer.forKind(kind).editableColumns().stream().map(FinanceExcelVO.Column::title).toList();
            assertTrue(columns.containsAll(List.of("付款账户", "付款参考号")));
            assertFalse(columns.contains("收款账户"));
        }
    }

    /** 执行流程：按全部入口分别加载纠错列 -> 同组只保存一张草稿 -> 复核档案和权限。 */
    @Test
    void allKindsResolveOnceAndMergeRows() {
        for (var kind : FinanceKind.values()) {
            // 收款账户不得出现在其他入口的模板。
            var columns = importer.forKind(kind).editableColumns().stream().map(FinanceExcelVO.Column::field).toList();
            assertEquals(kind.hasAccount(), columns.contains("accountId"));
            assertTrue(columns.containsAll(kind.required));
            // 每行都参与校验，最终按分组写入一次。
            assertEquals(2, importer.importRows(request(kind)).getSavedCount());
            verify(service).saveImported(eq(kind), argThat(batch -> batch.size() == 1 && batch.getFirst().getLines().size() == 2
                    && "9007199254740993".equals(batch.getFirst().getValues().get("partnerId"))));
            verify(sources).importOptions(kind, "subjectId", null);
            verify(service, atLeastOnce()).require(kind, "import");
            verify(service, atLeastOnce()).require(kind, "add");
        }
    }

    /** 执行流程：异常费用减款遗漏原因 -> 原行纠错 -> 保留减款符号并合单。 */
    @Test
    void expenseDeductionRequiresReasonAndKeepsSign() {
        // 首行正数不能替代第二行减款的原因。
        var input = request(payableexpense);
        var deduction = input.getRows().getLast().getData();
        deduction.setAmount("-101.02");
        deduction.setReason("  ");
        var rejected = importer.forKind(payableexpense).importRows(input);
        assertEquals(1, rejected.getInvalidCount());
        assertTrue(rejected.getRows().getLast().getInvalidFields().contains("reason"));
        verify(service, never()).saveImported(any(), anyList());
        // 修正后仍保留负号，禁止绝对值化导致方向颠倒。
        deduction.setReason("扣回多计费用");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).saveImported(eq(payableexpense), argThat(batch -> batch.size() == 1
                && "-101.02".equals(batch.getFirst().getLines().getLast().getValues().get("amount"))));
    }

    /** 执行流程：拒绝金额相抵的调账单 -> 修正一行并保留负数和各行动态值。 */
    @Test
    void signedAdjustmentsAndDynamicLines() {
        // 允许零作为动态数字，与财务金额的非零约束区分。
        var field = new Field("dyn_units", "件数", Kind.NUMBER, null, "rows.lines", true, false, true, true, true);
        when(design.schema(payableadjust.resource)).thenReturn(new Schema(1, List.of(new Visible(field, true, false, List.of())), List.of(), null));
        // 第一次重传的两行完全抵销。
        var input = request(payableadjust);
        input.getRows().getFirst().getData().setRowExtensions("件数|0");
        input.getRows().getLast().getData().setRowExtensions("件数|12.5");
        input.getRows().getLast().getData().setAmount("-100.01");
        assertEquals(2, importer.forKind(payableadjust).importRows(input).getInvalidCount());
        verify(service, never()).saveImported(any(), anyList());
        // 调整金额后整批重传。
        input.getRows().getLast().getData().setAmount("-0.01");
        assertEquals(2, importer.importRows(input).getSavedCount());
        verify(service).saveImported(eq(payableadjust), argThat(batch ->
                batch.getFirst().getLines().getFirst().getRowExtensions().get("dyn_units").equals(List.of("0"))
                && batch.getFirst().getLines().getLast().getValues().get("amount").equals("-0.01")));
    }

    /** 执行流程：低汇率折算为零 -> 定位两行汇率和金额 -> 按整单临界值修正后保存。 */
    @Test
    void roundOnlyAfterSummingAndRejectSubCentTotals() {
        // 两行合计两分，汇率 0.24 时本币四舍五入仍为零。
        var input = request(receivableadjust);
        input.getRows().forEach(row -> {
            row.getData().setAmount("0.01");
            row.getData().setExchangeRate("0.24");
        });
        // 在进入事务之前返回所有待纠错行。
        var result = importer.forKind(receivableadjust).importRows(input);
        assertEquals(2, result.getInvalidCount());
        assertTrue(result.getRows().stream().allMatch(row -> row.getInvalidFields().containsAll(List.of("amount", "exchangeRate"))));
        verify(service, never()).saveImported(any(), anyList());
        // 整单折算恰好半分，四舍五入后可写入一分。
        input.getRows().forEach(row -> row.getData().setExchangeRate("0.25"));
        assertEquals(2, importer.importRows(input).getSavedCount());
    }

    /** 执行流程：构造账户重名和非法日期、汇率、负数 -> 验证原始行号与金额原文保留。 */
    @Test
    void ambiguousAccountAndBadPrecisionStopBatch() {
        // 重名不可自动选择。
        when(sources.importOptions(advance, "accountId", null)).thenReturn(List.of(
                new SelectOptionVO(4L, "主账户"), new SelectOptionVO(5L, "主账户")));
        // 同一行可以一次返回所有错误。
        var input = request(advance);
        var data = input.getRows().getLast().getData();
        data.setAmount("-0.01");
        data.setDate("2026-02-29");
        data.setExchangeRate("1.0000001");
        var result = importer.forKind(advance).importRows(input);
        assertEquals(0, result.getSavedCount());
        assertEquals(8, result.getRows().getLast().getRowNumber());
        assertEquals("-0.01", result.getRows().getLast().getData().getAmount());
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("accountId", "date", "amount", "exchangeRate")));
        verify(service, never()).saveImported(any(), anyList());
    }

    /** 执行流程：撤掉备注新增权 -> 检查列隐藏及夹带拒绝 -> 撤掉科目权后拒绝模板。 */
    @Test
    void rejectHiddenFieldsAndMissingRequiredPermission() {
        // 备注为选填项，缺授权时不出现。
        when(access.canEdit(payableexpense.resource + "Create", "remark")).thenReturn(false);
        assertFalse(importer.forKind(payableexpense).editableColumns().stream().anyMatch(column -> "remark".equals(column.field())));
        // 夹带禁写列不能借用批量导入。
        var input = request(payableexpense);
        input.getRows().getFirst().getData().setRemark("未授权");
        assertThrows(BusinessException.class, () -> importer.importRows(input));
        // 科目为必填项，必须有新增权。
        when(access.canEdit(payableexpense.resource + "Create", "subjectId")).thenReturn(false);
        assertThrows(BusinessException.class, importer::editableColumns);
        verify(service, never()).saveImported(any(), anyList());
    }

    /** 执行流程：不带页码请求导出 -> 验证有效筛选传入业务层 -> 拒绝非法筛选。 */
    @Test
    void exportEndpointValidatesFiltersWithoutPagination() throws Exception {
        // 真实 MVC 绑定入口，使用与生产相同的按请求获取导入器的接口。
        var beans = new StaticListableBeanFactory(Map.of("financeImporter", importer));
        var controller = new FinanceExcelController(beans.getBeanProvider(FinanceImporter.class), mock(ResponseUtil.class), mock(FinanceMatchService.class));
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        // 无分页信息时仍应处理完整筛选。
        exportDocument(advance, Map.of("number", "SA01"));
        mvc.perform(get("/admin/finance/advance/exports").param("keyword", "SA")).andExpect(status().isOk());
        // 校验组只放宽分页输入，非法来源筛选不可传至业务层。
        mvc.perform(get("/admin/finance/advance/exports").param("currencyId", "-1")).andExpect(status().isBadRequest());
        verify(service).exportRows(eq(advance), argThat(query -> "SA".equals(query.getKeyword())
                && query.getPageNum() == null && query.getPageSize() == null), any());
    }

    /** 执行流程：生成带有两条明细的真实文件 -> 重开验证金额、状态和不可见列。 */
    @Test
    void exportedWorkbookContainsAuthorizedCellsOnly() throws Exception {
        // 对不可见列注入非空值，验证不会在工作簿出现。
        when(service.authorized(receivableadjust, "reason")).thenReturn(false);
        var query = new FinanceQueryDTO();
        exportDocument(receivableadjust, Map.of(
                "number", "SJ01", "partnerType", "CUSTOMER", "status", "REVERSED", "lines",
                List.of(Map.of("amount", "-0.01", "reason", "隐藏内容"), Map.of("amount", "999999999999.99"))));
        // 按真实业务授权生成工作簿，并重新读取结果。
        var sheet = importer.forKind(receivableadjust).export(query);
        var response = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(response, "应收调账单.xlsx", null, sheet.rows(), sheet.columns());
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            // 以实际标题定位单元格，避免索引变化误判。
            var page = workbook.getSheetAt(0);
            var titles = new ArrayList<String>();
            page.getRow(0).forEach(cell -> titles.add(cell.getStringCellValue()));
            assertFalse(titles.contains("原因"));
            assertEquals(2, page.getLastRowNum());
            assertEquals("已冲销", page.getRow(1).getCell(titles.indexOf("状态")).getStringCellValue());
            assertEquals("-0.01", page.getRow(1).getCell(titles.indexOf("明细金额")).getStringCellValue());
            assertEquals("999999999999.99", page.getRow(2).getCell(titles.indexOf("明细金额")).getStringCellValue());
        }
    }

    /** 执行流程：检查无列权限 -> 未读取业务行前直接拒绝生成工作簿。 */
    @Test
    void exportRequiresAtLeastOneVisibleColumn() {
        // 所有列均不可见，不允许用空表绕过字段权限。
        when(service.authorized(any(), anyString())).thenReturn(false);
        assertThrows(BusinessException.class, () -> importer.forKind(receivableopening).export(new FinanceQueryDTO()));
        verify(service, never()).exportRows(any(), any(), any());
    }

    /** 执行流程：限制明细组 -> 检查记录数和状态中文 -> 检查缺失来源标签不会输出系统标识。 */
    @Test
    void exportNeverFallsBackToIdsOrExposesHiddenRows() {
        // 即便底层投影带有多条明细，整组无权仍只输出一行单头。
        when(service.authorized(advance, "lines")).thenReturn(false);
        var query = new FinanceQueryDTO();
        exportDocument(advance, Map.of("accountId", "7654321", "status", "POSTED",
                "partnerType", "CUSTOMER", "partnerName", "甲", "lines", List.of(Map.of("amount", "8"), Map.of("amount", "10"))));
        // 金融账户缺少标签时不降级展示编号。
        var sheet = importer.forKind(advance).export(query);
        assertEquals(1, sheet.rows().size());
        assertEquals("", sheet.rows().getFirst().get("accountId"));
        assertEquals("甲", sheet.rows().getFirst().get("partnerId"));
        assertEquals("已过账", sheet.rows().getFirst().get("status"));
        assertFalse(sheet.rows().getFirst().containsKey("amount"));
        verify(service).require(advance, "export");
    }
}
