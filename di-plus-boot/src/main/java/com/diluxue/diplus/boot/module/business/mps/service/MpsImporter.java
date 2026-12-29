package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsImportDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 一行一张生产制单，使用生产订单和配码业务键反查来源。校验阶段不占用配码、不发单号。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Component
public class MpsImporter extends AbstractExcelImporter<MpsImportDTO, MpsUpdateDTO> {
    /** 每种明细均与手工草稿上限一致。 */
    private static final int LIMIT = 500;
    private final MpsService service;
    private final FieldAccess fields;
    private final PageDesignService design;

    /** 接入公共校验器 -> 保留制单权限与页面定义的实时读取入口。 */
    public MpsImporter(Validator validator, MpsService service, FieldAccess fields, PageDesignService design) {
        super(validator);
        this.service = service;
        this.fields = fields;
        this.design = design;
    }

    /** 指定文本原文 -> 由公共组件保留行号和纠错数据。 */
    @Override
    protected Class<MpsImportDTO> inputType() {
        return MpsImportDTO.class;
    }

    /** 按当前身份重新检查整单创建与读取来源的必要权限。 */
    @Override
    protected void checkAccess() {
        service.requireImport();
    }

    /** 读取关联来源权限 -> 核对本次制单新增填写权。 */
    private boolean writable(String key) {
        return service.authorized(key) && fields.canEdit("mpsOrderCreate", key);
    }

    /** 工序编码可见且组与关联工序均允许新增时才接收工序明细。 */
    private boolean stepsAllowed() {
        return writable("steps") && writable("operationId") && service.authorized("operationCode");
    }

    /** 依次登记文本字段 -> 按当前权限隐藏不可填写的整列。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        // 固定顺序与前端纠错表相同，行内选填项写入时还要按字段复核。
        var result = new ArrayList<ExcelImportTemplateColumnBO>();
        result.add(column("productionNo", "生产订单号"));
        result.add(column("date", "开单日期"));
        result.add(column("dueDate", "交货日期"));
        if (writable("remark")) result.add(column("remark", "制单备注"));
        result.add(column("lines", "配码明细"));
        if (stepsAllowed()) result.add(column("steps", "工序明细"));
        result.add(column("extensions", "单头动态字段"));
        return result;
    }

    /** 使用公共列定义 -> 模板与纠错共用同一字段标识。 */
    private static ExcelImportTemplateColumnBO column(String key, String title) {
        return ExcelImportTemplateColumnBO.builder().fieldName(key).title(title).build();
    }

    /** 下载名称独立于已有原单动态字段工作簿。 */
    @Override
    protected String templateFileName() {
        return "生产制单整单导入.xlsx";
    }

    /** 提供业务键、行格式和权限边界 -> 由公共模板生成说明页。 */
    @Override
    protected List<String> templateInstructions() {
        // 模板不写入未经授权的订单、档案值或价格原文。
        var instructions = new ArrayList<>(List.of(
                "一行一张草稿，日期 yyyy-MM-dd。整批通过后自动保存。已有有效制单占用的配码请改用手工下达余量。",
                "配码明细一行一条，填写 款号|PO|颜色|尺码|件数|明细备注|动态字段。单张只允许一个款号，件数为正整数。",
                "多条明细在同一格内换行。竖线写作 \\|，换行写作 \\n，反斜杠写作 \\\\。未授权的选填项请留空。",
                "单头动态字段每行填写 名称|值。明细最后一项写作 名称\\|值，多字段以 \\n 分隔。"));
        if (stepsAllowed()) {
            // 启用工序导入时附加实际工价选填规则。
            instructions.add("工序明细一行一条，填写 工序编码|工价|工序备注|动态字段。工价留空按已审工序档案带入。");
        }
        return instructions;
    }

