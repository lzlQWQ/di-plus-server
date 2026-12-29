package com.diluxue.diplus.boot.module.business.finance.voucher.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import java.util.List;

/** 公司策略注册。配置保存时必须验证模板，延迟获取制证服务以避免注册表循环。 */
@Component
public final class VoucherPolicies implements AutomationService.Policies {
    /** 应付对账审核只生成凭证草稿，不代替审核、过账或上传。 */
    static final Key<Boolean> AUTO = Key.flag("accountCheckAutoWmsOutVoucher","记账凭证","应付对账审核后自动制证",
            "仅使用唯一启用的应付对账模板。审核人须有制证及来源权限，生成失败对账审核一并回滚。");

    private final VoucherService service;

    /** 注册期只注入代理，保存配置时才读取模板。 */
    public VoucherPolicies(@Lazy VoucherService service) {
        this.service = service;
    }

    /** 返回本域唯一自动化选项 -> 使用公司统一的默认关闭和授权规则。 */
    @Override public List<Key<?>> keys() {
        return List.of(AUTO);
    }

    /** 关闭不依赖模板，启用时必须有唯一可用模板、账套和科目。 */
    @Override public void validate(AutomationService.Values values) {
        if (values.get(AUTO)) service.statementTemplate();
    }
}
