package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.RequisitionPurchaseDTO.Selection;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private final SrmSelectionService selection;

    /** 申购可传递的字段。单据专有属性、自由文本附件及动态字段不跨单复制。 */
    private static final List<String> HEAD = List.of("orderDate", "deliveryDate", "companyId",
            "ownerId", "currencyId", "exchangeRate", "warehouse", "lines");
    private static final List<String> LINE = List.of("itemId", "spec", "color", "colorCode", "unitName", "quantity",
            "price", "dueDate", "po", "productionNo", "sourceOrderId", "sourceOrderVersion", "sourceBomId", "sourceLineIds");
    // 逐行选择供应商时，采购价由目标单按供应商和本次数量匹配。勿带入申购建议供应商及其单价。
    private static final List<String> SPLIT_LINE = LINE.stream().filter(key -> !"price".equals(key)).toList();
    private static final List<String> DESCRIPTIONS = List.of("styleCode", "orderQty", "orderColorCode", "orderColor",
            "orderSize", "part", "singleQty", "usageUnit", "lossRate", "plannedDueDate", "purpose",
            "mateSource", "lineSeason", "lineWave", "width", "weight");

    /** 手工分批转采购只使用独立转单权，不借用审核或自动化权限。 */
    void requireTransfer() {
        var source = current();
        check(source.requisition() && allowed(prefix(source) + "query") && allowed(prefix(source) + "transfer"),
                "缺少申购查询或转单权限");
        RequestUtil.requireOpenRoute("GET /openapi/order/" + (source.accessory() ? "accessory" : "fabric") + "-requisition/{id}");
        check(fields.canView(source.resource, "status") && fields.canView(source.resource, "orderNo")
                && fields.canView(source.resource, "lines") && fields.canView(source.resource + "Line", "quantity")
                && fields.canView(source.resource + "Line", "purchasedQuantity"), "缺少申购或已转量查看权限");
    }

    /**
     * 仅在已锁定的原申购事务内执行。先核对全批余量，再按首次出现的供应商依次走标准采购建单。
     * @param row 已锁定的申购单
     * @param children 当前申购下的明细
     * @param selections 本次勾选行
     * @return 采购草稿主键
     */
    List<String> purchaseBySupplier(TradeOrderEntity row, List<OrderLineEntity> children, List<Selection> selections) {
        return createGroups(row, children, selections, purchasedQuantities(children), false);
    }

    /** 手工及自动转单共用原申购锁、逐行余额复核与分组创建，人工分批不触发自动审核。 */
    private List<String> createGroups(TradeOrderEntity row, List<OrderLineEntity> children, List<Selection> selections,
                                      Map<Long, BigDecimal> used, boolean automatic) {
        var source = current();
        var target = source.accessory() ? ACCESSORY_PURCHASE : FABRIC_PURCHASE;
        var originals = children.stream().collect(Collectors.toMap(OrderLineEntity::getId, line -> line));
        var groups = groupSelections(row.getId(), originals, used, selections);
        // 与手工选单一致，仅带入双方均已授权的可选快照，不复制原申购整笔的供应商数量、匹数等。
        var visible = DESCRIPTIONS.stream().filter(key -> fields.canView(source.resource + "Line", key)).toList();
        var optional = target.withTarget(() -> visible.stream().filter(key -> fields.canView("fabricPurchaseLine", key)
                && fields.canEdit("fabricPurchaseLineCreate", key)).toList());
        var ids = new ArrayList<String>();
        boolean approve = automatic && settings.get(PurchasePolicies.APPROVE);
        for (var group : groups.entrySet()) {
            var input = new TradeOrderAddDTO();
            copyVisible(row, input, HEAD, source.resource);
            input.setPartyId(group.getKey());
            var lines = new ArrayList<OrderLineAddDTO>();
            for (var selection : group.getValue()) {
                var line = new OrderLineAddDTO();
                var original = originals.get(selection.getId());
                boolean sameSupplier = group.getKey().equals(row.getPartyId())
                        && fields.canView(source.resource, "partyId");
                copyVisible(original, line, automatic && sameSupplier ? LINE : SPLIT_LINE, source.resource + "Line");
                copyVisible(original, line, optional, source.resource + "Line");
                line.setRequisitionLineId(selection.getId());
                line.setQuantity(selection.getQuantity());
                // 人工转单的选商依据按原行保留。同一供方合并后，某行确认不能代替其他行。
                if (!automatic) {
                    line.setSelectionConfirmed(selection.getSelectionConfirmed());
                    line.setSelectionReason(selection.getSelectionReason());
                    line.setSelectionStamp(selection.getSelectionStamp());
                }
                lines.add(line);
            }
            input.setLines(lines);
            ids.add(create(target, input, approve));
        }
        return ids;
    }

    /** 限定在同一张申购内，重复行和任何一行失效都要拒绝整批。 */
    static Map<Long, List<Selection>> groupSelections(Long orderId, Map<Long, OrderLineEntity> originals,
                                                      Map<Long, BigDecimal> used, List<Selection> selections) {
        var groups = new LinkedHashMap<Long, List<Selection>>();
        var seen = new HashSet<Long>();
        for (var selection : selections) {
            var id = selection.getId();
            var line = originals.get(id);
            check(line != null && orderId.equals(line.getOrderId()) && seen.add(id), "申购行已变更或重复，请重新选择");
            check(line.getClosedByPurchaseId() == null, "申购余料已结案，不能继续转采购");
            var taken = used.getOrDefault(id, BigDecimal.ZERO);
            check(taken.compareTo(selection.getPurchasedQuantity()) == 0, "申购已转量发生变化，请刷新后重新选择");
            check(selection.getQuantity().signum() > 0 && taken.add(selection.getQuantity()).compareTo(line.getQuantity()) <= 0,
                    "采购数量须大于零且不超过申购剩余量");
            groups.computeIfAbsent(selection.getPartyId(), key -> new ArrayList<>()).add(selection);
        }
        return groups;
    }

    /** 手工与审核自动转单都以当前事务锁定的有效采购为准，含尚未审核的采购草稿。 */
    private Map<Long, BigDecimal> purchasedQuantities(List<OrderLineEntity> children) {
        var ids = children.stream().map(OrderLineEntity::getId).collect(Collectors.toSet());
        return ledger.transfers(ids, null, true).stream().collect(Collectors.toMap(
                OrderLineEntity::getRequisitionLineId, OrderLineEntity::getQuantity, BigDecimal::add));
    }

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
        var used = purchasedQuantities(children);
        Long fallback = null;
        // 仅在缺少单头建议时收集尚待采购且无行建议的物料，批量查询各类候选。
        var missing = children.stream().filter(line -> row.getPartyId() == null
                        && line.getSuggestedSupplierId() == null && line.getClosedByPurchaseId() == null
                        && line.getQuantity().compareTo(used.getOrDefault(line.getId(), BigDecimal.ZERO)) > 0)
                .map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        // 未启用公司仍按原供应商目录判断，启用后绝不从不匹配的整档目录兜底。
        boolean scoped = !missing.isEmpty() && selection.enabled("PURCHASE");
        if (scoped) {
            // 依赖项明细须可读，未授权不查询候选。
            check(fields.canView(source.resource, "lines") && fields.canView(source.resource + "Line", "itemId")
                    && fields.canView(source.resource + "Line", "quantity"), "缺少申购物料或数量查看权限");
            check(!missing.contains(null), "请补全申购物料后再自动采购");
        }
        // 唯一性按当前物料类别与操作人可见范围分别判断。
        Map<Long, Long> suppliersByItem = scoped ? selection.uniqueSuppliers(missing) : Map.of();
        var selected = new ArrayList<Selection>();
        for (var child : children) {
            check(row.getId().equals(child.getOrderId()), "申购明细已变更");
            if (child.getClosedByPurchaseId() != null) continue;
            var remaining = child.getQuantity().subtract(used.getOrDefault(child.getId(), BigDecimal.ZERO));
            if (remaining.signum() <= 0) continue;
            Long party = child.getSuggestedSupplierId();
            if (party != null) {
                check(fields.canView(source.resource + "Line", "suggestedSupplierId"), "缺少申购行建议供应商查看权限");
            } else if (row.getPartyId() != null) {
                check(fields.canView(source.resource, "partyId"), "缺少申购单头建议供应商查看权限");
                party = row.getPartyId();
            } else if (scoped) {
                // 自动选用唯一候选后仍要经过采购建单复查，不代替人工确认。
                party = suppliersByItem.get(child.getItemId());
                check(party != null, "第" + child.getPositionNo() + "行没有唯一可选供应商，请人工指定");
            } else {
                if (fallback == null) {
                    var suppliers = refs.importParties();
                    check(suppliers.size() == 1 && suppliers.values().iterator().next() > 0, "请在申购单头或明细选择有效供应商");
                    fallback = suppliers.values().iterator().next();
                }
                party = fallback;
            }
            var choice = new Selection();
            choice.setId(child.getId());
            choice.setPartyId(party);
            choice.setPurchasedQuantity(used.getOrDefault(child.getId(), BigDecimal.ZERO));
            choice.setQuantity(remaining);
            selected.add(choice);
        }
        if (!selected.isEmpty()) createGroups(row, children, selected, used, true);
    }

    /** 公司申购提交开关同时约束审核队列和直接审批。 */
    boolean requiresRequisitionSubmit() {
        return settings.get(PurchasePolicies.REQUISITION_SUBMIT);
    }

    /**
     * 裁剪计划撤回前调用，按制单反查生产订单后检查是否仍有申购引用。
     * @param planId 已锁定的裁剪计划
     * @param mpsId 该计划制单
     * @param deleting 删除时保留已作废的申购历史
     */
    public void requireExcessReleased(Long planId, Long mpsId, boolean deleting) {
        ledger.guardExcess(planId, mpsId, deleting);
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
                    || name.equals("extensions") || name.equals("rowExtensions")
                    || name.equals("selectionStamp")) continue;
            if (bean.getPropertyValue(name) != null) {
                // 拆单行的本次确认、理由和单头选商使用同一组授权。版本值仅供服务端对比。
                var target = "selectionConfirmed".equals(name) || "selectionReason".equals(name)
                        ? "fabricPurchase" : resource;
                check(fields.canView(target, field(name)),
                        "缺少目标采购字段查看权限");
                fields.requireEdit(target + "Create", field(name));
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
                // 采购开启提交后，自动审核同样经过已授权的提交节点，失败回滚来源及所有目标。
                if (settings.get(PurchasePolicies.SUBMIT)) {
                    check(allowed(permission + "submit"), "缺少自动生成采购单的提交权限");
                    RequestUtil.requireOpenRoute("PUT " + path + "/submit");
                    service.transition(action, "submit");
                    action.setVersion(1);
                }
                service.transition(action, "approve");
            }
            return id;
        });
    }
}
