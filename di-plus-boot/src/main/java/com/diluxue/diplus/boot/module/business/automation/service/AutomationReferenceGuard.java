package com.diluxue.diplus.boot.module.business.automation.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Type;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 仓库和库位档案写入前检查公司策略引用，禁用的策略也须先解除引用。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class AutomationReferenceGuard {
    private final AutomationStore store;
    private final AutomationRegistry registry;
    private final BasicLocationDao locations;

    /** 仓库根锁内复核直接引用，以及仅选择了库位的间接引用。 */
    public void requireUnusedWarehouse(Long id) {
        var state = store.read(false);
        var bins = new ArrayList<Long>();
        for (var key : registry.entries().values()) {
            if (key.type() != Type.REFERENCE || state.value(key).isEmpty()) continue;
            if (key.parent() == null) {
                if (id.toString().equals(state.value(key))) throw AutomationStore.invalid("请先解除公司自动化配置的仓库引用");
            } else {
                bins.add(Long.valueOf(state.value(key)));
            }
        }
        if (!bins.isEmpty() && locations.shareByIds(bins).stream().anyMatch(row -> id.equals(row.getWarehouseId()))) {
            throw AutomationStore.invalid("请先解除公司自动化配置的库位引用");
        }
    }

    /** 当前读检查库位引用，不能被移仓、批量停用或导入绕过。 */
    public void requireUnusedLocation(Long id) {
        var state = store.read(false);
        if (registry.entries().values().stream().anyMatch(key -> key.parent() != null && id.toString().equals(state.value(key)))) {
            throw AutomationStore.invalid("请先解除公司自动化配置的库位引用");
        }
    }
}
