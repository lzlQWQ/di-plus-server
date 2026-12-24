package com.diluxue.diplus.boot.module.business.basic.location.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationImportDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.annotation.Resource;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 库位导入以模板原文预检，每次提交重新判定动作，全部通过后只委托一次事务保存。
 * @author lzl
 */
@Component
public class BasicLocationImporter extends AbstractExcelImporter<BasicLocationImportDTO, BasicLocationEntity> {

    /** 导入字段权限归属。 */
    private static final String RESOURCE = "basicLocation";
    private final BasicLocationService service;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final BasicWarehouseDao warehouses;
    @Resource
    private BasicLocationDao locations;

    /** 注册通用验证器，保留业务预检及事务入口。 */
    public BasicLocationImporter(Validator validator, BasicLocationService service, FieldAccess fields, DataScopeResolver resolver, BasicWarehouseDao warehouses) {
        super(validator);
        this.service = service;
        this.fields = fields;
        this.resolver = resolver;
        this.warehouses = warehouses;
    }

    /** 每次下载或提交都核实当前导入操作权。 */
    @Override
    protected void checkAccess() {
        StpAdminUtil.getLogic().checkPermission("basic:location:import");
    }

    /** 文件及纠错行仅解析模板规定的文本属性。 */
    @Override
    protected Class<BasicLocationImportDTO> inputType() {
        return BasicLocationImportDTO.class;
    }

    /** 为下载提供可区分的文件名。 */
    @Override
    protected String templateFileName() {
        return "库位档案导入.xlsx";
    }

    /** 模板注明新建与更新差异，避免把空白误当作清空。 */
    @Override
    protected List<String> templateInstructions() {
        return List.of("编码按文本填写，留空自动生成。已有编码只更新名称、启用、空箱、补空箱、货架号、层号和层高，可选列留空保留原值。",
                "仓库编码和名称必须匹配，不能通过导入移仓。启用填启用、停用或 1、0；两项空箱标记填是、否或 1、0。");
    }

    /** 模板顺序同时用于表头和错误字段定位。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("warehouseCode").title("仓库编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("warehouseName").title("仓库名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("库位编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("库位名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("enabled").title("是否启用").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("isEmptyBox").title("是否空箱").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("replenishEmptyBox").title("是否补空箱").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("shelfNo").title("货架号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("layerNo").title("层号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("layerHeight").title("层高").build());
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
    protected void save(List<BasicLocationEntity> prepared) {
        service.saveImported(prepared);
    }

    /** 开关只允许模板声明的文本及 1、0，不把非法值当作默认。 */
    private static Boolean flag(String raw, String key, int line, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(raw);
        if (value == null) return null;
        boolean status = "enabled".equals(key);
        if ("1".equals(value) || (status ? "启用" : "是").equals(value)) return true;
        if ("0".equals(value) || (status ? "停用" : "否").equals(value)) return false;
        errors.add(line, key, status ? "请填写启用、停用或 1、0" : "请填写是、否或 1、0");
        return null;
    }

    /** 数值空白保留原值，零是有效输入；负数、小数、超出范围均报行错误。 */
    private static Integer number(String raw, String key, int line, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(raw);
        if (value == null) return null;
        try {
            if (value.matches("[0-9]+")) return Integer.valueOf(value);
        } catch (NumberFormatException overflow) {
            // 超过整数上限时与其他非法数字共用同一条可修正提示。
            errors.add(line, key, "请填写 0 至 2147483647 的整数");
            return null;
        }
        errors.add(line, key, "请填写 0 至 2147483647 的整数");
        return null;
    }

    /** 手填非空列必须可写，空白只保留已有值。 */
    private <T> T choose(String key, T value, T original) {
        if (value == null) return original;
        fields.requireEdit(RESOURCE, key);
        return value;
    }

