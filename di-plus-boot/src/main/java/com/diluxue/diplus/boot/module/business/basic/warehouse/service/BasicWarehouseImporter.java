package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseImportDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 仓库导入以模板原文预检，每次提交重新判定动作，全部通过后只委托一次事务保存。
 * @author lzl
 */
@Component
public class BasicWarehouseImporter extends AbstractExcelImporter<BasicWarehouseImportDTO, BasicWarehouseEntity> {

    /** 导入字段权限归属。 */
    private static final String RESOURCE = "basicWarehouse";
    private final BasicWarehouseService service;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final BasicWarehouseDao warehouses;

    /** 注册通用验证器，保留业务预检及事务入口。 */
    public BasicWarehouseImporter(Validator validator, BasicWarehouseService service, FieldAccess fields, DataScopeResolver resolver, BasicWarehouseDao warehouses) {
        super(validator);
        this.service = service;
        this.fields = fields;
        this.resolver = resolver;
        this.warehouses = warehouses;
    }

    /** 每次下载或提交都核实当前导入操作权。 */
    @Override
    protected void checkAccess() {
        StpAdminUtil.getLogic().checkPermission("basic:warehouse:import");
    }

    /** 文件及纠错行仅解析模板规定的文本属性。 */
    @Override
    protected Class<BasicWarehouseImportDTO> inputType() {
        return BasicWarehouseImportDTO.class;
    }

    /** 为下载提供可区分的文件名。 */
    @Override
    protected String templateFileName() {
        return "仓库档案导入.xlsx";
    }

    /** 模板注明新建与更新差异，避免把空白误当作清空。 */
    @Override
    protected List<String> templateInstructions() {
        return List.of("编码按文本填写，留空自动生成。已有编码只更新名称，可选列留空保留原值。",
                "新增顶级仓库的上级填 Warehouse。更新能看原上级及编码时填原上级编码，否则留空。");
    }

