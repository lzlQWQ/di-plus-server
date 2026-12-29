package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 公司成品收发设置。与业务服务分开装配，避免自动化目录循环依赖。 */
@Component
public final class ReceiptPolicies implements AutomationService.Policies {
    /** 参数界面聚合分组。 */
    private static final String GROUP = "成品入库";
    /** 仅适用于实际自制件。 */
    static final Key<Boolean> SELF = Key.flag("imsInsourcingInGenImsOut", GROUP, "成品入库单生成销售出库",
            "仅适用于自制成品，过账时按实际入库件数和原仓生成销售出库，须在单头指定客户。");
    /** 仅适用于外购正向入库。 */
    static final Key<Boolean> BUY = Key.flag("imsProcessInGenImsOut", GROUP, "外购入库生成销售出库",
            "须指定客户，退货不生成，不以外购价格代替售价。");
    /** 仅适用于外协正向入库。 */
    static final Key<Boolean> PROCESS = Key.flag("imsOutsourcingInGenImsOut", GROUP, "外协入库生成销售出库",
            "须指定客户，按成品行批次发货，不影响原加工单价。");
    /** 自动审核仍需销售审核权限。 */
    static final Key<Boolean> APPROVE = Key.flag("imsReceiptSaleApprove", GROUP, "入库生成的出库单自动审核",
            "至少启用一种成品入库生成销售出库。");
    /** 自动记账不替代独立过账权限。 */
    static final Key<Boolean> POST = Key.flag("imsReceiptSalePost", GROUP, "入库生成的出库单自动过账",
            "按本次入库批次扣减实存，冲销先撤销联动单。").requires(APPROVE);
    /** 不改变成品检验只记录的规则。 */
    static final Key<Boolean> PROOF = Key.flag("imsReceiptImageRequired", GROUP, "成品入库必须凭图审核",
            "自制、外购、外协入库审核必须有有效图片，已上传凭图的单据始终需凭图审核权。");

    /** 从来源到过账依次登记 -> 交公司自动化管理独立授权。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(SELF, BUY, PROCESS, APPROVE, POST, PROOF);
    }

    /** 任一来源启用即可联动 -> 全部关闭时禁止单独启用审核和过账。 */
    @Override
    public void validate(AutomationService.Values values) {
        StockService.check(values.get(SELF) || values.get(BUY) || values.get(PROCESS)
                || !values.get(APPROVE) && !values.get(POST), "请先启用至少一种成品入库生成出库");
    }
}