    /** 批量匹配来源订单、工序和配码 -> 校验每行 -> 汇总同一来源重复使用的行号。 */
    @Override
    protected List<MpsUpdateDTO> validateAndConvert(List<ExcelImportRowDTO<MpsImportDTO>> rows, ExcelImportErrors errors) {
        // 收集合法长度的生产单号，保留大小写和前导零。
        var codes = rows.stream().map(row -> StringUtils.stripToNull(row.getData().getProductionNo()))
                .filter(s -> s != null && s.length() <= 100).collect(Collectors.toSet());
        var orders = service.importOrders(codes).stream().collect(Collectors.groupingBy(TradeOrderEntity::getOrderNo));
        // 配码同名不取第一条，要求整组业务键唯一。
        var sourceIds = orders.values().stream().filter(group -> group.size() == 1).map(group -> group.getFirst().getId()).toList();
        var lines = service.importLines(sourceIds).stream().collect(Collectors.groupingBy(OrderLineEntity::getOrderId));
        // 只收集允许输入的工序编码，避免通过隐藏列越权探测。
        var rawSteps = new HashMap<Integer, List<List<String>>>();
        var operationCodes = new HashSet<String>();
        for (var row : rows) {
            // 解析一次保留原始行号，授权列由本轮会话重新判断。
            int n = row.getRowNumber();
            var text = row.getData().getSteps();
            if (StringUtils.isNotBlank(text) && !stepsAllowed()) {
                errors.add(n, "steps", "工序不可填写，请重新下载模板");
                continue;
            }
            var parts = parse(text, 4, n, errors);
            rawSteps.put(n, parts);
            parts.stream().map(List::getFirst).filter(Objects::nonNull).forEach(operationCodes::add);
        }
        // 使用同一批次已启用且已审核的工序集合，保存时重新加锁复查。
        var steps = service.importSteps(operationCodes).stream().collect(Collectors.groupingBy(ProcessOperationEntity::getCode));
        var schema = design.schema("mpsOrder").fields().stream().filter(v -> v.create() && v.field().active()).toList();
        // 按有效配码主键查重，不允许把同一配码分到文件内多张制单。
        var firstUse = new HashMap<Long, Integer>();
        var result = new ArrayList<MpsUpdateDTO>();
        for (var row : rows) {
            // 每行独立收集问题，失败行也保留原文交由公共组件重传。
            int n = row.getRowNumber();
            var data = row.getData();
            var matches = orders.getOrDefault(StringUtils.stripToNull(data.getProductionNo()), List.of());
            var owner = matches.size() == 1 ? matches.getFirst() : null;
            if (owner == null) errors.add(n, "productionNo", "生产订单不可用或不唯一，请核对单号、状态和授权");
            var date = date(data.getDate(), "date", n, errors);
            var due = date(data.getDueDate(), "dueDate", n, errors);
            if (date != null && due != null && due.isBefore(date)) errors.add(n, "dueDate", "交期不能早于开单日期");
            var remark = StringUtils.stripToNull(data.getRemark());
            if (remark != null && !writable("remark")) errors.add(n, "remark", "制单备注不可填写，请重新下载模板");
            // 逐一匹配见到的生产配码。无权订单不会被用于继续匹配。
            var items = new ArrayList<MpsUpdateDTO.Line>();
            var source = owner == null ? List.<OrderLineEntity>of() : lines.getOrDefault(owner.getId(), List.of());
            for (var values : parse(data.getLines(), 7, n, errors)) {
                // 明细输入只允许业务键及本次用量，原始生产单行与技术资料不能由文件指定。
                var item = readLine(values, source, schema, n, errors);
                if (item == null) continue;
                var previous = firstUse.putIfAbsent(item.productionLineId(), n);
                if (previous != null) {
                    // 两侧均允许纠错，避免删除第一行后遗留重复提交。
                    errors.add(previous, "lines", "同一生产配码重复，请合并数量");
                    errors.add(n, "lines", "同一生产配码重复，请合并数量");
                }
                items.add(item);
            }
            if (items.isEmpty()) errors.add(n, "lines", "请填写有效配码");
            // 不同款号须分单，来源行实际主键和审批状态由保存服务在锁内复查。
            var ids = items.stream().map(MpsUpdateDTO.Line::productionLineId).collect(Collectors.toSet());
            if (source.stream().filter(line -> ids.contains(line.getId())).map(OrderLineEntity::getItemId).distinct().count() > 1) {
                errors.add(n, "lines", "一张制单只能填写一个款号");
            }
            // 工序次序按文件保留，附加字段只解析当前分区中授权项。
            var work = new ArrayList<MpsUpdateDTO.Step>();
            for (var values : rawSteps.getOrDefault(n, List.of())) {
                var step = readStep(values, steps, schema, n, errors);
                if (step != null) work.add(step);
            }
            var extensions = dynamic(data.getExtensions(), schema, "extensions", n, errors);
            if (owner != null) {
                // 来源版本由服务端读取，拒绝预检后到写入前发生的改动。
                result.add(new MpsUpdateDTO(null, null, owner.getId(), owner.getVersion(), date, due, remark, extensions, items, work));
            }
        }
        return result;
    }

    /** 解析配码 -> 唯一命中业务键 -> 核对件数和行备注 -> 只提交来源行主键与允许填写的字段。 */
    private MpsUpdateDTO.Line readLine(List<String> cells, List<OrderLineEntity> source, List<Visible> schema, int n, ExcelImportErrors errors) {
        // 空白 PO 与历史空串一致，色码名称歧义一律拒绝。
        var matches = source.stream().filter(row -> Objects.equals(row.getItemCode(), cells.get(0))
                && Objects.equals(StringUtils.stripToNull(row.getPo()), cells.get(1))
                && Objects.equals(StringUtils.stripToNull(row.getColor()), cells.get(2))
                && Objects.equals(StringUtils.stripToNull(row.getSizeName()), cells.get(3))).toList();
        if (matches.size() != 1) {
            errors.add(n, "lines", "请用款号、PO、颜色和尺码精确匹配唯一生产配码");
            return null;
        }
        // 原单数量只用于预检，锁内还会校验剩余额度。
        var row = matches.getFirst();
        var amount = cells.get(4);
        if (amount == null || !amount.matches("[0-9]{1,12}") || new BigDecimal(amount).signum() <= 0
                || row.getQuantity() == null || new BigDecimal(amount).compareTo(row.getQuantity()) > 0) {
            errors.add(n, "lines", "下达件数须为正整数，最多 12 位且不能超过订单数");
            return null;
        }
        // 备注与动态列分别受权，不以配码组授权代替。
        var remark = cells.get(5);
        if (remark != null && (!writable("lineRemark") || remark.length() > 500)) errors.add(n, "lines", "明细备注无填写权或超过 500 字");
        return new MpsUpdateDTO.Line(null, row.getId(), new BigDecimal(amount), remark, dynamic(cells.getLast(), schema, "lines", n, errors));
    }

