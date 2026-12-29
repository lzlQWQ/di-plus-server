package com.diluxue.diplus.boot.module.business.quality.physical.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 公司理化选项独立注册，避免自动化服务和业务服务形成循环依赖。 */
@Component
public final class PhysicalPolicies implements AutomationService.Policies {
    /** 未启用时允许已测完的草稿直接审核。 */
    static final Key<Boolean> SUBMIT = Key.flag("physicalSubmitRequired", "独立物测", "审核前必须提交",
            "面料、辅料和成品理化报告须先提交。已提交报告仍可撤交。");

    /** 注册服务读取公司目录 -> 按同一键解析历史设置。 */
    @Override
    public List<Key<?>> keys() {
        // 与审核入口共用键，默认关闭。
        return List.of(SUBMIT);
    }
}
