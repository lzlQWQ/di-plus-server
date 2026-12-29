package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 采购入库后的在途预留转拨，公司级配置，独立于领料通知跨仓调拨。
 * @author DiPlus
 * @since 2026/12/29
 */
@Component
public final class ReservationPolicies implements AutomationService.Policies {
    /** 未启用时仍可手动选择已审在途抵扣生成同仓转拨。 */
    static final Key<Boolean> CREATE = Key.flag("onWayReserveIsGenAllot", "订单物料计划", "在途预留入库转调拨",
            "采购入库过账时按本批次承接量，为同一采购行已审的在途抵扣生成库存抵扣及同仓调拨草稿。");
    /** 仅审核调拨单，目标库存抵扣继续等待过账。 */
    static final Key<Boolean> APPROVE = Key.flag("onWayReserveApproveAllot", "订单物料计划", "自动审核在途调拨单",
            "逐单复核调拨权限，任一来源或审核失败整笔入库回滚。").requires(CREATE);
    /** 调拨过账同时启用原订单的库存抵扣。 */
    static final Key<Boolean> POST = Key.flag("onWayReservePostAllot", "订单物料计划", "自动过账在途调拨单",
            "过账时同时审核目标库存抵扣，批次、库位与实存数量保持不变。").requires(APPROVE);

    @Override
    public List<Key<?>> keys() {
        return List.of(CREATE, APPROVE, POST);
    }
}