    /** 读取唯一已审工序 -> 校验工价与备注 -> 绑定对应工序分区的动态字段。 */
    private MpsUpdateDTO.Step readStep(List<String> cells, Map<String, List<ProcessOperationEntity>> steps,
                                        List<Visible> schema, int n, ExcelImportErrors errors) {
        // 工序编码大小写与原档一致，原值缺失或歧义都不使用默认工序。
        var group = steps.getOrDefault(cells.getFirst(), List.of());
        if (group.size() != 1) {
            errors.add(n, "steps", "请填写唯一且已审核启用的工序编码");
            return null;
        }
        // 工价空白时保留原档案取价规则，零元仍需工价新增权限。
        var price = cells.get(1);
        if (price != null && (!writable("price") || !price.matches("[0-9]{1,12}(\\.[0-9]{1,8})?"))) {
            errors.add(n, "steps", "工价无填写权或格式错误，最多 12 位整数和 8 位小数");
            return null;
        }
        var remark = cells.get(2);
        if (remark != null && (!writable("stepRemark") || remark.length() > 500)) errors.add(n, "steps", "工序备注无填写权或超过 500 字");
        return new MpsUpdateDTO.Step(null, group.getFirst().getId(), price == null ? null : new BigDecimal(price),
                remark, dynamic(cells.getLast(), schema, "steps", n, errors));
    }

    /** 识别分区 -> 解析授权字段的名称或代码 -> 调用统一字典、人员及精度校验。 */
    private static Map<String, List<String>> dynamic(String text, List<Visible> schema, String key, int n, ExcelImportErrors errors) {
        // 同名字段不得跨分区写入。
        var allowed = schema.stream().filter(v -> "extensions".equals(key) ? !v.field().detail()
                : ("rows." + key).equals(v.field().anchor())).toList();
        var result = new LinkedHashMap<String, List<String>>();
        try {
            for (var pair : ExcelDetailCells.parse(text, 2)) {
                // 不对未授权字段提供匹配结果。
                var matches = allowed.stream().filter(v -> v.field().code().equals(pair.getFirst()) || v.field().name().equals(pair.getFirst())).toList();
                if (matches.size() != 1 || pair.getLast() == null) {
                    errors.add(n, key, "动态字段不可用或名称不唯一");
                    continue;
                }
                var field = matches.getFirst();
                if (result.putIfAbsent(field.field().code(), PageWorkbook.parse(field, pair.getLast(), n)) != null) {
                    errors.add(n, key, "同一动态字段重复");
                }
            }
        } catch (BusinessException | IllegalArgumentException invalid) {
            // 仅返回输入位置，不泄露人员姓名、字典值或字段内容。
            errors.add(n, key, "动态字段格式、选项或填写权限有误");
        }
        for (var field : allowed) {
            // 与页面的后端必填开关一致。
            if (field.field().required() && Boolean.TRUE.equals(field.field().serverValidate())
                    && result.getOrDefault(field.field().code(), List.of()).isEmpty()) errors.add(n, key, "请填写必填动态字段");
        }
        return result;
    }

    /** 按公共转义协议解析 -> 限制单张制单的明细数。 */
    private static List<List<String>> parse(String text, int width, int n, ExcelImportErrors errors) {
        // 两种明细按固定模板宽度定位，未填写的尾列由公共工具补空。
        var key = width == 7 ? "lines" : "steps";
        try {
            var rows = ExcelDetailCells.parse(text, width);
            if (rows.size() <= LIMIT) return rows;
            errors.add(n, key, "每组最多 500 条明细");
        } catch (IllegalArgumentException invalid) {
            errors.add(n, key, "请核对分隔符与单行列数");
        }
        return List.of();
    }

    /** 严格解析标准日期 -> 保留错误行等待整批修正。 */
    private static LocalDate date(String text, String key, int n, ExcelImportErrors errors) {
        // 空白交给输入模型的必填约束收集。
        if (StringUtils.isBlank(text)) return null;
        try {
            var value = LocalDate.parse(text.strip());
            if (value.getYear() >= 1000 && value.getYear() <= 9999) return value;
        } catch (DateTimeParseException invalid) {
            errors.add(n, key, "日期须为有效的 yyyy-MM-dd 文本");
            return null;
        }
        errors.add(n, key, "年份应在 1000 至 9999 之间");
        return null;
    }

    /** 全部行通过时一次委托代理事务 -> 写入后返回公共成功协议。 */
    @Override
    protected void save(List<MpsUpdateDTO> prepared) {
        service.importBatch(prepared);
    }
}
