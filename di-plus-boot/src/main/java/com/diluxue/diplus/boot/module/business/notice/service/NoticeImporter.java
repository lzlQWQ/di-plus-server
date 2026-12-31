package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeImportDTO;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeUpdateDTO;
import com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeExcelVO;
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

import static com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeExcelVO.TITLES;

/**
 * 面料和辅料共用领料通知导入协议。每次请求独立绑定入口，按当前授权重建列和来源。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class NoticeImporter extends AbstractExcelImporter<NoticeImportDTO, NoticeUpdateDTO> {
    /** 单组明细上限与页面保存一致。 */
    private static final int MAX_LINES = 500;
    /** 文件第一行保留给表头。 */
    private static final int MAX_ROWS_OUT = 1_048_575;
    /** 按文档顺序排列，导出不含内部主键和状态数值。 */
    private static final List<String> HEAD_OUT = List.of("number", "status", "date", "sourceType", "sourceId",
            "mpsId", "warehouseId", "dueDate", "remark", "totalQuantity", "createByName", "createTime", "updateByName", "updateTime");
    /** 可由来源选项直接辨认的明细列。 */
    private static final List<String> LINE_OUT = List.of("demand", "materialId", "spec", "color", "unit",
            "remaining", "quantity", "lineRemark");
    /** 每条明细下的多次分配均在同一格换行，避免重复计算通知量。 */
    private static final List<String> LOT_OUT = List.of("lotId", "allocatedQuantity", "targetId");
    /** 只使用来源服务已裁剪的标签，不允许内部标识作为缺失值兜底。 */
    private static final Set<String> LABELS = Set.of("sourceId", "mpsId", "warehouseId", "demand", "materialId", "lotId", "targetId");
    private final NoticeService service;
    private final FieldAccess access;
    private final PageDesignService design;
    /** 由路径枚举绑定，导入表不允许自行指定面辅料类型。 */
    private NoticeKind kind;
    /** 本次请求有权查看且能新增的模板列。 */
    private final List<String> keys = new ArrayList<>();
    /** 仅用于本次请求的来源查询，同单同仓同制单复用选项。 */
    private final Map<NoticeController.OptionQuery, List<Map<String, Object>>> choices = new HashMap<>();
    /** 已获新增授权的动态字段，导出另取只读字段。 */
    private List<Visible> dynamic;

    /** 注册原文校验器 -> 使用主单服务与页面设计服务统一授权。 */
    public NoticeImporter(Validator validator, NoticeService service, FieldAccess access, PageDesignService design) {
        super(validator);
        this.service = service;
        this.access = access;
        this.design = design;
    }

    /** 绑定请求的业务入口 -> 返回本次独立导入器。 */
    public NoticeImporter forKind(NoticeKind kind) {
        this.kind = kind;
        return this;
    }

    /** 复核当前入口权限 -> 返回与文件模板一致的在线纠错列。 */
    public List<NoticeExcelVO.Column> editableColumns() {
        // 模板下载与重传均重做同样的检查。
        checkAccess();
        // 按已授权顺序返回列元数据。
        return keys.stream().map(key -> new NoticeExcelVO.Column(key, TITLES.get(key))).toList();
    }

    /** 检查可见性 -> 独立复核新增填写，禁止用修改权代替。 */
    private boolean writable(String key) {
        // 读取及写入资源按路由隔离。
        return service.authorized(kind, key) && access.canEdit(kind.resource + "Create", key);
    }

    /** 校验操作和必填权 -> 更新动态项 -> 固定下载与纠错列顺序。 */
    @Override
    protected void checkAccess() {
        // 导入只建草稿，不能绕过查询、新增、导入中任一项授权。
        service.require(kind, "query");
        service.require(kind, "add");
        service.require(kind, "import");
        // 主单状态只读，其他必填项必须可以写入。
        if (!service.authorized(kind, "status") || !service.authorized(kind, "materialId")
                || !service.authorized(kind, "remaining") || !kind.required.stream().allMatch(this::writable)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少领料通知必填字段或状态权限");
        }
        // 文件重传时不得沿用之前的授权或候选结果。
        choices.clear();
        keys.clear();
        // 只能填写本次可见并有新增权的动态字段。
        dynamic = design.schema(kind.resource).fields().stream().filter(Visible::create).toList();
        // 分组号仅用于本次合单，业务字段按单头、明细分别排列。
        keys.add("groupKey");
        kind.headers.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> !v.field().detail())) keys.add("extensions");
        kind.columns.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> v.field().detail())) keys.add("rowExtensions");
    }

    /** 接收单元格原文 -> 保留可纠正的错误内容。 */
    @Override
    protected Class<NoticeImportDTO> inputType() {
        return NoticeImportDTO.class;
    }

    /** 取路径对应名称 -> 提供区分面辅料的模板名。 */
    @Override
    protected String templateFileName() {
        return kind.title + "导入模板.xlsx";
    }

    /** 说明合单和来源匹配规则 -> 补充当前有权填写的扩展字段。 */
    @Override
    protected List<String> templateInstructions() {
        // 所有来源均按可选项查找，导入不能直接代配库。
        var tips = new ArrayList<>(List.of(
                "同一分组号生成一张领料通知草稿，每单不超过 500 行。分组号留空逐行建单。审核、配库及转领料需另行操作。",
                "每组首行填写开单日期、来源类型、来源单号和发料仓。后续行可省略单头，若重复填写须与首行相同。",
                "日期格式 yyyy-MM-dd，需料日期不得早于开单日期。发料仓填写“编码 · 名称”，来源单号按已审单据填写。",
                "逐行填写来源行的完整选项文字和通知数量，数量须大于零，最多 16 位整数和 8 位小数。",
                "例如生产来源 MO001 · 第1行 · 用料1，外协来源 OS001 · 第1行。不同物料或规格不得混用来源行。"));
        // 不展示无权的选填项。
        if (keys.contains("mpsId")) tips.add("制单编号只可用于生产订单，制单须对应来源单且已审核。");
        if (!dynamic.isEmpty()) {
            // 复用公共的字典、人员与转义文本约定。
            tips.add("动态字段每行填写 字段名|值，多选用 \\n 分隔，竖线写 \\|，反斜杠写 \\\\。人员填唯一姓名。");
            dynamic.forEach(v -> tips.add((v.field().detail() ? "明细" : "单头") + "动态字段 " + v.field().name()
                    + " [" + v.field().code() + "]" + (v.field().required() ? "（必填）" : "")));
        }
        return tips;
    }

    /** 按授权顺序生成模板 -> 来源类型使用业务枚举 -> 提示分组必填。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        // 模板、上传解析和纠错使用完全相同的业务列。
        return keys.stream().map(key -> {
            // DTO 属性名与用户可见表头分别绑定。
            var column = ExcelImportTemplateColumnBO.builder().fieldName(key).title(TITLES.get(key));
            // 每组首行校验单头，避免后续行必须重复填写。
            if (kind.headers.contains(key) && kind.required.contains(key)) column.formatDescription("每组首行必填");
            // 只展示业务支持的来源。
            if ("sourceType".equals(key)) column.options(Arrays.stream(NoticeKind.Source.values()).map(v -> v.title).toList());
            return column.build();
        }).toList();
    }

    /** 检查纠错列 -> 合并组内单头 -> 逐行核对授权来源和数量 -> 按物理行回传。 */
    @Override
    protected List<NoticeUpdateDTO> validateAndConvert(List<ExcelImportRowDTO<NoticeImportDTO>> rows, ExcelImportErrors errors) {
        // 相同分组号共享一份准备对象。空号始终独立。
        var groups = new HashMap<String, NoticeUpdateDTO>();
        // 公共导入器要求返回元素与原始文件行数对应，保存时按对象身份去重。
        var prepared = new ArrayList<NoticeUpdateDTO>();
        // 同一需求跨组累计，前置检查只做纠错，最终额度以主单保存加锁后的结果为准。
        var claimed = new HashMap<String, BigDecimal>();
        // 数据库按整单保存合计，防止各行合法但合计超出整数位上限。
        var totals = new IdentityHashMap<NoticeUpdateDTO, BigDecimal>();
        for (var row : rows) {
            // 原始输入不能改写，保证校验失败后仍可在线纠正。
            var data = row.getData();
            // 只允许列定义中的字段，已撤权的可选列也不能用空字符串夹带。
            var raw = new BeanWrapperImpl(data);
            for (String key : TITLES.keySet()) {
                if (raw.isReadableProperty(key) && !keys.contains(key) && raw.getPropertyValue(key) != null) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION, "存在当前模板外的列，请重新下载模板");
                }
            }
            // 统一处理空白和重复分组号。
            String group = StringUtils.stripToNull(data.getGroupKey());
            // 保留原始行号供所有字段定位。
            int number = row.getRowNumber();
            // 同组后续行读取首行已经解析的单头。
            var doc = group == null ? new NoticeUpdateDTO() : groups.computeIfAbsent(group, ignored -> new NoticeUpdateDTO());
            // 从授权来源反查单头，不依赖调用者传入标识。
            readHeader(raw, doc, number, errors);
            // 明细按自身来源与扩展值分别准备。
            var line = new NoticeUpdateDTO.Item();
            // 使用本单头确定的单据、制单和仓库筛选候选需求。
            String label = StringUtils.stripToNull(data.getDemand());
            var option = label == null ? null : reference("demand", label, doc.getValues(), number, errors);
            if (option != null) {
                // 对同组重复来源行给出纠错入口。
                String demand = option.get("value").toString();
                if (doc.getLines().stream().anyMatch(previous -> demand.equals(previous.getValues().get("demand")))) {
                    errors.add(number, "demand", "同一张通知请合并相同来源行");
                    errors.add(number, "groupKey", "请核对分组号");
                }
                line.put("demand", demand);
            }
            // 只接受精确十进制，拒绝指数、负值、零和截断。
            String quantity = StringUtils.stripToNull(data.getQuantity());
            if (quantity != null) {
                if (!quantity.matches("[0-9]{1,16}(\\.[0-9]{1,8})?") || new BigDecimal(quantity).signum() <= 0) {
                    errors.add(number, "quantity", "通知数量须大于零，最多 16 位整数、8 位小数");
                } else {
                    // 单头和来源均按十进制累加，不依赖客户端精度。
                    var amount = new BigDecimal(quantity);
                    line.put("quantity", amount.stripTrailingZeros().toPlainString());
                    if (totals.merge(doc, amount, BigDecimal::add).compareTo(BigDecimal.TEN.pow(16)) >= 0) {
                        errors.add(number, "quantity", "同组通知数量合计超出 16 位整数");
                        errors.add(number, "groupKey", "请拆分分组或调整数量");
                    }
                    if (option != null) {
                        // 每张制单有独立上限。跨制单共用的生产用量由业务事务统一复核。
                        String scope = doc.getValues().get("sourceType") + ":" + doc.getValues().get("mpsId") + ":" + option.get("value");
                        if (NoticeKind.Source.independent(doc.getValues().get("sourceType"))) {
                            scope = doc.getValues().get("warehouseId") + ":" + scope;
                        }
                        var available = new BigDecimal(option.get("remaining").toString());
                        if (claimed.merge(scope, amount, BigDecimal::add).compareTo(available) > 0) {
                            errors.add(number, "quantity", "本批累计超过来源可用量，请核对通知数量");
                            errors.add(number, "demand", "请核对来源行");
                        }
                    }
                }
            }
            // 省略空白可选备注，禁止制造无权字段。
            if (StringUtils.isNotBlank(data.getLineRemark())) line.put("lineRemark", data.getLineRemark().strip());
            // 通过授权动态列的统一解析规则转换。
            if (keys.contains("rowExtensions")) line.setRowExtensions(parseDynamic(data.getRowExtensions(), true, number, errors));
            // 行数超过页面限制时由用户重新分组。
            doc.getLines().add(line);
            if (doc.getLines().size() > MAX_LINES) errors.add(number, "groupKey", "每张通知最多 500 行，请拆分分组");
            prepared.add(doc);
        }
        return prepared;
    }

    /** 先解析组首行 -> 后续行仅比较非空单头 -> 校验日期先后与单头动态值。 */
    private void readHeader(BeanWrapperImpl raw, NoticeUpdateDTO doc, int row, ExcelImportErrors errors) {
        // 只有同组首次进入才允许写单头。
        boolean first = doc.getLines() == null;
        if (first) doc.setLines(new ArrayList<>());
        // 先解析来源类型再查询单号，避免用一类单号匹配另一类单据。
        for (String key : kind.headers) {
            // 空字符串按省略处理，原文仍由公共解析器保留给用户纠错。
            String value = StringUtils.stripToNull((String) raw.getPropertyValue(key));
            if (value == null) {
                if (first && kind.required.contains(key)) errors.add(row, key, "每组首行请填写" + TITLES.get(key));
                continue;
            }
            if ("sourceType".equals(key)) {
                // 导入模板显示中文选项，纠错时兼容业务编码。
                String label = value;
                value = Arrays.stream(NoticeKind.Source.values())
                        .filter(type -> type.title.equals(label) || type.name().equals(label))
                        .map(Enum::name).findFirst().orElse(null);
                if (value == null) errors.add(row, key, "请按模板选择来源类型");
            } else if (LABELS.contains(key)) {
                // 来源行不在单头，其他关联项只取业务服务返回的唯一匹配键。
                var option = reference(key, value, doc.getValues(), row, errors);
                value = option == null ? null : option.get("value").toString();
            } else if ("date".equals(key) || "dueDate".equals(key)) {
                try {
                    // 固定日期格式和数据库年份范围，避免自然月自动归整。
                    if (value.length() != 10 || LocalDate.parse(value).getYear() < 1000) throw new IllegalArgumentException();
                } catch (DateTimeParseException | IllegalArgumentException invalid) {
                    errors.add(row, key, TITLES.get(key) + "请按 yyyy-MM-dd 填写有效日期");
                    continue;
                }
            }
            if (value == null) continue;
            // 以已匹配的关联主键比较，单头冲突不自动拆单。
            if (first) doc.put(key, value);
            else if (!value.equals(doc.getValues().get(key))) {
                errors.add(row, key, "与同组首行的" + TITLES.get(key) + "不一致");
                errors.add(row, "groupKey", "请核对分组号");
            }
        }
        // 格式已规范化，允许同日需料。
        String date = doc.getValues().get("date");
        String dueDate = doc.getValues().get("dueDate");
        if (first && date != null && dueDate != null && dueDate.compareTo(date) < 0) {
            errors.add(row, "date", "请核对开单日期");
            errors.add(row, "dueDate", "需料日期不能早于开单日期");
        }
        // 与单头静态字段共享合单约束。
        String text = (String) raw.getPropertyValue("extensions");
        if (keys.contains("extensions") && (first || StringUtils.isNotBlank(text))) {
            // 转换后的动态键值相同才视作同组。
            var fields = parseDynamic(text, false, row, errors);
            if (first) doc.setExtensions(fields);
            else if (!fields.equals(doc.getExtensions())) {
                errors.add(row, "extensions", "同组单头动态字段不一致");
                errors.add(row, "groupKey", "请核对分组号");
            }
        }
    }

    /** 限定授权来源 -> 按已解析单头查询选项 -> 对缺失、不可见和重名统一纠错。 */
    private Map<String, Object> reference(String key, String label, Map<String, String> header, int row, ExcelImportErrors errors) {
        // 超长内容由输入模型标出，不将其用作查询。
        if (label.length() > ("demand".equals(key) ? 1000 : "warehouseId".equals(key) ? 200 : 100)) return null;
        // 来源单按所属类别查询；仓库不依赖任何来源。
        String type = "warehouseId".equals(key) ? null : header.get("sourceType");
        if (!"warehouseId".equals(key) && type == null) return null;
        if ("mpsId".equals(key) && !NoticeKind.Source.plan.name().equals(type)) {
            errors.add(row, key, "只有生产订单来源可指定制单编号");
            return null;
        }
        // 已经从受控候选中核实过的单号才能用于查询制单和需求。
        boolean child = "mpsId".equals(key) || "demand".equals(key);
        if (child && !header.containsKey("sourceId")) return null;
        // 需求行必须在同一制单内匹配。
        Long source = child ? Long.valueOf(header.get("sourceId")) : null;
        Long mps = "demand".equals(key) && header.containsKey("mpsId") ? Long.valueOf(header.get("mpsId")) : null;
        // 单号选择器按文本检索，明细、制单和仓库可按来源一次复用全量候选。
        Long warehouse = null;
        if ("demand".equals(key) && NoticeKind.Source.independent(type)) {
            if (!header.containsKey("warehouseId")) return null;
            warehouse = Long.valueOf(header.get("warehouseId"));
        }
        var query = new NoticeController.OptionQuery(key, type, source, mps, warehouse, null,
                "sourceId".equals(key) ? label : null, null);
        // 仅匹配完整标签，不允许用主键猜测不可见记录。
        var matched = choices.computeIfAbsent(query, q -> service.options(kind, q)).stream()
                .filter(item -> label.equals(item.get("label"))).limit(2).toList();
        if (matched.size() != 1 || matched.getFirst().get("value") == null) {
            errors.add(row, key, TITLES.get(key) + "不可用或不唯一，请按当前页面的完整选项填写");
            return null;
        }
        return matched.getFirst();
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

    /** 按组去重 -> 在同一事务内由业务服务重新核对来源、占用及写权后保存。 */
    @Override
    protected void save(List<NoticeUpdateDTO> prepared) {
        // 不按值去重，不合并未填写分组号的相同行。
        var unique = Collections.newSetFromMap(new IdentityHashMap<NoticeUpdateDTO, Boolean>());
        // 导入没有审核、配库、转单或实存过账副作用。
        service.importBatch(kind, prepared.stream().filter(unique::add).toList());
    }

    /** 核对导出权 -> 重用完整列表筛选逐页读取 -> 检查文档与行数 -> 交给公共文件工具。 */
    public NoticeExcelVO export(NoticeController.Query query) {
        // 选择路径固定，禁止面辅料导出权互相替代。
        service.require(kind, "query");
        service.require(kind, "export");
        // 明细与批次各自有组权限；批次关联必须同时有权查看所属明细。
        boolean lines = service.authorized(kind, "lines");
        boolean lots = lines && service.authorized(kind, "allocations");
        // 获取当前可查看的全部动态字段，未授权组不得泄露行数。
        var visible = design.schema(kind.resource).fields().stream().filter(v -> lines || !v.field().detail()).toList();
        // 先确定最终标题，防止仅返回空列。
        var titles = new LinkedHashMap<String, String>();
        HEAD_OUT.stream().filter(key -> service.authorized(kind, key)).forEach(key -> titles.put(key, TITLES.get(key)));
        if (lines) LINE_OUT.stream().filter(key -> service.authorized(kind, key)).forEach(key -> titles.put(key, TITLES.get(key)));
        if (lots) LOT_OUT.stream().filter(key -> service.authorized(kind, key)).forEach(key -> titles.put(key, TITLES.get(key)));
        // 动态标题包含代码以区分重名字段。
        for (var v : visible) {
            var field = v.field();
            titles.put("dynamic:" + field.code(), (field.detail() ? "明细 · " : "单头 · ") + field.name() + " [" + field.code() + "]");
        }
        if (titles.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可导出的字段");
        // 只在获得明细项查看权后按行展开，禁止借单头重复次数推断明细数量。
        boolean expandLots = LOT_OUT.stream().anyMatch(titles::containsKey);
        boolean expand = expandLots || LINE_OUT.stream().anyMatch(titles::containsKey) || visible.stream().anyMatch(v -> v.field().detail());
        // 分页去重键不进入工作簿。
        var records = new HashSet<String>();
        // 公共动态列组件只接收已经授权的文本。
        var rows = new ArrayList<Map<String, String>>();
        // 始终以首次查询总数为准，结果变化则整批停止。
        long expected = -1;
        for (int page = 1; page == 1 || records.size() < expected; page++) {
            // 保留全部筛选条件，忽略用户当前页码。
            var current = service.exportPage(kind, query.exportPage(page));
            if (page == 1) expected = current.total();
            if (expected != current.total() || expected > records.size() && current.list().isEmpty()) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "筛选结果已变化，请刷新后重新导出");
            }
            for (var entry : current.list()) {
                // 每张通知在完整结果内只能出现一次。
                var header = entry.fields();
                if (!records.add(Objects.requireNonNull(header.get("id")).toString()) || records.size() > expected) {
                    throw new BusinessException(UserErrorCode.PARAM_ERROR, "筛选结果已变化，请刷新后重新导出");
                }
                // 部分授权时允许只输出单头。
                var details = expand && header.get("lines") instanceof List<?> list ? list : List.of();
                if (rows.size() + Math.max(1L, details.size()) > MAX_ROWS_OUT) {
                    throw new BusinessException(UserErrorCode.PARAM_ERROR, "超出工作表容量，请缩小筛选范围");
                }
                // 按稳定的通知行主键归集多个批次，不能使用排序号匹配。
                var byLine = new HashMap<String, List<Map<?, ?>>>();
                if (expandLots && header.get("allocations") instanceof List<?> allocations) {
                    for (Object item : allocations) {
                        if (item instanceof Map<?, ?> lot && lot.get("lineId") != null) {
                            byLine.computeIfAbsent(lot.get("lineId").toString(), ignored -> new ArrayList<>()).add(lot);
                        }
                    }
                }
                // 缺少可见明细不额外制造一行假配库记录。
                if (details.isEmpty()) rows.add(cells(header, Map.of(), List.of(), titles.keySet(), visible));
                for (Object item : details) {
                    // 使用已通过业务字段过滤的关联标签，不读取持久化实体。
                    var line = (Map<?, ?>) item;
                    rows.add(cells(header, line, byLine.getOrDefault(Objects.toString(line.get("id")), List.of()), titles.keySet(), visible));
                }
            }
        }
        // 将有序标题对应的单元格交给已支持动态列的导出工具。
        var columns = new ArrayList<DynamicColumn>();
        titles.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(row -> row.get(key)).toList())));
        log.info("{}导出 - 生成工作表, rowCount: {}", kind.title, rows.size());
        return new NoticeExcelVO(rows, columns);
    }

    /** 逐列定位单头、明细与批次 -> 统一转换枚举、十进制值与动态选项 -> 检查单元格上限。 */
    private Map<String, String> cells(Map<?, ?> header, Map<?, ?> line, List<Map<?, ?>> lots, Set<String> keys, List<Visible> visible) {
        // 不允许未经明确授权的属性写入工作表。
        var cells = new HashMap<String, String>();
        for (String key : keys) {
            if (key.startsWith("dynamic:")) continue;
            // 可见批次按相同顺序换行展示，保持批次、数量和下游一一对应。
            if (LOT_OUT.contains(key)) cells.put(key, String.join("\n", lots.stream().map(lot -> display(key, lot)).toList()));
            else cells.put(key, display(key, LINE_OUT.contains(key) ? line : header));
        }
        for (var v : visible) {
            // 行动态列和单头动态字段严格隔离。
            var source = v.field().detail() ? line.get("rowExtensions") : header.get("extensions");
            if (source instanceof Map<?, ?> values && values.get(v.field().code()) instanceof List<?> items) {
                // 人员、字典只使用本次授权的显示值。
                cells.put("dynamic:" + v.field().code(), PageWorkbook.display(v, items.stream().map(Object::toString).toList()));
            }
        }
        if (cells.values().stream().anyMatch(text -> text.length() > 32767)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "单元格超出 Excel 长度上限，请减少单行配库批次或动态字段内容");
        }
        return cells;
    }

    /** 仅提取已授权标签 -> 空值留空 -> 将枚举和数量转换为可读文本。 */
    private String display(String key, Map<?, ?> row) {
        // 缺失标签不能直接输出主键。
        String text = Objects.toString(row.get(LABELS.contains(key) ? key + "Label" : key), "");
        if (text.isBlank()) return "";
        // 数量用十进制字符串保留精度并去除无意义尾零。
        return switch (key) {
            case "status" -> NoticeKind.Status.valueOf(text).title;
            case "sourceType" -> NoticeKind.Source.valueOf(text).title;
            case "createTime", "updateTime" -> text.replace('T', ' ');
            case "quantity", "totalQuantity", "remaining", "allocatedQuantity" -> new BigDecimal(text).stripTrailingZeros().toPlainString();
            default -> text;
        };
    }
}
