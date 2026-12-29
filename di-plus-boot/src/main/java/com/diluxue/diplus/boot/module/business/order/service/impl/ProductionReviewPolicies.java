package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 公司级生产订单审批条件，原流程默认不增加前置要求。 */
@Component
public final class ProductionReviewPolicies implements AutomationService.Policies {
    private static final String GROUP = "生产订单流转";
    static final Key<Boolean> CREATE = Key.flag("productionBomCreateMaterial", GROUP, "订单 BOM 导入时允许补建缺料",
            "填齐新料名称、分类编码及两项单位并有档案新增与导入权限时补建。编码填 [自动编码] 按系统规则发号，失败整单回滚。");
    static final Key<Boolean> SUBMIT = Key.flag("productionSubmitBeforeApprove", GROUP, "审核前必须提交",
            "生产订单先提交再审核，提交后要撤回才能修改。");
    static final Key<Boolean> REVIEW = Key.flag("productionReviewBeforeApprove", GROUP, "审核前复核已填分区",
            "核对款色，已填箱规配比、工时、生产说明或面辅料时须逐项审核。");
    static final Key<Boolean> SANDBOX = Key.flag("productionErpSandbox", GROUP, "允许模拟 ERP 下载",
            "只从本公司已审生产单带入新草稿，始终不连接外部系统。");

    @Override
    public List<Key<?>> keys() {
        return List.of(SUBMIT, REVIEW, SANDBOX, CREATE);
    }
}
