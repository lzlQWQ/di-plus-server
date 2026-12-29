package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleImportDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 默认仓库规则整批新建，不覆盖已有同名规则。 @author DiPlus @since 2026/12/28 */
@Component
public class BasicWarehouseRuleImporter extends AbstractExcelImporter<BasicWarehouseRuleImportDTO, BasicWarehouseRuleAddDTO> {
    private final BasicWarehouseRuleService service;
    private final FieldAccess fields;

    private final PageDesignService design;

    public BasicWarehouseRuleImporter(Validator validator, BasicWarehouseRuleService service, FieldAccess fields,
                                      PageDesignService design) {
        super(validator);
        this.service = service;
        this.fields = fields;
        this.design = design;
    }

    @Override
    protected void checkAccess() {
        // 模板和整批导入都有三个必填字段。
        for (var key : List.of("name", "business", "warehouseId")) fields.requireEdit("basicWarehouseRuleCreate", key);
    }

    @Override
    protected Class<BasicWarehouseRuleImportDTO> inputType() {
        return BasicWarehouseRuleImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "默认仓库规则导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        var tips = new ArrayList<>(List.of("按规则名称新增，部门名称须唯一，仓库和物料分类填档案编码。",
                "优先级范围 0 至 9999，留空为 100，数值越小越优先。"));
        var dynamic = writable();
        if (!dynamic.isEmpty()) {
            tips.add("动态字段一格多行，每行填 字段名|值。多选用 \\n 分隔，竖线写 \\|，反斜杠写 \\\\。人员填姓名。");
            dynamic.forEach(v -> tips.add("动态字段：" + v.field().name() + " [" + v.field().code() + "]"
                    + (v.field().required() ? "（必填）" : "")));
        }
        return tips;
    }

    /** 不在单例导入器中缓存当前用户的模板权限，修正行须重新核对。 */
    private List<Visible> writable() {
        return design.schema("basicWarehouseRule").fields().stream().filter(Visible::create)
                .filter(v -> !v.field().detail()).toList();
    }

    /** 导入列映射回业务字段，编码或名称导入同样检查来源键的新增权。 */
    private static String field(String column) {
        return switch (column) {
            case "warehouseCode" -> "warehouseId";
            case "categoryCode" -> "categoryId";
            case "departmentName" -> "departmentId";
            default -> column;
        };
    }

    /** 有权录入的列才可下载，业务名与界面使用相同目录。 */
    private List<ExcelImportTemplateColumnBO> fixedColumns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("规则名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("business").title("业务类型")
                        .formatDescription("支持中文业务名或业务编码")
                        .options(Arrays.stream(WarehouseUsage.values()).map(WarehouseUsage::getDesc).toList()).build(),
                ExcelImportTemplateColumnBO.builder().fieldName("departmentName").title("部门名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("categoryCode").title("物料分类编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("warehouseCode").title("仓库编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("priority").title("优先级").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()).stream()
                .filter(column -> fields.canEdit("basicWarehouseRuleCreate", field(column.getFieldName())))
                .toList();
    }

    /** 追加动态字段，保持原有七列顺序和授权裁剪。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        var columns = new ArrayList<>(fixedColumns());
        if (!writable().isEmpty()) {
            columns.add(ExcelImportTemplateColumnBO.builder().fieldName("extensions").title("动态字段").build());
        }
        return columns;
    }

    /** 旧模板仅允许省略末尾动态字段列，服务端必填约束仍执行。 */
    @Override
    protected Set<Integer> legacyColumnCounts() {
        return Set.of(fixedColumns().size());
    }

    /** 整批先查实际填写的列权限，再按该列中的非空业务键去重。 */
    private Set<String> keys(List<ExcelImportRowDTO<BasicWarehouseRuleImportDTO>> rows, String column,
                             Function<BasicWarehouseRuleImportDTO, String> getter) {
        var values = rows.stream().map(ExcelImportRowDTO::getData).map(getter)
                .map(StringUtils::stripToNull).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (!values.isEmpty()) fields.requireEdit("basicWarehouseRuleCreate", field(column));
        return values;
    }

    /** 保留缺省值；有输入但来源不存在、未获授权或重名时，不自动替换成通用规则。 */
    private Long reference(Map<String, Long> options, String key, String column, int line, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(key);
        if (value == null) return null;
        var id = options.get(value);
        if (id == null) errors.add(line, column, "来源不存在、无权使用或名称重复");
        return id;
    }

    /** 与库存及通用维护工作簿共用类型校验、人员可见范围与选项解析。 */
    static Map<String, List<String>> parseDynamic(String text, List<Visible> writable, int row, ExcelImportErrors errors) {
        var result = new java.util.LinkedHashMap<String, List<String>>();
        try {
            for (var pair : ExcelDetailCells.parse(text, 2)) {
                var matched = writable.stream().filter(v -> v.field().code().equals(pair.getFirst())
                        || v.field().name().equals(pair.getFirst())).toList();
                if (matched.size() != 1 || pair.getLast() == null) throw new IllegalArgumentException();
                var visible = matched.getFirst();
                var values = PageWorkbook.parse(visible, pair.getLast(), row);
                if (result.putIfAbsent(visible.field().code(), values) != null) throw new IllegalArgumentException();
            }
        } catch (BusinessException | IllegalArgumentException invalid) {
            errors.add(row, "extensions", "动态字段格式、权限、选项或重复项错误，请按模板填写");
        }
        for (var visible : writable) {
            var field = visible.field();
            if (field.required() && Boolean.TRUE.equals(field.serverValidate())
                    && result.getOrDefault(field.code(), List.of()).isEmpty()) {
                errors.add(row, "extensions", field.name() + "必填");
            }
        }
        return result;
    }

    /** 校验范围及精度，批次任意错误时由公共导入框架阻止写入。 */
    @Override
    protected List<BasicWarehouseRuleAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicWarehouseRuleImportDTO>> rows,
                                                                ExcelImportErrors errors) {
        // 按业务键批量取得经过仓库范围检查的候选。
        var dynamic = writable();
        var result = new ArrayList<BasicWarehouseRuleAddDTO>();
        var names = new HashSet<>(service.occupiedNames(keys(rows, "name", BasicWarehouseRuleImportDTO::getName)));
        var warehouses = service.importReferences("warehouseId", keys(rows, "warehouseCode", BasicWarehouseRuleImportDTO::getWarehouseCode));
        var categories = service.importReferences("categoryId", keys(rows, "categoryCode", BasicWarehouseRuleImportDTO::getCategoryCode));
        var departments = service.importReferences("departmentId", keys(rows, "departmentName", BasicWarehouseRuleImportDTO::getDepartmentName));
        for (var source : rows) {
            // 保留工作簿行号，修正后仍按真实来源校验。
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicWarehouseRuleAddDTO();
            input.setName(StringUtils.stripToNull(row.getName()));
            if (!names.add(input.getName())) errors.add(line, "name", "名称已占用或批内重复");
            // 旧工作簿可继续填写调整前的类别名，匹配后只保存原业务键。
            var business = StringUtils.stripToNull(row.getBusiness());
            // 未匹配时沿用工作簿行级错误，保留批内其他行的校验结果。
            var usage = Arrays.stream(WarehouseUsage.values())
                    .filter(u -> u.matches(business, true)).findFirst();
            if (usage.isEmpty()) errors.add(line, "business", "请检查业务类型");
            else input.setBusiness(usage.get().name());
            input.setWarehouseId(reference(warehouses, row.getWarehouseCode(), "warehouseCode", line, errors));
            input.setDepartmentId(reference(departments, row.getDepartmentName(), "departmentName", line, errors));
            input.setCategoryId(reference(categories, row.getCategoryCode(), "categoryCode", line, errors));
            if (StringUtils.isNotBlank(row.getPriority())) {
                fields.requireEdit("basicWarehouseRuleCreate", "priority");
                try {
                    var value = new java.math.BigDecimal(row.getPriority().strip()).intValueExact();
                    if (value < 0 || value > 9999) errors.add(line, "priority", "请填写 0 至 9999 的整数");
                    else input.setPriority(value);
                } catch (NumberFormatException | ArithmeticException invalid) {
                    errors.add(line, "priority", "请填写 0 至 9999 的整数");
                }
            }
            if (StringUtils.isNotBlank(row.getRemark())) fields.requireEdit("basicWarehouseRuleCreate", "remark");
            input.setRemark(StringUtils.stripToNull(row.getRemark()));
            input.setExtensions(parseDynamic(row.getExtensions(), dynamic, line, errors));
            result.add(input);
        }
        return result;
    }

    /** 同事务逐条进入正常新建流程。 */
    @Override
    protected void save(List<BasicWarehouseRuleAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
