package com.diluxue.diplus.base.common.util;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import cn.idev.excel.FastExcel;
import cn.idev.excel.write.metadata.WriteSheet;
import org.apache.poi.ss.SpreadsheetVersion;
import java.util.function.IntFunction;
import cn.idev.excel.ExcelWriter;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.ConditionalFormattingRule;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationConstraint;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.Drawing;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.PatternFormatting;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Workbook;
import java.util.List;
import cn.idev.excel.write.handler.SheetWriteHandler;
import cn.idev.excel.write.handler.CellWriteHandler;
import cn.idev.excel.write.handler.context.CellWriteHandlerContext;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import cn.idev.excel.write.metadata.style.WriteCellStyle;
import cn.idev.excel.write.metadata.style.WriteFont;
import cn.idev.excel.write.style.HorizontalCellStyleStrategy;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.xssf.usermodel.XSSFPictureData;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTPageSetup;
import org.apache.poi.xssf.usermodel.DefaultIndexedColorMap;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.VerticalAlignment;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.io.InputStream;
import com.diluxue.diplus.base.common.domain.ExcelTemplateCellBO;
import com.diluxue.diplus.base.common.domain.ExcelTemplateSheetBO;

/**
 *
 * excel 工具类
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public final class ExcelUtil {

    /**
     * 在同一只读快照内导出：校验首批 -> 设置下载头 -> 分批写入，超出容量续表。
     * @param response 下载响应
     * @param fileName 下载文件名
     * @param sheetName 首张工作表名称
     * @param head 已注册受控表头
     * @param readPage 从第一页开始按稳定顺序取数，空页结束
     * @throws IOException 文件流写入失败
     */
    public static <T> void exportBatches(HttpServletResponse response, String fileName, String sheetName,
                                         Class<T> head, IntFunction<List<T>> readPage) throws IOException {
        // 首批无数据、无可见列时沿用统一业务异常，不输出下载头。
        FieldAccess.FilteredExport first = prepareControlledExport(head, readPage.apply(1));
        if (first == null) {
            // 不支持缺少权限声明的流式导出。
            log.error("分批导出 - 未注册表头, head: {}", head);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "导出字段授权未配置");
        }
        // 校验完成后才开始下载。
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        // 使用流式工作簿，不把所有业务行留在内存。
        try (ExcelWriter writer = FastExcel.write(response.getOutputStream()).autoCloseStream(false).build()) {
            // 每批重新校验会话，末尾空批表示结束。
            writeBatches(writer, sheetName, first, page -> {
                // 沿用单表导出的表头和单元格裁剪。
                List<T> rows = readPage.apply(page);
                return rows.isEmpty() ? null : prepareControlledExport(head, rows);
            }, SpreadsheetVersion.EXCEL2007.getMaxRows());
        }
    }

    /**
     * 按可见列写出：扣除多级表头 -> 分段写入本页 -> 满表时续表，空页停止。
     * @param writer 本次导出的工作簿
     * @param name 业务页签
     * @param first 已裁剪的首批数据
     * @param next 按页读取剩余数据
     * @param limit 每张工作表允许的最大行数，含表头
     */
    private static void writeBatches(ExcelWriter writer, String name, FieldAccess.FilteredExport first,
                                     IntFunction<FieldAccess.FilteredExport> next, int limit) {
        // 按最深标题层数扣除非数据行。
        int capacity = limit - first.heads().stream().mapToInt(List::size).max().orElseThrow();
        // 页签编号从零开始，取数页号从一开始。
        int sheetIndex = 0;
        // 每张工作表已占用的数据行。
        int used = 0;
        // 同一取数页允许横跨两个页签。
        int page = 1;
        // 第一张沿用业务名称。
        WriteSheet sheet = FastExcel.writerSheet(sheetIndex, name).head(first.heads()).build();
        for (var batch = first; batch != null; batch = next.apply(++page)) {
            if (!first.heads().equals(batch.heads())) {
                // 拒绝把后续批次值写入不对应的标题列。
                log.error("分批导出 - 可见列发生变化, page: {}", page);
                throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "导出权限已变化，请重新查询");
            }
            // 等收到下一行时再续表，避免多写空页签。
            for (int from = 0; from < batch.rows().size();) {
                if (used == capacity) {
                    sheetIndex++;
                    used = 0;
                    // 续表复用首批表头。
                    sheet = FastExcel.writerSheet(sheetIndex, name + (sheetIndex + 1)).head(first.heads()).build();
                }
                // 只写本表剩余容量允许的行。
                int count = Math.min(capacity - used, batch.rows().size() - from);
                writer.write(batch.rows().subList(from, from + count), sheet);
                used += count;
                from += count;
            }
        }
    }


    /**
     * 输出公共导入模板。执行流程：设置下载响应 -> 建立首表固定表头及文本列 ->
     * 在第二张表写入填写说明 -> 设置提示及隐藏选项表 -> 关闭工作簿但保留响应流。
     *
     * @param response 下载响应
     * @param fileName 带 xlsx 后缀的文件名
     * @param columns 按业务字段顺序排列的列规则
     * @param instructions 填写规则及枚举选项，每项独立一行
     * @param maxRows 数据验证与必填提示覆盖的最大有效行数
     * @throws IOException 响应流不可写时抛出
     */
    public static void exportImportTemplate(HttpServletResponse response, String fileName,
                                            List<ExcelImportTemplateColumnBO> columns, List<String> instructions, int maxRows) throws IOException {
        // 复用下载响应，模板和普通导出保持同一响应头规则。
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        // 动态表头只用于生成模板，输入值仍由业务 DTO 接收。
        List<List<String>> head = columns.stream().map(column -> List.of(column.getTitle())).toList();
        // 模板不含数据行，内存写入允许表头完成后统一设置批注及数据验证。
        try (ExcelWriter writer = FastExcel.write(response.getOutputStream()).inMemory(true).autoCloseStream(false).build()) {
            // 所有输入列设为文本，尤其防止身份证及手机号被数字格式破坏。
            writer.write(List.of(), FastExcel.writerSheet(0, "导入数据").head(head)
                    .registerWriteHandler(new ImportTextColumnsHandler(columns.size())).build());
            // 填写说明不作为数据导入，公开完整枚举选项及格式提示。
            writer.write(instructions.stream().map(List::of).toList(),
                    FastExcel.writerSheet(1, "填写说明").head(List.of(List.of("填写说明"))).build());
            // 表头及说明页已经生成，此时创建隐藏第三表不会改变首表导入契约。
            configureImportRules(writer.writeContext().writeWorkbookHolder().getWorkbook(), columns, maxRows);
        }
    }

    /**
     * 设置模板交互规则。执行流程：建立隐藏选项表 -> 逐列添加批注及验证 -> 必填列追加条件格式。
     * @param workbook 已含固定表头及说明页的工作簿
     * @param columns 与表头顺序一致的业务规则
     * @param maxRows 从调用方传入的有效行数上限
     */
    private static void configureImportRules(Workbook workbook, List<ExcelImportTemplateColumnBO> columns, int maxRows) {
        // 第一表始终作为导入数据页。
        Sheet sheet = workbook.getSheetAt(0);
        // 第三表只承载列表验证的数据源，不参与导入。
        Sheet optionsSheet = workbook.createSheet("枚举选项");
        // 普通隐藏满足跨表命名区域引用并避免用户误填。
        workbook.setSheetHidden(workbook.getSheetIndex(optionsSheet), true);
        // 固定标题方便填写后续行。
        sheet.createFreezePane(0, 1);
        // 当前工作簿的对象工厂用于创建批注。
        CreationHelper helper = workbook.getCreationHelper();
        // 全部批注共享一张绘图层。
        Drawing<?> drawing = sheet.createDrawingPatriarch();
        // 验证器按当前文件格式创建规则。
        DataValidationHelper validationHelper = sheet.getDataValidationHelper();
        // 最末字段限制必填标色仅检查数据区，表外内容不触发。
        String lastColumn = CellReference.convertNumToColString(columns.size() - 1);
        // 列下标与 DTO、固定表头保持一一对应。
        for (int index = 0; index < columns.size(); index++) {
            // 当前列的业务约束用于全部提示位置。
            ExcelImportTemplateColumnBO column = columns.get(index);
            // 数据范围只覆盖调用方指定行数上限，不创建实际空行。
            CellRangeAddressList range = new CellRangeAddressList(1, maxRows, index, index);
            // Excel 列字母用于条件格式和命名区域公式。
            String letter = CellReference.convertNumToColString(index);
            // 默认普通文本列仅提示，长度或枚举列在分支内替换验证类型。
            DataValidationConstraint constraint = validationHelper.createCustomConstraint("TRUE");
            // 每个单元格只使用一套验证，枚举列表优先于长度限制。
            if (!column.getOptions().isEmpty()) {
                // 本列命名区域不使用中文标题，避免斜杠等非法名称字符。
                String rangeName = "ImportOptions_" + index;
                // 选项索引控制隐藏表行数，选项均以文本存储。
                for (int optionIndex = 0; optionIndex < column.getOptions().size(); optionIndex++) {
                    // 不同列共享隐藏表行，已存在的行不覆盖。
                    Row row = optionsSheet.getRow(optionIndex);
                    if (row == null) {
                        // 仅为实际枚举值创建隐藏表行。
                        row = optionsSheet.createRow(optionIndex);
                    }
                    // 文本选项直接来自业务枚举，禁止写入公式。
                    row.createCell(index).setCellValue(column.getOptions().get(optionIndex));
                }
                // 工作簿名称让数据验证支持跨表引用和长选项列表。
                Name name = workbook.createName();
                // 同一工作簿中每列名称唯一。
                name.setNameName(rangeName);
                // 固定绝对引用避免复制数据单元格后下拉源发生偏移。
                name.setRefersToFormula("'枚举选项'!$" + letter + "$1:$" + letter + "$" + column.getOptions().size());
                // 列表选择写入中文文本，由服务端转换业务编码。
                constraint = validationHelper.createFormulaListConstraint(rangeName);
            } else if (column.getMaxLength() != null) {
                // 非枚举文本列直接限制最大字符数。
                constraint = validationHelper.createTextLengthConstraint(DataValidationConstraint.OperatorType.LESS_OR_EQUAL,
                        column.getMaxLength().toString(), null);
            }
            // 单元格输入提示与表头批注使用同一说明。
            DataValidation validation = validationHelper.createValidation(constraint, range);
            // Excel 删除值不一定触发数据验证，缺失值由条件格式和后端共同兜底。
            validation.setEmptyCellAllowed(!column.isRequired());
            // POI 的此开关对 XLSX 需为 true 才会显示列表箭头。
            validation.setSuppressDropDownArrow(true);
            // 选择单元格即展示填写规则。
            validation.createPromptBox("填写要求", column.description());
            // 显式启用输入提示。
            validation.setShowPromptBox(true);
            // 非选项或超长输入显示停止级错误。
            validation.setErrorStyle(DataValidation.ErrorStyle.STOP);
            // 错误消息不重复长枚举列表，完整列表在下拉及填写说明中。
            validation.createErrorBox("填写内容不符合要求", column.getOptions().isEmpty() ? column.description() : "请从下拉列表选择模板中的中文选项。");
            // 显式启用错误提示。
            validation.setShowErrorBox(true);
            // 安装唯一一套列验证。
            sheet.addValidationData(validation);
            // 固定表头内容不变，只附加批注和必填颜色。
            Cell header = sheet.getRow(0).getCell(index);
            // 批注锚点覆盖相邻区域，避免长提示挤在窄列中。
            ClientAnchor anchor = helper.createClientAnchor();
            // 起点位于当前标题。
            anchor.setCol1(index);
            anchor.setRow1(0);
            // 批注宽三列高五行，不改变实际工作表数据。
            anchor.setCol2(index + 3);
            anchor.setRow2(5);
            // 批注在绘图层中创建，与输入提示共用规则。
            Comment comment = drawing.createCellComment(anchor);
            // 标明批注来源。
            comment.setAuthor("填写说明");
            // 富文本格式适配 POI 批注接口。
            comment.setString(helper.createRichTextString(column.description()));
            // 将说明挂到现有表头，不变更表头文字。
            header.setCellComment(comment);
            if (column.isRequired()) {
                // 基于原表头样式克隆，保留边框、填充与对齐方式。
                CellStyle requiredStyle = workbook.createCellStyle();
                // 避免修改共享样式导致选填列也显示必填色。
                requiredStyle.cloneStyleFrom(header.getCellStyle());
                // 必填标题使用红色粗体字体。
                org.apache.poi.ss.usermodel.Font font = workbook.createFont();
                // 字体仅服务本次模板必填标识。
                font.setColor(IndexedColors.RED.getIndex());
                font.setBold(true);
                // 字体与原表头其他样式组合。
                requiredStyle.setFont(font);
                // 覆盖当前标题样式，文本仍保持原值。
                header.setCellStyle(requiredStyle);
                // TRIM 配合整行非空检查：全空行不标色，已开始填写行的空白必填格标色。
                ConditionalFormattingRule rule = sheet.getSheetConditionalFormatting().createConditionalFormattingRule(
                        "AND(SUMPRODUCT(LEN(TRIM($A2:$" + lastColumn + "2)))>0,LEN(TRIM(" + letter + "2))=0)");
                // 实心浅红填充提示必填缺失，不影响输入内容。
                PatternFormatting pattern = rule.createPatternFormatting();
                // 实心填充使用前景色，单独设置背景色在部分客户端不可见。
                pattern.setFillForegroundColor(IndexedColors.ROSE.getIndex());
                // 显式设置实心模式，使客户端一致显示缺失标记。
                pattern.setFillPattern(PatternFormatting.SOLID_FOREGROUND);
                // 相对行引用随覆盖范围逐行计算。
                sheet.getSheetConditionalFormatting().addConditionalFormatting(
                        new CellRangeAddress[]{new CellRangeAddress(1, maxRows, index, index)}, rule);
            }
        }
    }

    /**
     * 模板输入列统一文本格式。
     * @author Codex
     * @since 2026/09/17
     */
    private static class ImportTextColumnsHandler implements SheetWriteHandler {
        /** 固定模板字段总数，不为表外列设置格式。 */
        private final int columnCount;

        /** 记录模板宽度。执行流程：保存列数 -> 建表后设置对应列格式。 */
        private ImportTextColumnsHandler(int columnCount) {
            this.columnCount = columnCount;
        }

        /** 设置默认文本样式。执行流程：创建文本样式 -> 逐列设置默认格式与可读宽度。 */
        @Override
        public void afterSheetCreate(WriteWorkbookHolder workbookHolder, WriteSheetHolder sheetHolder) {
            // 当前工作簿负责创建可复用的单元格样式。
            Workbook workbook = workbookHolder.getWorkbook();
            // Excel 的 @ 格式强制后续输入保留文本。
            CellStyle style = workbook.createCellStyle();
            // 使用当前工作簿的数据格式注册表，避免依赖外部样式编号。
            style.setDataFormat(workbook.createDataFormat().getFormat("@"));
            // 列宽单位为 1/256 字符，保证中文表头及证件号码可见。
            final int textColumnWidth = 24 * 256;
            // 每列默认样式适用于下载后新增的数据行。
            for (int column = 0; column < columnCount; column++) {
                // 同步设置文本格式与可读列宽。
                sheetHolder.getSheet().setDefaultColumnStyle(column, style);
                sheetHolder.getSheet().setColumnWidth(column, textColumnWidth);
            }
        }
    }

    /**
     * 通用单 sheet 导出；已登记受控表头会在开流前复核会话并按查看权限裁剪列与单元格。
     *
     * <p>执行流程：步骤一 -> 若表头已接入字段权限则先复核会话、过滤可见列并校验非空数据 ->
     * 步骤二 -> 设置下载响应头 -> 步骤三 -> 写出受控过滤数据或按原方式写出未登记表头数据。</p>
     *
     * @param response  HTTP 响应对象
     * @param fileName  下载文件名
     * @param sheetName 工作表名称
     * @param head      表头模型类型
     * @param data      待导出数据集合
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportExcel(HttpServletResponse response, String fileName, String sheetName, Class head, Collection<?> data) throws IOException {
        // 已登记受控表头在设置下载头前完成会话复核与列值过滤，无可见列或空数据均中止写流。
        FieldAccess.FilteredExport filtered = prepareControlledExport(head, data);
        // 设置下载消息头
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        if (filtered != null) {
            // 仅将过滤后的可见表头与单元格写入工作簿，避免不可见数据流入 FastExcel。
            FastExcel.write(response.getOutputStream())
                    .head(filtered.heads())
                    .autoCloseStream(Boolean.FALSE)
                    .sheet(sheetName)
                    .doWrite(filtered.rows());
            return;
        }
        // 未登记表头保持原有导出行为。
        FastExcel.write(response.getOutputStream(), head)
                .autoCloseStream(Boolean.FALSE)
                .sheet(sheetName)
                .doWrite(data);
    }

    /**
     * 按请求列序执行受控单 sheet 导出，文件基础名兼作页签名；开流前强制复核会话并校验受控模型与列权限。
     *
     * <p>执行流程：步骤一 -> 检查生效的字段权限注册表与受控导出模型，未登记时先复核会话并抛出参数错误 ->
     * 步骤二 -> 调用 FieldAccess.prepareExport 按有序 columnKeys 执行会话复核、列校验与权限裁剪 ->
     * 步骤三 -> 由文件名提取合法页签名并设置下载响应头 ->
     * 步骤四 -> 应用统一系统样式、自适应列宽与首行自动筛选写出可见列数据。</p>
     *
     * @param response   HTTP 响应对象
     * @param fileName   下载文件名（去除扩展名后的基础名兼作工作表页签名）
     * @param head       已登记字段权限的导出表头模型类型
     * @param data       待导出业务数据集合
     * @param columnKeys 请求指定的有序导出列属性键列表
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportExcel(HttpServletResponse response, String fileName,
                                   Class<?> head, Collection<?> data, List<String> columnKeys) throws IOException {
        FieldAccess.FilteredExport filtered = prepareSelectedExport(head, data, columnKeys);
        // 文件基础名兼作页签名，过滤非法字符并限制 Excel 页签名长度上限。
        String sheetName = resolveSheetName(fileName);
        // 仅在全部受控校验通过后设置下载响应头，避免业务异常被前端保存为损坏文件。
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        // 筛选区严格匹配裁剪后的实际可见列数与数据行数。
        int visibleColumnCount = filtered.heads().size();
        int rowCount = filtered.rows().size();
        FastExcel.write(response.getOutputStream())
                .head(filtered.heads())
                .autoCloseStream(false)
                .registerWriteHandler(createSystemStyleStrategy())
                .registerWriteHandler(new SystemAutoWidthHandler())
                .registerWriteHandler(createAutoFilterSheetHandler(visibleColumnCount, rowCount))
                .sheet(sheetName)
                .doWrite(filtered.rows());
    }

    /**
     * 业务无关的动态追加导出列载体，由调用方完成业务授权后构造并按导出行序对齐传值。
     *
     * @param title  动态列表头展示名称（非空白）
     * @param values 与导出数据集合按行一一对应的单元格值列表
     * @author lzl
     * @since 2026/12/24
     */
    public record DynamicColumn(String title, List<Object> values) {
    }

    /**
     * 受控固定列与业务已授权动态追加列合并导出，文件基础名兼作页签名。
     *
     * <p>执行流程：步骤一 -> 校验动态列结构（非空标题与行数对齐） ->
     * 步骤二 -> 复用 FieldAccess 裁剪固定受控表头（当固定列全无权但存在已授权动态列时允许继续，均无可见列抛 30005） ->
     * 步骤三 -> 校验导出数据非空并在开流前复核当前会话 ->
     * 步骤四 -> 合并固定列与动态列表头及行单元格，设置下载头并应用统一系统样式与自适应列宽写出。</p>
     *
     * @param response       HTTP 响应对象
     * @param fileName       下载文件名（去除扩展名后的基础名兼作工作表页签名）
     * @param head           固定列导出表头模型类型（支持受控 {@code @FieldResource} 模型）
     * @param data           待导出业务数据集合
     * @param dynamicColumns 业务层已鉴权准备的动态追加列清单，可为空
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportExcelWithDynamicColumns(HttpServletResponse response, String fileName,
                                                     Class<?> head, Collection<?> data,
                                                     List<DynamicColumn> dynamicColumns) throws IOException {
        // 原有调用沿用模型全部可见固定列及仅动态列导出规则。
        exportExcelWithDynamicColumns(response, fileName, head, data, null, dynamicColumns);
    }

    /**
     * 按业务视图指定固定列，追加已授权动态列。
     * 执行流程：检查追加列行数 -> 指定列序时按受控模型复核，否则沿用默认列 -> 合并列并写入工作簿。
     * @param response 下载响应
     * @param fileName 文件名及页签名来源
     * @param head 固定列模型，指定列序时必须登记字段权限
     * @param data 本次导出的全部记录
     * @param columnKeys 当前视图的固定列键及顺序，为 null 时沿用模型默认列
     * @param dynamicColumns 逐行对齐的已授权追加列
     * @throws IOException 写入响应流失败
     */
    public static void exportExcelWithDynamicColumns(HttpServletResponse response, String fileName,
                                                     Class<?> head, Collection<?> data, List<String> columnKeys,
                                                     List<DynamicColumn> dynamicColumns) throws IOException {
        // 规范化并校验动态追加列定义，确保业务层传入的标题合法且行数对齐
        List<DynamicColumn> safeDynamicColumns = normalizeDynamicColumns(dynamicColumns, data);
        // 先核验已声明受控模型是否完成启动期注册，禁止未注册受控模型降级输出
        FieldAccess access = FieldAccess.current();
        if (head != null && head.isAnnotationPresent(FieldResource.class) && (access == null || !access.isRegistered(head))) {
            BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, "导出字段授权未配置");
            log.error("Excel动态追加列导出 - 受控表头未注册, headType: {}", head.getName(), exception);
            throw exception;
        }

        // 存放裁剪后的固定表头与固定行数据，供后续与动态列合并
        List<List<String>> fixedHeads;
        List<List<Object>> fixedRows;
        if (columnKeys != null) {
            // 和无动态列的选列导出使用同一校验，拒绝未登记、重复或全部不可见的固定列。
            FieldAccess.FilteredExport filtered = prepareSelectedExport(head, data, columnKeys);
            fixedHeads = filtered.heads();
            fixedRows = filtered.rows();
        } else if (access != null && head != null && access.isRegistered(head)) {
            // 已注册受控模型先委托 FieldAccess 按当前查看权裁剪固定列
            try {
                FieldAccess.FilteredExport filtered = access.prepareExport(head, data);
                fixedHeads = filtered.heads();
                fixedRows = filtered.rows();
            } catch (BusinessException exception) {
                // 仅当固定列全不可见但存在已授权动态列时放行仅导出动态列；否则保持原 30005/30002 异常
                if (exception.getErrorCode() == UserErrorCode.NO_PERMISSION && !safeDynamicColumns.isEmpty()) {
                    fixedHeads = Collections.emptyList();
                    fixedRows = buildEmptyRows(data);
                } else {
                    throw exception;
                }
            }
        } else {
            // 未接入字段权限的普通模型先复核当前会话，再按 @ExcelProperty 读取固定列
            RequestUtil.verifyCurrentSession();
            FieldAccess.FilteredExport plainExport = extractPlainExport(head, data);
            fixedHeads = plainExport.heads();
            fixedRows = plainExport.rows();
        }

        // 合并前再次核验总可见列数，固定列与动态列均为空时返回 30005 无权异常且不写响应流
        int totalColumns = fixedHeads.size() + safeDynamicColumns.size();
        if (totalColumns == 0) {
            BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, "当前账号没有可导出的字段权限");
            log.error("Excel动态追加列导出 - 固定列与动态列均无可见列, fileName: {}", fileName, exception);
            throw exception;
        }
        // 空数据统一按原业务契约返回 DATA_NOT_EXIST，禁止输出空工作簿文件
        if (data == null || data.isEmpty()) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "暂无可导出的数据");
            log.error("Excel动态追加列导出 - 导出数据为空, fileName: {}", fileName, exception);
            throw exception;
        }

        // 开流前复核当前请求会话有效性，防止导出准备阶段后会话失效仍写出文件
        RequestUtil.verifyCurrentSession();

        // 合并固定列与动态列表头，动态列统一采用单层标题
        List<List<String>> mergedHeads = new ArrayList<>(totalColumns);
        mergedHeads.addAll(fixedHeads);
        for (DynamicColumn dynamicColumn : safeDynamicColumns) {
            mergedHeads.add(List.of(dynamicColumn.title()));
        }

        // 逐行合并固定列单元格与动态列单元格
        int rowCount = fixedRows.size();
        List<List<Object>> mergedRows = new ArrayList<>(rowCount);
        for (int rowIndex = 0; rowIndex < rowCount; rowIndex++) {
            List<Object> mergedRow = new ArrayList<>(totalColumns);
            mergedRow.addAll(fixedRows.get(rowIndex));
            for (DynamicColumn dynamicColumn : safeDynamicColumns) {
                mergedRow.add(dynamicColumn.values().get(rowIndex));
            }
            mergedRows.add(mergedRow);
        }

        // 由文件名解析合法工作表名称，仅在全部校验通过后写入下载响应头
        String sheetName = resolveSheetName(fileName);
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        // 使用统一系统表头样式、自适应列宽与表头筛选区写出合并后的工作簿
        FastExcel.write(response.getOutputStream())
                .head(mergedHeads)
                .autoCloseStream(false)
                .registerWriteHandler(createSystemStyleStrategy())
                .registerWriteHandler(new SystemAutoWidthHandler())
                .registerWriteHandler(createAutoFilterSheetHandler(mergedHeads.size(), mergedRows.size()))
                .sheet(sheetName)
                .doWrite(mergedRows);
    }

    /**
     * 校验并规范化动态追加列清单。
     *
     * <p>执行流程：步骤一 -> 动态列列表为空时返回空集合 ->
     * 步骤二 -> 逐列校验对象非空、标题非空白及值列表非空 ->
     * 步骤三 -> 当导出数据非空时核验每列值数量与数据行数严格一致。</p>
     *
     * @param dynamicColumns 原始动态列清单
     * @param data           待导出业务数据集合
     * @return 校验通过的动态列列表
     */
    private static List<DynamicColumn> normalizeDynamicColumns(List<DynamicColumn> dynamicColumns, Collection<?> data) {
        if (dynamicColumns == null || dynamicColumns.isEmpty()) {
            return Collections.emptyList();
        }
        // 目标导出行数，用于核验每个动态列的单元格值列表长度严格对齐
        int expectedRows = data == null ? 0 : data.size();
        List<DynamicColumn> normalized = new ArrayList<>(dynamicColumns.size());
        for (DynamicColumn column : dynamicColumns) {
            if (column == null || column.title() == null || column.title().isBlank()) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "动态导出列标题不能为空");
                log.error("Excel动态追加列导出 - 动态列标题非法, columnCount: {}", dynamicColumns.size(), exception);
                throw exception;
            }
            if (column.values() == null) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "动态导出列数据不能为空");
                log.error("Excel动态追加列导出 - 动态列值列表为空, title: {}", column.title(), exception);
                throw exception;
            }
            if (expectedRows > 0 && column.values().size() != expectedRows) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "动态导出列行数与数据不一致");
                log.error("Excel动态追加列导出 - 动态列行数不匹配, title: {}", column.title(), exception);
                throw exception;
            }
            normalized.add(new DynamicColumn(column.title().trim(), column.values()));
        }
        return normalized;
    }

    /**
     * 为无可见固定列但存在动态列的导出场景构造等长空行骨架。
     *
     * <p>执行流程：步骤一 -> 数据为空时返回空列表 -> 步骤二 -> 按数据条数生成空行占位列表。</p>
     *
     * @param data 待导出数据集合
     * @return 与数据条数等长的空行占位列表
     */
    private static List<List<Object>> buildEmptyRows(Collection<?> data) {
        if (data == null || data.isEmpty()) {
            return Collections.emptyList();
        }
        List<List<Object>> rows = new ArrayList<>(data.size());
        for (int i = 0; i < data.size(); i++) {
            rows.add(Collections.emptyList());
        }
        return rows;
    }

    /**
     * 为未登记字段权限的普通模型按 {@code @ExcelProperty} 提取固定表头与单元格值。
     *
     * <p>执行流程：步骤一 -> 表头类为空时返回空表头与空行骨架 ->
     * 步骤二 -> 收集带 @ExcelProperty 的声明字段作为固定列 ->
     * 步骤三 -> 遍历导出数据通过反射读取各列值并封装返回。</p>
     *
     * @param head 普通导出表头模型类型
     * @param data 待导出业务数据集合
     * @return 提取后的固定表头与单元格数据
     */
    private static FieldAccess.FilteredExport extractPlainExport(Class<?> head, Collection<?> data) {
        if (head == null) {
            return new FieldAccess.FilteredExport(Collections.emptyList(), buildEmptyRows(data));
        }
        // 收集标注了 @ExcelProperty 的导出字段及其标题定义
        List<Field> exportFields = new ArrayList<>();
        List<List<String>> heads = new ArrayList<>();
        for (Field field : head.getDeclaredFields()) {
            ExcelProperty property = field.getAnnotation(ExcelProperty.class);
            if (property == null) {
                continue;
            }
            field.trySetAccessible();
            exportFields.add(field);
            heads.add(property.value().length > 0 ? Arrays.asList(property.value()) : List.of(field.getName()));
        }
        if (data == null || data.isEmpty()) {
            return new FieldAccess.FilteredExport(heads, Collections.emptyList());
        }
        // 按行读取普通导出模型的固定列字段值
        List<List<Object>> rows = new ArrayList<>(data.size());
        for (Object item : data) {
            List<Object> row = new ArrayList<>(exportFields.size());
            for (Field field : exportFields) {
                try {
                    row.add(item == null ? null : field.get(item));
                } catch (IllegalAccessException exception) {
                    log.error("Excel动态追加列导出 - 读取普通模型字段失败, field: {}", field.getName(), exception);
                    throw new IllegalStateException("读取导出字段失败：" + field.getName(), exception);
                }
            }
            rows.add(row);
        }
        return new FieldAccess.FilteredExport(heads, rows);
    }

    /**
     * 从导出文件名提取符合 Excel 规范的工作表页签名。
     *
     * <p>执行流程：步骤一 -> 文件名为空时返回默认页签名 ->
     * 步骤二 -> 剥离路径段与扩展名，清除 Excel 非法字符 ->
     * 步骤三 -> 超出 31 字符上限时截断，结果为空时回退默认页签名。</p>
     *
     * @param fileName 导出文件名
     * @return 合法的工作表页签名
     */
    private static String resolveSheetName(String fileName) {
        // 默认工作表名称，供文件名缺失或清洗后为空时回退。
        final String defaultSheetName = "导出数据";
        // Excel 工作表名称允许的最大字符长度。
        final int maxSheetNameLength = 31;
        if (fileName == null || fileName.isBlank()) {
            return defaultSheetName;
        }
        // 仅保留文件名末段并去掉最后一个点号起的扩展名。
        String baseName = fileName.trim().replace('\\', '/');
        int slashIndex = baseName.lastIndexOf('/');
        if (slashIndex >= 0) {
            baseName = baseName.substring(slashIndex + 1);
        }
        int dotIndex = baseName.lastIndexOf('.');
        if (dotIndex > 0) {
            baseName = baseName.substring(0, dotIndex);
        }
        // 移除 Excel 工作表名称禁止的 7 个特殊字符，并去除首尾空白。
        String sanitized = baseName.replaceAll("[:\\\\/?*\\[\\]]", "").trim();
        if (sanitized.isEmpty()) {
            return defaultSheetName;
        }
        return sanitized.length() > maxSheetNameLength ? sanitized.substring(0, maxSheetNameLength) : sanitized;
    }

    /**
     * 统一业务列表导出样式，列宽自适应并保留表头筛选与冻结；已登记受控表头自动裁剪列与筛选范围。
     *
     * <p>执行流程：步骤一 -> 若表头已接入字段权限则先复核会话、过滤可见列并校验非空数据 ->
     * 步骤二 -> 设置下载响应头并按可见列数配置筛选区 -> 步骤三 -> 应用系统样式与列宽自适应写出工作簿。</p>
     *
     * @param response  HTTP 响应对象
     * @param fileName  下载文件名
     * @param sheetName 工作表名称
     * @param head      表头模型类型
     * @param data      待导出数据集合
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportExcelWithAutoWidth(HttpServletResponse response, String fileName,
                                                String sheetName, Class<?> head, Collection<?> data) throws IOException {
        exportExcelWithAutoWidth(response, fileName, sheetName, head, data, null);
    }

    /** 动态列导出统一复核受控模型，禁止未登记表头降级输出所有列。 */
    private static FieldAccess.FilteredExport prepareSelectedExport(Class<?> head, Collection<?> data, List<String> columnKeys) {
        // 动态列导出必须绑定已登记的受控导出模型，禁止绕过字段权限直接按客户端列序导出。
        FieldAccess access = FieldAccess.current();
        if (access == null || head == null || !access.isRegistered(head)) {
            // 即使模型未登记也先复核当前会话，防止失效会话探测模型状态。
            RequestUtil.verifyCurrentSession();
            String headName = head == null ? "null" : head.getName();
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "导出表头未登记字段权限");
            log.error("Excel动态列导出 - 表头未登记受控模型, headType: {}", headName, exception);
            throw exception;
        }
        // 按请求列序执行会话复核、未知/重复列拦截、字段权限裁剪与空数据校验。
        return access.prepareExport(head, data, columnKeys);
    }

    /** 自适应列宽导出：先按受控列序裁剪，再设置响应头并写流；未指定列序沿用原表头。 */
    public static void exportExcelWithAutoWidth(HttpServletResponse response, String fileName,
                                                String sheetName, Class<?> head, Collection<?> data,
                                                List<String> columnKeys) throws IOException {
        FieldAccess.FilteredExport filtered = columnKeys == null ? prepareControlledExport(head, data)
                : prepareSelectedExport(head, data, columnKeys);
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        if (filtered != null) {
            // 筛选范围必须严格匹配裁剪后的实际可见列数与数据行数。
            int visibleColumnCount = filtered.heads().size();
            int rowCount = filtered.rows().size();
            FastExcel.write(response.getOutputStream())
                    .head(filtered.heads())
                    .autoCloseStream(false)
                    .registerWriteHandler(createSystemStyleStrategy())
                    .registerWriteHandler(new SystemAutoWidthHandler())
                    .registerWriteHandler(createAutoFilterSheetHandler(visibleColumnCount, rowCount))
                    .sheet(sheetName)
                    .doWrite(filtered.rows());
            return;
        }
        int columnCount = (int) Arrays.stream(head.getDeclaredFields())
                .filter(field -> field.isAnnotationPresent(ExcelProperty.class)).count();
        int rowCount = data == null ? 0 : data.size();
        FastExcel.write(response.getOutputStream(), head)
                .autoCloseStream(false)
                .registerWriteHandler(createSystemStyleStrategy())
                .registerWriteHandler(new SystemAutoWidthHandler())
                .registerWriteHandler(createAutoFilterSheetHandler(columnCount, rowCount))
                .sheet(sheetName)
                .doWrite(data);
    }

    /**
     * 通用单 sheet 水印导出；已登记受控表头会在开流前复核会话并按查看权限裁剪列与单元格。
     *
     * <p>执行流程：步骤一 -> 若表头已接入字段权限则先复核会话、过滤可见列并校验非空数据 ->
     * 步骤二 -> 设置下载响应头并准备水印 -> 步骤三 -> 在内存模式写出带水印工作簿。</p>
     *
     * @param response        HTTP 响应对象
     * @param fileName        下载文件名
     * @param sheetName       工作表名称
     * @param head            表头模型类型
     * @param data            待导出数据集合
     * @param watermarkString 水印文本
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportExcelWithWatermark(HttpServletResponse response, String fileName, String sheetName, Class head, Collection<?> data, String watermarkString) throws IOException {
        // 已登记受控表头在设置下载头与绘制水印前先完成会话复核与列值过滤。
        FieldAccess.FilteredExport filtered = prepareControlledExport(head, data);
        // 设置下载消息头
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        // 水印
        Watermark watermark = new Watermark(watermarkString);
        if (filtered != null) {
            // 受控导出使用过滤后的动态表头和单元格，保留内存模式水印绘制能力。
            FastExcel.write(response.getOutputStream())
                    .head(filtered.heads())
                    .inMemory(true)
                    .sheet(sheetName)
                    .registerWriteHandler(new CustomWaterMarkHandler(watermark))
                    .doWrite(filtered.rows());
            return;
        }
        // 一定要inMemory
        FastExcel.write(response.getOutputStream(), head)
                .inMemory(true)
                .sheet(sheetName)
                .registerWriteHandler(new CustomWaterMarkHandler(watermark))
                .doWrite(data);
    }

    /**
     * 带水印并按内容自适应列宽的系统样式导出；已登记受控表头会在开流前复核会话并裁剪列与单元格。
     *
     * <p>执行流程：步骤一 -> 若表头已接入字段权限则先复核会话、过滤可见列并校验非空数据 ->
     * 步骤二 -> 设置下载响应头并构造水印 -> 步骤三 -> 组合系统样式、列宽自适应与水印写出工作簿。</p>
     *
     * @param response        HTTP 响应对象
     * @param fileName        下载文件名
     * @param sheetName       工作表名称
     * @param head            表头模型类型
     * @param data            待导出数据集合
     * @param watermarkString 水印文本
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportExcelWithWatermarkAndAutoWidth(HttpServletResponse response, String fileName,
                                                             String sheetName, Class head, Collection<?> data,
                                                             String watermarkString) throws IOException {
        // 已登记受控表头在开流前完成会话复核、可见列过滤与空数据校验。
        FieldAccess.FilteredExport filtered = prepareControlledExport(head, data);
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        Watermark watermark = new Watermark(watermarkString);
        if (filtered != null) {
            // 受控导出仅向工作簿写入可见列及对应单元格，保持原样式、自适应列宽与水印。
            FastExcel.write(response.getOutputStream())
                    .head(filtered.heads())
                    .inMemory(true)
                    .sheet(sheetName)
                    .registerWriteHandler(createSystemStyleStrategy())
                    .registerWriteHandler(new SystemAutoWidthHandler())
                    .registerWriteHandler(new CustomWaterMarkHandler(watermark))
                    .doWrite(filtered.rows());
            return;
        }
        FastExcel.write(response.getOutputStream(), head)
                .inMemory(true)
                .sheet(sheetName)
                .registerWriteHandler(createSystemStyleStrategy())
                .registerWriteHandler(new SystemAutoWidthHandler())
                .registerWriteHandler(new CustomWaterMarkHandler(watermark))
                .doWrite(data);
    }

    /**
     * 对已接入字段权限的导出表头执行会话复核、可见列过滤与空数据检查。
     *
     * <p>执行流程：步骤一 -> 获取当前生效的字段权限注册表 ->
     * 步骤二 -> 若未启用注册表或表头未登记则返回 null，否则委托 FieldAccess.prepareExport 裁剪表头与单元格。</p>
     *
     * @param head 导出表头类型
     * @param data 待导出业务数据集合
     * @return 受控表头对应的过滤结果；未登记表头返回 {@code null}
     */
    private static FieldAccess.FilteredExport prepareControlledExport(Class<?> head, Collection<?> data) {
        FieldAccess access = FieldAccess.current();
        // 已声明受控的表头缺少注册时，禁止降级成普通导出。
        if (head != null && head.isAnnotationPresent(FieldResource.class) && (access == null || !access.isRegistered(head))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "导出字段授权未配置");
        }
        if (access == null || head == null) {
            return null;
        }
        return access.prepareExport(head, data);
    }

    /**
     * 创建冻结首行、固定默认行高并按列数设置自动筛选区的工作表处理器。
     *
     * <p>执行流程：步骤一 -> 在工作表创建后冻结表头行并设置行高 ->
     * 步骤二 -> 列数大于零时按实际列数和数据行数开启自动筛选。</p>
     *
     * @param columnCount 实际导出的总列数
     * @param rowCount    实际导出的数据行数
     * @return FastExcel 工作表写处理器
     */
    private static SheetWriteHandler createAutoFilterSheetHandler(int columnCount, int rowCount) {
        return new SheetWriteHandler() {
            @Override
            public void afterSheetCreate(WriteWorkbookHolder workbook, WriteSheetHolder holder) {
                Sheet sheet = holder.getSheet();
                sheet.createFreezePane(0, 1);
                sheet.setDefaultRowHeightInPoints(22);
                if (columnCount > 0) {
                    sheet.setAutoFilter(new CellRangeAddress(0, rowCount, 0, columnCount - 1));
                }
            }
        };
    }

    /** 统一系统导出的表头和正文样式。 */
    private static HorizontalCellStyleStrategy createSystemStyleStrategy() {
        WriteFont headFont = new WriteFont();
        headFont.setFontName("Microsoft YaHei");
        headFont.setFontHeightInPoints((short) 11);
        headFont.setBold(Boolean.TRUE);

        WriteCellStyle headStyle = new WriteCellStyle();
        headStyle.setWriteFont(headFont);
        headStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
        headStyle.setFillPatternType(FillPatternType.SOLID_FOREGROUND);
        headStyle.setHorizontalAlignment(HorizontalAlignment.CENTER);
        headStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        WriteFont contentFont = new WriteFont();
        contentFont.setFontName("Microsoft YaHei");
        contentFont.setFontHeightInPoints((short) 11);
        WriteCellStyle contentStyle = new WriteCellStyle();
        contentStyle.setWriteFont(contentFont);
        contentStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        return new HorizontalCellStyleStrategy(headStyle, contentStyle);
    }

    /** 按实际内容计算列宽，并将表头调整为系统浅蓝色。 */
    private static class SystemAutoWidthHandler implements CellWriteHandler {
        private static final int MAX_COLUMN_WIDTH = 60;

        @Override
        public void afterCellDispose(CellWriteHandlerContext context) {
            if (Boolean.TRUE.equals(context.getHead()) && context.getCell().getCellStyle() instanceof XSSFCellStyle style) {
                style.setFillForegroundColor(new XSSFColor(new Color(230, 244, 255), new DefaultIndexedColorMap()));
                style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            if (Boolean.TRUE.equals(context.getHead()))
                context.getCell().getRow().setHeightInPoints(28);
            Object originalValue = context.getOriginalValue();
            String text = originalValue == null ? context.getCell().toString() : String.valueOf(originalValue);
            int displayLength = text.codePoints().map(codePoint -> codePoint > 255 ? 2 : 1).sum();
            int targetWidth = Math.min(MAX_COLUMN_WIDTH, Math.max(8, displayLength + 4)) * 256;
            Sheet sheet = context.getWriteSheetHolder().getSheet();
            if (targetWidth > sheet.getColumnWidth(context.getColumnIndex())) {
                sheet.setColumnWidth(context.getColumnIndex(), targetWidth);
            }
        }
    }


    @Slf4j
    private static class CustomWaterMarkHandler implements SheetWriteHandler {

        private final Watermark watermark;

        public CustomWaterMarkHandler(Watermark watermark) {
            this.watermark = watermark;
        }

        @Override
        public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
            BufferedImage bufferedImage = createWatermarkImage();
            XSSFWorkbook workbook = (XSSFWorkbook) writeSheetHolder.getParentWriteWorkbookHolder().getWorkbook();
            try {
                // 添加水印的具体操作
                addWatermarkToSheet(workbook, bufferedImage);
            } catch (Exception e) {
                log.error("添加水印出错:", e);
            }

        }

        /**
         * 创建水印图片
         *
         * @return
         */
        private BufferedImage createWatermarkImage() {
            // 获取水印相关参数
            Font font = watermark.getFont();
            int width = watermark.getWidth();
            int height = watermark.getHeight();
            Color color = watermark.getColor();
            String text = watermark.getContent();

            // 创建带有透明背景的 BufferedImage
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();

            // 设置画笔字体、平滑、颜色
            g.setFont(font);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(color);

            // 计算水印位置和角度
            int y = watermark.getYAxis();
            int x = watermark.getXAxis();
            AffineTransform transform = AffineTransform.getRotateInstance(Math.toRadians(-watermark.getAngle()), 0, y);
            g.setTransform(transform);
            // 绘制水印文字
            g.drawString(text, x, y);

            // 释放资源
            g.dispose();

            return image;
        }

        private void addWatermarkToSheet(XSSFWorkbook workbook, BufferedImage watermarkImage) {
            try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
                ImageIO.write(watermarkImage, "png", os);
                int pictureIdx = workbook.addPicture(os.toByteArray(), XSSFWorkbook.PICTURE_TYPE_PNG);
                XSSFPictureData pictureData = workbook.getAllPictures().get(pictureIdx);
                for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                    // 获取每个Sheet表
                    XSSFSheet sheet = workbook.getSheetAt(i);
                    PackagePartName ppn = pictureData.getPackagePart().getPartName();
                    String relType = XSSFRelation.IMAGES.getRelation();
                    PackageRelationship pr = sheet.getPackagePart().addRelationship(ppn, TargetMode.INTERNAL, relType, null);
                    sheet.getCTWorksheet().addNewPicture().setId(pr.getId());
                }
            } catch (Exception e) {
                // 处理ImageIO.write可能抛出的异常
                log.error("添加水印图片时发生错误", e);
            }
        }
    }

    @Data
    private static class Watermark {

        public Watermark(String content) {
            this.content = content;
            init();
        }

        public Watermark(String content, Color color, Font font, double angle) {
            this.content = content;
            this.color = color;
            this.font = font;
            this.angle = angle;
            init();
        }

        /**
         * 根据水印内容长度自适应水印图片大小，简单的三角函数
         */
        private void init() {
            FontMetrics fontMetrics = new JLabel().getFontMetrics(this.font);
            int stringWidth = fontMetrics.stringWidth(this.content);
            int charWidth = fontMetrics.charWidth('A');
            this.width = (int) Math.abs(stringWidth * Math.cos(Math.toRadians(this.angle))) + 5 * charWidth;
            this.height = (int) Math.abs(stringWidth * Math.sin(Math.toRadians(this.angle))) + 5 * charWidth;
            this.yAxis = this.height;
            this.xAxis = charWidth;
        }

        /**
         * 水印内容
         */
        private String content;

        /**
         * 画笔颜色
         */
        private Color color = new Color(239,239,239);

        /**
         * 字体样式
         */
        private Font font = new Font("Microsoft YaHei", Font.BOLD, 26);

        /**
         * 水印宽度
         */
        private int width;

        /**
         * 水印高度
         */
        private int height;

        /**
         * 倾斜角度，非弧度制
         */
        private double angle = 25;

        /**
         * 字体的y轴位置
         */
        private int yAxis = 50;

        /**
         * 字体的X轴位置
         */
        private int xAxis;

        /**
         * 水平倾斜度
         */
        private double shearX = 0.1;

        /**
         * 垂直倾斜度
         */
        private double shearY = -0.26;
    }

    /**
     * 输出固定模板的多工作表文件，先完整生成再设置响应，避免业务错误成为损坏文件。
     * 执行流程：步骤一 -> 构建完整文件 -> 步骤二 -> 复用下载头 -> 步骤三 -> 写入响应流。
     * @param response 下载响应
     * @param fileName 带扩展名的文件名
     * @param templatePath 固定类路径模板
     * @param sheets 各表的文本及样式填充数据
     * @throws IOException 模板或响应读写失败
     */
    public static void exportTemplate(HttpServletResponse response, String fileName, String templatePath,
                                      List<ExcelTemplateSheetBO> sheets) throws IOException {
        // 文件在设置下载响应前完整生成，校验及IO失败继续沿用统一错误链。
        byte[] bytes = buildTemplateWorkbook(templatePath, sheets);
        // 沿用统一文件名及Content-Disposition约定。
        ResponseUtil.setDownloadFileHeader(response, fileName, null);
        // 明确XLSX媒体类型，供下载拦截器区分JSON业务错误。
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        // 不主动关闭容器管理的响应流。
        response.getOutputStream().write(bytes);
    }

    /**
     * 从固定模板复制工作表，仅写文本，保留可编辑单元格及打印版式。
     * 执行流程：步骤一 -> 打开模板 -> 步骤二 -> 克隆各表并写值 ->
     * 步骤三 -> 移除源模板并输出字节；缺模板、空工作表或非法坐标立即失败。
     * @param templatePath 固定类路径模板
     * @param sheets 按输出顺序排列的文本模型
     * @return 完整XLSX字节
     * @throws IOException 模板不存在或文件生成失败
     */
    public static byte[] buildTemplateWorkbook(String templatePath, List<ExcelTemplateSheetBO> sheets) throws IOException {
        if (sheets == null || sheets.isEmpty()) {
            // 空内容不得返回伪成功文件。
            throw templateFailure("导出工作表不能为空");
        }
        // 模板由服务端常量指定，不允许客户端路径注入。
        try (InputStream input = ExcelUtil.class.getResourceAsStream(templatePath)) {
            if (input == null) {
                throw templateFailure("导出模板不存在");
            }
            // 每次请求独立工作簿，避免并发导出覆盖单元格。
            try (XSSFWorkbook workbook = new XSSFWorkbook(input); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                // 仅克隆首张固定模板；模板不包含业务数据。
                XSSFSheet source = workbook.getSheetAt(0);
                // 克隆工作表不会自动复制所有工作簿级打印名称，显式保留范围。
                String printArea = workbook.getPrintArea(0);
                // 灰底按源样式复用，避免31列逐格创建大量样式。
                Map<Short, CellStyle> disabledStyles = new HashMap<>();
                for (ExcelTemplateSheetBO data : sheets) {
                    // 克隆保留合并格、列宽、行高及边框。
                    XSSFSheet sheet = workbook.cloneSheet(0, data.getName());
                    if (printArea != null) {
                        // 单模板打印区域采用固定连续范围，无动态外部引用。
                        workbook.setPrintArea(workbook.getSheetIndex(sheet), printArea.substring(printArea.indexOf('!') + 1));
                    }
                    // 模板有重复标题时一并保留；单页模板为空时不追加标题。
                    sheet.setRepeatingRows(source.getRepeatingRows());
                    if (source.getCTWorksheet().isSetPageSetup()) {
                        // POI克隆会清除pageSetup，恢复模板纸张、方向及单页缩放，防止导出后打印失真。
                        CTPageSetup pageSetup = (CTPageSetup) source.getCTWorksheet().getPageSetup().copy();
                        if (pageSetup.isSetId()) {
                            // 不携带源工作表的本地打印机关系，避免引用未克隆的设备设置。
                            pageSetup.unsetId();
                        }
                        // 使用独立副本恢复当前月份，不修改源模板及其他月份。
                        sheet.getCTWorksheet().setPageSetup(pageSetup);
                    }
                    for (ExcelTemplateCellBO value : data.getCells()) {
                        // 坐标必须指向现有模板单元格，禁止错位扩展报表。
                        Row row = sheet.getRow(value.getRow());
                        // 仅填充已定义的位置，保护标准表结构。
                        Cell cell = row == null ? null : row.getCell(value.getColumn());
                        if (cell == null) {
                            throw templateFailure("导出单元格不在模板范围内");
                        }
                        // 清除潜在公式后按字符串写入，姓名等外部文本不会被执行。
                        cell.setBlank();
                        cell.setCellValue(value.getText());
                        if (value.isDisabled()) {
                            // 通过源样式编号缓存禁用样式，保留原边框和字体。
                            short styleIndex = cell.getCellStyle().getIndex();
                            // 同源样式共用一个灰底副本。
                            CellStyle disabled = disabledStyles.get(styleIndex);
                            if (disabled == null) {
                                // 克隆再修改，避免普通有效日期同时变灰。
                                disabled = workbook.createCellStyle();
                                disabled.cloneStyleFrom(cell.getCellStyle());
                                disabled.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
                                disabled.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                                disabledStyles.put(styleIndex, disabled);
                            }
                            // 无效日期已由业务写入不可填写斜线。
                            cell.setCellStyle(disabled);
                        }
                    }
                }
                // 删除无业务值的源模板，只保留各自然月工作表。
                workbook.removeSheetAt(0);
                // 首月作为打开文件时默认选中的工作表。
                workbook.setActiveSheet(0);
                // 完整序列化后才能交给响应流。
                workbook.write(output);
                return output.toByteArray();
            }
        }
    }

    /**
     * 构造模板失败异常，日志不包含任何业务单元格。
     * 执行流程：步骤一 -> 构造IO异常 -> 步骤二 -> 记录模板失败类型并返回。
     * @param message 不含敏感数据的失败说明
     * @return 模板异常
     */
    private static IOException templateFailure(String message) {
        // 只保存固定错误描述，不包含身份证或文件二进制。
        IOException exception = new IOException(message);
        // 公共工具不直接调用错误日志DAO，继续传播给统一异常链。
        log.error("模板导出 - 生成失败, reason: {}", message, exception);
        return exception;
    }
}
