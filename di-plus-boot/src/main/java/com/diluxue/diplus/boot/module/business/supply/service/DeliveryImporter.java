package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryImportDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.DeliveryExcelVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.DeliveryExcelVO.Column;
import com.diluxue.diplus.boot.module.business.supply.service.DeliveryWorkbookService.Source;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService.Command;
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
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.require;

/**
 * 面辅料送货按行开单。每次请求重新确定采购类型、授权列及允许填写的动态值。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class DeliveryImporter extends AbstractExcelImporter<DeliveryImportDTO, Command> {
    private final DeliveryWorkbookService workbook;
    private final FieldAccess access;
    private final PageDesignService design;
    private SupplyKind kind;
    private List<Column> editable;
    private List<Visible> dynamic;

    public DeliveryImporter(Validator validator, DeliveryWorkbookService workbook, FieldAccess access, PageDesignService design) {
        super(validator);
        this.workbook = workbook;
        this.access = access;
        this.design = design;
    }

    /** 拦截其他供应链类型，避免通过路径切换业务授权。 */
    public DeliveryImporter forKind(SupplyKind kind) {
        require(kind != null && kind.delivery());
        this.kind = kind;
        return this;
    }

    /** 用于公共纠错面板，随权限变化即时重算。 */
    public List<Column> editableColumns() {
        checkAccess();
        return editable;
    }

    /** 所有必填列需同时具备可见和新增权，选填列无权时完全移出模板。 */
    @Override
    protected void checkAccess() {
        workbook.requireImport(kind);
        var writable = kind.inputs.stream().filter(key -> access.canView(kind.resource, key)
                && access.canEdit(kind.resource + "Create", key)).collect(Collectors.toSet());
        require(writable.containsAll(kind.required));
        dynamic = design.schema(kind.resource).fields().stream().filter(v -> !v.field().detail() && v.create()).toList();
        editable = DeliveryExcelVO.INPUTS.stream().filter(column -> switch (column.field()) {
            case "purchaseNo", "lineNo" -> writable.contains("purchaseId");
            case "extensions" -> !dynamic.isEmpty();
            default -> writable.contains(column.field());
        }).toList();
    }

    /** 原始文本行由公共导入器绑定并校验长度。 */
    @Override
    protected Class<DeliveryImportDTO> inputType() {
        return DeliveryImportDTO.class;
    }

    /** 按当前菜单命名，避免误用另一类采购来源。 */
    @Override
    protected String templateFileName() {
        return kind.title + "导入模板.xlsx";
    }

    /** 用同一列配置处理生成模板、校验上传和原行纠错。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return editable.stream().map(c -> ExcelImportTemplateColumnBO.builder()
                .fieldName(c.field()).title(c.title()).build()).toList();
    }

    /** 说明表只列出当前用户可用于新增的动态项。 */
    @Override
    protected List<String> templateInstructions() {
        var tips = new ArrayList<>(List.of(
                "每行新建一张送货草稿。每卷单独填写一行，送货批次相同可重复。单号由系统分配。",
                "请填写对应已审核采购单的完整单号及采购明细行号，不填系统主键。日期使用 yyyy-MM-dd。",
                "送货数量必须大于零。数值最多 14 位整数、10 位小数。预计到货日不得早于送货日期。"));
        if (!dynamic.isEmpty()) {
            tips.add("动态字段按“字段代码|值”填写，一行一个字段。多选用 \\n 分隔，竖线写作 \\|，反斜杠写作 \\\\。");
            dynamic.forEach(v -> tips.add(v.field().name() + " [" + v.field().code() + "]" + (v.field().required() ? "（必填）" : "")));
        }
        return tips;
    }

    /** 采购号精确匹配，行号不得为零、小数或科学计数法。 */
    static Source source(DeliveryImportDTO row) {
        String order = StringUtils.stripToNull(row.getPurchaseNo());
        String position = StringUtils.stripToNull(row.getLineNo());
        if (order == null || order.length() > 100 || position == null || !position.matches("[1-9][0-9]{0,8}")) return null;
        return new Source(order, Integer.valueOf(position));
    }

    /** 反查采购明细 -> 拒绝纠错接口夹带的无权列 -> 逐行准备与手工建单一致的请求。 */
    @Override
    protected List<Command> validateAndConvert(List<ExcelImportRowDTO<DeliveryImportDTO>> rows, ExcelImportErrors errors) {
        var requested = rows.stream().map(r -> source(r.getData())).filter(Objects::nonNull).collect(Collectors.toSet());
        var ids = workbook.purchases(kind, requested);
        var prepared = new ArrayList<Command>();
        var rollRows = new HashMap<Long, Map<String, Integer>>();
        for (var row : rows) {
            int number = row.getRowNumber();
            var data = row.getData();
            var bean = new BeanWrapperImpl(data);
            var values = new LinkedHashMap<String, String>();
            for (var column : DeliveryExcelVO.INPUTS) {
                var key = column.field();
                var raw = (String) bean.getPropertyValue(key);
                if (raw == null) continue;
                require(editable.contains(column));
                if (kind.inputs.contains(key) && !raw.isBlank()) values.put(key, raw.strip());
            }
            var key = source(data);
            Long id = key == null ? null : ids.get(key);
            if (id == null) {
                errors.add(number, "purchaseNo", "请核对有权的已审采购单号和行号");
                errors.add(number, "lineNo", "请核对有权的已审采购单号和行号");
            } else {
                values.put("purchaseId", id.toString());
                // 同采购行同卷号会违反送货规则，提前标出两行供用户就地修正。
                if (values.containsKey("rollNumber")) {
                    var rolls = rollRows.computeIfAbsent(id, ignored -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
                    Integer first = rolls.putIfAbsent(values.get("rollNumber"), number);
                    if (first != null) {
                        errors.add(first, "rollNumber", "同一采购行的卷号不得重复");
                        errors.add(number, "rollNumber", "同一采购行的卷号不得重复");
                    }
                }
            }
            validateValues(values, number, errors);
            prepared.add(new Command(null, null, values, parseDynamic(data.getExtensions(), number, errors)));
        }
        return prepared;
    }

    /** 保留原文精度，先检查单元格格式，再核对同一行的日期和重量关系。 */
    static void validateValues(Map<String, String> values, int number, ExcelImportErrors errors) {
        var amounts = new HashMap<String, BigDecimal>();
        for (String field : List.of("quantity", "grossWeight", "netWeight")) {
            var value = values.get(field);
            if (value == null) continue;
            if (!value.matches("[0-9]{1,14}([.][0-9]{1,10})?")) {
                errors.add(number, field, "请输入非负数字，最多 14 位整数、10 位小数");
                continue;
            }
            var amount = new BigDecimal(value);
            if ("quantity".equals(field) && amount.signum() <= 0) errors.add(number, field, "送货数量必须大于零");
            amounts.put(field, amount);
        }
        if (amounts.containsKey("netWeight") && amounts.containsKey("grossWeight")
                && amounts.get("netWeight").compareTo(amounts.get("grossWeight")) > 0) {
            errors.add(number, "netWeight", "净重不能大于毛重");
            errors.add(number, "grossWeight", "净重不能大于毛重");
        }
        var dates = new HashMap<String, LocalDate>();
        for (String field : List.of("bizDate", "dueDate")) {
            if (!values.containsKey(field)) continue;
            try {
                dates.put(field, LocalDate.parse(values.get(field)));
            } catch (DateTimeParseException invalid) {
                errors.add(number, field, "请按 yyyy-MM-dd 填写有效日期");
            }
        }
        if (dates.size() == 2 && dates.get("dueDate").isBefore(dates.get("bizDate"))) {
            errors.add(number, "dueDate", "预计到货日不能早于送货日期");
        }
    }

    /** 按有权代码或唯一名称解析，动态人员及字典只接受可见选项。 */
    private Map<String, List<String>> parseDynamic(String text, int row, ExcelImportErrors errors) {
        var values = new LinkedHashMap<String, List<String>>();
        try {
            for (var pair : ExcelDetailCells.parse(text, 2)) {
                var matched = dynamic.stream().filter(v -> v.field().code().equals(pair.getFirst())
                        || v.field().name().equals(pair.getFirst())).toList();
                if (matched.size() != 1 || pair.getLast() == null) throw new IllegalArgumentException();
                var field = matched.getFirst();
                var parsed = PageWorkbook.parse(field, pair.getLast(), row);
                if (values.putIfAbsent(field.field().code(), parsed) != null) throw new IllegalArgumentException();
            }
        } catch (BusinessException | IllegalArgumentException invalid) {
            errors.add(row, "extensions", "请检查动态字段格式、权限、选项及重复项");
        }
        for (var v : dynamic) {
            if (v.field().required() && Boolean.TRUE.equals(v.field().serverValidate())
                    && values.getOrDefault(v.field().code(), List.of()).isEmpty()) {
                errors.add(row, "extensions", v.field().name() + "必填");
            }
        }
        return values;
    }

    /** 通过独立事务服务统一落库。 */
    @Override
    protected void save(List<Command> prepared) {
        workbook.save(kind, prepared);
    }

    /** 导出单独校验查询与导出权限，不需要新建权限。 */
    public DeliveryExcelVO export(SupplyQueryDTO query) {
        return workbook.export(kind, query);
    }
}
