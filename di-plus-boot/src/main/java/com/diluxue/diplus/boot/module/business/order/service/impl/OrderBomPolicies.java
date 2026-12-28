package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import java.util.List;
import org.springframework.stereotype.Component;

/** 订单用料计划与面辅料采购的公司级设置。 */
@Component
public final class OrderBomPolicies implements AutomationService.Policies {
    private static final String GROUP = "订单物料计划";

    public static final Key<Boolean> APPROVAL = Key.flag("apsOrderMrp", GROUP, "转单前审核计划",
            "启用后，新增订单申购和直接采购占用前须审核整张订单物料计划。已审计划须先撤审再调整生产订单。");
    public static final Key<Boolean> AUTO_APPROVE = Key.flag("apsOrderAutoApsOrderMrp", GROUP, "生产审核时自动审核计划",
            "生产订单有适用用料时，同时审核计划。需具备计划查询和审核权限。").requires(APPROVAL);
    public static final Key<Long> WAREHOUSE = Key.reference("orderBomReserveWarehouseId", GROUP, "库存抵扣仓库",
            "仅分配指定仓库内已过账且尚可用的同料、同规格、同色号、同单位批次。");
    public static final Key<Boolean> HOLD = Key.flag("orderBomAutoBatchReserve", GROUP, "自动抵扣库存",
            "审核时先生成库存抵扣，按批次顺序分配可用实存。草稿即占用，不自动领料。").requiredValue(WAREHOUSE);
    public static final Key<Boolean> APPROVE_HOLD = Key.flag("orderBomAutoBatchReserveApprove", GROUP, "自动审核库存抵扣",
            "关闭时只生成库存抵扣草稿，不改变实存。").requires(HOLD);
    public static final Key<Boolean> TRANSIT = Key.flag("orderBomAutoTransit", GROUP, "自动抵扣在途",
            "库存抵扣后优先使用既有采购未收货且未占用的数量，不重复占用已分摊生产需求的采购行。");
    public static final Key<Boolean> APPROVE_TRANSIT = Key.flag("orderBomAutoTransitApprove", GROUP, "自动审核在途抵扣",
            "关闭时只生成在途抵扣草稿，不进行收货或入库。").requires(TRANSIT);
    public static final Key<Boolean> PURCHASE = Key.flag("orderBomCheckGenPur", GROUP, "审核用料后自动转采购",
            "审核计划后按供应商及面辅料拆单，扣除申购、采购及库存和在途抵扣。未启用计划审核时随生产审核触发。");
    public static final Key<String> SCOPE = Key.choice("effBillByCheckGenPur", GROUP, "自动转采购适用类型",
            "按生产订单的订单类型匹配，空类型按普通订单处理。", List.of(
                    new Option("0", "订单"), new Option("1", "板单"), new Option("2", "订单与板单")));
    public static final Key<Boolean> APPROVE_PURCHASE = Key.flag("orderBomGenPurApprove", GROUP, "自动审核生成的采购单",
            "关闭时仅生成采购草稿。启用时需同时具备目标采购审核权限，不进行财审及过账。").requires(PURCHASE);

    @Override
    public List<Key<?>> keys() {
        return List.of(APPROVAL, AUTO_APPROVE, WAREHOUSE, HOLD, APPROVE_HOLD, TRANSIT, APPROVE_TRANSIT,
                PURCHASE, SCOPE, APPROVE_PURCHASE);
    }
}
