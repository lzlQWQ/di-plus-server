package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO;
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

import static com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO.TITLES;

/**
 * 每次请求单独创建，防止不同单据的勾选权限、关联选项和分组状态跨请求混用。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class StockImporter extends AbstractExcelImporter<StockImportDTO, StockUpdateDTO> {
    private final StockService service;
    private final StockExcelService excel;
    private final FieldAccess access;
    private final PageDesignService design;
    /** 与新增 DTO 的明细条数上限一致。 */
    private static final int MAX_LINES = 500;
    /** 普通选项接口每个关键词最多返回一百条，截断结果不能证明名称唯一。 */
    private static final int OPTIONS_LIMIT = 100;
    /** 本请求所属的业务单据。 */
    private StockKind kind;
    /** 按授权裁剪后的模板字段顺序。 */
    private final List<String> keys = new ArrayList<>();
    /** 当前允许新增的单头和行动态字段。 */
    private List<Visible> dynamic;
    /** 同表重复关联值仅匹配一次，查询按仓库和往来单位隔离。 */
    private final Map<List<Object>, List<Map<String, Object>>> references = new HashMap<>();

    /** 执行流程：初始化公共导入协议 -> 注入单据、授权与动态设计能力。 */
    public StockImporter(Validator validator, StockService service, StockExcelService excel,
                               FieldAccess access, PageDesignService design) {
        super(validator);
        this.service = service;
        this.excel = excel;
        this.access = access;
        this.design = design;
    }

    /** 执行流程：绑定受控单据枚举 -> 返回调用方当前持有的请求实例。 */
    public StockImporter forKind(StockKind kind) {
        this.kind = kind;
        return this;
    }

    /** 执行流程：按本次请求重算模板 -> 只返回表格纠错所需的信息。 */
    public List<StockExcelVO.Column> editableColumns() {
        // 模板、首次上传、重传、纠错列都先校验同一组权限。
        checkAccess();
        return keys.stream().map(key -> new StockExcelVO.Column(key, StockExcelVO.title(kind, key))).toList();
    }

    /** 执行流程：检查查看及来源 -> 检查新增填写。 */
    private boolean writable(String key) {
        // 附图只从详情选择本人有权文件，禁止将文件主键放入通用模板。
        if ("receiptImage".equals(key)) return false;
        if (kind == StockKind.factoryreject && "price".equals(key) && !StockService.granted(kind.permission + "price")) return false;
        // 专用动作缺权时不在导入模板或重传白名单开放该字段。
        if (kind == StockKind.frame && "frameCode".equals(key) && !StockService.granted(kind.permission + "pack")) return false;
        if (kind == StockKind.otherin && "barcode".equals(key) && !StockService.granted(kind.permission + "opening")) return false;
        if (kind == StockKind.transfer) {
            var permission = switch (key) {
                case "targetColor", "targetSpec" -> "reclassify";
                case "colorSeries" -> "color";
                case "releaseTrack" -> "release";
                case "scanCode" -> "scan";
                default -> null;
            };
            if (permission != null && !StockService.granted(kind.permission + permission)) return false;
        }
        // 销售可直接出库，缺转单授权只移除承接列，正常导入仍可使用。
        if (kind == StockKind.sale && "sourceLineId".equals(key)
                && !StockService.granted(kind.permission + "transfer")) return false;
        // 单头和明细共用所属单据的新增资源。
        return service.authorized(kind, key) && access.canEdit(kind.resource + "Create", key);
    }

    /** 执行流程：校验入口和明细组 -> 按可写列生成模板 -> 缺必填权限时整体拒绝。 */
    @Override
    protected void checkAccess() {
        // 仅导入权限不足以创建业务单据。
        service.require(kind, "query");
        service.require(kind, "import");
        service.require(kind, "add");
        // 强制依赖上游单据的入口应先复核转单授权，不能绕过选单直接导入。
        if (kind == StockKind.selfin || kind == StockKind.factoryreject || kind == StockKind.salereturn) {
            service.require(kind, "transfer");
        }
        // 复核整个子表的创建权限。
        if (!service.authorized(kind, "status") || !writable("lines") || !kind.required.stream().allMatch(this::writable)
                || kind != StockKind.selfin && !kind.lot() && !writable("materialId") && !writable("styleId")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少库存单据必填项或明细组的新增、来源权限");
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
    protected Class<StockImportDTO> inputType() {
        return StockImportDTO.class;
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
                "日期按 yyyy-MM-dd 填写。关联填可见完整标签或唯一编码，不填系统主键。整批只新增，不直接过账。",
                "数量、单价最多 26 位整数和 10 位小数，请按文本填写，避免 Excel 舍入或丢失前导零。"));
        // 只有可手填批次的模板才需要说明区分重名批次的方式。
        if (kind == StockKind.sale && keys.contains("sourceLineId")) {
            // 承接配货时，保留批次交叉核验并允许直接出库的行混填。
            tips.add("配货单行留空则按仓库批次直接出库。承接配货请填已过账单号#行号和该行原批号、客户及仓库。");
        } else if (kind.dedicatedLedger() != null) {
            String category = kind.dedicatedLedger().materialKind();
            tips.add(kind.receipt() ? "请填写已启用的" + category + "物料编码，按采购单位入库。"
                    : "请填写所选仓库的" + category + "批号，重名时请填写完整批次标签。");
        } else if (kind.columns.contains("lotId")) {
            tips.add("来源批次须属于所填仓库。相同批号请填完整标签，仍有重名时请在页面选取，避免扣错批次。");
        } else if (kind == StockKind.selfin) {
            tips.add("填写已审核的生产报工单号。款号、PO、颜色和尺码自动带入。子款制单的货品规格留空即可按配码带入。");
        } else if (kind == StockKind.salereturn) {
            // 退货只承接原单，不能在表格变更销售批次或单价。
            tips.add("销售出库单行填已过账单号#行号，客户和仓库须与原单一致。按原批次和单价退货。");
        } else {
            tips.add("物料编码和款号二选一。只能填写有权在该仓库操作的商品。");
        }
        if (keys.contains("lotId") && kind.dedicatedLedger() == null && kind != StockKind.roll && kind != StockKind.frame) {
            tips.add("直接选成品批次可填“条码:完整码值”，如“条码:00071”。批号重名、规格或批次不唯一时填完整批次标签，承接配货仍填原批号。");
        }
        tips.add(switch (kind) {
            case factoryreject -> "退厂数量须大于零。批次须来自所填加工厂的已过账入库单，调拨批次逐级核对原厂。";
            case allocate -> "配货数量须大于零。保存即预占库存，配货过账后由销售出库承接。";
            case salereturn -> "数量须大于零，原销售行的累计退货量不能超过已出库数量。";
            case selfin -> "入库量须大于零且不超过报工合格余量。普通生产行按总量、子款按制单配码件数分别扣除自制和外协占用。";
            case count, toolcount, consumecount -> "实盘数量允许为零，导入时锁定账面快照，过账前库存变动须重新盘点。";
            case adjust -> "调整数量为正表示增加，为负表示减少，不能为零。请填写原因。";
            case safety -> "安全下限允许为零，安全上限可不填，填写时不能低于下限。颜色或规格留空覆盖全部，设置不能重叠。";
            case transfer -> "数量须大于零。跨仓须核对目标库位。同仓限物料变批、换色规、色系或整批释放跟单，释放列填写 true。";
            case tooltransfer, consumetransfer -> "数量须大于零。仓库和目标仓库不能相同，目标库位须属于目标仓库。";
            case frame -> "一行一个辅料唯一码，须为正数。同一框码使用同一分组号，来源须在同一库位。";
            case roll -> "一行一卷，数量须大于零，卷匹条码不可重复。";
            default -> "数量须大于零，单价不可为负。";
        });
        if (!dynamic.isEmpty()) {
            // 沿用整档明细转义和动态工作簿字典、人员输入格式。
            tips.add("动态字段一格多行，每行填 字段名|值。多选用 \\n 分隔，竖线写 \\|，反斜杠写 \\\\。人员填姓名。");
            dynamic.forEach(v -> tips.add((v.field().detail() ? "明细" : "单头") + "动态字段：" + v.field().name()
                    + " [" + v.field().code() + "]" + (v.field().required() ? "（必填）" : "")));
        }
        return tips;
    }

    /** 执行流程：按目录生成授权表头 -> 标明业务必填和条件必填项。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        // 必填属性由公共层读取 DTO；条件必填单独在列提示中说明。
        return keys.stream().map(key -> {
            var column = ExcelImportTemplateColumnBO.builder().fieldName(key).title(StockExcelVO.title(kind, key));
            if (kind.required.contains(key)) column.formatDescription("本单据必填");
            if ("materialId".equals(key) && kind.dedicatedLedger() != null) {
                column.formatDescription("必填，请填写" + kind.dedicatedLedger().materialKind() + "物料编码");
            } else if ("materialId".equals(key) || "styleId".equals(key)) column.formatDescription("物料编码和款号二选一");
            return column.build();
        }).toList();
    }

    /** 执行流程：拒绝越权列 -> 转换每一行 -> 同组校验单头并保留原行位置。 */
    @Override
    protected List<StockUpdateDTO> validateAndConvert(List<ExcelImportRowDTO<StockImportDTO>> rows,
                                                            ExcelImportErrors errors) {
        // 转换结果与输入行一一对应，重复分组复用同一单据实例。
        var result = new ArrayList<StockUpdateDTO>();
        var groups = new HashMap<String, StockUpdateDTO>();
        // 卷匹条码跨单唯一，盘点批次和安全库存商品在同组内唯一。
        var barcodes = new HashSet<String>();
        var groupedItems = new HashSet<List<String>>();
        // 跨分组累计同一配货行或销售行的本次用量，避免各分组重复使用同一份余量。
        var sourceDemand = new HashMap<String, BigDecimal>();
        for (var row : rows) {
            // 纠错接口不信任客户端原来下载的可见列。
            var raw = new BeanWrapperImpl(row.getData());
            for (String field : TITLES.keySet()) {
                if (raw.isReadableProperty(field) && !keys.contains(field) && raw.getPropertyValue(field) != null) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION, "存在当前模板外的列，请重新下载模板");
                }
            }
            // 单头先解析，明细再用同一行的真实来源主键匹配。
            var input = convert(row, raw, errors, sourceDemand);
            var group = StringUtils.stripToNull(row.getData().getGroupKey());
            var document = group == null ? input : groups.computeIfAbsent(group, ignored -> input);
            var values = input.getLines().getFirst().getValues();
            if ((kind == StockKind.roll || kind == StockKind.frame || kind == StockKind.otherin) && values.containsKey("barcode")
                    && !barcodes.add(values.get("barcode"))) {
                errors.add(row.getRowNumber(), "barcode", "卷匹条码与本文件其他行重复");
            }
            if (group != null && (kind.stocktake() || kind == StockKind.safety)) {
                String key = kind.lot() ? "lotId" : values.containsKey("styleId") ? "styleId" : "materialId";
                if (values.containsKey(key) && !groupedItems.add(List.of(group, key, values.get(key),
                        values.getOrDefault("color", ""), values.getOrDefault("spec", "")))) {
                    errors.add(row.getRowNumber(), key, "同组" + StockExcelVO.title(kind, key) + "重复");
                }
            }
            if (document != input) {
                // 出错时同时允许修改分组号，不自动覆盖已有单头。
                for (String key : kind.headers) {
                    if (!Objects.equals(document.getValues().get(key), input.getValues().get(key))) {
                        errors.add(row.getRowNumber(), key, "同组" + StockExcelVO.title(kind, key) + "不一致");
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

    /**
     * 执行流程：逐列转换原始值 -> 按单头、明细归集 -> 按可见来源余量预检本批需求 -> 校验动态字段。
     *
     * @param row 用户提交的原始物理行
     * @param raw 仅按模板字段名读取的原文
     * @param errors 可修正的业务错误按原列回传，权限异常直接终止
     * @param sourceDemand 同一工作簿内每个上游行的累计用量
     * @return 尚未合并同组明细的单行建单请求
     */
    private StockUpdateDTO convert(ExcelImportRowDTO<StockImportDTO> row, BeanWrapperImpl raw,
                                  ExcelImportErrors errors, Map<String, BigDecimal> sourceDemand) {
        // 两个可写映射仅接收固定目录内的字段。
        var document = new StockUpdateDTO();
        var item = new StockUpdateDTO.Item();
        int number = row.getRowNumber();
        // 已选的配货或销售行唯一确定原批次和可转数量，不再从同名的其他批次中选取。
        Map<String, Object> source = null;
        Long progressStyle = null;
        // 子单明确指定唯一规格，不能用同色同码的其他规格替代。
        String childSku = null;
        String childLabel = null;
        for (String key : keys) {
            if (!kind.headers.contains(key) && !kind.columns.contains(key)) continue;
            // 空白选填项不构造赋值，防止以空值写入只读列。
            String text = StringUtils.stripToNull((String) raw.getPropertyValue(key));
            if (text == null) {
                if (kind.required.contains(key)) errors.add(number, key, StockExcelVO.title(kind, key) + "必填");
                continue;
            }
            try {
                // 可选配货来源先于批次解析，已占满的原批次不依赖普通出库候选。
                String value;
                if ("lotId".equals(key) && source != null) {
                    // 按可见的原批号交叉核对，批次主键只信任上游选单结果。
                    if (!text.equals(source.get("lotName")) || source.get("lotId") == null) {
                        errors.add(number, key, "来源批次须填写配货单行的原批号");
                        continue;
                    }
                    // 保留完整的长整型主键。
                    value = source.get("lotId").toString();
                } else if ("skuId".equals(key) && childSku != null) {
                    // 内建子件不进入独立款下拉，只接受已授权报工返回的完整规格标签。
                    if (!text.equals(childLabel)) {
                        errors.add(number, key, "请填写子款制单对应的货品规格，或留空自动带入");
                        continue;
                    }
                    value = childSku;
                } else if (key.endsWith("Id")) {
                    // 仅关联字段查询权限范围内的候选项。
                    var match = resolve(key, text, document.getValues(), item.getValues(), progressStyle);
                    if ("progressId".equals(key) && match.get("styleId") != null) {
                        progressStyle = Long.valueOf(match.get("styleId").toString());
                        if (match.get("skuId") != null && keys.contains("skuId")) {
                            childSku = match.get("skuId").toString();
                            childLabel = Objects.toString(match.get("skuName"), null);
                        }
                    }
                    // 后续批次列必须与配货来源一致，退货单则由业务服务直接派生。
                    if ("sourceLineId".equals(key)) source = match;
                    // 盘点版本取候选批次的非零流水条数，拒绝表格自行指定。
                    if (kind.stocktake() && "lotId".equals(key)) {
                        if (match.get("eventMark") == null) throw new IllegalArgumentException();
                        item.put("eventMark", match.get("eventMark").toString());
                    }
                    // 关联字段只提交经过唯一匹配的业务主键。
                    value = match.get("value").toString();
                } else {
                    // 日期和数量复用单据服务精度和格式约束。
                    value = normalize(key, text);
                }
                if (kind.headers.contains(key)) document.put(key, value);
                else item.put(key, value);
            } catch (BusinessException invalid) {
                // 仅业务格式错误允许纠错，权限或系统失败必须终止整批。
                if (invalid.getErrorCode() != UserErrorCode.PARAM_ERROR) throw invalid;
                errors.add(number, key, StockExcelVO.title(kind, key) + "：" + invalid.getMessage());
            } catch (IllegalArgumentException e) {
                errors.add(number, key, StockExcelVO.title(kind, key) + "格式错误、超出范围或未唯一匹配可用选项");
            }
        }
        // 先做跨列检查，让用户能在纠错表内修复。库存锁定与最终可用量复核仍由建单事务执行。
        var header = document.getValues();
        if (kind.warehouseTransfer() && header.containsKey("warehouseId")
                && header.get("warehouseId").equals(header.get("targetWarehouseId"))) {
            if (kind != StockKind.transfer) {
                errors.add(number, "targetWarehouseId", "目标仓库不能与来源仓库相同");
            } else if (item.getValues().keySet().stream()
                    .noneMatch(Set.of("batch", "targetColor", "targetSpec", "colorSeries", "releaseTrack")::contains)) {
                errors.add(number, "targetWarehouseId", "同仓调拨须填写新批次、目标色规、色系或释放跟单");
            }
        }
        var values = item.getValues();
        // 只回填获准新增的规格列，显式填写的值已在上方核对。
        if (childSku != null && !values.containsKey("skuId")) item.put("skuId", childSku);
        // 只使用候选中可见的余量做提前纠错，隐藏余量和并发变动均由建单事务持锁复核。
        if (source != null && source.get("available") != null && values.containsKey("quantity")) {
            // 同一授权来源的分拆行按精确十进制合并，不依赖单头分组号。
            var demand = sourceDemand.merge(values.get("sourceLineId"), new BigDecimal(values.get("quantity")), BigDecimal::add);
            // 只提示超额，不在错误信息回显来源数量或客户资料。
            if (demand.compareTo(new BigDecimal(source.get("available").toString())) > 0) {
                errors.add(number, "quantity", "同一来源单据行的累计数量超过可转余量");
            }
        }
        if (kind != StockKind.selfin && !kind.lot() && values.containsKey("materialId") == values.containsKey("styleId")) {
            for (String key : List.of("materialId", "styleId")) {
                if (keys.contains(key)) errors.add(number, key, kind.dedicatedLedger() == null
                        ? "物料编码和款号必须且只能填写一项" : "请填写可用的" + kind.dedicatedLedger().materialKind() + "物料编码");
            }
        } else if (kind == StockKind.otherin || kind == StockKind.toolin || kind == StockKind.consumein) {
            // 保持与 StockService.calculate 的商品维度规则一致。
            if (values.containsKey("styleId") && values.containsKey("spec")) {
                errors.add(number, "spec", "成品请填写尺码，物料规格留空");
            }
            if (values.containsKey("materialId")) {
                for (String key : List.of("po", "size")) {
                    if (values.containsKey(key)) errors.add(number, key, "物料行不能填写成品 PO 或尺码");
                }
                for (String key : List.of("color", "spec")) {
                    if (values.getOrDefault(key, "").length() > 200) errors.add(number, key, "物料颜色和规格最多 200 个字符");
                }
            }
        }
        if (kind == StockKind.safety && values.containsKey("upperQuantity") && values.containsKey("quantity")
                && new BigDecimal(values.get("upperQuantity")).compareTo(new BigDecimal(values.get("quantity"))) < 0) {
            errors.add(number, "upperQuantity", "安全上限不能低于下限");
        }
        // 主表和子行即使未填值亦要校验必填。
        document.setExtensions(parseDynamic(row.getData().getExtensions(), false, number, errors));
        item.setRowExtensions(parseDynamic(row.getData().getRowExtensions(), true, number, errors));
        document.setLines(new ArrayList<>(List.of(item)));
        return document;
    }

    /** 执行流程：按明细类型和单据类别转换 -> 规范化日期与十进制值。 */
    private String normalize(String key, String text) {
        if ("date".equals(key)) return StockService.parse(LocalDate.class, text, key).toString();
        if ("releaseTrack".equals(key)) return StockService.parse(Boolean.class, text, key).toString();
        if ("rollCount".equals(key)) return StockService.parse(Long.class, text, key).toString();
        if (Set.of("quantity", "price", "upperQuantity").contains(key)) {
            // 原始十进制文本交由单据服务约束总精度和小数位，绝不通过浮点数中转。
            BigDecimal decimal = (BigDecimal) StockService.parse(BigDecimal.class, text, key);
            if (decimal.signum() < 0 && !(kind == StockKind.adjust && "quantity".equals(key))) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "不能为负数");
            }
            if (decimal.signum() == 0 && "quantity".equals(key) && !kind.stocktake() && kind != StockKind.safety) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "不能为零");
            }
            return decimal.stripTrailingZeros().toPlainString();
        }
        return StockService.parse(String.class, text, key).toString();
    }

    /**
     * 执行流程：限定来源或目标仓库 -> 退厂按原厂筛批次，转单按客户筛来源 -> 唯一匹配可见标签。
     *
     * @param key 关联列名
     * @param raw 表格填写的编码或可见标签
     * @param header 已解析的本行单头
     * @return 仅包含当前授权值的唯一候选
     * @throws IllegalArgumentException 未选择上级、候选不唯一或查询截断时返回行级错误
     */
    private Map<String, Object> resolve(String key, String raw, Map<String, String> header, Map<String, String> line, Long progressStyle) {
        // 不允许在仓库尚未通过校验时回退到全仓查批次。
        Long warehouse = switch (key) {
            case "lotId", "binId", "sourceLineId" -> Long.valueOf(header.get("warehouseId"));
            case "targetBinId" -> Long.valueOf(header.get("targetWarehouseId"));
            default -> null;
        };
        // 不同客户或加工厂即便填写相同单号或批号也必须分别核验。
        Long parent = switch (key) {
            case "sourceLineId", "salesLineId" -> Long.valueOf(header.get("customerId"));
            case "skuId" -> kind == StockKind.selfin ? progressStyle : Long.valueOf(line.get("styleId"));
            case "lotId" -> kind == StockKind.factoryreject ? Long.valueOf(header.get("factoryId")) : null;
            default -> null;
        };
        // 允许原批号含有标签分隔符，其他关联使用首段业务编号检索。
        boolean lot = "lotId".equals(key);
        String keyword = lot || "skuId".equals(key) || "salesLineId".equals(key) ? raw : StringUtils.substringBefore(raw, " · ");
        if (keyword.isBlank() || keyword.length() > 1000) throw new IllegalArgumentException();
        // 工作簿内按完整查询范围去重，避免选项跨仓或跨客户串用。
        var context = Arrays.<Object>asList(key, keyword, warehouse, parent);
        // 复用页面候选的来源状态、记录范围与仓库权限。
        var options = references.computeIfAbsent(context,
                ignored -> service.options(kind, key, keyword, parent, warehouse));
        if (options.size() >= OPTIONS_LIMIT) throw new IllegalArgumentException();
        // 只接受完整标签或唯一首段编码。不可见、缺失及同名均拒绝，不泄露选项。
        var matches = options.stream().filter(option -> {
            String label = Objects.toString(option.get("label"), "");
            // 来源行必须同时匹配单号和行号，不能凭只有一行就推定用户的选择。
            String code = switch (key) {
                case "sourceLineId" -> Objects.toString(option.get("sourceLineName"), "");
                case "lotId" -> Objects.toString(option.get("lotName"), StringUtils.substringBefore(label, " · "));
                default -> StringUtils.substringBefore(label, " · ");
            };
            // 规格允许原完整标签或带授权编码的新完整标签，重复命中仍由下方拒绝。
            if ("skuId".equals(key)) return label.equals(raw) || raw.equals(option.get("skuName"));
            return label.equals(raw) || !"salesLineId".equals(key) && raw.equals(code);
        }).toList();
        // 显式条码不得静默解释为恰好同名的历史批号；完整标签由批号和商品组成，可以独立消歧。
        if (lot && kind.dedicatedLedger() == null && (raw.startsWith("条码:") || raw.startsWith("条码："))) {
            if (!matches.isEmpty()) {
                StockService.check(matches.size() == 1 && raw.equals(matches.getFirst().get("label"))
                                && !raw.equals(matches.getFirst().get("lotName")) && raw.contains(" · "),
                        "条码填写内容与批号重名，请从页面复制目标批次的完整标签");
                return matches.getFirst();
            }
            // 未命中普通批次时，只有经条码授权且唯一匹配批次的输入能建单。
            var barcode = raw.substring(3).strip();
            if (barcode.isEmpty() || barcode.length() > 160) throw new IllegalArgumentException();
            var query = new Lookup(null, parent, warehouse, null, null, barcode);
            matches = references.computeIfAbsent(Arrays.asList("skuBarcode", barcode, warehouse, parent),
                    ignored -> service.options(kind, key, query));
        }
        if (matches.size() != 1) throw new IllegalArgumentException();
        // 交由本行转换逻辑按需要提取主键、盘点版本或配货批次。
        return matches.getFirst();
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
            errors.add(row, key, StockExcelVO.title(kind, key) + "格式、权限、选项或重复项错误，请按模板填写");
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
    protected void save(List<StockUpdateDTO> prepared) {
        // 同一组中的每一行引用同一个 DTO，空分组号始终单独保存。
        excel.saveAll(kind, prepared.stream().distinct().toList());
    }
}
