package com.diluxue.diplus.base.module.support.excelimport.service;

import cn.idev.excel.FastExcel;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.enums.ReadDefaultReturnEnum;
import cn.idev.excel.event.AnalysisEventListener;
import cn.idev.excel.metadata.data.ReadCellData;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelValidVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import jakarta.validation.Validator;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.metadata.BeanDescriptor;
import jakarta.validation.metadata.PropertyDescriptor;
import jakarta.validation.metadata.ConstraintDescriptor;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;

import java.io.IOException;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 文件和 JSON 共用的整批导入编排，不持有跨请求数据或业务表依赖。
 *
 * @author Codex
 * @since 2026/09/17
 */
@Slf4j
public abstract class AbstractExcelImporter<T, P> {
    /**
     * 首次及再次提交共用的有效行数上限。
     */
    public static final int MAX_ROWS = 1000;
    /**
     * 单文件上限，单位字节。
     */
    public static final long MAX_FILE_BYTES = 10L * 1024 * 1024;
    /**
     * 框架 Validator 逐行收集所有约束。
     */
    private final Validator validator;

    /**
     * 注入逐行约束校验器。执行流程：检查依赖非空 -> 保留无请求状态的校验器。
     *
     * @param validator Jakarta 校验器
     */
    protected AbstractExcelImporter(Validator validator) {
        // 依赖缺失属于内部配置失败，禁止延迟到文件解析时才暴露。
        this.validator = Objects.requireNonNull(validator, "导入校验器不能为空");
    }

    /**
     * @return 可实例化且模板属性可写的字符串 DTO 类型；非法配置中止导入
     */
    protected abstract Class<T> inputType();

    /**
     * @return 按模板顺序声明的列；字段和标题不得重复，约束由父类确定
     */
    protected abstract List<ExcelImportTemplateColumnBO> columns();

    /**
     * 无写入地校验整批业务并转换。
     *
     * @param rows   保留原始值和行号的全部输入
     * @param errors 本轮可修正错误集合
     * @return 无错误时与输入等量且不含空元素的保存对象
     * @throws RuntimeException 无法作为行错误处理的系统失败继续传播
     */
    protected abstract List<P> validateAndConvert(List<ExcelImportRowDTO<T>> rows, ExcelImportErrors errors);

    /**
     * 通过另一个 Spring Bean 的事务代理一次保存整批。
     *
     * @param prepared 已校验转换的全部对象
     * @throws RuntimeException 写入异常必须继续传播，不得逐行提交或吞掉异常
     */
    protected abstract void save(List<P> prepared);

    /**
     * 默认访问检查。执行流程：无额外限制时直接返回；业务按需覆盖授权。
     *
     * @throws RuntimeException 业务覆盖方法可抛授权异常
     */
    protected void checkAccess() {
        // 默认公共导入器不推断业务权限边界。
    }

    /**
     * 默认文件名。执行流程：返回带后缀的公共名称。 @return 模板附件名称
     */
    protected String templateFileName() {
        return "导入模板.xlsx";
    }

    /**
     * 默认补充说明。执行流程：返回空列表，由业务按需增加。 @return 业务专属填写说明
     */
    protected List<String> templateInstructions() {
        // 空集合不增加与公共规则重复的说明。
        return List.of();
    }

