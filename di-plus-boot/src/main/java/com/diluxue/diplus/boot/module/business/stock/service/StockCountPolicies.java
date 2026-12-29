package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 盘点单审核前置条件，开关默认关闭，不自动审核或过账。
 * @author DiPlus
 * @since 2026/12/29
 */
@Component
public final class StockCountPolicies implements AutomationService.Policies {
    /** 仅限制草稿直接审核，保留已提交单的撤回和审核路径。 */
    public static final Key<Boolean> SUBMIT = Key.flag("countSubmitRequired", "库存盘点", "先提交再审核",
            "库存盘点草稿须提交后才可审核。提交后如要修改实盘量，先撤回到草稿。");

    /** 将开关和使用说明登记在公司自动化配置。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(SUBMIT);
    }
}
