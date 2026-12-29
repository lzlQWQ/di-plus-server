package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceImportDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Partner;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO.TITLES;

/**
 * 往来单据共用的工作簿。每个请求独立构造，按当前用户重算模板、选项和导出列。
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class FinanceImporter extends AbstractExcelImporter<FinanceImportDTO, FinanceUpdateDTO> {
    private final FinanceService service;
    private final FinanceSources sources;
    private final FieldAccess access;
    private final PageDesignService design;
    /** 与单据提交的最大明细行数相同。 */
    private static final int MAX_LINES = 500;
    /** xlsx 工作表扣除标题行后的可用行数。 */
    private static final int MAX_EXPORT_ROWS = 1_048_575;
    /** 原币合计按表头汇率折算本币，必须至少达到一分。 */
    private static final int BASE_SCALE = 2;
    /** 本次模板中的业务入口。 */
    private FinanceKind kind;
    /** 每次上传或重传重新确定用户允许填写的列。 */
    private final List<String> keys = new ArrayList<>();
    /** 仅允许读取、创建的动态字段。 */
    private List<Visible> dynamic;
    /** 同一来源每个类型只读取一次，标签重名的所有标识都保留以便拒绝歧义。 */
    private final Map<String, Map<String, Set<Long>>> references = new HashMap<>();

    /** 执行流程：初始化公共校验器 -> 接入业务授权、来源及页面设计。 */
    public FinanceImporter(Validator validator, FinanceService service, FinanceSources sources, FieldAccess access,
                           PageDesignService design) {
        // 文件和 JSON 重传共用同一校验器。
        super(validator);
        this.service = service;
        this.sources = sources;
        this.access = access;
        this.design = design;
    }

    /** 执行流程：绑定路径上的财务单据种类 -> 将当前请求实例交给工作簿入口。 */
    public FinanceImporter forKind(FinanceKind kind) {
        this.kind = kind;
        return this;
    }

    /** 模板、纠错和导出采用同一收付方向的标签。 */
    private String title(String key) {
        if (kind.payable && kind.hasAccount() && key.equals("accountId")) return "付款账户";
        if (kind.payable && kind.hasAccount() && key.equals("receiptNo")) return "付款参考号";
        return TITLES.get(key);
    }

    /** 执行流程：复核用户授权 -> 返回与模板一致的纠错列表。 */
    public List<FinanceExcelVO.Column> editableColumns() {
        // 纠错界面不列出用户无权新建的属性。
        checkAccess();
        // 使用与模板生成相同的字段顺序。
        return keys.stream().map(key -> new FinanceExcelVO.Column(key, title(key))).toList();
    }

    /** 执行流程：检查字段查看权和所属组 -> 核实独立新增填写权。 */
    private boolean writable(String key) {
        // 编辑现有财务单据的权限不能自动授予导入填写能力。
        if (FinanceExpenseSources.IMAGES.contains(key) && !FinanceService.granted("support:file:upload")) return false;
        return service.authorized(kind, key) && access.canEdit(kind.resource + "Create", key);
    }

    /** 执行流程：核对操作和必填权限 -> 过滤当前模板各列 -> 以最新设计限定动态字段。 */
    @Override
    protected void checkAccess() {
        // 不凭导入权限单独创建财务单据。
        service.require(kind, "query");
        service.require(kind, "import");
        if (kind.linked()) service.require(kind, "source");
        service.require(kind, "add");
        // 缺少创建必需的字段权限时，下载模板、首传和重传都拒绝。
        if (!service.authorized(kind, "status") || !writable("lines") || !kind.required.stream().allMatch(this::writable)) {
            // 仅记录拒绝的入口，不暴露关联值和金额。
            log.error("财务导入 - 必填字段未授权, kind: {}", kind);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少财务单据必填字段或明细的新增权限");
        }
        // 每次校验均丢弃旧关联档案及列集合。
        references.clear();
        keys.clear();
        // 单头和明细动态项分别放入授权后的多行文本列。
        dynamic = design.schema(kind.resource).fields().stream().filter(Visible::create).toList();
        // 分组号只控制文件内合单，不写入单据编号。
        keys.add("groupKey");
        // 两组动态字段紧随各自所属的静态列。
        kind.headers.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> !v.field().detail())) keys.add("extensions");
        kind.columns.stream().filter(this::writable).forEach(keys::add);
        if (dynamic.stream().anyMatch(v -> v.field().detail())) keys.add("rowExtensions");
    }

    /** 执行流程：返回纯文本行类型 -> 由公共导入器负责原文绑定。 */
    @Override
    protected Class<FinanceImportDTO> inputType() {
        return FinanceImportDTO.class;
    }

    /** 执行流程：取当前业务中文名 -> 生成模板文件名。 */
    @Override
    protected String templateFileName() {
        return kind.title + "导入模板.xlsx";
    }

    /** 执行流程：按应收、应付区分可用往来单位 -> 同时用于模板和反查校验。 */
    private List<Partner> partners() {
        // 不允许跨应收应付方向选择对象。
        return kind.payable ? List.of(Partner.SUPPLIER, Partner.FACTORY) : List.of(Partner.CUSTOMER);
    }

    /** 执行流程：生成分组及金额规则 -> 补充已授权的动态字段名和转义方式。 */
    @Override
    protected List<String> templateInstructions() {
        // 说明与当前业务方向及金额符号约束一致。
        var tips = new ArrayList<>(List.of(
                "每行填写一条明细。同组重复相同单头，合成一张草稿，分组号留空时逐行建单。单号由系统分配。",
                "日期按 yyyy-MM-dd 填写。关联档案填可见的完整选项标签，不填系统主键。",
                "汇率大于零，最多 6 位整数和 6 位小数。金额最多 12 位整数和 2 位小数。整单折算本币后不得为零。",
                kind.positiveOnly() ? "每行金额必须大于零。" : "每行金额及同组金额合计均不能为零，减少余额填负数。"));
        if (kind.linked()) {
            tips.add("来源类型填 " + String.join("、", kind.sourceTypes()) + " 之一，来源编号填写选单所示原单号或单号#行序。");
            if (kind == FinanceKind.prepayment) {
                tips.add("按已审原单号预付。供应商填 FABRIC_PURCHASE 面料采购、ACCESSORY_PURCHASE 辅料采购或 BUY 成品外购。");
                tips.add("加工厂填 PROCESS 外协加工或 MATERIAL 物料加工。同一来源在一单内只填一行，分次累计不得超过原单金额。");
            } else if (kind.statement()) {
                tips.add("来源逐行全额对账，客户退货按负数填写，同一来源只能使用一次。");
            } else {
                tips.add("可核销已结算的对账单、已过账期初或调账单。同单同一来源只填一行，可分单收付。");
                if (kind == FinanceKind.payout) tips.add("正额应付异常费填 payableexpense，只能支付未转单且未被其他付款占用的部分。");
            }
        }
        if (kind == FinanceKind.receipt) tips.add("正额应收异常费用的来源类型填 receivableexpense，只能收取未占用金额。");
        if (kind == FinanceKind.receivableexpense || kind == FinanceKind.receipt)
            tips.add("图片填本人在对应图片位预传且尚未绑定的唯一文件名。");
        // 加款与减款均须逐行填写原因，避免只在整单备注中说明。
        if (kind.required.contains("reason")) tips.add("每行须填写原因，不能用单头备注代替。");
        if (kind == FinanceKind.payableexpense) {
            tips.add("来源填同一往来对象的准确单号。面料与辅料采购二选一，入库须对应所填加工单。图片填本人在新建单据对应图片位上传、未绑定的唯一凭据文件名。");
        }
        if (!dynamic.isEmpty()) {
            // 提醒用户按页面字段类型写入同一格的多组值。
            tips.add("动态字段每行填写 字段名|值，多选用 \\n 分隔，竖线写 \\|，反斜杠写 \\\\。人员填唯一姓名。");
            dynamic.forEach(v -> tips.add((v.field().detail() ? "明细" : "单头") + "动态字段 " + v.field().name()
                    + " [" + v.field().code() + "]" + (v.field().required() ? "（必填）" : "")));
        }
        return tips;
    }

    /** 执行流程：按可填顺序生成模板 -> 根据所属入口标记必填项和往来类型选项。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        // 纠错与文件解析使用相同的标题和枚举选项。
        return keys.stream().map(key -> {
            // 条件必填项另外标记说明，避免对无此字段的单据做无效校验。
            var column = ExcelImportTemplateColumnBO.builder().fieldName(key).title(title(key));
            if (kind.required.contains(key)) column.formatDescription("本单据必填");
            if ("partnerType".equals(key)) column.options(partners().stream().map(p -> p.title).toList());
            return column.build();
        }).toList();
    }

    /** 执行流程：逐行转换 -> 同组复用单据并检查单头 -> 汇总校验零金额，保留原始行定位。 */
    @Override
    protected List<FinanceUpdateDTO> validateAndConvert(List<ExcelImportRowDTO<FinanceImportDTO>> rows,
                                                       ExcelImportErrors errors) {
        // 每一原始行均须生成一个准备对象，同组的多行持有相同实例。
        var prepared = new ArrayList<FinanceUpdateDTO>();
        // 只按用户显式填写的分组号合单，空分组不与其他记录合并。
        var groups = new LinkedHashMap<String, FinanceUpdateDTO>();
        // 记住同一单据每个明细的原始行号，用于批量标记金额冲抵错误。
        var positions = new IdentityHashMap<FinanceUpdateDTO, List<Integer>>();
        for (var row : rows) {
            // 先解析各字段并校验权限，再决定分组归属。
            var input = convert(row, errors);
            // 分组号按文本保留前导零。
            String group = StringUtils.stripToNull(row.getData().getGroupKey());
            // 空分组号逐行新增，非空仅首行建立单头。
            var document = group == null ? input : groups.computeIfAbsent(group, ignored -> input);
            if (document != input) {
                // 单头不一致时不进行静默覆盖，允许修改对应字段或分组号。
                compareHeaders(document, input, row.getRowNumber(), errors);
                document.getLines().addAll(input.getLines());
            }
            // 超限只允许重新分组，不截断明细。
            if (document.getLines().size() > MAX_LINES) {
                errors.add(row.getRowNumber(), "groupKey", "每张单据最多 500 行，请拆分分组");
            }
            // 记住原工作表行号，整批结束后统一检查合计。
            positions.computeIfAbsent(document, ignored -> new ArrayList<>()).add(row.getRowNumber());
            prepared.add(document);
        }
        // 已有非法金额的单据先按原行格式纠错，不重复提示合计错误。
        positions.forEach((document, numbers) -> {
            // 只对全部明细金额均有效的单据求和。
            var amounts = document.getLines().stream().map(line -> line.getValues().get("amount")).toList();
            if (amounts.stream().anyMatch(Objects::isNull)) return;
            // 与单据保存使用同一整单汇总方式，不逐行取整。
            BigDecimal sum = amounts.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
            // 非法汇率已在原行定位，暂不参与换算。
            String rate = document.getValues().get("exchangeRate");
            if (sum.signum() == 0) {
                // 冲抵为零时允许用户更改分组或任一明细金额。
                numbers.forEach(n -> {
                    errors.add(n, "amount", "同组金额合计不能为零");
                    errors.add(n, "groupKey", "请核对分组号");
                });
            } else if (rate != null && sum.multiply(new BigDecimal(rate)).setScale(BASE_SCALE, RoundingMode.HALF_UP).signum() == 0) {
                // 整单合计不足一分时，允许整组同时更改汇率和各行金额。
                numbers.forEach(n -> {
                    errors.add(n, "amount", "折算本币后金额为零，请核对原币金额");
                    errors.add(n, "exchangeRate", "请核对同组汇率");
                });
            }
        });
        return prepared;
    }

    /** 执行流程：比较规范化后的单头 -> 分别定位固定列及单头动态字段差异。 */
    private void compareHeaders(FinanceUpdateDTO first, FinanceUpdateDTO next, int row, ExcelImportErrors errors) {
        // 经字典、十进制和来源规范化后再判断是否同组。
        for (String key : kind.headers) {
            if (!Objects.equals(first.getValues().get(key), next.getValues().get(key))) {
                errors.add(row, key, "同组" + title(key) + "不一致");
                errors.add(row, "groupKey", "请核对分组号");
            }
        }
        // 动态字段也属于单头的一部分。
        if (!Objects.equals(first.getExtensions(), next.getExtensions())) {
            errors.add(row, "extensions", "同组单头动态字段不一致");
            errors.add(row, "groupKey", "请核对分组号");
        }
    }

    /** 执行流程：拒绝未授权列 -> 逐字段转换并累积错误 -> 关联单头与当前一行明细。 */
    private FinanceUpdateDTO convert(ExcelImportRowDTO<FinanceImportDTO> row, ExcelImportErrors errors) {
        // 仅按模板属性读取，拒绝通过 JSON 重传写入未授权列。
        var raw = new BeanWrapperImpl(row.getData());
        for (String key : TITLES.keySet()) {
            if (raw.isReadableProperty(key) && !keys.contains(key) && raw.getPropertyValue(key) != null) {
                // 只记录入口，避免回显未经裁剪的表单。
                log.error("财务导入 - 提交模板外列, kind: {}", kind);
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "存在当前模板外的列，请重新下载模板");
            }
        }
        // 通过新的 DTO 保留原文以供用户纠错。
        var input = new FinanceUpdateDTO();
        // 同组多条行数据在全部字段校验后并入首行。
        var item = new FinanceUpdateDTO.Item();
        // 保留工作表上的物理行号。
        int number = row.getRowNumber();
        for (String key : keys) {
            if (!kind.headers.contains(key) && !kind.columns.contains(key)) continue;
            // 仅去首尾空格，保留前导零和小数精度。
            String text = StringUtils.stripToNull((String) raw.getPropertyValue(key));
            if (text == null) {
                if (kind.required.contains(key)) errors.add(number, key, title(key) + "必填");
                continue;
            }
            // 往来对象必须在类型完成转换后才查询。
            if ("sourceId".equals(key)) {
                var origin = service.importOrigin(kind, item.getValues().get("sourceType"), text, input.getValues());
                if (origin == null) errors.add(number, key, "请核对来源类型、单号及行序，且来源须有可用余额");
                else {
                    item.put(key, origin.sourceId());
                    item.setSourceVersion(origin.sourceVersion());
                }
                continue;
            }
            String value = FinanceExpenseSources.extra(key) ? service.resolveExpense(key, text, input.getValues())
                    : key.endsWith("Id") ? resolve(key, text, input.getValues().get("partnerType")) : normalize(key, text);
            if (value == null) {
                // 模糊或无权来源与不存在的来源给出一致提示。
                errors.add(number, key, title(key) + (key.endsWith("Id") ? "未唯一匹配可用选项" : "格式或取值错误"));
            } else if (kind.headers.contains(key)) {
                // 写入经过验证的单头字段。
                input.put(key, value);
            } else {
                // 明细单独保留其科目、金额和原因。
                item.put(key, value);
            }
        }
        // 两类动态字段即使未填写，也按本次设计检查必填。
        input.setExtensions(parseDynamic(row.getData().getExtensions(), false, number, errors));
        item.setRowExtensions(parseDynamic(row.getData().getRowExtensions(), true, number, errors));
        // 交给上层按分组号合并。
        input.setLines(new ArrayList<>(List.of(item)));
        return input;
    }

    /** 执行流程：按字段类型检验文本 -> 非法值返回空交由所属行纠错，合法值规范化。 */
    private String normalize(String key, String text) {
        // 类型仅接受本业务方向的中文名称或枚举值。
        if ("partnerType".equals(key)) {
            return partners().stream().filter(p -> p.title.equals(text) || p.name().equals(text))
                    .map(Partner::name).findFirst().orElse(null);
        }
        try {
            // 严格复用普通保存的日历、年份和数值精度校验。
            if ("date".equals(key)) return FinanceService.parse(LocalDate.class, text, key).toString();
            // 汇率始终为正，金额按财务入口决定是否允许负数。
            boolean rate = "exchangeRate".equals(key);
            if (!rate && !"amount".equals(key)) return text;
            // 原币金额必须保留精确十进制文本，不能通过浮点中转。
            BigDecimal value = (BigDecimal) FinanceService.parse(BigDecimal.class, text, key);
            if (value.signum() == 0 || value.signum() < 0 && (rate || kind.positiveOnly())) return null;
            return value.stripTrailingZeros().toPlainString();
        } catch (BusinessException invalid) {
            // 仅参数错误进入可纠错单元格，其他异常由公共链路处理。
            if (invalid.getErrorCode() != UserErrorCode.PARAM_ERROR) throw invalid;
            return null;
        }
    }

    /** 执行流程：按类型分区 -> 首次成批读取已授权有效标签 -> 只返回唯一匹配的系统标识。 */
    private String resolve(String key, String text, String partnerType) {
        // 不把非法往来类型传给来源服务，也不在同名供应商和加工厂间猜测。
        if ("partnerId".equals(key) && partnerType == null) return null;
        // 币种、科目和账户与往来类别无关。
        String scope = "partnerId".equals(key) ? partnerType : key;
        // 只在本批次、本来源下共享已授权的完整选项快照。
        var labels = references.computeIfAbsent(scope, ignored -> {
            // 一个标签可能对应多条有效档案，禁止按同名首条写入。
            var index = new HashMap<String, Set<Long>>();
            for (var option : sources.importOptions(kind, key, "partnerId".equals(key) ? partnerType : null)) {
                // 只接受可见完整标签，不按内部主键、截断名称猜测。
                index.computeIfAbsent(option.getLabel(), label -> new HashSet<>()).add(option.getValue());
            }
            return index;
        });
        // 重名时不泄露候选数量。
        var matches = labels.get(text);
        return matches != null && matches.size() == 1 ? matches.iterator().next().toString() : null;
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
                if (result.putIfAbsent(visible.field().code(), parsed) != null) throw new IllegalArgumentException();
            }
        } catch (BusinessException | IllegalArgumentException invalid) {
            // 不回显姓名、原值或受限字段名。
            errors.add(row, key, title(key) + "格式、权限、选项或重复项错误，请按模板填写");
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

    /** 执行流程：去除同组重复引用 -> 由财务业务服务在同一事务复核权限、来源和保存。 */
    @Override
    protected void save(List<FinanceUpdateDTO> prepared) {
        // 按对象身份去重，空分组单据即使内容完全相同也保持独立。
        var unique = Collections.newSetFromMap(new IdentityHashMap<FinanceUpdateDTO, Boolean>());
        // 保持源文件中各单据首次出现的顺序。
        service.saveImported(kind, prepared.stream().filter(unique::add).toList());
    }

    /** 执行流程：按当前授权选列 -> 查询全部筛选结果 -> 展开明细与动态列并检查容量。 */
    public FinanceExcelVO export(FinanceQueryDTO query) {
        // 导出需要同时具备查询和独立导出权限。
        service.require(kind, "query");
        service.require(kind, "export");
        // 未授权的明细整组隐藏，也不通过重复的单头行数泄露行数。
        boolean showLines = service.authorized(kind, "lines");
        // 复用页面设计的可见动态项，按明细组再次裁剪。
        var visible = design.schema(kind.resource).fields().stream().filter(v -> showLines || !v.field().detail()).toList();
        // 只为当前可见的固定字段及扩展生成表头。
        var titles = titles(showLines, visible);
        if (titles.isEmpty()) {
            log.error("财务导出 - 无授权列, kind: {}", kind);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可导出的字段");
        }
        // 列表和导出由同一服务执行数据范围、查询条件及来源复核。
        var rows = new ArrayList<Map<String, String>>();
        service.exportRows(kind, query, header -> {
            // 无权行不生成空白的重复记录。
            var lines = showLines && header.get("lines") instanceof List<?> list ? list : List.of();
            if (rows.size() + Math.max(1, lines.size()) > MAX_EXPORT_ROWS) {
                log.error("财务导出 - 工作表容量超限, kind: {}", kind);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "超出工作表容量，请缩小筛选范围");
            }
            // 无行时保留单头，否则一行一条明细。
            if (lines.isEmpty()) {
                rows.add(cells(header, Map.of(), titles.keySet(), visible));
            } else {
                for (Object line : lines) rows.add(cells(header, (Map<?, ?>) line, titles.keySet(), visible));
            }
        });
        // ExcelUtil 按列接收已经经过授权裁剪的文本，不直接读取原始实体。
        var columns = new ArrayList<DynamicColumn>();
        titles.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(row -> row.get(key)).toList())));
        // 仅记录行数，不记录账务明细。
        log.info("财务导出 - 生成工作表, rowCount: {}", rows.size());
        return new FinanceExcelVO(rows, columns);
    }

    /** 执行流程：选取单头与授权明细 -> 追加带有字段编码的可见动态项。 */
    private Map<String, String> titles(boolean showLines, List<Visible> visible) {
        // 固定列先按所属业务筛选，再复核查看权限。
        var fields = new ArrayList<>(List.of("number", "status"));
        fields.addAll(kind.headers);
        if (kind == FinanceKind.advance) fields.addAll(List.of("advanceSalesId", "contractNo"));
        fields.addAll(FinanceService.reviewFields(kind));
        fields.addAll(List.of("totalAmount", "baseAmount", "balance", "createTime", "updateTime", "approveTime", "postTime", "reverseTime"));
        if (kind.statement()) fields.add("settled");
        if (showLines) fields.addAll(kind.columns);
        if (showLines && kind == FinanceKind.payablestatement) fields.addAll(List.of("originalAmount", "confirmTime"));
        if (showLines && kind.linked()) fields.addAll(List.of("sourceAmount", "sourceRemaining"));
        // 只有明确登记的业务列可进入文件，动态字段加命名空间以避开同名列。
        var titles = new LinkedHashMap<String, String>();
        fields.stream().filter(key -> service.authorized(kind, key)).forEach(key -> titles.put(key, title(key)));
        // 整单与明细不重复展开分票，沿用发票号码与金额的双重可见性。
        if (titles.containsKey("invoiceNo") && titles.containsKey("invoiceAmount")) titles.put("invoiceParts", "分票明细（票号与原币金额）");
        for (var v : visible) {
            // 保留分组和稳定代码以区分同名字段。
            var field = v.field();
            titles.put("dynamic:" + field.code(), (field.detail() ? "明细 · " : "单头 · ") + field.name() + " [" + field.code() + "]");
        }
        return titles;
    }

    /** 执行流程：区分单头和明细 -> 只用授权标签展示关联 -> 处理动态列选项。 */
    private Map<String, String> cells(Map<?, ?> header, Map<?, ?> line, Set<String> fields, List<Visible> visible) {
        // 缺少来源名称时始终留空，不回退至原始主键。
        var cells = new HashMap<String, String>();
        for (String key : fields) {
            if (key.startsWith("dynamic:")) continue;
            // 关联字段和对应标签共用同一授权。
            String name = FinanceExpenseSources.IMAGES.contains(key) ? "imageFileName" + key.charAt(key.length() - 1)
                    : "sourceId".equals(key) ? "sourceLabel" : key.endsWith("Id") ? key.substring(0, key.length() - 2) + "Name" : key;
            // 单头与明细严格分区，禁止明细缺值时从单头借值。
            Object raw = (kind.columns.contains(key) || key.startsWith("source") || key.equals("originalAmount") || key.equals("confirmTime") ? line : header).get(name);
            cells.put(key, display(key, raw));
        }
        for (var v : visible) {
            // 明细按当前行读取扩展值。
            Object raw = v.field().detail() ? line.get("rowExtensions") : header.get("extensions");
            if (raw instanceof Map<?, ?> values && values.get(v.field().code()) instanceof List<?> items) {
                // 字典与人员交给统一工作簿按查看权显示，禁止直接输出系统编号。
                cells.put("dynamic:" + v.field().code(), PageWorkbook.display(v, items.stream().map(Object::toString).toList()));
            }
        }
        return cells;
    }

    /** 执行流程：空值留空 -> 枚举转中文，日期时间转常用格式，十进制保留精度。 */
    private String display(String key, Object raw) {
        if (raw == null) return "";
        if ("invoiceParts".equals(key) && raw instanceof List<?> parts) {
            return parts.stream().map(FinanceUpdateDTO.InvoicePart.class::cast)
                    .map(part -> part.invoiceNo() + "（" + part.invoiceAmount().toPlainString() + "）")
                    .collect(java.util.stream.Collectors.joining("；"));
        }
        // 只将已授权、经过单据服务裁剪的值转换为文本。
        String text = raw.toString();
        return switch (key) {
            case "partnerType" -> Partner.valueOf(text).title;
            case "settled" -> Boolean.parseBoolean(text) ? "已结算" : "未结算";
            case "status" -> Status.valueOf(text).title;
            case "submitTime", "financeApproveTime", "managerApproveTime", "cashierApproveTime", "invoiceApproveTime", "confirmTime",
                 "createTime", "updateTime", "approveTime", "postTime", "reverseTime" -> text.replace('T', ' ');
            case "amount", "totalAmount", "baseAmount", "balance", "exchangeRate" -> new BigDecimal(text).toPlainString();
            default -> text;
        };
    }
}