    /**
     * 下载模板。执行流程：校验访问 -> 检查列配置并派生 DTO 约束 -> 生成说明 -> 输出工作簿。
     *
     * @param response 下载响应
     * @throws IOException 下载流不可写时传播
     */
    public final void downloadTemplate(HttpServletResponse response) throws IOException {
        // 模板下载与两个写入入口遵循相同授权钩子。
        checkAccess();
        // 本次模板的局部列副本同时供说明与工作簿规则使用。
        List<ExcelImportTemplateColumnBO> snapshot = checkedColumns();
        // 公共说明的容量限制与导入检查引用同一常量。
        List<String> instructions = new ArrayList<>(List.of(
                "仅填写第一张工作表；不得修改表头。从第2行连续填写，最多" + MAX_ROWS
                        + "条有效数据，文件不超过" + MAX_FILE_BYTES / 1024 / 1024 + " MB。",
                "任一行错误整批不保存，修正后须重新提交全部行。",
                "所有输入列使用文本格式，禁止公式。Excel 提示只辅助填写，最终以服务端校验为准。"));
        // 每列说明直接派生自与表头、下拉和错误排序一致的定义。
        snapshot.forEach(column -> instructions.add(column.getTitle() + "：" + column.description()
                + (column.getOptions().isEmpty() ? "" : "；可选值：" + String.join("、", column.getOptions()))));
        // 追加业务专属语义，公共父类不感知具体实体或状态。
        instructions.addAll(templateInstructions());
        // 仅记录配置列数，不携带敏感输入。
        log.info("公共 Excel 导入 - 下载模板, columnCount: {}", snapshot.size());
        // 渲染工具仅接收容量参数，不依赖导入器常量。
        ExcelUtil.exportImportTemplate(response, templateFileName(), snapshot, instructions, MAX_ROWS);
    }

    /**
     * 校验并复制单一列配置。执行流程：实例化 DTO -> 检查字段和标题唯一且字段可写 ->
     * 读取实际约束 -> 复制选项和列；非法配置抛内部异常，不进入上传错误处理。
     *
     * @return 当前入口独享的不可变有序列列表
     * @throws IllegalStateException 输入类型或列配置不合法
     */
    private List<ExcelImportTemplateColumnBO> checkedColumns() {
        // 类型只用于检查 DTO 构造与字符串属性，不写入请求数据。
        Class<T> type = inputType();
        // 业务原始声明不直接交给监听器，防止跨请求可变状态串用。
        List<ExcelImportTemplateColumnBO> declared = columns();
        if (type == null || declared == null || declared.isEmpty()) {
            // 空类型或空列无法构成可导入模板。
            throw misconfigured("导入类型和列定义不能为空");
        }
        // 构造失败必须在文件解析的异常转换边界之外发现。
        BeanWrapper wrapper;
        try {
            // 真实实例化确保无参构造可用，而不只检查反射签名。
            wrapper = new BeanWrapperImpl(type);
        } catch (RuntimeException exception) {
            // 不打印构造异常详情，避免意外携带业务内部数据。
            throw misconfigured("导入输入类型不可实例化");
        }
        // 元数据与逐行 Validator 使用相同来源，兼容字段和 getter 上的注解。
        BeanDescriptor descriptor = validator.getConstraintsForClass(type);
        // 字段唯一性保障赋值和错误归属不会被后一列覆盖。
        Set<String> fields = new HashSet<>();
        // 表头唯一性避免上传列产生歧义。
        Set<String> titles = new HashSet<>();
        // 只向本入口返回完整的约束副本。
        List<ExcelImportTemplateColumnBO> snapshot = new ArrayList<>();
        // 逐列检查的范围由业务声明限定，不暴露其它实体属性。
        for (ExcelImportTemplateColumnBO column : declared) {
            if (column == null || column.getFieldName() == null || column.getFieldName().isBlank()
                    || column.getTitle() == null || column.getTitle().isBlank()
                    || !fields.add(column.getFieldName()) || !titles.add(column.getTitle())) {
                // 配置提示不包含用户行，保持内部错误与业务错误分离。
                throw misconfigured("导入字段和标题必须非空且唯一");
            }
            if (!wrapper.isWritableProperty(column.getFieldName())
                    || wrapper.getPropertyType(column.getFieldName()) != String.class
                    || column.getFieldName().contains(".") || column.getFieldName().contains("[")) {
                // 只允许 DTO 的直接字符串属性，拒绝嵌套写入路径。
                throw misconfigured("导入字段必须存在且为可写字符串属性");
            }
            // 无约束属性使用默认选填和不限长语义。
            PropertyDescriptor property = descriptor.getConstraintsForProperty(column.getFieldName());
            // 必填只接受实际 NotBlank 约束，不信任业务传入标记。
            boolean required = false;
            // 多个长度约束取最严格上限，与逐行同时校验一致。
            Integer maxLength = null;
            if (property != null) {
                // 仅翻译当前实际使用的两种约束，不扩展通用注解框架。
                for (ConstraintDescriptor<?> constraint : property.getConstraintDescriptors()) {
                    if (constraint.getAnnotation() instanceof NotBlank) {
                        required = true;
                    } else if (constraint.getAnnotation() instanceof Size size) {
                        // 同一属性的多个约束都需要满足，因此取较小上限。
                        maxLength = maxLength == null ? size.max() : Math.min(maxLength, size.max());
                    }
                }
            }
            // 缺省选项归一为空集合，复制后不再受业务列表修改影响。
            List<String> options = column.getOptions() == null ? List.of() : List.copyOf(column.getOptions());
            // 约束字段由父类覆盖，其余业务语义原样保留。
            snapshot.add(ExcelImportTemplateColumnBO.builder().fieldName(column.getFieldName())
                    .title(column.getTitle()).legacyTitle(column.getLegacyTitle()).required(required).maxLength(maxLength)
                    .formatDescription(column.getFormatDescription()).options(options).build());
        }
        // 不可变列表确保一个入口内所有阶段看到相同顺序。
        return List.copyOf(snapshot);
    }

