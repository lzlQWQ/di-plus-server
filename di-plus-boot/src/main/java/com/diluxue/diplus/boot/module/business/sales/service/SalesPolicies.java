package com.diluxue.diplus.boot.module.business.sales.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 销售订单自动化参数。各阶段单独授权，默认不生成下游。 */
@Component
public final class SalesPolicies implements AutomationService.Policies {
    private static final String GROUP = "销售订单";
    static final Key<Boolean> SUBMIT = Key.flag("imsOrderSubmit", GROUP, "销售订单先提交再审核",
            "启用后须先提交，再整单或按款审核。关闭时仍可主动提交，已提交单据继续原流程。");
    static final Key<Boolean> PRODUCTION = Key.flag("genCheckImsOrder", GROUP, "审核转生产订单",
            "按款号生成草稿，带入面辅料清单，每个规格、PO 分行。需要销售转产和生产新增权限。");
    static final Key<Boolean> APPROVE_PRODUCTION = Key.flag("salesToProductionApprove", GROUP, "自动审核生产订单",
            "创建后调用生产审核，失败时撤回本次整笔审核。").requires(PRODUCTION);
    static final Key<Boolean> SYNC_QTY = Key.flag("imsOrderSynUpdateApsOrderQty", GROUP, "已审调量同步生产",
            "同步到关联生产明细。已审生产单须有调整与审批权，已有下游时阻止变更。");
    static final Key<Boolean> SYNC_PRICE = Key.flag("imsOrderSynUpdateApsOrderPrice", GROUP, "已审调价同步生产",
            "按销售行关联更新生产价格，仅对尚未执行的关联单据生效。");
    static final Key<Boolean> SYNC_APPROVED = Key.flag("salesSyncApprovedProduction", GROUP, "允许同步已审核生产订单",
            "启用后还须同时具备生产单调整和审批权。财审、结案、已执行、待审批单仍拒绝联动。");
    static final Key<Long> WAREHOUSE = Key.reference("salesAllocationWarehouseId", GROUP, "自动配货仓库",
            "指定成品仓库，执行时复核操作人仓库与批次权限。");
    static final Key<Boolean> ALLOCATE = Key.flag("salesToAllocation", GROUP, "审核生成配货单",
            "须另授审核自动配货权。按配置仓可用批次配货，不足部分可手动配货。").requiredValue(WAREHOUSE);
    static final Key<Boolean> APPROVE_ALLOCATION = Key.flag("salesToAllocationApprove", GROUP, "自动审核配货单",
            "仅审核本次生成的配货单。").requires(ALLOCATE);
    static final Key<Boolean> POST_ALLOCATION = Key.flag("salesToAllocationPost", GROUP, "自动过账配货单",
            "审核后按库存规则过账，仍须单独执行销售出库。").requires(APPROVE_ALLOCATION);

    /** 返回本组参数 -> 公司配置页统一绑定查看与修改授权。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(SUBMIT, PRODUCTION, APPROVE_PRODUCTION, SYNC_QTY, SYNC_PRICE, SYNC_APPROVED,
                ALLOCATE, WAREHOUSE, APPROVE_ALLOCATION, POST_ALLOCATION);
    }
}
