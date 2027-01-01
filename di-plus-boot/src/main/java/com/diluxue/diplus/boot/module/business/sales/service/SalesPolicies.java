package com.diluxue.diplus.boot.module.business.sales.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/** 销售订单自动化参数。各阶段单独授权，默认不生成下游。 */
@Component
public final class SalesPolicies implements AutomationService.Policies {
    private static final String GROUP = "销售订单";
    /** 开启后同一客户的已审未收金额和财务应收余额分别受授信额度限制。 */
    static final Key<Boolean> CREDIT = Key.flag("customerCreditControl", GROUP, "审核检查客户授信",
            "按本位币检查应收和已审未收金额。整单审核、按款审核、恢复订单与审后增额均校验，授信为空或零时不限额。");
    static final Key<Boolean> SUBMIT = Key.flag("imsOrderSubmit", GROUP, "销售订单先提交再审核",
            "启用后须先提交，再整单或按款审核。关闭时仍可主动提交，已提交单据继续原流程。");
    static final Key<Boolean> PRODUCTION = Key.flag("genCheckImsOrder", GROUP, "审核转生产订单",
            "按款号生成草稿，带入面辅料清单，每个规格、PO 分行。需要销售转产和生产新增权限。");
    static final Key<Boolean> APPROVE_PRODUCTION = Key.flag("salesToProductionApprove", GROUP, "自动审核生产订单",
            "创建后调用生产审核，失败时撤回本次整笔审核。").requires(PRODUCTION);
    static final Key<Boolean> SYNC_QTY = Key.flag("imsOrderSynUpdateApsOrderQty", GROUP, "已审调量同步生产",
            "已审生产单需调整与审批权。唯一整量、未执行的普通制单草稿另验制单修改权并同步件数，拆分或已有执行占用时阻止。");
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
    /** 只接受公司配置中授权的成品仓，转单时再次校验两端操作范围。 */
    static final Key<Long> CLOSE_WAREHOUSE = Key.reference("salesCloseWarehouseId", GROUP, "明细结案调入仓库",
            "选择接收未发成品的仓库。调入仓须与原配货仓不同。");
    /** 仅明细关闭使用，整单关闭保留原有配货。 */
    static final Key<Boolean> CLOSE_TRANSFER = Key.flag("salesCloseToTransfer", GROUP, "关闭明细时调拨配货余量",
            "将所选明细已过账配货的未发量转为跨仓调拨草稿。恢复时撤销未处理草稿并恢复原配货。").requiredValue(CLOSE_WAREHOUSE);

    /** 返回本组参数 -> 公司配置页统一绑定查看与修改授权。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(SUBMIT, CREDIT, PRODUCTION, APPROVE_PRODUCTION, SYNC_QTY, SYNC_PRICE, SYNC_APPROVED,
                ALLOCATE, WAREHOUSE, APPROVE_ALLOCATION, POST_ALLOCATION, CLOSE_TRANSFER, CLOSE_WAREHOUSE);
    }
}