    /**
     * 内部配置失败。执行流程：记录固定原因 -> 构造系统异常。 @param message 固定配置原因 @return 内部异常
     */
    private static IllegalStateException misconfigured(String message) {
        // 只允许固定配置提示，不拼接原始行值。
        log.error("公共 Excel 导入 - 配置错误, reason: {}", message);
        return new IllegalStateException(message);
    }

    /**
     * 文件入口。执行流程：限制文件 -> 解析首表及固定表头 -> 合并行错误 -> 整批校验保存。
     *
     * @param file 原始文件
     * @return 全量校验结果
     * @throws BusinessException 文件格式或结构非法
     */
    public final ExcelImportResultVO<T> importExcel(MultipartFile file) {
        // 所有入口先授权，再验证服务端定义，避免配置问题被归类为上传错误。
        checkAccess();
        // 当前请求独享已校验的有序列副本。
        List<ExcelImportTemplateColumnBO> snapshot = checkedColumns();
        // 文件层错误不得伪装成行级结果。
        if (file == null || file.isEmpty() || file.getSize() > MAX_FILE_BYTES) {
            throw rejected("文件不能为空且不得超过 " + MAX_FILE_BYTES / 1024 / 1024 + " MB");
        }
        // 仅放行项目约定的两种 Excel 扩展名，实际格式仍由解析器校验。
        String name = file.getOriginalFilename();
        if (name == null || !(name.toLowerCase(Locale.ROOT).endsWith(".xls")
                || name.toLowerCase(Locale.ROOT).endsWith(".xlsx"))) {
            throw rejected("仅支持 .xls 和 .xlsx 文件");
        }
        // 解析错误与后续业务错误共享同一轮集合。
        ExcelImportErrors errors = new ExcelImportErrors(snapshot.stream().map(ExcelImportTemplateColumnBO::getFieldName).toList());
        // 监听器只保存不超过上限的有效行。
        ImportListener<T> listener = new ImportListener<>(inputType(), snapshot, errors, legacyColumnCounts());
        // 输入流在读取结束后关闭，业务保存在解析成功后单独调用。
        try (InputStream input = file.getInputStream()) {
            // 无缓存值的公式会被 FastExcel 判为空行，因此必须由监听器统一判断真正空行。
            // 关闭自动裁剪，保留用户原值；标准化交由业务校验完成。
            FastExcel.read(input, listener).headRowNumber(0).ignoreEmptyRow(false).autoTrim(false)
                    .readDefaultReturn(ReadDefaultReturnEnum.READ_CELL_DATA).sheet(0).doRead();
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            // 不记录解析异常文本，其中可能含原始敏感单元格。
            log.error("公共 Excel 导入 - 文件解析失败, exceptionType: {}", exception.getClass().getSimpleName());
            throw new BusinessException("文件损坏或格式不正确，请重新下载模板填写");
        }
        // 与 JSON 入口汇合，任何错误行均禁止调用保存。
        return execute(listener.rows, errors);
    }

