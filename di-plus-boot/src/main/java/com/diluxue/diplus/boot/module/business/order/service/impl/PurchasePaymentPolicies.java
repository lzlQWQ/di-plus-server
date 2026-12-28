package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationStore;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** 面辅料采购付款方式对应的分期与预付规则，分别启用。 */
@Component
public final class PurchasePaymentPolicies implements AutomationService.Policies {
    private static final String PLAN = "采购分期";
    private static final String PAYMENT = "采购预付";
    static final Key<String> PLAN_TYPE = Key.payType("purInstallmentsPayType", PLAN, "分期付款方式",
            "与采购单付款方式完整匹配，不能为空。");
    static final Key<Boolean> INSTALLMENTS = Key.flag("purInstallmentsEnabled", PLAN, "自动生成分期",
            "仅匹配指定付款方式。无分期时按填单日和各期比例生成，保留手工计划。").requiredValue(PLAN_TYPE);
    static final Key<String> PLAN_STAGE = Key.choice("purGenInstallments", PLAN, "分期生成时机",
            "审核生成的分期随撤审撤销。保存生成的分期可在草稿中维护。", List.of(
            new Option("0", "审核时"), new Option("1", "保存时")));
    static final List<Key<BigDecimal>> RATES = IntStream.rangeClosed(1, 5).mapToObj(index ->
            Key.decimal("purInstallmentsRate" + index, PLAN, "第" + index + "期比例（%）",
                    "填 0 跳过该期，合计应大于 0 且不超过 100%。", BigDecimal.ZERO)
                    .range("0", "100", "8")).toList();
    static final Key<String> PREPAY_TYPE = Key.payType("purPrepaymentPayType", PAYMENT, "预付款方式",
            "仅对完整匹配的采购单生成预付款，不能为空。");
    static final Key<Boolean> PREPAYMENT = Key.flag("purPrepaymentEnabled", PAYMENT, "自动生成预付款",
            "按采购全额生成预付款草稿，取采购本方账户、供应商凭证科目，仅在系统内记账。").requiredValue(PREPAY_TYPE);
    static final Key<String> PREPAY_STAGE = Key.choice("wmsPurCirculation", PAYMENT, "预付生成时机",
            "撤销对应审核时联动处理未被修改的预付单。已过账须先人工冲销。", List.of(
            new Option("1", "采购审核时"), new Option("2", "采购财审时")));
    static final Key<Boolean> APPROVE = Key.flag("purPrepaymentApprove", PAYMENT, "自动审核预付款",
            "生成后复核预付款审核授权并审核。").requires(PREPAYMENT);
    static final Key<Boolean> POST = Key.flag("purPrepaymentPost", PAYMENT, "自动过账预付款",
            "自动审核后复核过账授权并生成内部往来流水，无外部资金操作。").requires(APPROVE);

    /** 公司启用分期时检查全部期数，避免到业务审核才发现合计配置错误。 */
    @Override
    public void validate(AutomationService.Values values) {
        if (!values.get(INSTALLMENTS)) return;
        var total = RATES.stream().map(values::get).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() <= 0 || total.compareTo(BigDecimal.valueOf(100)) > 0)
            throw AutomationStore.invalid("请检查自动分期比例合计，应大于 0 且不超过 100%");
    }

    /** 统一注册强类型键，所有动作默认关闭。 */
    @Override
    public List<Key<?>> keys() {
        List<Key<?>> result = new ArrayList<>(List.of(INSTALLMENTS, PLAN_TYPE, PLAN_STAGE));
        result.addAll(RATES);
        result.addAll(List.of(PREPAYMENT, PREPAY_TYPE, PREPAY_STAGE, APPROVE, POST));
        return List.copyOf(result);
    }
}
