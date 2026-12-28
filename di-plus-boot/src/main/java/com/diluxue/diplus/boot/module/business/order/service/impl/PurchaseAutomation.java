package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import static com.diluxue.diplus.boot.module.business.order.service.impl.DemandLedger.allowed;

/** 申购、生产订单审核后的采购生成。始终沿用操作人的会话和调用方事务。 */
@Service
@RequiredArgsConstructor
public class PurchaseAutomation {
    private final AutomationService settings;
    private final FieldAccess fields;
    private final OrderReferences refs;
    private final DemandLedger ledger;
    private final Validator validator;
    private final ObjectProvider<TradeOrderService> orders;
    private final ObjectProvider<StockReferences> stock;

    /** 申购可传递的字段。单据专有属性、自由文本附件及动态字段不跨单复制。 */
    private static final List<String> HEAD = List.of("orderDate", "deliveryDate", "partyId", "companyId",
            "ownerId", "currencyId", "exchangeRate", "warehouse", "lines");
    private static final List<String> LINE = List.of("itemId", "spec", "color", "colorCode", "unitName", "quantity",
            "price", "dueDate", "po", "productionNo", "sourceOrderId", "sourceOrderVersion", "sourceBomId", "sourceLineIds");

    /**
     * 审核已成功写入的申购 → 复核转单与来源字段 → 按未转量生成。
     * @param row 当前事务已取得写锁的申购单
     * @param children 由服务端读取的申购行
     */
    public void requisition(TradeOrderEntity row, List<OrderLineEntity> children) {
        if (!settings.get(PurchasePolicies.GENERATE)) return;
        var source = current();
        RequestUtil.requireOpenRoute("GET /openapi/order/" + (source.accessory() ? "accessory" : "fabric") + "-requisition/{id}");
        check(canGenerate(source, DemandLedger::allowed), "缺少申购查询、审核、转单或审核自动转采购权限");
        check(source.name().equals(row.getKind()) && "APPROVED".equals(row.getStatus())
                && fields.canView(source.resource, "status") && fields.canView(source.resource, "orderNo")
                && fields.canView(source.resource + "Line", "purchasedQuantity"), "缺少申购审核、转单或明细查看权限");
        var used = ledger.transfers(children.stream().map(OrderLineEntity::getId).collect(Collectors.toSet()), null, true)
                .stream().collect(Collectors.toMap(OrderLineEntity::getRequisitionLineId, OrderLineEntity::getQuantity, BigDecimal::add));
        var input = new TradeOrderAddDTO();
        copyVisible(row, input, HEAD, source.resource);
        if (input.getPartyId() == null) {
            var suppliers = refs.importParties();
            check(suppliers.size() == 1 && suppliers.values().iterator().next() > 0, "请在申购单上明确选择有效供应商");
            input.setPartyId(suppliers.values().iterator().next());
        }
        var lines = new ArrayList<OrderLineAddDTO>();
        for (var child : children) {
            check(row.getId().equals(child.getOrderId()), "申购明细已变更");
            if (child.getClosedByPurchaseId() != null) continue;
            var remaining = child.getQuantity().subtract(used.getOrDefault(child.getId(), BigDecimal.ZERO));
            if (remaining.signum() <= 0) continue;
            var line = new OrderLineAddDTO();
            copyVisible(child, line, LINE, source.resource + "Line");
            line.setRequisitionLineId(child.getId());
            line.setQuantity(remaining);
            lines.add(line);
        }
        if (lines.isEmpty()) return;
        input.setLines(lines);
        create(source.accessory() ? ACCESSORY_PURCHASE : FABRIC_PURCHASE, input, settings.get(PurchasePolicies.APPROVE));
    }

    /** 手工转单和自动执行单独授权，面料和辅料不能共用授权。 */
    static boolean canGenerate(OrderKind source, Predicate<String> granted) {
        if (source == null || !source.requisition()) return false;
        var permission = prefix(source);
        return granted.test(permission + "query") && granted.test(permission + "approve")
                && granted.test(permission + "transfer") && granted.test(permission + "autoPurchase");
    }

    /** 按固定清单复制，来源不可见时拒绝，避免漏带币种或生产来源。 */
    private void copyVisible(Object source, Object target, List<String> keys, String resource) {
        var from = new BeanWrapperImpl(source);
        var to = new BeanWrapperImpl(target);
        for (var key : keys) {
            if (key.equals("lines")) {
                check(fields.canView(resource, key), "缺少申购明细查看权限");
                continue;
            }
            var value = from.getPropertyValue(key);
            if (value == null) continue;
            check(fields.canView(resource, field(key)), "缺少申购转采购所需的来源字段查看权限");
            to.setPropertyValue(key, value);
        }
    }

    /** 按当前订单业务资源绑定按钮。 */
    static String prefix(OrderKind kind) {
        return "order:" + kind.resource.toLowerCase(Locale.ROOT) + ":";
    }

    /** 来源 ID、版本和分摊行均随生产单号授权。 */
    private static String field(String name) {
        return Set.of("sourceOrderId", "sourceOrderVersion", "sourceBomId", "sourceLineIds").contains(name)
                ? "productionNo" : name;
    }

    /** 内部转单不会经过请求反序列化，所有有值的业务属性须逐字段复核新增权。 */
    private void requireCreate(Object input, String resource) {
        var bean = new BeanWrapperImpl(input);
        for (var property : bean.getPropertyDescriptors()) {
            var name = property.getName();
            if (property.getReadMethod() == null || property.getWriteMethod() == null
                    || name.equals("extensions") || name.equals("rowExtensions")) continue;
            if (bean.getPropertyValue(name) != null) {
                check(fields.canView(resource, field(name)),
                        "缺少目标采购字段查看权限");
                fields.requireEdit(resource + "Create", field(name));
            }
        }
    }

    /**
     * 复核目标权限 → 切换到正确采购资源 → 通过代理创建并按配置审核。调用方负责核验来源。
     * @param target 服务端判定的采购类型
     * @param input 已核实来源的采购数据
     * @param approve 是否自动审核
     * @return 创建的单据主键
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public String create(OrderKind target, TradeOrderAddDTO input, boolean approve) {
        check(target == FABRIC_PURCHASE || target == ACCESSORY_PURCHASE, "采购目标无效");
        var permission = prefix(target);
        check(allowed(permission + "add") && allowed(permission + "query") && (!approve || allowed(permission + "approve")),
                "缺少目标采购单查询、新增或审核权限");
        var path = "/openapi/order/" + (target.accessory() ? "accessory" : "fabric") + "-purchase";
        RequestUtil.requireOpenRoute("POST " + path);
        if (approve) RequestUtil.requireOpenRoute("PUT " + path + "/approve");
        return target.withTarget(() -> {
            check(validator.validate(input).isEmpty(), "采购数据不完整或超出精度，请检查来源");
            requireCreate(input, "fabricPurchase");
            for (var line : input.getLines()) requireCreate(line, "fabricPurchaseLine");
            stock.getObject().requirePurchaseWarehouse(input.getWarehouse());
            var service = orders.getObject();
            var id = service.create(input);
            if (approve) {
                var action = new OrderActionDTO();
                action.setId(Long.valueOf(id));
                action.setVersion(0);
                service.transition(action, "approve");
            }
            return id;
        });
    }
}
