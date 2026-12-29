package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesCostDao;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesCost;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.sales.service.SalesService.*;

/**
 * 销售订单专属成本明细，不与生产 BOM、仓库结存或财务发生额混用。
 * 调用方先核验销售范围及版本，保存、动态值和单头审计共用销售事务。
 */
@Component
@RequiredArgsConstructor
class SalesCosts {
    private static final Set<String> WRITE = Set.of("costMaterialId", "costItem", "costQuantity", "costPrice", "costRemark");
    private final SalesCostDao costs;
    private final MaterialItemDao materials;
    private final DataScopeOperations scopes;
    private final SnowflakeIdGenerator ids;
    private final PageDesignService design;

    /** 复用面料和辅料档案的独立权限、有效状态和数据范围，按主键定位历史来源。 */
    private Map<Long, String> labels(SalesService service, Collection<Long> keys, String word, boolean active, boolean lock) {
        if (keys != null && keys.isEmpty()) return Map.of();
        var names = new LinkedHashMap<Long, String>();
        for (var type : MaterialArchive.values()) {
            if (!service.canReadMaterial(type)) continue;
            // 选择时限制单次查询，用于校验的已存键不受前端搜索页限制。
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .eq(MaterialItemEntity::getAccessoryFlag, type.accessory())
                    .eq(active, MaterialItemEntity::getDisabledFlag, false)
                    .in(keys != null, MaterialItemEntity::getId, keys)
                    .and(word != null, q -> q.like(MaterialItemEntity::getCode, word).or().like(MaterialItemEntity::getName, word))
                    .orderByAsc(MaterialItemEntity::getId);
            // 每个类别先完成记录授权，候选限量，保存时锁住授权的原料以防校验后失效。
            var scoped = scopes.query(query, type.scope, MaterialItemEntity::getDepartmentId);
            if (keys == null) scoped.last("LIMIT 100");
            else if (lock) scoped.last("FOR SHARE");
            // 只把命中的授权档案拼成选项或回显标签。
            for (var row : materials.selectList(scoped)) {
                names.put(row.getId(), row.getCode() + " · " + row.getName());
            }
        }
        return names;
    }

    /** 费用动态筛选前排除含不可见物料的订单。所有范围参数均由服务端解析并绑定。 */
    void restrict(SalesService service, LambdaQueryWrapper<SalesOrder> query, DataScopeResolver resolver) {
        var conditions = new StringJoiner(" OR ", "(", ")").add("0=1");
        var bindings = new ArrayList<Object>();
        for (var type : MaterialArchive.values()) {
            if (!service.authorized("costMaterialId") || !service.canReadMaterial(type)) continue;
            var scope = resolver.resolve(type.scope);
            var visible = new StringJoiner(" OR ");
            if (scope.kind() == ResolvedDataScope.Kind.ALL) visible.add("1=1");
            if (scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
                visible.add("m.create_by={" + bindings.size() + "}");
                bindings.add(scope.userId());
            }
            if ((scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS)
                    && scope.departmentIds() != null && !scope.departmentIds().isEmpty()) {
                var slots = new StringJoiner(",");
                for (var department : scope.departmentIds()) {
                    slots.add("{" + bindings.size() + "}");
                    bindings.add(department);
                }
                visible.add("m.department_id IN (" + slots + ")");
            }
            if (visible.length() > 0) conditions.add("(m.accessory_flag=" + (type.accessory() ? "1" : "0")
                    + " AND (" + visible + "))");
        }
        query.notExists("SELECT 1 FROM sales_order_cost c WHERE c.order_id=sales_order.id AND c.deleted=0"
                + " AND c.cost_material_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM material_item m"
                + " WHERE m.id=c.cost_material_id AND m.deleted=0 AND " + conditions + ")", bindings.toArray());
    }

    /** 仅返回已授权可用候选，不返回物料档案价格。 */
    List<Map<String, Object>> options(SalesService service, String word, Long id) {
        var names = labels(service, id == null ? null : List.of(id), word, true, false);
        return names.entrySet().stream().map(row -> Map.<String, Object>of(
                "id", row.getKey().toString(), "label", row.getValue())).toList();
    }

    /** 按原销售顺序读取，查询范围和记录锁由销售单头承载。 */
    List<SalesCost> rows(Long id) {
        return costs.selectList(Wrappers.lambdaQuery(SalesCost.class)
                .eq(SalesCost::getOrderId, id).orderByAsc(SalesCost::getSeq));
    }

    /** 原行、变更后行或审批单均需校验全部关联，不信任显示名称。 */
    private void verify(SalesService service, List<SalesCost> rows, boolean active, boolean lock) {
        if (rows.isEmpty()) return;
        permit(service.authorized("costs"));
        var keys = rows.stream().map(SalesCost::getCostMaterialId).filter(Objects::nonNull).distinct().sorted().toList();
        permit(keys.isEmpty() || service.authorized("costMaterialId")
                && labels(service, keys, null, active, lock).size() == keys.size());
    }

    /** 逐行校验数量、金额精度，整单先逐行舍入再合计。 */
    static BigDecimal calculate(List<SalesCost> rows) {
        BigDecimal total = BigDecimal.ZERO;
        for (var row : rows) {
            check(row.costItem != null && !row.costItem.isBlank(), "请填写费用项目或用料部位");
            check(row.costQuantity != null && row.costQuantity.signum() > 0, "成本数量须大于零");
            check(row.costPrice != null && row.costPrice.signum() >= 0, "请填写非负成本单价");
            row.costAmount = row.costQuantity.multiply(row.costPrice).setScale(10, RoundingMode.HALF_UP);
            total = total.add(row.costAmount);
            check(total.precision() <= 36, "成本金额超出范围");
        }
        return total;
    }