    /** 模板顺序同时用于表头和错误字段定位。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("parentCode").title("上级编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("type").title("类型")
                        .options(Arrays.stream(WarehouseTypeEnum.values()).map(WarehouseTypeEnum::getDesc).toList()).build(),
                ExcelImportTemplateColumnBO.builder().fieldName("warehouseType").title("仓库类型")
                        .options(Arrays.stream(WarehouseQualityEnum.values()).map(WarehouseQualityEnum::getDesc).toList()).build(),
                ExcelImportTemplateColumnBO.builder().fieldName("floor").title("楼层").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build());
    }

    /** 预检时按实际允许操作的仓库判断；指定父级不包含子级。 */
    private static boolean includes(ResolvedDataScope scope, Long id) {
        return scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id);
    }

    /** 记录重复项涉及的两个物理行，纠错后重算。 */
    private static void duplicate(Map<String, Integer> seen, String key, int line, String field, ExcelImportErrors errors) {
        if (key == null) return;
        Integer previous = seen.putIfAbsent(key, line);
        if (previous != null) {
            errors.add(previous, field, "批内重复");
            errors.add(line, field, "批内重复");
        }
    }

    /** 只委托一次事务，禁止逐行独立提交。 */
    @Override
    protected void save(List<BasicWarehouseEntity> prepared) {
        service.saveImported(prepared);
    }

    /** 导入只按中文选项解析，非法原文留在对应行。 */
    private static Integer category(String raw, boolean quality, int line, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(raw);
        if (value == null) return null;
        if (quality) {
            for (var item : WarehouseQualityEnum.values()) if (item.getDesc().equals(value)) return item.getValue();
        } else {
            for (var item : WarehouseTypeEnum.values()) if (item.getDesc().equals(value)) return item.getValue();
        }
        errors.add(line, quality ? "warehouseType" : "type", "请按模板选择类型");
        return null;
    }

    /** 只允许新增时填写可修改列，更新时已填列必须与可查看原值相同。 */
    private void validateColumn(String key, Object value, BasicWarehouseEntity current, int line, ExcelImportErrors errors) {
        if (value == null) return;
        if (current == null) {
            fields.requireEdit(RESOURCE, key);
            return;
        }
        Object saved = switch (key) {
            case "type" -> current.getType();
            case "warehouseType" -> current.getWarehouseType();
            case "floor" -> current.getFloor();
            case "remark" -> current.getRemark();
            default -> throw new IllegalArgumentException(key);
        };
        if (!fields.canView(RESOURCE, key) || !value.equals(saved)) errors.add(line, key, "更新仓库时只允许修改名称");
    }

    /** 批量定位现有仓库和上级 -> 逐项校验权限及条件 -> 按父级依赖排序。 */
    @Override
    protected List<BasicWarehouseEntity> validateAndConvert(List<ExcelImportRowDTO<BasicWarehouseImportDTO>> rows,
                                                            ExcelImportErrors errors) {
        var codes = new HashSet<String>();
        var names = new HashSet<String>();
        for (var source : rows) {
            var input = source.getData();
            codes.add(StringUtils.stripToEmpty(input.getCode()));
            codes.add(StringUtils.stripToEmpty(input.getParentCode()));
            names.add(StringUtils.stripToEmpty(input.getName()));
        }
        // 只加载可能冲突、命中的原仓和所需的上级，不逐行检索。
        var existing = warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .in(BasicWarehouseEntity::getCode, codes).or().in(BasicWarehouseEntity::getName, names)
                .or().isNull(BasicWarehouseEntity::getParentId));
        var byCode = existing.stream().collect(Collectors.toMap(BasicWarehouseEntity::getCode, Function.identity()));
        var byName = existing.stream().collect(Collectors.toMap(BasicWarehouseEntity::getName, Function.identity()));
        var root = existing.stream().filter(row -> row.getParentId() == null).findFirst().orElseThrow();
        var read = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        var write = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        var batchCodes = new HashMap<String, Integer>();
        var batchNames = new HashMap<String, Integer>();
        var prepared = new LinkedHashMap<Integer, BasicWarehouseEntity>();
        for (var source : rows) {
            var input = source.getData();
            int line = source.getRowNumber();
            var row = new BasicWarehouseEntity();
            row.setCode(StringUtils.stripToNull(input.getCode()));
            row.setName(StringUtils.stripToNull(input.getName()));
            duplicate(batchCodes, row.getCode(), line, "code", errors);
            duplicate(batchNames, row.getName(), line, "name", errors);
            var current = byCode.get(row.getCode());
            var conflict = byName.get(row.getName());
            if (conflict != null && current != conflict) errors.add(line, "name", "仓库名称已占用");
            fields.requireEdit(RESOURCE, "name");
            row.setType(category(input.getType(), false, line, errors));
            row.setWarehouseType(category(input.getWarehouseType(), true, line, errors));
            row.setFloor(StringUtils.stripToNull(input.getFloor()));
            row.setRemark(StringUtils.stripToNull(input.getRemark()));
            String parentCode = StringUtils.stripToNull(input.getParentCode());
            var parent = byCode.get(parentCode);
            // 仅在未命中真实编码时，将旧标记 1 视作根。
            if (parent == null && "1".equals(parentCode) && rows.stream().noneMatch(other ->
                    "1".equals(StringUtils.strip(other.getData().getCode())))) parent = root;
            if (current == null) {
                StpAdminUtil.getLogic().checkPermission("basic:warehouse:add");
                fields.requireEdit(RESOURCE, "parentId");
                if (row.getCode() != null) fields.requireEdit(RESOURCE, "code");
                if (parentCode == null) errors.add(line, "parentCode", "新增必须填写上级编码");
                if (!fields.canView(RESOURCE, "code") && parent != root) errors.add(line, "parentCode", "无权选择该上级");
                if (parent != null) {
                    if (!includes(write, parent.getId()) || !parent.getEnabled()) errors.add(line, "parentCode", "上级不可用");
                    row.setParentId(parent.getId());
                    row.setParentLabel(parent.getCode());
                } else {
                    if (write.kind() != ResolvedDataScope.Kind.ALL) errors.add(line, "parentCode", "上级不可用");
                    row.setParentLabel(parentCode);
                }
            } else {
                StpAdminUtil.getLogic().checkPermission("basic:warehouse:update");
                if (current == root || !fields.canView(RESOURCE, "code") || !includes(write, current.getId())) {
                    errors.add(line, "code", "该仓库不可更新");
                    continue;
                }
                row.setId(current.getId());
                row.setVersion(current.getVersion());
                row.setParentId(current.getParentId());
                boolean visible = includes(read, current.getParentId()) && fields.canView(RESOURCE, "parentId")
                        && fields.canView(RESOURCE, "code");
                if (!visible && parentCode != null) errors.add(line, "parentCode", "上级编码须留空");
                if (visible && (parent == null || !current.getParentId().equals(parent.getId()))) {
                    errors.add(line, "parentCode", "请填写原上级编码");
                }
                if (visible && parent != null) row.setParentLabel(parent.getCode());
            }
            validateColumn("type", row.getType(), current, line, errors);
            validateColumn("warehouseType", row.getWarehouseType(), current, line, errors);
            validateColumn("floor", row.getFloor(), current, line, errors);
            validateColumn("remark", row.getRemark(), current, line, errors);
            prepared.put(line, row);
        }
        // 无外部依赖的行先写，未找到上级或无法消除的环不得部分提交。
        var sorted = new ArrayList<BasicWarehouseEntity>();
        var created = new HashSet<String>();
        while (!prepared.isEmpty()) {
            int before = prepared.size();
            var iterator = prepared.entrySet().iterator();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                var row = entry.getValue();
                if (row.getParentId() == null && (row.getParentLabel() == null || !created.contains(row.getParentLabel()))) continue;
                if (row.getId() == null && row.getCode() != null) created.add(row.getCode());
                sorted.add(row);
                iterator.remove();
            }
            if (before == prepared.size()) {
                prepared.forEach((line, row) -> errors.add(line, "parentCode", "上级不存在或存在循环归属"));
                break;
            }
        }
        return sorted;
    }
}
