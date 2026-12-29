package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/** 订单用料计划与面辅料采购的公司级设置。 */
@Component
public final class OrderBomPolicies implements AutomationService.Policies {
    /** 生产订单结案参数与备料参数分组展示，均由同一公司目录鉴权。 */
    private static final String CLOSE_GROUP = "生产订单结案";
    /** 所有自动结案均以财审完成为前提，不替代生产订单财审。 */
    static final Key<Boolean> CLOSE = Key.flag("orderAutoClose", CLOSE_GROUP, "成品收发达量自动结案",
            "财审后的生产订单按过账净量判断。只计整件，不把拆分子件当成整套。冲销或退货不足原比例时撤回对应自动结案。");
    /** 旧系统类型 0 按入库，1 按出库。 */
    static final Key<String> CLOSE_TYPE = Key.choice("orderAutoCloseType", CLOSE_GROUP, "达量依据",
            "自制、整件外协入库分别累计。销售出库按原批次追溯生产订单，调拨不重复计入。",
            List.of(new Option("0", "入库"), new Option("1", "销售出库")));
    /** 百分比正值，历史缺省 100，最多四位小数。 */
    static final Key<BigDecimal> CLOSE_RATIO = Key.decimal("orderAutoCloseRatio", CLOSE_GROUP, "结案比例（%）",
            "实际净量达到订单总量乘以此百分比时结案。修改只影响后续结案，不重算历史。", new BigDecimal("100"))
            .range("0.0001", "99999.9999", "4");
    /** 手工结案可独立选择联动。历史已同步的制单仍随订单撤销。 */
    static final Key<Boolean> SYNC_CLOSE = Key.flag("orderSyncClose", CLOSE_GROUP, "生产订单结案时同步制单",
            "同步结案该订单下已审核制单。撤销只还原本次同步的制单，保留原人工结案。");
    private static final String GROUP = "订单物料计划";

    public static final Key<Boolean> APPROVAL = Key.flag("apsOrderMrp", GROUP, "转单前审核计划",
            "启用后，新增订单申购和直接采购占用前须审核对应需求行。已审计划须先撤审再调整生产订单。");
    public static final Key<Boolean> CONFIRM = Key.flag("orderBomCreate", GROUP, "审核计划前须确认备料",
            "先确认备料再审核相应需求行。未开启新增用料自动确认时，适用生产单等待人工确认及审核。").requires(APPROVAL);
    public static final Key<String> CONFIRM_SCOPE = Key.choice("orderTypeBomCreate", GROUP, "备料确认适用类型",
            "按生产订单类型匹配，仅在启用确认备料时生效。", List.of(
                    new Option("2", "订单与板单"), new Option("0", "订单"), new Option("1", "板单")));
    public static final Key<Boolean> AUTO_APPROVE = Key.flag("apsOrderAutoApsOrderMrp", GROUP, "生产审核时自动审核计划",
            "生产订单有适用用料时，同时审核计划。需具备计划查询和审核权限。").requires(APPROVAL);
    public static final Key<Long> WAREHOUSE = Key.reference("orderBomReserveWarehouseId", GROUP, "库存抵扣仓库",
            "仅分配指定仓库内已过账且尚可用的同料、同规格、同色号、同单位批次。");
    public static final Key<Boolean> HOLD = Key.flag("orderBomAutoBatchReserve", GROUP, "自动抵扣库存",
            "审核时先生成库存抵扣，按批次顺序分配可用实存。草稿即占用，不自动领料。").requiredValue(WAREHOUSE);
    public static final Key<String> RESERVE_SCOPE = Key.choice("orderBomReserveScope", GROUP, "自动抵扣范围",
            "对库存和在途自动抵扣生效。按已确认筛选时，未确认行不参与自动抵扣。", List.of(
                    new Option("1", "全部需求"), new Option("2", "仅已确认"), new Option("3", "排除库存来源"),
                    new Option("4", "已确认且非备料")));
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
        return List.of(APPROVAL, CONFIRM, CONFIRM_SCOPE, AUTO_APPROVE, WAREHOUSE, HOLD, APPROVE_HOLD, TRANSIT, APPROVE_TRANSIT,
                RESERVE_SCOPE, PURCHASE, SCOPE, APPROVE_PURCHASE, CLOSE, CLOSE_TYPE, CLOSE_RATIO, SYNC_CLOSE);
    }
}
