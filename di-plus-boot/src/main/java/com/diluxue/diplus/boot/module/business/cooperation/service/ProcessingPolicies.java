package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 物料加工审核联动。原料可以由加工单或入库单触发，生成、审批和过账分别授权。
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
public final class ProcessingPolicies implements AutomationService.Policies {
    private static final String GROUP = "物料加工";
    /** 按加工单产出生成对应类别的入库单。 */
    static final Key<Boolean> RECEIVE = Key.flag("wmsProcessAutoGenIn", GROUP, "加工审核生成入库单",
            "审核时选择入库仓。面料和辅料产出须分开开单。");
    /** 自动入库只在单据已生成时审批。 */
    static final Key<Boolean> APPROVE_IN = Key.flag("wmsProcessInAutoApprove", GROUP, "自动审核加工入库单",
            "仅审核本次自动生成的加工入库单。").requires(RECEIVE);
    /** 不用审核权代替实际库存操作权。 */
    static final Key<Boolean> POST_IN = Key.flag("wmsProcessInAutoPost", GROUP, "自动过账加工入库单",
            "审核后增加实存。撤销来源时尝试冲销并作废自动入库单。").requires(APPROVE_IN);
    /** 指定批次分仓出单。 */
    static final Key<Boolean> ISSUE = Key.flag("mateProcessGenerateRawMateOut", GROUP, "加工审核生成领料单",
            "按所选原料批次和数量分仓生成。与入库领料同时启用时优先在加工审核时领料。");
    /** 入库审批时补领，不能与原加工自动领料重复。 */
    static final Key<Boolean> ISSUE_ON_IN = Key.flag("processInGenerateRawMateOut", GROUP, "入库审核生成领料单",
            "加工审核领料未开启时，在加工入库审核选择加工单剩余用料。");
    /** 两个原料触发点共用相同的审核规则。 */
    static final Key<Boolean> APPROVE_OUT = Key.flag("wmsProcessOutAutoApprove", GROUP, "自动审核加工领料单",
            "需启用一种领料触发方式。仅审核本次自动生成的领料单，未过账时仅预占。");
    /** 两个原料触发点共用相同的出库规则。 */
    static final Key<Boolean> POST_OUT = Key.flag("wmsProcessOutAutoPost", GROUP, "自动过账加工领料单",
            "审核后扣减实存并登记在外量。撤销来源时尝试冲销并作废自动领料单。").requires(APPROVE_OUT);

    /** 按业务流程排列 -> 交给公司策略目录逐字段授权。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(RECEIVE, APPROVE_IN, POST_IN, ISSUE, ISSUE_ON_IN, APPROVE_OUT, POST_OUT);
    }

    /** 核对合并后的配置 -> 关闭最后一个领料入口时同步要求停止相关审核和过账。 */
    @Override
    public void validate(AutomationService.Values values) {
        CooperationService.check(values.get(ISSUE) || values.get(ISSUE_ON_IN)
                        || !values.get(APPROVE_OUT) && !values.get(POST_OUT),
                "请启用一种加工领料方式，或同时关闭加工领料自动审核和过账");
    }
}
