package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 公司月结策略。仅在本次结账时生效，已结月不追溯。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Component
public class StockMonthPolicies implements AutomationService.Policies {
    /** 只影响数量月结，不改变送货或成本期间。 */
    static final Key<Boolean> AUTO_LOCK = Key.flag("stockMonthAutoLock", "库存月结", "月结后自动锁月",
            "物料、成品月结或补结后立即锁月。经办人须同时具备对应锁月权，反月结或重算须先解锁。");

    /** 交由统一目录登记公司开关和启停权限。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(AUTO_LOCK);
    }
}
