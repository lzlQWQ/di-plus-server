package com.diluxue.diplus.boot.module.business.cost.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 生产制单结案使用的公司参数。归集保留未确认版本，确认和撤销仍由成本核算处理。
 * @author DiPlus
 * @since 2026/12/29
 */
@Component
public final class MpsCostPolicies implements AutomationService.Policies {
    /** 已审核制单结案时启用成本归集。 */
    public static final Key<Boolean> COLLECT = Key.flag("apsMpsClosedAutoCollectImsCost", "生产制单",
            "结案时归集成本", "保存未确认的核算记录，已确认成本保持原值。缺少依据或授权时整张制单不结案。");

    /** 注册配置项 -> 统一生成公司配置页和字段权限。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(COLLECT);
    }
}
