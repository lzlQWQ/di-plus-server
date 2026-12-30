package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationImportDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO.TITLES;

/**
 * 每次请求单独创建，防止 14 类单据的勾选权限、关联选项和分组状态跨请求混用。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class CooperationImporter extends AbstractExcelImporter<CooperationImportDTO, CooperationUpdateDTO> {
    private final CooperationService service;
    private final CooperationExcelService excel;
    private final FieldAccess access;
    private final PageDesignService design;
    /** 与新增 DTO 的明细条数上限一致。 */
    private static final int MAX_LINES = 500;
    /** 普通选项接口每个关键词最多返回一百条，截断结果不能证明名称唯一。 */
    private static final int OPTIONS_LIMIT = 100;
    /** 本请求所属的业务单据。 */
    private CooperationKind kind;
    /** 按授权裁剪后的模板字段顺序。 */
    private final List<String> keys = new ArrayList<>();
    /** 当前允许新增的单头和行动态字段。 */
    private List<Visible> dynamic;
    /** 同表重复关联值仅匹配一次，查询上下文包含单头、仓库和物料。 */
    private final Map<List<Object>, List<Map<String, Object>>> references = new HashMap<>();

    /** 执行流程：初始化公共导入协议 -> 注入单据、授权与动态设计能力。 */
    public CooperationImporter(Validator validator, CooperationService service, CooperationExcelService excel,
                               FieldAccess access, PageDesignService design) {
        super(validator);
        this.service = service;
        this.excel = excel;
        this.access = access;
        this.design = design;
    }

    /** 执行流程：绑定受控单据枚举 -> 返回调用方当前持有的请求实例。 */
    public CooperationImporter forKind(CooperationKind kind) {
        this.kind = kind;
        return this;
    }

    /** 执行流程：按本次请求重算模板 -> 只返回表格纠错所需的信息。 */
    public List<CooperationExcelVO.Column> editableColumns() {
        // 模板、首次上传、重传、纠错列都先校验同一组权限。
        checkAccess();
        return keys.stream().map(key -> new CooperationExcelVO.Column(key, TITLES.get(key))).toList();
    }

    /** 执行流程：检查查看及来源 -> 检查新增填写。 */
    private boolean writable(String key) {
        // 附图只从详情选择本人有权文件，禁止将文件主键放入通用模板。
        if ("receiptImage".equals(key)) return false;
        // 旧模板没有能唯一定位冻结用料的业务键，禁止按名称反查或生成断开的订单引用。
        if (kind == CooperationKind.material && ("productionId".equals(key) || "sourceBomId".equals(key))) return false;
        // 手开加工单无须生产转单权，但生产关联列必须单独授权。
        if (Set.of("productionId", "productionLineId", "mpsId").contains(key)
                && !CooperationService.granted(kind.permission + "transfer")) return false;
        // 单头和明细共用所属单据的新增资源。
        return service.authorized(kind, key) && access.canEdit(kind.resource + "Create", key);
    }

    /** 执行流程：校验入口和明细组 -> 按可写列生成模板 -> 缺必填权限时整体拒绝。 */
    @Override
    protected void checkAccess() {
        // 仅导入权限不足以创建业务单据或转单。
        service.require(kind, "query");
        service.require(kind, "import");
        service.require(kind, "add");
        if (kind.posting) service.require(kind, "transfer");
        // 复核整个子表的创建权限。
        if (!service.authorized(kind, "status") || !writable("lines") || !kind.required.stream().allMatch(this::writable)
                || kind == CooperationKind.process && !writable("styleId")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少外协单据必填项或明细组的新增、来源权限");
        }
        // 以最新可见动态字段为准，不允许上传其他模块或只读属性。
        dynamic = design.schema(kind.resource).fields().stream().filter(Visible::create).toList();
        keys.clear();
        keys.add("groupKey");
        kind.headers.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> !v.field().detail())) keys.add("extensions");
        kind.columns.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> v.field().detail())) keys.add("rowExtensions");
    }

    /** 执行流程：向公共导入器提供仅含字符串字段的原始 DTO。 */
    @Override
    protected Class<CooperationImportDTO> inputType() {
        return CooperationImportDTO.class;
    }

    /** 执行流程：用固定单据名生成模板文件名。 */
    @Override
    protected String templateFileName() {
        return kind.title + "导入模板.xlsx";
    }

    /** 执行流程：生成单据规则 -> 附加当前用户能填写的动态字段清单。 */
    @Override
    protected List<String> templateInstructions() {
        // 分组号为文件内临时标识，不覆盖已保存单号。
        var tips = new ArrayList<>(List.of(
                "每行一条明细。同一分组号合成一张草稿，每行重复填写相同单头。分组号留空则逐行建单。",
                "日期按 yyyy-MM-dd 填写。关联填可见完整标签或档案编码，跟单员只填唯一姓名，不填系统主键。",
                "来源明细示例：来源单号 · 第1行。库存批次按选择器中的完整文字填写。",
                kind == CooperationKind.consume ? "数量列填写实耗，可为零。损耗数量可空，实耗与损耗合计必须大于零。"
                        : "明细数量必须大于零，单价和其他费用不能为负数。单号由系统分配，整批只新增。"));
        if (kind.outside()) tips.add("仅引用已过账的领料明细，仓库填原领料仓库。批次自动继承，无需填写。");
        if (kind.columns.contains("binId")) tips.add("入库库位可空，填写时须为本仓启用的库位编码或完整标签。");
        if (!dynamic.isEmpty()) {
            // 沿用整档明细转义和动态工作簿字典、人员输入格式。
            tips.add("动态字段一格多行，每行填 字段名|值。多选用 \\n 分隔，竖线写 \\|，反斜杠写 \\\\。人员填姓名。");
            dynamic.forEach(v -> tips.add((v.field().detail() ? "明细" : "单头") + "动态字段：" + v.field().name()
                    + " [" + v.field().code() + "]" + (v.field().required() ? "（必填）" : "")));
        }
        return tips;
    }

    /** 执行流程：按目录生成授权表头 -> 对混合行提供行类型选项。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        // 必填属性由公共层读取 DTO；条件必填单独在列提示中说明。
        return keys.stream().map(key -> {
            var column = ExcelImportTemplateColumnBO.builder().fieldName(key).title(TITLES.get(key));
            if (kind.required.contains(key)) column.formatDescription("本单据必填");
            if ("lineType".equals(key)) column.options(kind.bom() ? List.of("产出", "用料") : List.of("产出"));
            return column.build();
        }).toList();
    }

    /** 执行流程：拒绝越权列 -> 转换每一行 -> 同组校验单头并保留原行位置。 */
    @Override
    protected List<CooperationUpdateDTO> validateAndConvert(List<ExcelImportRowDTO<CooperationImportDTO>> rows,
                                                            ExcelImportErrors errors) {
        // 转换结果与输入行一一对应，重复分组复用同一单据实例。
        var result = new ArrayList<CooperationUpdateDTO>();
        var groups = new HashMap<String, CooperationUpdateDTO>();
        for (var row : rows) {
            // 纠错接口不信任客户端原来下载的可见列。
            var raw = new BeanWrapperImpl(row.getData());
            for (String field : TITLES.keySet()) {
                if (raw.isReadableProperty(field) && !keys.contains(field) && raw.getPropertyValue(field) != null) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION, "存在当前模板外的列，请重新下载模板");
                }
            }
            // 单头先解析，明细再用同一行的真实来源主键匹配。
            var input = convert(row, raw, errors);
            var group = StringUtils.stripToNull(row.getData().getGroupKey());
            var document = group == null ? input : groups.computeIfAbsent(group, ignored -> input);
            if (document != input) {
                // 出错时同时允许修改分组号，不自动覆盖已有单头。
                for (String key : kind.headers) {
                    if (!Objects.equals(document.getValues().get(key), input.getValues().get(key))) {
                        errors.add(row.getRowNumber(), key, "同组" + TITLES.get(key) + "不一致");
                        errors.add(row.getRowNumber(), "groupKey", "请核对分组号");
                    }
                }
                if (!Objects.equals(document.getExtensions(), input.getExtensions())) {
                    errors.add(row.getRowNumber(), "extensions", "同组单头动态字段不一致");
                    errors.add(row.getRowNumber(), "groupKey", "请核对分组号");
                }
                document.getLines().addAll(input.getLines());
            }
            if (document.getLines().size() > MAX_LINES) {
                errors.add(row.getRowNumber(), "groupKey", "每张单据最多 500 行，请拆分分组");
            }
            result.add(document);
        }
        return result;
    }

    /** 执行流程：逐列转换原始值 -> 归入单头或明细 -> 校验动态字段。 */
    private CooperationUpdateDTO convert(ExcelImportRowDTO<CooperationImportDTO> row, BeanWrapperImpl raw,
                                         ExcelImportErrors errors) {
        // 两个可写映射仅接收固定目录内的字段。
        var document = new CooperationUpdateDTO();
        var item = new CooperationUpdateDTO.Item();
        // 只复用本行已唯一定位且经授权的来源字段，不能借助通用档案搜索探测隐藏的内建款。
        Map<String, Object> source = new HashMap<>();
        int number = row.getRowNumber();
        for (String key : keys) {
            if (!kind.headers.contains(key) && !kind.columns.contains(key)) continue;
            // 空白选填项不构造赋值，防止以空值写入只读列。
            String text = StringUtils.stripToNull((String) raw.getPropertyValue(key));
            if (text == null) {
                if (kind.required.contains(key)) errors.add(number, key, TITLES.get(key) + "必填");
                continue;
            }
            try {
                // 仅关联字段查询权限范围内的候选项；普通字符串按原值保存。
                String value = key.endsWith("Id") ? resolve(key, text, document.getValues(), item.getValues(), source)
                        : normalize(key, text);
                if (kind.headers.contains(key)) document.put(key, value);
                else item.put(key, value);
            } catch (BusinessException invalid) {
                // 仅业务格式错误允许纠错，权限或系统失败必须终止整批。
                if (invalid.getErrorCode() != UserErrorCode.PARAM_ERROR) throw invalid;
                errors.add(number, key, TITLES.get(key) + "：" + invalid.getMessage());
            } catch (IllegalArgumentException e) {
                errors.add(number, key, TITLES.get(key) + "格式错误、超出范围或未唯一匹配可用选项");
            }
        }
        // 日期均已标准化，格式错误时不再执行前后比较。
        var header = document.getValues();
        if (header.containsKey("date") && header.containsKey("dueDate")
                && header.get("dueDate").compareTo(header.get("date")) < 0) {
            errors.add(number, "dueDate", "交期不能早于开单日期");
        }
        // 两类加工单允许用料，成品、物料各自使用对应档案。
        var values = item.getValues();
        // 核销允许纯损耗行，实耗和损耗同时为零时定位原工作表行。
        if (kind == CooperationKind.consume && "0".equals(values.get("quantity"))
                && "0".equals(values.getOrDefault("lossQuantity", "0"))) {
            errors.add(number, "quantity", "实耗和损耗合计必须大于零");
        }
        if (kind.bom()) {
            boolean rawLine = "BOM".equals(values.get("lineType")) || kind == CooperationKind.material;
            String reference = rawLine ? "materialId" : "styleId";
            if (!values.containsKey(reference)) {
                if (!keys.contains(reference)) throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少当前行必填关联的新增权限");
                errors.add(number, reference, TITLES.get(reference) + "必填");
            }
            for (String wrong : rawLine ? List.of("styleId", "productionLineId", "po", "color", "size") : List.of("materialId", "spec")) {
                if (values.containsKey(wrong)) errors.add(number, wrong, "请核对行类型和" + TITLES.get(wrong));
            }
        }
        // 主表和子行即使未填值亦要校验必填。
        document.setExtensions(parseDynamic(row.getData().getExtensions(), false, number, errors));
        item.setRowExtensions(parseDynamic(row.getData().getRowExtensions(), true, number, errors));
        document.setLines(new ArrayList<>(List.of(item)));
        return document;
    }

    /** 执行流程：按明细类型和单据类别转换 -> 规范化日期与十进制值。 */
    private String normalize(String key, String text) {
        if ("lineType".equals(key)) {
            // 用料行只有两类加工单允许。
            if ("产出".equals(text) || "成品".equals(text) || "OUTPUT".equals(text)) return "OUTPUT";
            if (kind.bom() && ("用料".equals(text) || "BOM".equals(text))) return "BOM";
            throw new IllegalArgumentException();
        }
        if ("date".equals(key) || "dueDate".equals(key)) return CooperationService.parse(LocalDate.class, text, key).toString();
        if ("rollCount".equals(key)) return CooperationService.parse(Long.class, text, key).toString();
        if (Set.of("quantity", "lossQuantity", "price", "extraFee").contains(key)) {
            // 只接受十进制文本，避免指数展开、舍入或浮点丢失精度。
            BigDecimal decimal = (BigDecimal) CooperationService.parse(BigDecimal.class, text, key);
            if (kind != CooperationKind.consume && "quantity".equals(key) && decimal.signum() == 0) throw new IllegalArgumentException();
            return decimal.stripTrailingZeros().toPlainString();
        }
        return CooperationService.parse(String.class, text, key).toString();
    }

    /** 执行流程：按所属单据或仓库物料确定选项范围 -> 校验可见匹配唯一 -> 返回内部关联键。 */
    private String resolve(String key, String raw, Map<String, String> header, Map<String, String> line,
                           Map<String, Object> source) {
        // 已指定子件制单或加工来源时，款号、入库规格须与本行带出的授权值一致。
        if (("styleId".equals(key) || "skuId".equals(key)) && source.get(key) != null) {
            var label = Objects.toString(source.get("styleId".equals(key) ? "styleName" : "skuName"), "");
            if (label.equals(raw) || "styleId".equals(key) && label.startsWith(raw + " · ")) return source.get(key).toString();
            throw new IllegalArgumentException();
        }
        // 先把原始文字解到单头，再查询其明细；人员仅接受完整姓名。
        Long parent = switch (key) {
            case "stockId" -> (kind == CooperationKind.fabricissue || kind == CooperationKind.accessoryissue)
                    && line.containsKey("sourceLineId") ? Long.valueOf(line.get("sourceLineId")) : null;
            case "sourceLineId" -> Long.valueOf(header.get("sourceId"));
            case "skuId" -> Long.valueOf(line.get("styleId"));
            case "productionLineId", "mpsId" -> Long.valueOf(header.get("productionId"));
            default -> null;
        };
        Long warehouse = key.equals("stockId") || key.equals("binId") ? Long.valueOf(header.get("warehouseId")) : null;
        Long material = key.equals("stockId") ? Long.valueOf(line.get("materialId")) : null;
        Long process = key.equals("productionLineId") && header.containsKey("processId")
                ? Long.valueOf(header.get("processId")) : null;
        // 编码查询只取标签首段；有相同编码时仍以完整文字区分。
        boolean coded = Set.of("styleId", "materialId", "warehouseId", "binId", "supplierId", "factoryId").contains(key);
        String keyword = coded || key.equals("stockId") ? StringUtils.substringBefore(raw, " · ") : raw;
        // 两张子件制单可引用同一套装生产行，候选缓存和查询都必须按单头制单分开。
        Long mps = key.equals("productionLineId") && header.containsKey("mpsId") ? Long.valueOf(header.get("mpsId")) : null;
        var context = Arrays.<Object>asList(key, keyword, parent, warehouse, material, process, mps);
        var options = references.computeIfAbsent(context,
                ignored -> mps == null ? service.options(kind, key, keyword, parent, warehouse, material, process)
                        : service.options(kind, key, keyword, parent, warehouse, material, process, null, mps));
        // 规格候选有上限，截断后无法证明原完整标签唯一，不能猜测导入目标。
        if ((parent == null || "skuId".equals(key)) && options.size() >= OPTIONS_LIMIT) throw new IllegalArgumentException();
        // 对歧义、超出授权和不存在使用相同提示，不透露候选项。
        var matches = options.stream().filter(option -> {
            var label = Objects.toString(option.get("label"), "");
            // 已填写主条码或外部码时仍要求完整标签匹配，旧表原规格名只接受唯一命中。
            if ("skuId".equals(key)) return label.equals(raw) || raw.equals(option.get("skuName"));
            return label.equals(raw) || coded && label.startsWith(raw + " · ");
        }).toList();
        if (matches.size() != 1) throw new IllegalArgumentException();
        if (mps != null || "sourceLineId".equals(key) && (kind == CooperationKind.processin
                || kind == CooperationKind.processreturn || kind == CooperationKind.settle)) source.putAll(matches.getFirst());
        return matches.getFirst().get("value").toString();
    }

    /** 执行流程：解析转义键值对 -> 仅匹配可写字段 -> 按字段类型转换并检查必填。 */
    private Map<String, List<String>> parseDynamic(String text, boolean detail, int row, ExcelImportErrors errors) {
        // 同名的单头与明细字段不可互相赋值。
        var result = new LinkedHashMap<String, List<String>>();
        var fields = dynamic.stream().filter(v -> v.field().detail() == detail).toList();
        String key = detail ? "rowExtensions" : "extensions";
        try {
            // 允许字段名或唯一代码，避免同名字段串值。
            for (var pair : ExcelDetailCells.parse(text, 2)) {
                var matched = fields.stream().filter(v -> v.field().code().equals(pair.getFirst())
                        || v.field().name().equals(pair.getFirst())).toList();
                if (matched.size() != 1 || pair.getLast() == null) throw new IllegalArgumentException();
                var visible = matched.getFirst();
                var parsed = PageWorkbook.parse(visible, pair.getLast(), row);
                if (result.putIfAbsent(visible.field().code(), parsed) != null) throw new IllegalArgumentException();
            }
        } catch (BusinessException | IllegalArgumentException invalid) {
            // 不回显姓名、原值或受限字段名。
            errors.add(row, key, TITLES.get(key) + "格式、权限、选项或重复项错误，请按模板填写");
        }
        for (var v : fields) {
            if (v.field().required() && Boolean.TRUE.equals(v.field().serverValidate())
                    && result.getOrDefault(v.field().code(), List.of()).isEmpty()) {
                errors.add(row, key, v.field().name() + "必填");
            }
        }
        return result;
    }

    /** 执行流程：按准备对象身份去重 -> 通过 Spring 代理在同一事务内逐单写入。 */
    @Override
    protected void save(List<CooperationUpdateDTO> prepared) {
        // 同一组中的每一行引用同一个 DTO，空分组号始终单独保存。
        excel.saveAll(kind, prepared.stream().distinct().toList());
    }
}