    /** 字段补丁只作用于本单已核验的行。缺键保持原值，显式空值用于清空可选列。 */
    private void patch(SalesService service, SalesCost row, SalesUpdateDTO.Item input, boolean add) {
        row.rowExtensions = input.getRowExtensions();
        input.getValues().forEach((key, value) -> {
            permit(WRITE.contains(key));
            service.writable(key, add);
            switch (key) {
                case "costItem" -> row.costItem = clean(value, 120);
                case "costMaterialId" -> row.costMaterialId = value == null || value.isBlank() ? null : identifier(value);
                case "costQuantity" -> row.costQuantity = decimal(value);
                case "costPrice" -> row.costPrice = decimal(value);
                case "costRemark" -> row.costRemark = clean(value, 500);
            }
        });
    }

    /** 复核原行 -> 合并授权字段 -> 校验来源 -> 逐行按版本保存 -> 同事务保存动态列。 */
    void save(SalesService service, SalesOrder doc, List<SalesUpdateDTO.Item> input, boolean add) {
        if (input == null) return;
        service.writable("costs", add);
        List<SalesCost> original = add ? List.of() : rows(doc.id);
        verify(service, original, false, true);
        var remaining = original.stream().collect(Collectors.toMap(SalesCost::getId, row -> row));
        var merged = new ArrayList<SalesCost>();
        for (var item : input) {
            var row = item.getId() == null ? new SalesCost() : remaining.remove(item.getId());
            check(row != null, "成本明细已变化、重复或不属于本单");
            row.seq = merged.size() + 1;
            patch(service, row, item, add);
            merged.add(row);
        }
        calculate(merged);
        verify(service, merged, true, true);
        // 删除整行要求能够编辑其全部业务列，动态字段由原分组再次核验。
        if (!remaining.isEmpty()) {
            WRITE.forEach(key -> service.writable(key, false));
            check(costs.deleteByIds(remaining.keySet()) == remaining.size(), "成本明细已变化，请刷新");
        }
        var old = merged.stream().map(SalesCost::getId).toList();
        for (var row : merged) {
            if (row.id == null) {
                row.id = ids.nextLongId();
                row.orderId = doc.id;
                row.version = 0;
                row.deleted = false;
                check(costs.insert(row) == 1, "成本明细保存失败");
            } else check(costs.updateById(row) == 1, "成本明细已变化，请刷新");
        }
        design.saveRows("salesOrder", doc.id, "costs", merged, old, merged.stream().map(SalesCost::getId).toList(), add);
    }

    /** 审核或工作簿读取全量来源。财审要求能够核实全部成本和预计利润。 */
    void load(SalesService service, SalesOrder doc, boolean active, boolean lock, boolean financial) {
        doc.costs = rows(doc.id);
        verify(service, doc.costs, active, lock);
        if (financial && !doc.costs.isEmpty()) permit(service.authorized("estimatedProfit"));
        if (!lock) design.fillRows("salesOrder", doc.id, "costs", doc.costs, SalesCost::getId);
    }

    /** 对查询批次统一读取物料及费用，先过滤越权来源，再决定是否可显示汇总。 */
    void fill(SalesService service, List<SalesOrder> docs, List<Map<String, Object>> output) {
        if (!service.authorized("costs")) return;
        var all = costs.selectList(Wrappers.lambdaQuery(SalesCost.class)
                .in(SalesCost::getOrderId, docs.stream().map(SalesOrder::getId).toList()).orderByAsc(SalesCost::getSeq));
        var byOrder = all.stream().collect(Collectors.groupingBy(SalesCost::getOrderId));
        var keys = all.stream().map(SalesCost::getCostMaterialId).filter(Objects::nonNull).distinct().toList();
        var names = service.authorized("costMaterialId") ? labels(service, keys, null, false, false) : Map.<Long,String>of();
        for (int index = 0; index < docs.size(); index++) {
            var doc = docs.get(index);
            var data = output.get(index);
            var rows = byOrder.getOrDefault(doc.id, List.of());
            var visible = rows.stream().filter(row -> row.costMaterialId == null || names.containsKey(row.costMaterialId)).toList();
            // 费用组按完整行键保存。不能把缺失来源的局部集合交给草稿重算或当作完整集合回写。
            if (visible.size() != rows.size()) continue;
            // 只显示完整成本的合计。没有录成本时不把订单收入误当利润。
            if (!visible.isEmpty() && service.authorized("costTotal")) {
                var total = visible.stream().map(SalesCost::getCostAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
                data.put("costTotal", total.toPlainString());
                if (service.authorized("estimatedProfit") && data.containsKey("totalAmount")) {
                    data.put("estimatedProfit", doc.totalAmount.subtract(total).toPlainString());
                }
            }
            if (!visible.isEmpty()) design.fillRows("salesOrder", doc.id, "costs", visible, SalesCost::getId);
            var cells = new ArrayList<Map<String, Object>>();
            for (var row : visible) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", row.id.toString());
                item.put("rowExtensions", row.rowExtensions);
                service.project(item, row, "costItem", "costQuantity", "costPrice", "costAmount", "costRemark", "costMaterialId");
                if (row.costMaterialId != null) item.put("costMaterialName", names.get(row.costMaterialId));
                cells.add(item);
            }
            data.put("costs", cells);
        }
    }
}
