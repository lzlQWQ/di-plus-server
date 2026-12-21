package com.diluxue.diplus.base.module.support.excelimport;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import org.apache.poi.ss.usermodel.DataValidationConstraint;
import org.apache.poi.ss.usermodel.DataValidation;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import lombok.Data;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.ss.usermodel.PatternFormatting;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 公共编排及真实 xls/xlsx 解析边界测试，不连接数据库。
 * @author Codex
 * @since 2026/09/17
 */
class AbstractExcelImporterTest {
    /** 当前测试组共享的 Jakarta 工厂，结束时释放。 */
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

    /** 配置拒绝。执行流程：提供缺失属性或重复列 -> 两个入口均先抛内部配置错误。 */
    @ParameterizedTest
    @ValueSource(strings = {"missing", "duplicateField", "duplicateTitle", "empty"})
    void invalidColumnsAreConfigurationFailures(String mode) {
        // 本次实例仅改变配置，用于隔离文件错误与配置错误。
        Definition definition = new Definition();
        // 根据模式形成三种明确的非法列定义。
        definition.declaredColumns = switch (mode) {
            case "missing" -> List.of(column("missing", "不存在"));
            case "duplicateField" -> List.of(column("name", "姓名"), column("name", "重复"));
            case "duplicateTitle" -> List.of(column("name", "姓名"), column("phone", "姓名"));
            default -> List.of();
        };
        // 即使文件为空，服务端定义错误也不能伪装成上传错误。
        assertThrows(IllegalStateException.class, () -> definition.importExcel(null));
        // JSON 使用相同的提前配置检查。
        assertThrows(IllegalStateException.class, () -> definition.importRows(request(1)));
    }

    /** 准备对象守卫。执行流程：模拟三类不完整转换 -> 无行错误时仍禁止保存。 */
    @ParameterizedTest
    @ValueSource(strings = {"null", "empty", "element"})
    void incompletePreparedObjectsNeverSave(String mode) {
        // 自定义转换失败不应制造成功保存结果。
        Definition definition = new Definition();
        definition.preparedMode = mode;
        // 内部不变量失败必须抛系统异常。
        assertThrows(IllegalStateException.class, () -> definition.importRows(request(1)));
        // 保存计数证明失败停留在事务边界之前。
        assertEquals(0, definition.saveCalls);
    }

