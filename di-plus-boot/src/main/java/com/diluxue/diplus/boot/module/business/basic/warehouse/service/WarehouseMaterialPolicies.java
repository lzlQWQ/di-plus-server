package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 物料采购、入出库和调拨共用的生产订单结案限制。调用方负责单据本身的操作权限和事务。
 * @author lhm
 * @since 2026/12/28
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class WarehouseMaterialPolicies {
    /** 仓库开关在公司启用后才生效，避免已有仓库档案改变存量业务。 */
    static final Key<Boolean> RESTRICT = Key.flag("orderClosedMateBomRestrict", "仓库管理", "订单结案限制物料业务",
            "仓库勾选“订单物料结案”后，已结案生产订单不能审核关联采购、入库、领补料或调入，过账再校验。采购未指定仓库也检查。");

    private final AutomationService automation;
    private final BasicWarehouseDao warehouses;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;

    /** 目录只加载声明，避免注册配置时反向创建仓库、数据范围和字段服务。 */
    @Component
    public static final class Registration implements AutomationService.Policies {
        /** 执行流程：注册公司开关 → 统一配置页按授权呈现。 */
        @Override
        public List<Key<?>> keys() {
            return List.of(RESTRICT);
        }
    }

    /**
     * 执行流程：读取已核权采购行 → 确认历史仓库标签 → 批量复核实际关联的生产单。
     * @param purchase 经过采购范围和版本检查的面料或辅料采购单
     * @throws BusinessException 仓库无法唯一确认、越权或生产订单已结案
     */
    public void guardPurchase(TradeOrderEntity purchase) {
        if (!automation.get(RESTRICT)) return;
        // 采购明细继承单头权限。订单号文本不作为关联，单据修订仍受外层版本条件保护。
        var query = Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getSourceOrderId)
                .eq(OrderLineEntity::getOrderId, purchase.getId())
                .isNotNull(OrderLineEntity::getSourceOrderId);
        var ids = lines.selectList(query).stream().map(OrderLineEntity::getSourceOrderId).distinct().sorted().toList();
        if (ids.isEmpty()) return;
        // 空仓与未匹配的旧仓按受限处理。同名不猜仓，避免选到未勾选的仓库。
        var label = StringUtils.stripToNull(purchase.getWarehouse());
        if (label != null) {
            var matches = warehouses.sharePurchaseMatches(label);
            if (!matches.isEmpty() && !restricted(matches)) return;
        }
        // 仅对有权追溯的真实关联提示结案，不能藉审核枚举隐藏来源。
        requireProductionLink(purchase);
        guardOrders(ids);
    }

    /**
     * 执行流程：沿已锁定的可见采购行取生产单 → 核对入库仓及关联字段 → 执行结案检查。
     * @param warehouseId 从实际收货和检验单继承的仓库
     * @param line 已按采购单权限、状态、部门、创建人及明细归属核验的原采购行
     * @throws BusinessException 来源不可见或已结案
     */
    public void guardInbound(Long warehouseId, OrderLineEntity line) {
        if (line.getSourceOrderId() == null || !automation.get(RESTRICT)) return;
        require(warehouseId != null && line.getOrderId() != null);
        if (!restricted(warehouses.shareByIds(List.of(warehouseId)))) return;
        // SupplyService.orderLines 已锁定并核验单头。按真实采购类别复核生产单号字段，禁止通过结果反推隐藏关联。
        requireProductionLink(orders.selectById(line.getOrderId()));
        guardOrders(List.of(line.getSourceOrderId()));
    }

    /** 执行流程：核验真实采购类别 → 检查明细及映射至生产单号的关联键查看权。 */
    private void requireProductionLink(TradeOrderEntity purchase) {
        require(purchase != null && (OrderKind.FABRIC_PURCHASE.name().equals(purchase.getKind())
                || OrderKind.ACCESSORY_PURCHASE.name().equals(purchase.getKind())));
        var resource = OrderKind.valueOf(purchase.getKind()).resource;
        require(fields.canView(resource, "lines") && fields.canView(resource + "Line", "productionNo"));
    }

    /**
     * 执行流程：确认实际收发仓或调入仓 → 核对仓库开关 → 持锁检查对应生产订单。
     * @param warehouseId 实际业务仓，调拨只传调入仓
     * @param productionOrderId 已从授权来源解析的生产订单，调拨只传调入订单
     * @throws BusinessException 来源不可用、权限不足或已结案
     */
    public void guardTransfer(Long warehouseId, Long productionOrderId) {
        if (!automation.get(RESTRICT)) return;
        // 调用方只在业务明细存在真实生产关联时进入，关联缺失不能以空仓、空单绕过。
        require(warehouseId != null && productionOrderId != null);
        if (restricted(warehouses.shareByIds(List.of(warehouseId)))) {
            guardOrders(List.of(productionOrderId));
        }
    }

    /** 执行流程：确认唯一且启用 → 复核仓库双范围 → 判断仓库策略，不返回档案值。 */
    private boolean restricted(List<BasicWarehouseEntity> matches) {
        require(matches.size() == 1 && permitted("basic:warehouse:query")
                && fields.canView("basicWarehouse", "code") && fields.canView("basicWarehouse", "name"));
        var warehouse = matches.getFirst();
        require(warehouse.getParentId() != null && Boolean.TRUE.equals(warehouse.getEnabled()));
        // 不能只凭仓库查询权完成受限单据审核。
        for (var type : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY, DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
            var scope = resolver.resolve(type);
            require(scope.kind() == ResolvedDataScope.Kind.ALL
                    || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(warehouse.getId()));
        }
        return Boolean.TRUE.equals(warehouse.getOrderMateClose());
    }

    /** 执行流程：复核追溯权限 → 升序当前读 → 所有来源均可见后再提示结案。 */
    private void guardOrders(List<Long> ids) {
        require(permitted("order:productionorder:query") && fields.canView("productionOrder", "status")
                && fields.canView("productionOrder", "orderNo"));
        // 只投影主键及状态，持共享锁到调用方事务结束，防止查后结案。
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getStatus)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getId, ids).orderByAsc(TradeOrderEntity::getId);
        var sources = orders.selectList(scopes.query(query, OrderKind.PRODUCTION_ORDER.scope,
                TradeOrderEntity::getDepartmentId).last("FOR SHARE"));
        require(sources.size() == ids.size());
        if (sources.stream().anyMatch(source -> "CLOSED".equals(source.getStatus()))) {
            log.error("订单物料结案校验失败，来源生产订单已结案");
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "关联生产订单已结案，不能继续办理此笔物料业务");
        }
    }

    /** 执行流程：按当前账号判断管理员 → 检查来源查询权限。 */
    private static boolean permitted(String permission) {
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 执行流程：统一拒绝失效或越权来源 → 触发原单事务回滚。 */
    private static void require(boolean valid) {
        if (!valid) {
            log.error("订单物料结案校验失败，仓库或生产来源不可用");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对仓库唯一性、启用状态、操作范围及生产来源授权");
        }
    }
}
