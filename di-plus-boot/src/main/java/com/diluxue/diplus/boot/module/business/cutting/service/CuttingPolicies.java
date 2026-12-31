package com.diluxue.diplus.boot.module.business.cutting.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 公司级排产到裁剪自动化。
 * @author DiPlus
 * @since 2026/12/29
 */
@Component
public final class CuttingPolicies implements AutomationService.Policies {
    /** 只生成草稿，缺少制单来源的普通排产不参与。 */
    static final Key<Boolean> ENABLED = Key.flag("scheduleCuttingEnabled", "裁剪计划", "排产审核时生成裁剪草稿",
            "仅处理已关联制单配码行的排产。需要裁剪新增及来源权限，数量或必填项不符合时整单回滚。");

    /** 对所有新建裁剪草稿统一生效，不改变已生成计划的工票与撤销流程。 */
    public static final Key<Boolean> CUT_REQUIRED = Key.flag("mpsToCut", "裁剪计划", "新建裁剪计划前须允许开裁",
            "启用后，手工、批量及排产自动转入均须先对已审正量制单允许开裁。关闭后原许可保留，仍可独立取消。");

    /** 登记布尔配置 -> 复用自动化页面的独立权限、启停和审计。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(ENABLED, CUT_REQUIRED);
    }
}
