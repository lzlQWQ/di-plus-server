package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 采购送货和入库策略。下游审核及实存过账均独立授权，默认关闭。 */
@Component
public final class DeliveryPolicies implements AutomationService.Policies {
    private static final String GROUP = "采购送货与入库";

    /** 按实际用料显示可见的已审核赠量，不改变订单需求、采购金额和库存。 */
    static final Key<Boolean> DELIVERY_GIFT = Key.flag("deliveryGiftQty", GROUP, "订单物料计划显示已审送货赠量",
            "按生产订单、用料及配码汇总有权查看的同单位送货赠量。撤审后不再计入，未指定订单用料的送货不参与。");

    /** 签收明确指定调入仓 -> 按已入库批次生成待审调拨，代工直送走独立领料。 */
    static final Key<Boolean> SIGN_TRANSFER = Key.flag("deliverySignTransfer", GROUP, "送货签收生成调拨单",
            "启用后普通签收必须选择调入仓和库位，生成调拨草稿。代工直送仅生成加工领料草稿，不重复占用。");

    static final Key<Boolean> OVERAGE = Key.flag("isCalculateExcessInQty", GROUP, "按入库规则允许超数",
            "送货、收货和入库共用已审核的面料或辅料入库超数规则。无匹配时仍以采购行数量为限。");
    static final Key<Long> WAREHOUSE = Key.reference("providerDeliveryWarehouseId", GROUP, "送货转收货仓库",
            "请选择有操作权限的业务仓库，送货审核时再核对物料类别和仓库用途。");
    static final Key<Boolean> RECEIPT = Key.flag("providerDeliveryGenIn", GROUP, "送货审核生成收货单",
            "按送货批次和数量生成采购收货草稿。须先选择收货仓库，不跳过来料质检。").requiredValue(WAREHOUSE);
    static final Key<Boolean> RECEIPT_APPROVE = Key.flag("providerDeliveryApprove", GROUP, "自动审核生成的收货单",
            "收货通过后可进行来料检验，此步不增加库存。").requires(RECEIPT);
    static final Key<Long> BIN = Key.location("deliveryReceivingBinId", GROUP, "送货入库库位",
            "仅用于送货来源的采购收货，必须属于实际收货仓库。", WAREHOUSE);
    static final Key<Boolean> INBOUND = Key.flag("deliveryReceiving", GROUP, "送货收货质检合格后生成入库单",
            "按送货来源收货单的质检合格量生成入库草稿。须先选库位，前检和入库复检不转入库。").requiredValue(BIN);
    static final Key<Boolean> INBOUND_APPROVE = Key.flag("deliveryReceivingApprove", GROUP, "自动审核生成的入库单",
            "只审核本次由合格量生成的采购入库单。").requires(INBOUND);
    static final Key<Boolean> INBOUND_POST = Key.flag("deliveryReceivingPost", GROUP, "自动过账生成的入库单",
            "过账增加库存。无操作权限、期间已关或库位不符时整笔回滚。").requires(INBOUND_APPROVE);

    /** 将同组开关与仓库、库位选择交给公司配置统一授权。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(OVERAGE, WAREHOUSE, RECEIPT, RECEIPT_APPROVE, BIN, INBOUND, INBOUND_APPROVE, INBOUND_POST, SIGN_TRANSFER, DELIVERY_GIFT);
    }
}