    /** 模板复用。执行流程：下载带真实约束的模板 -> 填写数据 -> 直接上传保存一次。 */
    @Test
    void generatedTemplateUsesDtoConstraintsAndCanBeImported() throws Exception {
        // 故意填写错误的模板约束，确认父类以 DTO 为准。
        Definition definition = new Definition();
        definition.declaredColumns = List.of(ExcelImportTemplateColumnBO.builder().fieldName("name")
                .title("姓名").required(false).maxLength(1).options(List.of("测试")).build(), column("phone", "电话"));
        // 下载响应保存完整工作簿供后续填入数据。
        MockHttpServletResponse response = new MockHttpServletResponse();
        // 使用继承入口验证模板组装不留在业务类中。
        definition.downloadTemplate(response);
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            // 真实 DTO 的必填和长度覆盖业务误填值。
            assertEquals("必填；最多20字符", workbook.getSheetAt(0).getRow(0).getCell(0).getCellComment().getString().getString());
            // 在生成的数据页中填写历史合法原始字符串。
            workbook.getSheetAt(0).createRow(1).createCell(0).setCellValue("测试");
            // 上传同一模板，首表首行和隐藏页不影响解析。
            assertEquals(1, definition.importExcel(file(workbook, true)).getSavedCount());
            // 一个批次只跨越保存边界一次。
            assertEquals(1, definition.saveCalls);
        }
    }

    /** 行数边界。执行流程：提交恰好上限的行 -> 验证一次整批保存。 */
    @Test
    void maximumRowsAreAcceptedInOneSave() {
        // 单独实例确保计数不受其它测试影响。
        Definition definition = new Definition();
        // 最大合法规模必须通过，避免仅验证超限而误伤边界。
        assertEquals(AbstractExcelImporter.MAX_ROWS, definition.importRows(request(AbstractExcelImporter.MAX_ROWS)).getSavedCount());
        // 证明不是逐行独立保存。
        assertEquals(1, definition.saveCalls);
    }

    /** 文件边界。执行流程：声明恰好上限的合法文件 -> 正常解析保存。 */
    @Test
    void maximumFileSizeIsAccepted() throws Exception {
        // 真实有效内容用于区分大小检查与解析检查。
        try (Workbook workbook = new XSSFWorkbook()) {
            // 使用合法固定表头与一条完整数据。
            var sheet = workbook.createSheet("数据");
            // 两个标题来自本测试业务约定。
            sheet.createRow(0).createCell(0).setCellValue("姓名");
            // 补齐电话表头后结构有效。
            sheet.getRow(0).createCell(1).setCellValue("电话");
            // 只填必填姓名即可构成合法输入。
            sheet.createRow(1).createCell(0).setCellValue("测试");
            // 固化真实内容后由上传包装声明精确容量边界。
            MockMultipartFile source = file(workbook, true);
            // 元数据大小与边界完全相等，不分配十兆无意义填充。
            MockMultipartFile boundary = new MockMultipartFile("file", "boundary.xlsx", null, source.getBytes()) {
                /** 精确大小。执行流程：返回允许最大字节数。 @return 文件边界 */
                @Override
                public long getSize() { return AbstractExcelImporter.MAX_FILE_BYTES; }
            };
            // 大小相等时必须继续解析且成功保存。
            assertEquals(1, new Definition().importExcel(boundary).getSavedCount());
        }
    }

    /** 业务隔离。执行流程：首业务产生错误 -> 第二 DTO 成功导入 -> 第一业务修正后成功。 */
    @Test
    void differentImportersDoNotShareRowsOrErrors() {
        // 第一业务独立维护姓名和电话列。
        Definition first = new Definition();
        // 第二业务使用完全不同的 DTO 和单列模板。
        OtherImporter second = new OtherImporter();
        // 第一批缺少姓名，应只影响第一业务。
        ExcelImportRequestDTO<Input> invalid = request(1);
        // 在当前批次制造真实字段错误。
        invalid.getRows().get(0).getData().setName("");
        // 第一业务返回可修正结果。
        assertEquals(1, first.importRows(invalid).getInvalidCount());
        // 第二业务输入仅承载其独有字段。
        OtherInput data = new OtherInput();
        // 设置第二业务的合法原始值。
        data.setCode("编码");
        // 同一行号可在另一个业务中独立使用。
        ExcelImportRowDTO<OtherInput> row = new ExcelImportRowDTO<>();
        // 行号与数据共同构成第二业务请求。
        row.setRowNumber(2);
        // 原始 DTO 不与第一业务共享。
        row.setData(data);
        // 第二业务重新建立请求容器。
        ExcelImportRequestDTO<OtherInput> request = new ExcelImportRequestDTO<>();
        // 提交完整行集合。
        request.setRows(List.of(row));
        // 第二业务没有继承第一业务的姓名错误。
        assertEquals(1, second.importRows(request).getSavedCount());
        // 第一业务重传会清除上次请求错误。
        assertEquals(1, first.importRows(request(1)).getSavedCount());
    }

    /** 测试列声明。执行流程：仅填属性与表头 -> 返回待父类补约束的列。 @return 列定义 */
    private static ExcelImportTemplateColumnBO column(String field, String title) {
        // 简化配置错误和多业务测试中的单一声明。
        return ExcelImportTemplateColumnBO.builder().fieldName(field).title(title).build();
    }

    /** 模板下载。执行流程：调用公共导出 -> 读取真实 xlsx -> 核对样式、批注、长度、下拉及隐藏数据源。 */
    @Test
    void templateContainsInstructionsAndTextColumns() throws Exception {
        // 模拟下载响应，检查真实产物而非方法调用次数。
        MockHttpServletResponse response = new MockHttpServletResponse();
        // 文本列涵盖身份证及手机号，说明包含可选枚举示例。
        ExcelUtil.exportImportTemplate(response, "模板.xlsx",
                List.of(ExcelImportTemplateColumnBO.builder().fieldName("idCard").title("身份证号码")
                                .required(true).maxLength(18).options(List.of()).formatDescription("使用文本格式").build(),
                        ExcelImportTemplateColumnBO.builder().fieldName("phone").title("联系电话")
                                .required(false).options(List.of("13800000000", "13900000000")).build()),
                List.of("申请类型：首次申请", "请使用文本格式"), AbstractExcelImporter.MAX_ROWS);
        // POI 打开成功证明输出为有效的 xlsx 工作簿。
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            // 第一表仅含固定表头，不混入说明数据。
            assertEquals(3, workbook.getNumberOfSheets());
            assertEquals("导入数据", workbook.getSheetName(0));
            assertEquals("身份证号码", workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertEquals("联系电话", workbook.getSheetAt(0).getRow(0).getCell(1).getStringCellValue());
            assertEquals(0, workbook.getSheetAt(0).getLastRowNum());
            // 下载后新增行继承文本列格式，避免数字精度或科学计数法转换。
            assertEquals("@", workbook.getSheetAt(0).getColumnStyle(0).getDataFormatString());
            assertEquals("@", workbook.getSheetAt(0).getColumnStyle(1).getDataFormatString());
            // 第二表保留业务传入的完整填写说明。
            assertEquals("填写说明", workbook.getSheetName(1));
            assertEquals("申请类型：首次申请", workbook.getSheetAt(1).getRow(1).getCell(0).getStringCellValue());
            assertEquals("请使用文本格式", workbook.getSheetAt(1).getRow(2).getCell(0).getStringCellValue());
            // 隐藏页保存真实文本选项，命名区域严格引用选项范围。
            assertEquals("枚举选项", workbook.getSheetName(2));
            assertTrue(workbook.isSheetHidden(2));
            assertEquals("13900000000", workbook.getSheetAt(2).getRow(1).getCell(1).getStringCellValue());
            assertEquals("'枚举选项'!$B$1:$B$2", workbook.getName("ImportOptions_1").getRefersToFormula());
            // 每个输入列只有一套验证，分别为文本长度和列表。
            List<? extends DataValidation> validations = workbook.getSheetAt(0).getDataValidations();
            // 文本长度来自列规则，包含边界值。
            assertEquals(2, validations.size());
            assertEquals(DataValidationConstraint.ValidationType.TEXT_LENGTH, validations.get(0).getValidationConstraint().getValidationType());
            assertEquals("18", validations.get(0).getValidationConstraint().getFormula1());
            assertEquals(DataValidationConstraint.OperatorType.LESS_OR_EQUAL, validations.get(0).getValidationConstraint().getOperator());
            // 下拉引用命名区域，避免直接列表的长度限制。
            assertEquals(DataValidationConstraint.ValidationType.LIST, validations.get(1).getValidationConstraint().getValidationType());
            assertEquals("ImportOptions_1", validations.get(1).getValidationConstraint().getFormula1());
            // XLSX showDropDown=false 表示显示箭头；验证真实序列化属性而非只检查 POI 包装方法。
            assertFalse(((XSSFSheet) workbook.getSheetAt(0)).getCTWorksheet().getDataValidations().getDataValidationArray(1).getShowDropDown());
            // 全部校验覆盖第二行到最大允许数据行，提示及停止级错误显式启用。
            for (DataValidation validation : validations) {
                // 验证范围不向表外延伸且不创建实际空行。
                assertEquals(1, validation.getRegions().getCellRangeAddresses()[0].getFirstRow());
                assertEquals(AbstractExcelImporter.MAX_ROWS, validation.getRegions().getCellRangeAddresses()[0].getLastRow());
                // 输入提示和错误提示都保留在导出的工作簿中。
                assertTrue(validation.getShowPromptBox());
                assertTrue(validation.getShowErrorBox());
                assertEquals(DataValidation.ErrorStyle.STOP, validation.getErrorStyle());
            }
            // 必填和选填有各自批注，必填样式不会污染选填列。
            assertEquals("必填；最多18字符；使用文本格式", workbook.getSheetAt(0).getRow(0).getCell(0).getCellComment().getString().getString());
            assertEquals("选填", workbook.getSheetAt(0).getRow(0).getCell(1).getCellComment().getString().getString());
            assertNotEquals(workbook.getSheetAt(0).getRow(0).getCell(0).getCellStyle().getFontIndex(), workbook.getSheetAt(0).getRow(0).getCell(1).getCellStyle().getFontIndex());
            // 仅必填列设置缺失规则，公式明确排除整行空白。
            assertEquals(1, workbook.getSheetAt(0).getSheetConditionalFormatting().getNumConditionalFormattings());
            assertEquals("AND(SUMPRODUCT(LEN(TRIM($A2:$B2)))>0,LEN(TRIM(A2))=0)",
                    workbook.getSheetAt(0).getSheetConditionalFormatting().getConditionalFormattingAt(0).getRule(0).getFormula1());
            // 缺失提示必须携带实心填充及前景色，避免只有背景色而不可见。
            assertEquals(PatternFormatting.SOLID_FOREGROUND, workbook.getSheetAt(0).getSheetConditionalFormatting().getConditionalFormattingAt(0).getRule(0).getPatternFormatting().getFillPattern());
            assertEquals(IndexedColors.ROSE.getIndex(), workbook.getSheetAt(0).getSheetConditionalFormatting().getConditionalFormattingAt(0).getRule(0).getPatternFormatting().getFillForegroundColor());
            // 冻结标题不影响导入起始行。
            assertTrue(workbook.getSheetAt(0).getPaneInformation().isFreezePane());
        }
        // 响应声明附件下载，调用方无需重复组装响应头。
        assertTrue(response.getHeader("Content-Disposition").contains("attachment"));
    }

    /** 严格 JSON 行号。执行流程：分别解析小数和字符串行号 -> 在反序列化边界拒绝。 */
    @Test
    void rowNumberDoesNotCoerceFractionOrString() {
        // 使用默认 Jackson 配置验证字段级限制独立于全局设置。
        ObjectMapper mapper = new ObjectMapper();
        assertThrows(Exception.class, () -> mapper.readValue(
                "{\"rowNumber\":1.5,\"data\":{}}", ExcelImportRowDTO.class));
        assertThrows(Exception.class, () -> mapper.readValue(
                "{\"rowNumber\":\"2\",\"data\":{}}", ExcelImportRowDTO.class));
    }

    /** 释放校验器。执行流程：测试结束 -> 关闭工厂。 */
    @AfterAll
    static void closeFactory() {
        // 释放 Validator 提供者资源。
        FACTORY.close();
    }

    /** 整批守卫。执行流程：创建一百行二十错 -> 验证全量返回 -> 修正后重新提交全部。 */
    @Test
    void allRowsAreReturnedAndOnlyFullyValidBatchIsSaved() {
        // 业务保存调用计数用于证明校验失败时零写入。
        Definition definition = new Definition();
        // 每五行构造一条字段错误，总计二十条。
        ExcelImportRequestDTO<Input> request = request(100);
        for (int index = 0; index < 100; index += 5) {
            // 触发真实 Jakarta 非空校验。
            request.getRows().get(index).getData().setName("");
        }
        // 校验失败不调用保存，仍返回全部一百行。
        ExcelImportResultVO<Input> result = definition.importRows(request);
        assertEquals(100, result.getTotalCount());
        assertEquals(80, result.getValidCount());
        assertEquals(20, result.getInvalidCount());
        assertEquals(100, result.getRows().size());
        assertEquals(0, result.getSavedCount());
        assertEquals(0, definition.saved);
        // 必填错误准确定位到姓名字段。
        assertEquals(List.of("name"), result.getRows().get(0).getInvalidFields());
        // 同批正确行没有可编辑字段。
        assertEquals(List.of(), result.getRows().get(1).getInvalidFields());
        // 保留空白原文供前端修正，不用转换后的值覆盖。
        assertEquals("", result.getRows().get(0).getData().getName());
        // 修正所有错误后再次执行服务端校验。
        request.getRows().forEach(row -> row.getData().setName("修正值"));
        // 全部通过后保存一次整批。
        result = definition.importRows(request);
        assertEquals(ExcelImportStatusEnum.SUCCESS, result.getStatus());
        assertEquals(100, definition.saved);
        // 新一轮成功结论清空全部可编辑字段。
        assertTrue(result.getRows().stream().allMatch(row -> row.getInvalidFields().isEmpty()));
    }

    /** 排序去重。执行流程：逆序插入字段原因 -> 验证模板顺序及跨字段去重。 */
    @Test
    void reasonsFollowTemplateOrderAndDeduplicate() {
        // 名称字段优先于电话字段。
        ExcelImportErrors errors = new ExcelImportErrors(List.of("name", "phone"));
        // 多来源错误同时写入，顺序与模板不同。
        errors.add(2, "phone", "电话错误");
        errors.add(2, "name", "姓名错误");
        errors.add(2, "name", "姓名错误");
        errors.add(2, "phone", "姓名错误");
        assertEquals(List.of("姓名错误", "电话错误"), errors.reasons(2));
        assertEquals(List.of(), errors.reasons(3));
        // 同一字段多条原因以及跨字段同文案都不影响字段定位。
        assertEquals(List.of("name", "phone"), errors.invalidFields(2));
        // 正确行固定返回空列表。
        assertEquals(List.of(), errors.invalidFields(3));
    }

    /** 文件行为。执行流程：生成真实工作簿 -> 插入空行及公式 -> 验证原行号和公式可编辑。 */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void formulaAndPartialBlankRowsAreRetained(boolean xlsx) throws Exception {
        // 两种文件格式必须呈现同一行级契约。
        Definition definition = new Definition();
        try (Workbook workbook = xlsx ? new XSSFWorkbook() : new HSSFWorkbook()) {
            // 第一张工作表唯一参与解析。
            var sheet = workbook.createSheet("数据");
            // 创建固定表头。
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("姓名");
            header.createCell(1).setCellValue("电话");
            // 完全空白第二行应被忽略。
            sheet.createRow(1);
            // 第三行仅姓名有公式，也必须保留。
            Row formula = sheet.createRow(2);
            formula.createCell(0).setCellFormula("1+1");
            // 第四行部分为空保留，由 Jakarta 校验说明。
            sheet.createRow(3).createCell(1).setCellValue("13800000000");
            // 第二表即使有内容也不导入。
            workbook.createSheet("说明").createRow(0).createCell(0).setCellValue("说明");
            // 解析后验证公式不能被缓存数字替代。
            ExcelImportResultVO<Input> result = definition.importExcel(file(workbook, xlsx));
            assertEquals(2, result.getTotalCount());
            assertEquals(3, result.getRows().get(0).getRowNumber());
            assertEquals("=1+1", result.getRows().get(0).getData().getName());
            assertTrue(result.getRows().get(0).getValidationFailureReasons().contains("姓名不支持公式，请填写文本"));
            // 公式解析错误也必须允许前端修改原字段。
            assertTrue(result.getRows().get(0).getInvalidFields().contains("name"));
            assertEquals(4, result.getRows().get(1).getRowNumber());
            assertEquals(0, definition.saved);
        }
    }

    /** 结构限制。执行流程：超量、空和非法行号分别提交 -> 均在业务保存前拒绝。 */
    @Test
    void jsonCannotBypassRowAndStructureLimits() {
        // 有效业务定义用于识别公共边界拒绝。
        Definition definition = new Definition();
        assertThrows(BusinessException.class, () -> definition.importRows(request(1001)));
        assertThrows(BusinessException.class, () -> definition.importRows(request(0)));
        // 重复行号不能覆盖原正确行。
        ExcelImportRequestDTO<Input> duplicate = request(2);
        duplicate.getRows().get(1).setRowNumber(2);
        assertThrows(BusinessException.class, () -> definition.importRows(duplicate));
        // 行号必须为正整数。
        duplicate.getRows().get(1).setRowNumber(0);
        assertThrows(BusinessException.class, () -> definition.importRows(duplicate));
        assertEquals(0, definition.saved);
    }

    /** 文件限制。执行流程：逐个提交损坏、空、超大小文件 -> 均为文件级错误。 */
    @Test
    void rejectsInvalidFilesBeforeSaving() {
        // 文件检查不依赖业务数据库。
        Definition definition = new Definition();
        assertThrows(BusinessException.class, () -> definition.importExcel(
                new MockMultipartFile("file", "broken.xlsx", null, new byte[]{1, 2, 3})));
        assertThrows(BusinessException.class, () -> definition.importExcel(
                new MockMultipartFile("file", "empty.xlsx", null, new byte[0])));
        assertThrows(BusinessException.class, () -> definition.importExcel(
                new MockMultipartFile("file", "large.xlsx", null, new byte[(int) AbstractExcelImporter.MAX_FILE_BYTES + 1])));
        assertEquals(0, definition.saved);
    }

    /** 表头和数量。执行流程：生成错误表头及超量真实文件 -> 逐项拒绝。 */
    @ParameterizedTest
    @ValueSource(strings = {"姓名,姓名", "姓名", "电话,姓名", "姓名,电话,多余"})
    void rejectsNonMatchingHeaders(String headerText) throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            // 输入表头覆盖重复、缺失、错序及额外列四种结构错误。
            Row header = workbook.createSheet("数据").createRow(0);
            // 控制当前模板列下标。
            int index = 0;
            for (String title : headerText.split(",")) {
                // 按给定非法结构构造工作簿。
                header.createCell(index++).setCellValue(title);
            }
            // 在调用 lambda 前生成文件，避免把工作簿 IO 和业务异常混淆。
            MockMultipartFile input = file(workbook, true);
            assertThrows(BusinessException.class, () -> new Definition().importExcel(input));
        }
    }

    /** 文件行数。执行流程：创建一千零一行 -> 超限后中止解析且不保存。 */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void excelCannotBypassRowLimit(boolean xlsx) throws Exception {
        try (Workbook workbook = xlsx ? new XSSFWorkbook() : new HSSFWorkbook()) {
            // 有效表头保证失败来源仅为数量。
            var sheet = workbook.createSheet("数据");
            sheet.createRow(0).createCell(0).setCellValue("姓名");
            sheet.getRow(0).createCell(1).setCellValue("电话");
            // 第一行为表头，后续生成一千零一条有效数据。
            for (int index = 1; index <= 1001; index++) {
                sheet.createRow(index).createCell(0).setCellValue("测试");
            }
            // 固化文件再执行公共入口。
            MockMultipartFile input = file(workbook, xlsx);
            assertThrows(BusinessException.class, () -> new Definition().importExcel(input));
        }
    }

    /** 仅表头文件。执行流程：创建合法模板但无数据 -> 有效行数检查拒绝。 */
    @Test
    void headerOnlyWorkbookIsRejected() throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            // 空模板不能作为成功保存零条的结果返回。
            Row header = workbook.createSheet("数据").createRow(0);
            header.createCell(0).setCellValue("姓名");
            header.createCell(1).setCellValue("电话");
            // 结构有效但没有有效数据，须进入公共数量拒绝。
            MockMultipartFile input = file(workbook, true);
            assertThrows(BusinessException.class, () -> new Definition().importExcel(input));
        }
    }

    /** 写入异常。执行流程：业务保存抛错 -> 公共编排继续抛出且不伪造 SUCCESS。 */
    @Test
    void saveExceptionIsNotConvertedToSuccess() {
        // 保存阶段故障用于证明结果不会被吞掉。
        Definition definition = new Definition();
        definition.failSave = true;
        assertThrows(IllegalStateException.class, () -> definition.importRows(request(1)));
    }

    /** 构造请求。执行流程：按指定行数构造有效 DTO -> 封装为全量输入。 */
    private static ExcelImportRequestDTO<Input> request(int count) {
        // 请求内保留原行号和原始字段。
        ExcelImportRequestDTO<Input> request = new ExcelImportRequestDTO<>();
        // 可修改集合模拟前端编辑后全量重传。
        List<ExcelImportRowDTO<Input>> rows = new ArrayList<>();
        // 行数参数控制验证边界规模。
        for (int index = 0; index < count; index++) {
            // 业务输入字段不承载主键、机构等实体属性。
            Input input = new Input();
            input.setName("测试");
            input.setPhone("13800000000");
            // 第一条数据在 Excel 第二行。
            ExcelImportRowDTO<Input> row = new ExcelImportRowDTO<>();
            row.setRowNumber(index + 2);
            row.setData(input);
            rows.add(row);
        }
        // 同一请求包含正确行和待修正行。
        request.setRows(rows);
        return request;
    }

    /** 序列化文件。执行流程：写入字节数组 -> 使用对应扩展名创建上传文件。 */
    private static MockMultipartFile file(Workbook workbook, boolean xlsx) throws Exception {
        // 内存字节流仅供测试文件传递。
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        // 真实工作簿格式由对应 POI 实现生成。
        workbook.write(bytes);
        return new MockMultipartFile("file", xlsx ? "input.xlsx" : "input.xls", null, bytes.toByteArray());
    }

    /**
     * 测试输入，仅用文本承接原值。
     * @author Codex
     * @since 2026/09/17
     */
    @Data
    public static class Input {
        /** 姓名使用 Jakarta 必填约束。 */
        @NotBlank(message = "姓名不能为空")
        @Size(max = 20)
        private String name;
        /** 电话保留空值，验证部分为空仍被解析。 */
        private String phone;
    }

    /**
     * 无数据库的业务定义，保存计数用于确认编排调用边界。
     * @author Codex
     * @since 2026/09/17
     */
    private static class Definition extends AbstractExcelImporter<Input, Input> {
        /** 创建业务实例。执行流程：传入共享无状态校验器 -> 初始化测试计数。 */
        Definition() {
            // 父类负责公共逐行约束。
            super(FACTORY.getValidator());
        }
        /** 已进入保存边界的行数。 */
        private int saved;
        /** 是否模拟保存失败，不参与业务校验。 */
        private boolean failSave;
        /** 保存方法进入次数，证明仅调用一次整批保存。 */
        private int saveCalls;
        /** 可选配置覆盖，仅在配置边界测试中使用。 */
        private List<ExcelImportTemplateColumnBO> declaredColumns;
        /** 转换失败模式，仅用于守卫测试。 */
        private String preparedMode;
        /** 输入类型。执行流程：返回文本 DTO 类型。 */
        public Class<Input> inputType() { return Input.class; }
        /** 单一列声明。执行流程：按顺序声明文本属性和表头。 @return 测试模板列 */
        protected List<ExcelImportTemplateColumnBO> columns() {
            if (declaredColumns != null) {
                return declaredColumns;
            }
            // 两列共享同一声明，约束由父类从 DTO 提取。
            return List.of(ExcelImportTemplateColumnBO.builder().fieldName("name").title("姓名").build(),
                    ExcelImportTemplateColumnBO.builder().fieldName("phone").title("电话").build());
        }
        /** 测试转换。执行流程：保留输入作为准备对象，不执行写入。 */
        public List<Input> validateAndConvert(List<ExcelImportRowDTO<Input>> rows, ExcelImportErrors errors) {
            if (preparedMode != null) {
                // 三种错误覆盖空列表引用、数量不足和空元素。
                return switch (preparedMode) {
                    case "null" -> null;
                    case "empty" -> List.of();
                    default -> Arrays.asList((Input) null);
                };
            }
            // 简化测试业务转换，只验证公共编排行为。
            return rows.stream().map(ExcelImportRowDTO::getData).toList();
        }
        /** 模拟保存。执行流程：故障时抛错；正常时记录保存行数。 */
        public void save(List<Input> prepared) {
            // 每次跨越保存边界增加计数，失败场景也可被观察。
            saveCalls++;
            if (failSave) {
                throw new IllegalStateException("测试写入故障");
            }
            // 完全通过后记录一次整批调用的规模。
            saved = prepared.size();
        }
    }

    /** 第二业务输入，仅提供独有编码列。 @author Codex @since 2026/09/17 */
    @Data
    public static class OtherInput {
        /** 第二业务的必填文本编码。 */
        @NotBlank
        private String code;
    }

    /** 第二业务测试实现，无生产模块或数据库依赖。 @author Codex @since 2026/09/17 */
    private static class OtherImporter extends AbstractExcelImporter<OtherInput, OtherInput> {
        /** 创建实例。执行流程：使用相同校验器 -> 保留独立业务类型。 */
        OtherImporter() {
            // 共享无状态 Validator 不共享请求数据。
            super(FACTORY.getValidator());
        }
        /** 输入类型。执行流程：返回第二业务 DTO。 @return 独立 DTO 类型 */
        protected Class<OtherInput> inputType() { return OtherInput.class; }
        /** 模板列。执行流程：返回编码列。 @return 独立列配置 */
        protected List<ExcelImportTemplateColumnBO> columns() {
            // 编码字段与第一业务姓名、电话字段无交集。
            return List.of(column("code", "编码"));
        }
        /** 转换。执行流程：提取所有 DTO -> 返回完整列表。 @return 保存对象 */
        protected List<OtherInput> validateAndConvert(List<ExcelImportRowDTO<OtherInput>> rows, ExcelImportErrors errors) {
            // 不写库，仅准备当前业务原始对象。
            return rows.stream().map(ExcelImportRowDTO::getData).toList();
        }
        /** 保存。执行流程：测试内无需持久化 -> 正常返回供公共统计。 @param prepared 合法整批 */
        protected void save(List<OtherInput> prepared) {
            // 本测试验证配置与错误隔离，不引入数据库。
        }
    }
}
