package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 库存、外协共用的生产订单收发结案。各自完成库存记账后，在同一事务按生产订单串行复查。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class ProductionCloseService {
    private final AutomationService settings;
    private final TradeOrderDao orders;
    private final DemandLedger demand;
    private final FieldAccess fields;
    private final ObjectProvider<TradeOrderService> transitions;

    /** 执行流程：识别自制入库或销售收发 -> 退货方向翻转 -> 复算已过账净量。 */
    public void afterStock(StockKind kind, Long id, boolean reversing) {
        // 调拨沿用原批归属，不能直接触发达量；配货只预占，同样不算出库。
        switch (kind) {
            case selfin, sale -> reconcile(kind.name(), kind.name(), id, reversing, kind.resource);
            case salereturn -> reconcile(kind.name(), StockKind.sale.name(), id, !reversing, kind.resource);
            case factoryreject -> reconcile(kind.name(), CooperationKind.processin.name(), id, !reversing, kind.resource);
            default -> { }
        }
    }

    /** 执行流程：只接收外协成品收退 -> 折算实际变动方向 -> 复算整件入库量。 */
    public void afterCooperation(CooperationKind kind, Long id, boolean reversing) {
        // 外购、面辅料加工无可计的生产成品行。
        if (kind == CooperationKind.processin || kind == CooperationKind.processreturn) {
            reconcile(kind.name(), CooperationKind.processin.name(), id,
                    reversing != (kind == CooperationKind.processreturn), kind.resource);
        }
    }

    /**
     * 执行流程：正向读取公司设置，逆向沿用原比例 -> 提取原单的整件订单 -> 锁单后重算净量 -> 仅跨越阈值时走原单状态机。
     * 已授权、锁定和校验仓库的来源单由库存、外协各自传入。任何一步失败使本次收发和已经变更的订单一起回滚。
     */
    private void reconcile(String kind, String channel, Long id, boolean reducing, String source) {
        // 关闭自动化后不新增结案，撤销仍按当时真实触发来源恢复。
        if (!reducing && (!settings.get(OrderBomPolicies.CLOSE)
                || StockKind.sale.name().equals(channel) != "1".equals(settings.get(OrderBomPolicies.CLOSE_TYPE)))) return;
        // 排除不关联生产单的批次和拆单子件，不按款号、客户或文本单号推断订单。
        var ids = orders.stockCloseSources(kind, channel, id);
        if (ids.isEmpty()) return;
        // 按订单主键升序锁定，再取同一订单全部部门的实际已过账数量。跨单据合计仅用于防重和阈值判断。
        var targets = demand.lockHeaders(ids, OrderKind.PRODUCTION_ORDER).stream()
                .filter(row -> reducing ? "CLOSED".equals(row.getStatus()) && channel.equals(row.getStockCloseKind())
                        : "FINANCED".equals(row.getStatus())).toList();
        if (targets.isEmpty()) return;
        // 未财审单不会在收货时越权代财审；手工结案不受冲销影响。
        var locked = targets.stream().map(TradeOrderEntity::getId).collect(Collectors.toSet());
        // 同一订单的多款、多批和不同仓库一次聚合，聚合结果不向调用方返回。
        var amounts = orders.stockCloseAmounts(channel, locked).stream()
                .collect(Collectors.toMap(OrderLineEntity::getOrderId, OrderLineEntity::getQuantity));
        // 只有正向结案才采用当前设置。逆向各单分别读取自己结案时的规则。
        var ratio = reducing ? null : settings.get(OrderBomPolicies.CLOSE_RATIO);
        for (var row : targets) {
            // 最后一笔冲销后没有有效批次即净量为零。
            var actual = amounts.getOrDefault(row.getId(), BigDecimal.ZERO);
            // 比率与来源随自动结案同时落库，后续修改公司参数不修改既有结案。
            var threshold = reducing ? row.getStockCloseRatio() : ratio;
            // 增量只可结案，减量只可在低于原比例时反结案。
            if (reached(actual, row.getTotalQty(), threshold) == reducing) continue;
            // 对本批每张实际需要变更的生产单独立复核执行、明细和原单权限。
            authorize(source, channel, reducing);
            // 每张订单由代理调用原单的事务和审计入口，避免批次只记首张。
            var input = new OrderActionDTO();
            // 当前版本来自持锁重读，原单更新还要再次核实范围、状态和版本。
            input.setId(row.getId());
            input.setVersion(row.getVersion());
            // 订单权限、快照服务和数据审计均按真实生产资源处理，返回时恢复先前的上下文。
            OrderKind.PRODUCTION_ORDER.withTarget(() -> {
                // 结案仍核查待办和待批调整，撤销仅还原订单自动关闭的制单。
                transitions.getObject().transitionAfterStock(input, reducing ? "reopen" : "close", channel, threshold);
                return null;
            });
            // 仅记录单据内部标识，不回显数量、金额、仓库和客户。
            log.info("生产订单 - 成品达量联动, orderId: {}", row.getId());
        }
    }

    /** 执行流程：拒绝异常订单数量 -> 先乘百分比再比较，不按展示精度提前舍入。 */
    static boolean reached(BigDecimal actual, BigDecimal total, BigDecimal ratio) {
        // 空数量和无效比例不能触发空单结案，也不能被当作原单撤销依据。
        if (total == null || total.signum() <= 0 || ratio == null || ratio.signum() <= 0) {
            log.error("生产订单 - 达量依据无效, context: {}", "收发数量");
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请核对生产订单总量和达量结案比例");
        }
        // 十进制乘积精确比较，等于阈值属于达量。
        return actual.movePointRight(2).compareTo(total.multiply(ratio)) >= 0;
    }

    /** 执行流程：复核触发来源数量、原单及操作 -> 整件外协另查工序可见性 -> 开放平台同时校验目标路由。 */
    private void authorize(String source, String channel, boolean reducing) {
        // 人员具有原操作权仍不能替代默认关闭的自动化执行权。
        var action = reducing ? "reopen" : "close";
        // 不因隐藏字段、人员关联或同名原单获得达量结案权限。
        if (!DemandLedger.allowed("order:productionorder:query") || !DemandLedger.allowed("order:productionorder:autoClose")
                || !DemandLedger.allowed("order:productionorder:" + action)
                || !fields.canView(source, "lines") || !fields.canView(source, "quantity")
                || !List.of("status", "totalQty", "lines", "adjustmentStatus").stream()
                        .allMatch(key -> fields.canView(OrderKind.PRODUCTION_ORDER.resource, key))
                || !fields.canView("productionOrderLine", "quantity")
                || CooperationKind.processin.name().equals(channel) && (!DemandLedger.allowed(ProcessEnums.PERM_OUTSOURCE_QUERY)
                || !fields.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "isWholeOutsource")
                || !fields.canView(CooperationKind.process.resource, "processId"))) {
            // 不透露具体订单、仓库或其他部门收发量。
            log.error("生产订单 - 达量联动无权, action: {}", action);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对生产订单自动结案、来源和字段权限");
        }
        // 原单明细和状态操作分别核对授权，不能借库存过账路由调用未开放的生产单。
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/" + action);
    }
}
