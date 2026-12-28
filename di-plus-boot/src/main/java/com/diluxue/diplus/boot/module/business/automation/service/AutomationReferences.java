package com.diluxue.diplus.boot.module.business.automation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationStore.State;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 仓库、库位选择仅允许查询且可操作并具有标签权限的有效记录。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class AutomationReferences {
    private final BasicWarehouseDao warehouses;
    private final BasicLocationDao locations;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;

    /** 与仓库档案统一锁序，防止选仓与档案停用、删除、移仓交叉通过。 */
    public void lockRoot() {
        if (warehouses.lockRoot() == null) throw AutomationStore.invalid("仓库根目录未初始化");
    }

    /** 仅本次管理请求使用，仓库与库位不共用主键空间。 */
    public record Choices(List<Option> warehouses, List<Option> locations) {
        /** 按引用类型取选项。 */
        public List<Option> options(Key<?> key) { return key.parent() == null ? warehouses : locations; }

        /** 原值越权不暴露真实主键，也不能被任意清空。 */
        public boolean contains(Key<?> key, String value) {
            return !options(key).isEmpty() && (value.isEmpty()
                    || options(key).stream().anyMatch(option -> option.value().equals(value)));
        }
    }

    /** 按仓库操作范围过滤 -> 排除根与停用仓 -> 按需取有效库位。 */
    public Choices choices(boolean needLocations) {
        var none = new Choices(List.of(), List.of());
        if (!StpAdminUtil.hasPermission("basic:warehouse:query")) return none;
        boolean code = fields.canView("basicWarehouse", "code");
        boolean name = fields.canView("basicWarehouse", "name");
        if (!code && !name) return none;
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        boolean all = scope.kind() == ResolvedDataScope.Kind.ALL;
        if (!all && (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty())) return none;
        var query = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                .isNotNull(BasicWarehouseEntity::getParentId).eq(BasicWarehouseEntity::getEnabled, true)
                .orderByAsc(BasicWarehouseEntity::getId);
        if (!all) query.in(BasicWarehouseEntity::getId, scope.warehouseIds());
        Map<Long, Option> result = new LinkedHashMap<>();
        for (var row : warehouses.selectList(query)) {
            String label = label(code ? row.getCode() : null, name ? row.getName() : null);
            if (!label.isBlank()) result.put(row.getId(), new Option(row.getId().toString(), label));
        }
        return new Choices(List.copyOf(result.values()), needLocations ? locations(result) : List.of());
    }

    /** 仅有库位和所属仓库查看权时允许关联。 */
    private List<Option> locations(Map<Long, Option> selected) {
        if (selected.isEmpty() || !StpAdminUtil.hasPermission("basic:location:query")
                || !fields.canView("basicLocation", "warehouseId")) return List.of();
        boolean code = fields.canView("basicLocation", "code");
        boolean name = fields.canView("basicLocation", "name");
        if (!code && !name) return List.of();
        var query = Wrappers.lambdaQuery(BasicLocationEntity.class)
                .select(BasicLocationEntity::getId, BasicLocationEntity::getWarehouseId,
                        BasicLocationEntity::getCode, BasicLocationEntity::getName)
                .in(BasicLocationEntity::getWarehouseId, selected.keySet()).eq(BasicLocationEntity::getEnabled, true)
                .orderByAsc(BasicLocationEntity::getWarehouseId, BasicLocationEntity::getId);
        var result = new ArrayList<Option>();
        for (var row : locations.selectList(query)) {
            var parent = selected.get(row.getWarehouseId());
            String label = label(code ? row.getCode() : null, name ? row.getName() : null);
            if (!label.isBlank()) result.add(new Option(row.getId().toString(), parent.label() + " / " + label, parent.value()));
        }
        return List.copyOf(result);
    }

    /** 不用主键替代不可见的名称。 */
    private String label(String code, String name) {
        if (code == null || code.isBlank()) return name == null ? "" : name;
        return name == null || name.isBlank() ? code : code + " · " + name;
    }

    /** 校验提交项与关联仓库、库位当前状态，执行单据时还须复核类型、归属和权限。 */
    public void validate(Key<?> key, State state, Choices choices) {
        String value = state.value(key);
        if (value.isEmpty()) return;
        if (!choices.contains(key, value)) throw AutomationStore.invalid("请选择有操作权的仓库或库位");
        Long id = Long.valueOf(value);
        if (key.parent() == null) {
            requireWarehouse(id);
            return;
        }
        var option = choices.locations().stream().filter(item -> item.value().equals(value)).findFirst().orElseThrow();
        String parent = state.value(key.parent());
        if (!parent.isEmpty() && !parent.equals(option.parentValue())) {
            throw AutomationStore.invalid("库位不属于所选仓库");
        }
        Long warehouse = Long.valueOf(option.parentValue());
        requireWarehouse(warehouse);
        var rows = locations.shareByIds(List.of(id));
        if (rows.size() != 1 || !warehouse.equals(rows.get(0).getWarehouseId()) || !Boolean.TRUE.equals(rows.get(0).getEnabled())) {
            throw AutomationStore.invalid("库位已失效或发生移仓，请重新选择");
        }
    }

    /** 当前读复核启用和非根仓库条件。 */
    private void requireWarehouse(Long id) {
        var rows = warehouses.shareByIds(List.of(id));
        if (rows.size() != 1 || rows.get(0).getParentId() == null || !Boolean.TRUE.equals(rows.get(0).getEnabled())) {
            throw AutomationStore.invalid("仓库不可用，请重新选择");
        }
    }
}