    /**
     * 全量修正入口。执行流程：创建新错误集合 -> 校验请求结构 -> 全量重算并保存。
     *
     * @param request 仅行号与原始字段
     * @return 不使用客户端旧校验结论的全量结果
     */
    public final ExcelImportResultVO<T> importRows(ExcelImportRequestDTO<T> request) {
        // 修正入口重新检查授权和列配置，不复用上一请求状态。
        checkAccess();
        // 列快照决定本轮错误顺序。
        List<ExcelImportTemplateColumnBO> snapshot = checkedColumns();
        // 空请求在业务校验之前拒绝。
        if (request == null) {
            throw rejected("导入数据不能为空");
        }
        // 新轮次不复用旧错误或保存对象。
        return execute(request.getRows(), new ExcelImportErrors(snapshot.stream().map(ExcelImportTemplateColumnBO::getFieldName).toList()));
    }

    /**
     * 公共编排。执行流程：结构限制 -> 整批标准化与业务校验转换 -> 逐行 Jakarta 校验 ->
     * 有错时返回全部行；无错时一次事务保存 -> 返回统计。
     *
     * @param rows   全量原始输入
     * @param errors 当前请求错误集合
     * @return 全部行及整批统计
     * @throws RuntimeException 结构、转换不变量或保存失败向上传播
     */
    private ExcelImportResultVO<T> execute(List<ExcelImportRowDTO<T>> rows, ExcelImportErrors errors) {
        // 文件和 JSON 无差别执行结构、数量和行号校验。
        checkRows(rows);
        // 只记录数量，避免姓名、证件和联系电话进入日志。
        log.info("公共 Excel 导入 - 整批校验开始, rowCount: {}", rows.size());
        // 业务层可批量查询关联数据，但本阶段不得写库。
        List<P> prepared = validateAndConvert(rows, errors);
        // 在业务标准化之后收集所有字段约束，不因首个违规中止整批处理。
        rows.forEach(row -> validator.validate(row.getData()).forEach(violation ->
                errors.add(row.getRowNumber(), violation.getPropertyPath().toString(), violation.getMessage())));
        // 输出包含所有行，并保留原始 DTO 供前端编辑。
        List<ExcelValidVO<T>> resultRows = new ArrayList<>();
        // 未通过的行数按行累计，不能按原因条数统计。
        int invalid = 0;
        for (ExcelImportRowDTO<T> row : rows) {
            // 行结果每轮重新构造，不接受客户端 valid 等字段。
            ExcelValidVO<T> resultRow = new ExcelValidVO<>();
            // 同一行的字段和业务错误按模板排序后统一返回。
            List<String> reasons = errors.reasons(row.getRowNumber());
            // 原行号与原数据构成前端跨页编辑的稳定标识。
            resultRow.setRowNumber(row.getRowNumber());
            // 保留输入 DTO 原文，避免转换对象替换可编辑值。
            resultRow.setData(row.getData());
            // 写入当前行按列顺序去重的全部错误。
            resultRow.setValidationFailureReasons(reasons);
            // 字段级结论用于前端限制编辑，不从错误文案反推字段。
            resultRow.setInvalidFields(errors.invalidFields(row.getRowNumber()));
            // 由错误集合确定本行是否通过。
            resultRow.setValid(reasons.isEmpty());
            // 汇总完整结果，不仅保留错误行。
            resultRows.add(resultRow);
            if (!reasons.isEmpty()) {
                invalid++;
            }
        }
        if (invalid == 0) {
            // 转换对象缺失是实现错误，不能返回保存成功。
            if (prepared == null || prepared.size() != rows.size() || prepared.stream().anyMatch(Objects::isNull)) {
                throw misconfigured("导入转换结果不完整");
            }
            // 业务定义必须委托 Spring 事务代理，任何异常继续向上抛出。
            save(prepared);
        }
        // 汇总结果只在保存正常结束后标记成功。
        ExcelImportResultVO<T> result = new ExcelImportResultVO<>();
        // 只有保存正常返回才能标记整批成功。
        result.setStatus(invalid == 0 ? ExcelImportStatusEnum.SUCCESS : ExcelImportStatusEnum.VALIDATION_FAILED);
        // 统计本轮参与校验的全部有效行。
        result.setTotalCount(rows.size());
        // 正确行数排除存在任一错误的行。
        result.setValidCount(rows.size() - invalid);
        // 错误计数按行累计而非按原因条数。
        result.setInvalidCount(invalid);
        // 错误批次固定零保存，成功批次等于全部输入。
        result.setSavedCount(invalid == 0 ? rows.size() : 0);
        // 返回全部原始行供全量修正提交。
        result.setRows(resultRows);
        // 数量日志保留审计定位能力，不含全量输入。
        log.info("公共 Excel 导入 - 整批处理结束, savedCount: {}", result.getSavedCount());
        return result;
    }