    /** 批量定位仓库和已有库位 -> 校验动作 -> 保存预检版本与合并后的目标值。 */
    @Override
    protected List<BasicLocationEntity> validateAndConvert(List<ExcelImportRowDTO<BasicLocationImportDTO>> rows,
                                                           ExcelImportErrors errors) {
        var codes = rows.stream().map(row -> StringUtils.stripToEmpty(row.getData().getCode())).collect(Collectors.toSet());
        var owners = rows.stream().map(row -> StringUtils.stripToEmpty(row.getData().getWarehouseCode())).collect(Collectors.toSet());
        var byCode = locations.selectList(Wrappers.lambdaQuery(BasicLocationEntity.class)
                .in(BasicLocationEntity::getCode, codes)).stream().collect(Collectors.toMap(BasicLocationEntity::getCode, Function.identity()));
        var byWarehouse = warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .in(BasicWarehouseEntity::getCode, owners)).stream().collect(Collectors.toMap(BasicWarehouseEntity::getCode, Function.identity()));
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        var seen = new HashMap<String, Integer>();
        var prepared = new ArrayList<BasicLocationEntity>();
        StpAdminUtil.getLogic().checkPermission("basic:warehouse:query");
        for (var source : rows) {
            var input = source.getData();
            int line = source.getRowNumber();
            String code = StringUtils.stripToNull(input.getCode());
            duplicate(seen, code, line, "code", errors);
            var original = byCode.get(code);
            var owner = byWarehouse.get(StringUtils.stripToNull(input.getWarehouseCode()));
            if (owner == null || owner.getParentId() == null || !includes(scope, owner.getId())
                    || !fields.canView("basicWarehouse", "code") || !fields.canView("basicWarehouse", "name")
                    || !owner.getName().equals(StringUtils.strip(input.getWarehouseName()))) {
                errors.add(line, "warehouseCode", "仓库不可用或编码名称不匹配");
                errors.add(line, "warehouseName", "仓库不可用或编码名称不匹配");
                continue;
            }
            BasicLocationEntity row;
            if (original == null) {
                StpAdminUtil.getLogic().checkPermission("basic:location:add");
                if (!owner.getEnabled()) errors.add(line, "warehouseCode", "停用仓库不能新增库位");
                fields.requireEdit(RESOURCE, "warehouseId");
                if (code != null) fields.requireEdit(RESOURCE, "code");
                row = new BasicLocationEntity();
                row.setWarehouseId(owner.getId());
                row.setCode(code);
            } else {
                StpAdminUtil.getLogic().checkPermission("basic:location:update");
                if (!fields.canView(RESOURCE, "code") || !fields.canView(RESOURCE, "warehouseId")
                        || !owner.getId().equals(original.getWarehouseId())) {
                    errors.add(line, "code", "该仓库下无权更新此库位");
                    continue;
                }
                row = BeanUtil.copy(original, BasicLocationEntity.class);
            }
            row.setExpectedWarehouseVersion(owner.getVersion());
            fields.requireEdit(RESOURCE, "name");
            row.setName(StringUtils.stripToNull(input.getName()));
            Boolean enabled = flag(input.getEnabled(), "enabled", line, errors);
            if (enabled != null && (original == null ? !enabled : !enabled.equals(original.getEnabled()))) {
                StpAdminUtil.getLogic().checkPermission(enabled ? "basic:location:enable" : "basic:location:disable");
            }
            row.setEnabled(choose("enabled", enabled, row.getEnabled()));
            row.setIsEmptyBox(choose("isEmptyBox", flag(input.getIsEmptyBox(), "isEmptyBox", line, errors), row.getIsEmptyBox()));
            row.setReplenishEmptyBox(choose("replenishEmptyBox", flag(input.getReplenishEmptyBox(), "replenishEmptyBox", line, errors), row.getReplenishEmptyBox()));
            row.setShelfNo(choose("shelfNo", number(input.getShelfNo(), "shelfNo", line, errors), row.getShelfNo()));
            row.setLayerNo(choose("layerNo", number(input.getLayerNo(), "layerNo", line, errors), row.getLayerNo()));
            row.setLayerHeight(choose("layerHeight", number(input.getLayerHeight(), "layerHeight", line, errors), row.getLayerHeight()));
            prepared.add(row);
        }
        return prepared;
    }
}
