package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/** 申购、采购审批和余料结案的公司参数。 */
@Component
public final class PurchasePolicies implements AutomationService.Policies {
    /** 申购审核后按未转数量生成同类采购单。 */
    public static final Key<Boolean> GENERATE = Key.flag("matePurRqsGenerateMatePur", "申购与采购", "申购审核转采购",
            "面料、辅料申购审核时，按剩余数量生成对应采购草稿，请先选择供应商。");
    /** 生成后的审核为独立开关。 */
    public static final Key<Boolean> APPROVE = Key.flag("matePurRqsApproveMatePur", "申购与采购", "自动审核申购生成的采购单",
            "要求有目标采购审核权限。审核失败同时撤销本次生成与申购审核。").requires(GENERATE);
    /** 订单或款号的已审核报价上限。 */
    public static final Key<Boolean> QUOTE = Key.flag("quoteControl", "申购与采购", "按报价控制采购价",
            "审核时按生产来源核对已审核报价的同物料、同规格单价，超价禁止审核。");
    /** 旧采购价控制模式，保留 1、2 的业务含义。 */
    public static final Key<String> PRICE = Key.choice("purPriceControl", "申购与采购", "采购价上限",
            "审核时按正数上限检查采购原币单价，订单用料价只检查生产来源。",
            List.of(new Option("0", "关闭"), new Option("1", "订单用料价"), new Option("2", "物料档案成本价"))).zeroDisables();
    /** 尾数阈值，仅生产订单用料适用。 */
    public static final Key<BigDecimal> REMAIN = Key.decimal("wmsPurRemainAutoCloseQty", "申购与采购", "用料待采购尾数阈值",
            "0 关闭。生产订单用料的待采购量大于零且严格小于阈值时结案，单位沿用用料单位。",
            BigDecimal.ZERO).range("0", "999999999999", "8").zeroDisables();
    /** 允许在采购草稿上独立指定结案。 */
    public static final Key<Boolean> ODDMENTS = Key.flag("purchaseCloseOddments", "申购与采购", "允许按采购单结案余料",
            "采购单勾选后，审核时结案来源申购行或生产订单用料的剩余量。撤审只恢复本单结案的来源。");

    /** 仅在开启时要求申购先提交，关闭后已提交单据仍可撤回。 */
    public static final Key<Boolean> REQUISITION_SUBMIT = Key.flag("wmsPurRqsUseSubmit", "申购与采购", "申购审核前须提交",
            "启用后面辅料申购草稿必须先提交再审核。撤回或拒绝后可继续修改。");
    /** 原采购提交开关。 */
    public static final Key<Boolean> SUBMIT = Key.flag("wmsPurUseSubmit", "申购与采购", "采购审核前须提交",
            "提交锁定草稿。申购自动转单并审核时，还需对应采购提交权限。");
    /** 对应原财审前要求采购复审的控制项。 */
    public static final Key<Boolean> RECHECK = Key.flag("purchaseRecheck", "申购与采购", "采购财审前须复审",
            "审核后须由有权人员复审才能财审。已复审的单据先撤销复审再改价或撤审。");
    /** 工厂财审和最终财审独立授权。 */
    public static final Key<Boolean> FACTORY = Key.flag("wmsPurFactoryFinanceCheck", "申购与采购", "采购财审前须工厂财审",
            "工厂财审和复审可分别执行。已工厂财审的单据须先反向撤销才能改价或撤审。");

    @Override
    public List<Key<?>> keys() {
        return List.of(GENERATE, APPROVE, QUOTE, PRICE, REMAIN, ODDMENTS, SUBMIT, RECHECK, FACTORY, REQUISITION_SUBMIT);
    }
}
