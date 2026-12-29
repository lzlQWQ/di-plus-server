package com.diluxue.diplus.boot.module.business.basic.contract.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 采购与外协共用的公司级合同策略。 */
@Component
public class ContractPolicies implements AutomationService.Policies {
    /** 默认关闭，安装后不影响历史发单流程。 */
    public static final Key<Boolean> REQUIRED = Key.flag("contractAgreementRequired", "合同管理", "发单须有效框架协议",
            "采购、成品外购、外协及物料加工审核时须有相同往来方、业务日期在有效期内的已审协议。采购另查抬头主体与公司。");

    /** 收集本模块需要的独立开关 -> 交给已有公司自动化页面管理。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(REQUIRED);
    }
}
