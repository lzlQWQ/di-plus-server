package com.diluxue.diplus.boot.module.business.sales.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesImportDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesQueryDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.format.DateTimeParseException;
import java.time.LocalDate;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesExcelVO.TITLES;

/**
 * 销售订单按文件内分组号合单。每次请求重新核对操作、字段和来源，失败时整批纠错。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class SalesImporter extends AbstractExcelImporter<SalesImportDTO, SalesUpdateDTO> {
    private static final List<String> HEAD = List.of("date", "customerId", "shop", "dueDate", "remark");
    private static final List<String> LINE = List.of("skuId", "po", "quantity", "price", "lineRemark");
    private static final Set<String> REQUIRED = Set.of("date", "customerId", "dueDate", "lines", "skuId", "quantity");
    private static final List<String> HEAD_OUT = List.of("number", "status", "financeApproved", "date", "customerName", "shop", "dueDate",
            "remark", "totalQuantity", "totalAmount", "costTotal", "estimatedProfit", "createTime", "updateTime");
    private static final List<String> COST_OUT = List.of("costMaterialName", "costItem", "costQuantity", "costPrice", "costAmount", "costRemark");
    private static final List<String> LINE_OUT = List.of("styleCode", "styleName", "brandName", "subItemCode",
            "barcode", "color", "size", "po", "quantity", "price", "amount", "used", "available", "styleApproved", "styleFinanceApproved", "lineClosed", "lineRemark");
    private static final Map<String, String> STATES = Map.of("DRAFT", "草稿", "SUBMITTED", "已提交", "APPROVED", "已审核", "CLOSED", "已结案", "VOID", "已作废");
    /** 单据和工作表各自的上限，表头占一行。 */
    private static final int MAX_LINES = 500;
    private static final int MAX_EXPORT_ROWS = 1_048_575;
    private final SalesService service;
    private final FieldAccess access;
    private final PageDesignService design;
    /** 纠错列顺序与下载及上传的实际标题一致。 */
    private final List<String> keys = new ArrayList<>();
    /** 仅当前请求有权新增的扩展字段。 */
    private List<Visible> dynamic;
    /** 同一表内以来源类型及文本缓存精确匹配结果，重传重新查询。 */
    private final Map<String, Map<String, Optional<String>>> references = new HashMap<>();

    /** 执行流程：使用公共导入校验器 -> 接入与列表和保存一致的服务。 */
    public SalesImporter(Validator validator, SalesService service, FieldAccess access, PageDesignService design) {
        super(validator);
        this.service = service;
        this.access = access;
        this.design = design;
    }

    /** 执行流程：重新检查权限 -> 返回可在线纠错的模板列。 */
    public List<SalesExcelVO.Column> editableColumns() {
        checkAccess();
        return keys.stream().map(key -> new SalesExcelVO.Column(key, TITLES.get(key))).toList();
    }

    /** 执行流程：检查查看和新增填写，已有单据的编辑权不能代替新增。 */
    private boolean writable(String key) {
        return service.authorized(key) && access.canEdit("salesOrderCreate", key);
    }

    /** 执行流程：操作授权 -> 必填和关联展示权 -> 重新生成单头、明细及动态列。 */
    @Override
    protected void checkAccess() {
        service.require("query");
        service.require("import");
        service.require("add");
        // 关联档案只按可见名称或条码匹配，不允许凭主键绕开来源复核。
        if (!service.authorized("status") || !service.authorized("customerName") || !service.authorized("barcode")
                || !REQUIRED.stream().allMatch(this::writable)) {
            log.error("销售订单导入 - 必填项或关联档案未授权");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少销售订单必填项、客户名称或规格条码权限");
        }
        references.clear();
        keys.clear();
        dynamic = design.schema("salesOrder").fields().stream().filter(Visible::create)
                .filter(v -> !v.field().detail() || "rows.lines".equals(v.field().anchor())).toList();
        keys.add("groupKey");
        HEAD.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> !v.field().detail())) keys.add("extensions");
        LINE.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> v.field().detail())) keys.add("rowExtensions");
    }

    /** 执行流程：以字符串 DTO 绑定原文 -> 保留纠错前数据。 */
    @Override
    protected Class<SalesImportDTO> inputType() {
        return SalesImportDTO.class;
    }

    /** 执行流程：生成与业务入口同名的模板。 */
    @Override
    protected String templateFileName() {
        return "销售订单导入模板.xlsx";
    }

    /** 执行流程：生成固定填写规则 -> 追加本账号可用的动态项清单。 */
    @Override
    protected List<String> templateInstructions() {
        var tips = new ArrayList<>(List.of(
                "一行一条明细，同组创建一张销售草稿，分组号留空逐行建单。每单最多 500 行。单号自动生成。",
                "每组首行填写客户名称、开单日期和交货日期。其余行的单头可留空，重复填写必须与首行一致。",
                "日期按 yyyy-MM-dd 填写，交货日期不能早于开单日期。客户名称和规格条码须在可用档案中唯一匹配，不填主键。",
                "订单数量大于零，最多 16 位整数、8 位小数。"));
        if (keys.contains("price")) tips.add("销售单价非负，留空按零处理，最多 16 位整数、8 位小数。");
        if (!dynamic.isEmpty()) {
            tips.add("动态字段每行填写 字段名|值，多选用 \\n 分隔，竖线写 \\|，反斜杠写 \\\\。人员填唯一姓名。");
            dynamic.forEach(v -> tips.add((v.field().detail() ? "明细" : "单头") + "动态字段 " + v.field().name()
                    + " [" + v.field().code() + "]" + (v.field().required() ? "（必填）" : "")));
        }
        return tips;
    }

    /** 执行流程：按授权顺序生成标题 -> 说明仅单头首行的必填规则。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return keys.stream().map(key -> {
            var column = ExcelImportTemplateColumnBO.builder().fieldName(key).title(TITLES.get(key));
            if (HEAD.contains(key) && REQUIRED.contains(key)) column.formatDescription("每组首行必填");
            return column.build();
        }).toList();
    }

    /** 执行流程：校验授权 -> 逐组检查单头 -> 逐行添加明细 -> 保留原表顺序供整批纠错。 */
    @Override
    protected List<SalesUpdateDTO> validateAndConvert(List<ExcelImportRowDTO<SalesImportDTO>> rows, ExcelImportErrors errors) {
        var groups = new HashMap<String, SalesUpdateDTO>();
        var prepared = new ArrayList<SalesUpdateDTO>();
        var positions = new IdentityHashMap<SalesUpdateDTO, List<Integer>>();
        for (var row : rows) {
            var data = row.getData();
            var raw = new BeanWrapperImpl(data);
            // 重传也拒绝当前模板外的任意列，即使传入空串。
            for (String key : TITLES.keySet()) {
                if (raw.isReadableProperty(key) && !keys.contains(key) && raw.getPropertyValue(key) != null) {
                    log.error("销售订单导入 - 提交未授权列");
                    throw new BusinessException(UserErrorCode.NO_PERMISSION, "存在当前模板外的列，请重新下载模板");
                }
            }
            String group = StringUtils.stripToNull(data.getGroupKey());
            int number = row.getRowNumber();
            var order = group == null ? new SalesUpdateDTO() : groups.computeIfAbsent(group, k -> new SalesUpdateDTO());
            readHeader(raw, order, number, errors);
            var line = new SalesUpdateDTO.Item();
            for (String key : LINE) {
                String value = StringUtils.stripToNull((String) raw.getPropertyValue(key));
                // 空白必填列交由 DTO 标注校验，其他列不写入空值。
                if (value == null) continue;
                String normalized = switch (key) {
                    case "skuId" -> reference(key, value, number, errors);
                    case "price", "quantity" -> decimal(key, value, number, errors);
                    default -> value;
                };
                if (normalized != null) line.put(key, normalized);
            }
            if (keys.contains("rowExtensions")) line.setRowExtensions(parseDynamic(data.getRowExtensions(), true, number, errors));
            order.getLines().add(line);
            if (order.getLines().size() > MAX_LINES) errors.add(number, "groupKey", "每张订单最多 500 行，请拆分分组");
            positions.computeIfAbsent(order, ignored -> new ArrayList<>()).add(number);
            prepared.add(order);
        }
        positions.forEach((order, numbers) -> checkTotals(order, numbers, errors));
        return prepared;
    }

    /** 执行流程：仅检查有效明细 -> 沿用整单计算精度 -> 超限时在原位置开放分组、数量及单价纠错。 */
    private void checkTotals(SalesUpdateDTO order, List<Integer> numbers, ExcelImportErrors errors) {
        if (numbers.size() > MAX_LINES || !keys.contains("price")) return;
        var lines = new ArrayList<SalesLine>();
        for (var item : order.getLines()) {
            var values = item.getValues();
            // 格式或来源无效已有逐行提示，避免误报整组金额超限。
            if (!values.keySet().containsAll(List.of("skuId", "quantity"))) return;
            var line = new SalesLine();
            line.skuId = Long.valueOf(values.get("skuId"));
            line.quantity = new BigDecimal(values.get("quantity"));
            line.price = new BigDecimal(values.getOrDefault("price", "0"));
            lines.add(line);
        }
        try {
            SalesService.calculate(new SalesOrder(), lines);
        } catch (BusinessException invalid) {
            for (int row : numbers) {
                errors.add(row, "groupKey", "该组订单金额超限，请核对分组");
                errors.add(row, "quantity", "请核对该组数量");
                errors.add(row, "price", "请核对该组单价");
            }
        }
    }

    /** 执行流程：首行创建单头 -> 同组允许省略重复内容 -> 拒绝冲突的静态与动态值。 */
    private void readHeader(BeanWrapperImpl raw, SalesUpdateDTO order, int row, ExcelImportErrors errors) {
        boolean first = order.getLines() == null;
        if (first) order.setLines(new ArrayList<>());
        for (String key : HEAD) {
            String value = StringUtils.stripToNull((String) raw.getPropertyValue(key));
            if (value == null) {
                if (first && REQUIRED.contains(key)) errors.add(row, key, "每组首行须填写" + TITLES.get(key));
                continue;
            }
            if ("customerId".equals(key)) value = reference(key, value, row, errors);
            if ("date".equals(key) || "dueDate".equals(key)) {
                try {
                    if (value.length() != 10 || LocalDate.parse(value).getYear() < 1000) throw new IllegalArgumentException();
                } catch (DateTimeParseException | IllegalArgumentException invalid) {
                    errors.add(row, key, TITLES.get(key) + "请按 yyyy-MM-dd 填写有效日期");
                    continue;
                }
            }
            if (value == null) continue;
            if (first) order.put(key, value);
            else if (!value.equals(order.getValues().get(key))) {
                errors.add(row, key, "与同组首行的" + TITLES.get(key) + "不一致");
                errors.add(row, "groupKey", "请核对分组号");
            }
        }
        String date = order.getValues().get("date");
        String dueDate = order.getValues().get("dueDate");
        if (first && date != null && dueDate != null && dueDate.compareTo(date) < 0) {
            errors.add(row, "date", "请核对开单日期");
            errors.add(row, "dueDate", "交货日期不能早于开单日期");
        }
        String text = (String) raw.getPropertyValue("extensions");
        if (keys.contains("extensions") && (first || StringUtils.isNotBlank(text))) {
            var fields = parseDynamic(text, false, row, errors);
            if (first) order.setExtensions(fields);
            else if (!fields.equals(order.getExtensions())) {
                errors.add(row, "extensions", "同组单头动态字段不一致");
                errors.add(row, "groupKey", "请核对分组号");
            }
        }
    }

    /** 执行流程：按授权范围反查唯一名称或条码 -> 对缺失、重名、不可见给出一致提示。 */
    private String reference(String key, String value, int row, ExcelImportErrors errors) {
        // 超长输入由 DTO 定位，不将异常长度送往档案查询。
        if (value.length() > 500) return null;
        var cache = references.computeIfAbsent(key, k -> new HashMap<>());
        var result = cache.computeIfAbsent(value, v -> Optional.ofNullable(service.importReference(key, v)));
        if (result.isEmpty()) errors.add(row, key, TITLES.get(key) + "不可用或不唯一，请按可选档案填写");
        return result.orElse(null);
    }

    /** 执行流程：检查十进制长度和正负 -> 以普通字符串保留有效精度。 */
    private String decimal(String key, String text, int row, ExcelImportErrors errors) {
        boolean positive = key.equals("quantity");
        try {
            var value = SalesService.decimal(text);
            if (!positive || value.signum() > 0) return value.stripTrailingZeros().toPlainString();
        } catch (BusinessException invalid) {
            // 与单据使用相同的数值约束，但文件中须定位原行并继续校验其他行。
            errors.add(row, key, TITLES.get(key) + (positive ? "须大于零" : "不可为负") + "，最多 16 位整数和 8 位小数");
            return null;
        }
        errors.add(row, key, "订单数量须大于零");
        return null;
    }

    /** 执行流程：解析转义键值对 -> 仅匹配可写字段 -> 按字段类型转换并检查必填。 */
    private Map<String, List<String>> parseDynamic(String text, boolean detail, int row, ExcelImportErrors errors) {
        // 同名的单头与明细字段不可互相赋值。
        var result = new LinkedHashMap<String, List<String>>();
        // 只允许目标分区内通过授权的字段参与匹配。
        var fields = dynamic.stream().filter(v -> v.field().detail() == detail).toList();
        // 明细与单头错误分别定位到自身列。
        String key = detail ? "rowExtensions" : "extensions";
        try {
            // 允许字段名或唯一代码，避免同名字段串值。
            for (var pair : ExcelDetailCells.parse(text, 2)) {
                // 名称与代码冲突时拒绝按任一候选写入。
                var matched = fields.stream().filter(v -> v.field().code().equals(pair.getFirst())
                        || v.field().name().equals(pair.getFirst())).toList();
                if (matched.size() != 1 || pair.getLast() == null) throw new IllegalArgumentException();
                // 使用页面设计定义的授权选项集。
                var visible = matched.getFirst();
                // 对人员、字典和多选执行统一解析。
                var parsed = PageWorkbook.parse(visible, pair.getLast(), row);
                boolean multiple = visible.field().kind() == PageDesignService.Kind.MULTI
                        || visible.field().kind() == PageDesignService.Kind.USERS;
                if (parsed.size() > (multiple ? 100 : 1)) throw new IllegalArgumentException();
                if (result.putIfAbsent(visible.field().code(), parsed) != null) throw new IllegalArgumentException();
            }
        } catch (BusinessException | IllegalArgumentException invalid) {
            // 不回显姓名、原值或受限字段名。
            errors.add(row, key, TITLES.get(key) + "格式、权限、选项或重复项错误，请按模板填写");
        }
        // 缺少必填字段时仅对开启后端校验的项目报错。
        for (var v : fields) {
            if (v.field().required() && Boolean.TRUE.equals(v.field().serverValidate())
                    && result.getOrDefault(v.field().code(), List.of()).isEmpty()) {
                errors.add(row, key, v.field().name() + "必填");
            }
        }
        return result;
    }

    /** 执行流程：按实例去重 -> 经销售服务事务一次保存，空分组永不误合并。 */
    @Override
    protected void save(List<SalesUpdateDTO> prepared) {
        var unique = Collections.newSetFromMap(new IdentityHashMap<SalesUpdateDTO, Boolean>());
        service.importBatch(prepared.stream().filter(unique::add).toList());
    }

    /** 执行流程：核验查询和导出 -> 按权限确定列 -> 复用列表范围及来源检查 -> 仅写授权文本。 */
    public SalesExcelVO export(SalesQueryDTO query) {
        service.require("query");
        service.require("export");
        boolean showLines = service.authorized("lines");
        boolean showCosts = service.authorized("costs");
        var visible = design.schema("salesOrder").fields().stream().filter(v -> !v.field().detail()
                || showLines && "rows.lines".equals(v.field().anchor())
                || showCosts && "rows.costs".equals(v.field().anchor())).toList();
        var titles = new LinkedHashMap<String, String>();
        HEAD_OUT.stream().filter(service::authorized).forEach(key -> titles.put(key, TITLES.get(key)));
        if (showLines) LINE_OUT.stream().filter(service::authorized).forEach(key -> titles.put(key, TITLES.get(key)));
        if (showCosts) COST_OUT.stream().filter(service::authorized).forEach(key -> titles.put(key, TITLES.get(key)));
        for (var v : visible) {
            var field = v.field();
            String section = "rows.costs".equals(field.anchor()) ? "费用" : field.detail() ? "明细" : "单头";
            titles.put("dynamic:" + field.code(), section + " · " + field.name() + " [" + field.code() + "]");
        }
        if (titles.isEmpty()) {
            log.error("销售订单导出 - 无授权列");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可导出的字段");
        }
        // 明细组无权或所有明细列均被裁剪时，禁止通过重复单头行数推断明细数量。
        boolean expand = showLines && (LINE_OUT.stream().anyMatch(titles::containsKey)
                || visible.stream().anyMatch(v -> "rows.lines".equals(v.field().anchor())));
        boolean expandCosts = showCosts && (COST_OUT.stream().anyMatch(titles::containsKey)
                || visible.stream().anyMatch(v -> "rows.costs".equals(v.field().anchor())));
        var rows = new ArrayList<Map<String, String>>();
        for (var order : service.export(query)) {
            var lines = expand && order.get("lines") instanceof List<?> list ? list : List.of();
            var costs = expandCosts && order.get("costs") instanceof List<?> items ? items : List.of();
            if (rows.size() + Math.max(1, lines.size() + costs.size()) > MAX_EXPORT_ROWS) {
                log.error("销售订单导出 - 工作表容量超限");
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "超出工作表容量，请缩小筛选范围");
            }
            // 独立分组顺序输出，禁止将成本与销售明细做笛卡尔积放大金额。
            if (lines.isEmpty() && costs.isEmpty()) rows.add(cells(order, Map.of(), titles.keySet(), visible));
            for (var item : lines) rows.add(cells(order, (Map<?, ?>) item, titles.keySet(), visible));
            for (var item : costs) rows.add(cells(order, (Map<?, ?>) item, titles.keySet(), visible));
        }
        // 公共工作簿组件只接收经过字段裁剪的文本。
        var columns = new ArrayList<DynamicColumn>();
        titles.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(row -> row.get(key)).toList())));
        log.info("销售订单导出 - 生成工作表, rowCount: {}", rows.size());
        return new SalesExcelVO(rows, columns);
    }

    /** 执行流程：按头行分区取值 -> 转换动态枚举和人员 -> 不以原始主键代替缺失来源。 */
    private Map<String, String> cells(Map<?, ?> order, Map<?, ?> line, Set<String> fields, List<Visible> visible) {
        var cells = new HashMap<String, String>();
        for (String key : fields) {
            if (key.startsWith("dynamic:")) continue;
            var raw = (LINE_OUT.contains(key) || COST_OUT.contains(key) ? line : order).get(key);
            cells.put(key, display(key, raw));
        }
        for (var v : visible) {
            var raw = v.field().detail() ? line.get("rowExtensions") : order.get("extensions");
            if (raw instanceof Map<?, ?> values && values.get(v.field().code()) instanceof List<?> items) {
                cells.put("dynamic:" + v.field().code(), PageWorkbook.display(v, items.stream().map(Object::toString).toList()));
            }
        }
        return cells;
    }

    /** 执行流程：处理空值 -> 状态转名称 -> 以无指数十进制文本保存精度。 */
    private String display(String key, Object raw) {
        if (raw == null) return "";
        String text = raw.toString();
        return switch (key) {
            case "status" -> STATES.getOrDefault(text, text);
            case "financeApproved", "styleFinanceApproved" -> Boolean.parseBoolean(text) ? "已财审" : "未财审";
            case "styleApproved" -> Boolean.parseBoolean(text) ? "已审核" : "待审核";
            case "lineClosed" -> Boolean.parseBoolean(text) ? "已关闭" : "开放";
            case "createTime", "updateTime" -> text.replace('T', ' ');
            case "price", "quantity", "amount", "totalAmount", "totalQuantity", "available", "used",
                    "costQuantity", "costPrice", "costAmount", "costTotal", "estimatedProfit" ->
                    new BigDecimal(text).stripTrailingZeros().toPlainString();
            default -> text;
        };
    }
}
