package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 外发工价的公司审批流程，关闭时沿用直接审核。 */
@Component
public final class RatePolicies implements AutomationService.Policies {
    /** 工价提交后由其他经办人复核，停用时保留已提交草稿的处理入口。 */
    static final Key<Boolean> SUBMIT = Key.flag("imsProcessPriceSubmit", "工价审批", "工价审核前须提交",
            "提交后锁定工序、加工厂和单价，由其他有权人员审核或驳回。撤回或驳回后才可修改。");

    /**
     * 将工价开关登记到公司的配置及字段权限目录。
     * 执行流程为取固定开关 -> 返回只读清单。
     * @return 默认关闭的工价提交开关
     */
    @Override
    public List<Key<?>> keys() {
        // 与面辅料检验的开关独立授权和生效。
        return List.of(SUBMIT);
    }
}