    /**
     * 结构校验。执行流程：检查非空及数量 -> 检查每行数据及正整数唯一行号。
     *
     * @param rows 当前请求全量行
     * @throws BusinessException 结构不合法时拒绝
     */
    private void checkRows(List<? extends ExcelImportRowDTO<?>> rows) {
        if (rows == null || rows.isEmpty() || rows.size() > MAX_ROWS) {
            throw rejected("有效数据须为 1 至 " + MAX_ROWS + " 行");
        }
        // 当前请求已出现的行号，阻止前端重复行覆盖。
        Set<Integer> numbers = new HashSet<>();
        for (ExcelImportRowDTO<?> row : rows) {
            if (row == null || row.getRowNumber() == null || row.getRowNumber() <= 0
                    || row.getData() == null || !numbers.add(row.getRowNumber())) {
                throw rejected("行数据不能为空，行号须为不重复的正整数");
            }
        }
    }

    /**
     * 安全拒绝。执行流程：记录不含原数据的原因 -> 构造统一业务异常。
     *
     * @param message 固定结构错误提示
     * @return 统一业务异常
     */
    private static BusinessException rejected(String message) {
        // 这里只能传固定结构提示，禁止拼接用户单元格。
        log.error("公共 Excel 导入 - 请求拒绝, reason: {}", message);
        return new BusinessException(message);
    }

    /**
     * 首工作表原始行监听器，避免默认实体转换遇到坏日期直接中断。
     *
     * @author Codex
     * @since 2026/09/17
     */
    private static class ImportListener<T> extends AnalysisEventListener<Map<Integer, ReadCellData<?>>> {
        /**
         * 业务字段与表头定义。
         */
        private final Class<T> inputType;
        /**
         * 当前请求的已校验列快照。
         */
        private List<ExcelImportTemplateColumnBO> columns;
        private final java.util.Set<Integer> legacyCounts;
        /**
         * 本轮公式及单元格错误。
         */
        private final ExcelImportErrors errors;
        /**
         * 原 Excel 行号及全量非空行。
         */
        private final List<ExcelImportRowDTO<T>> rows = new ArrayList<>();
        /**
         * 首行必须存在且精确匹配模板。
         */
        private boolean headerSeen;

        /**
         * 初始化监听器。执行流程：记录定义与本轮错误容器 -> 等待解析回调。
         */
        private ImportListener(Class<T> inputType, List<ExcelImportTemplateColumnBO> columns, ExcelImportErrors errors, java.util.Set<Integer> legacyCounts) {
            this.legacyCounts = legacyCounts;
            this.inputType = inputType;
            this.columns = columns;
            this.errors = errors;
        }

        /**
         * 原始行回调。执行流程：首行验证表头；其他行排除全空 -> 检查数量 -> 装配字符串 DTO。
         */
        @Override
        public void invoke(Map<Integer, ReadCellData<?>> cells, AnalysisContext context) {
            // Excel 展示行号从一开始，表头是第一行。
            int rowNumber = context.readRowHolder().getRowIndex() + 1;
            if (!headerSeen) {
                // 不允许先空一行再把第二行当成表头。
                // 仅兼容显式登记、表头完全一致的旧版前缀列，其他模块保持严格匹配。
                if (cells.size() < columns.size() && legacyCounts.contains(cells.size())) {
                    columns = columns.subList(0, cells.size());
                }
                if (rowNumber != 1 || cells.size() != columns.size()) {
                    throw rejected("表头不符合模板，请使用第一行固定表头");
                }
                // 每列顺序也属于模板契约，重复、缺失、额外字段均拒绝。
                for (int column = 0; column < columns.size(); column++) {
                    // 仅显式声明过的旧列名可替代同位置的当前列名。
                    var rule = columns.get(column);
                    String heading = text(cells.get(column));
                    if ((!rule.getTitle().equals(heading) && !heading.equals(rule.getLegacyTitle()))
                            || hasFormula(cells.get(column))) {
                        throw rejected("表头缺失、重复或不符合模板");
                    }
                }
                headerSeen = true;
                return;
            }
            // 仅所有单元格均空时忽略；部分字段为空仍保留。
            if (cells.values().stream().allMatch(cell -> text(cell).isBlank())) {
                return;
            }
            if (rows.size() >= MAX_ROWS) {
                throw rejected("有效数据不得超过 " + MAX_ROWS + " 行");
            }
            // 通过无参构造和属性写入只装配业务声明的字符串字段。
            BeanWrapper wrapper = new BeanWrapperImpl(inputType);
            // 列号控制允许写入的业务字段，禁止写入机构、状态和主键。
            for (int column = 0; column < columns.size(); column++) {
                // 缺失单元格转换为空字符串，交给逐行约束处理。
                ReadCellData<?> cell = cells.get(column);
                // 模板属性与表头严格按同一个下标对应。
                String field = columns.get(column).getFieldName();
                // 公式原文保持可编辑，不执行计算或采用缓存值。
                wrapper.setPropertyValue(field, text(cell));
                if (hasFormula(cell)) {
                    // 错误只指出模板字段，不回显公式中的敏感数据。
                    errors.add(rowNumber, field, columns.get(column).getTitle() + "不支持公式，请填写文本");
                }
            }
            // 正常表头之外的非空数据不能被静默丢弃。
            if (cells.entrySet().stream().anyMatch(cell -> cell.getKey() >= columns.size()
                    && !text(cell.getValue()).isBlank())) {
                throw rejected("存在模板列之外的数据");
            }
            // 保留原始物理行号供前端定位与后续重新提交。
            ExcelImportRowDTO<T> row = new ExcelImportRowDTO<>();
            // 保留原始工作表物理行号。
            row.setRowNumber(rowNumber);
            // 从仅写入声明属性的 DTO 实例取得原始输入。
            row.setData(inputType.cast(wrapper.getWrappedInstance()));
            // 当前请求按原始顺序保留每条有效数据行。
            rows.add(row);
        }

        /**
         * 完成回调。执行流程：确认表头存在 -> 无表头时作为文件结构错误拒绝。
         */
        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            if (!headerSeen) {
                throw rejected("文件为空或缺少表头");
            }
        }

        /**
         * 判断公式。执行流程：检查单元格及公式元数据 -> 返回是否存在公式。
         */
        private static boolean hasFormula(ReadCellData<?> cell) {
            // 公式内容即使没有缓存计算值也必须作为有效数据处理。
            return cell != null && cell.getFormulaData() != null
                    && cell.getFormulaData().getFormulaValue() != null;
        }

        /**
         * 保留文本。执行流程：空格返回空串 -> 公式保留原文 -> 数字普通格式 -> 其他标量文本。
         */
        private static String text(ReadCellData<?> cell) {
            if (cell == null) {
                return "";
            }
            if (hasFormula(cell)) {
                // 添加 Excel 公式前缀，保留用户可定位的原始表达式。
                return "=" + cell.getFormulaData().getFormulaValue();
            }
            // 数字不使用科学计数法，避免手机号展示时失真。
            return switch (cell.getType()) {
                case NUMBER -> cell.getNumberValue().toPlainString();
                case BOOLEAN -> String.valueOf(cell.getBooleanValue());
                case EMPTY -> "";
                default -> cell.getStringValue() == null ? "" : cell.getStringValue();
            };
        }
    }
    /** 兼容追加列之前的固定模板，默认不接受其他列数。 */
    protected java.util.Set<Integer> legacyColumnCounts() {
        return java.util.Set.of();
    }
}
