package com.diluxue.diplus.boot.module.business.progress.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.progress.service.PurchaseProgressService.*;

/**
 * 对采购明细关联的物料、往来单位、申购和生产行做批量来源复核。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
class ProgressSources {
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final ProductionBomDao bom;
    private final PartnerSupplierAddressDao partners;
    private final OrderReferences references;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;

    /** 每批先核对所有物料，越权物料不进入报表及总数。 */
    List<OrderLineEntity> materials(OrderKind kind, List<OrderLineEntity> rows) {
        var ids = rows.stream().map(OrderLineEntity::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        var visible = references.items(ids, false, kind);
        return rows.stream().filter(row -> visible.containsKey(row.getItemId())).toList();
    }

    /** 非空字段集合要求所有列都有来源查看权限。 */
    boolean see(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 新旧入口都从实际单据类型确定权限域。 */
    boolean query(OrderKind kind) {
        return allowed("order:" + kind.resource.toLowerCase(Locale.ROOT) + ":query")
                && see(kind.resource, "orderNo", "status", "lines") && see(kind.resource + "Line", "itemId");
    }

    /** 先取有权主记录 -> 再识别可追溯的生产或申购。 */
    Map<Long, TradeOrderEntity> documents(OrderKind kind, Set<Long> ids) {
        if (ids.isEmpty() || !query(kind)) return Map.of();
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo)
                .eq(TradeOrderEntity::getKind, kind.name()).ne(TradeOrderEntity::getStatus, "CANCELLED")
                .in(TradeOrderEntity::getId, ids);
        return orders.selectList(scopes.query(q, kind.scope, TradeOrderEntity::getDepartmentId)).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, v -> v));
    }

    /** 供应商复用往来档案的身份范围。未取得供应商查看权时仅隐藏名称。 */
    private Set<Long> suppliers(OrderKind kind, Collection<TradeOrderEntity> heads) {
        if (!allowed("partner:supplier:query") || !see("partnerSupplier", "name") || !see(kind.resource, "partyId")) return Set.of();
        var ids = heads.stream().map(TradeOrderEntity::getPartyId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Set.of();
        return partners.suppliers(false, false, ids).stream().map(row -> row.getValue()).collect(Collectors.toSet());
    }

    /** 核对申购类别和原采购行关联的物料，不能仅凭采购快照读取上游单号。 */
    private Map<Long, String> requests(OrderKind kind, List<OrderLineEntity> rows) {
        OrderKind type = kind.accessory() ? ACCESSORY_REQUISITION : FABRIC_REQUISITION;
        if (!see(kind.resource + "Line", "requisitionLineId", "requisitionNo") || !query(type)) return Map.of();
        var ids = rows.stream().map(OrderLineEntity::getRequisitionLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        var linked = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId)
                .in(OrderLineEntity::getId, ids));
        var heads = documents(type, linked.stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet()));
        var sourceLines = linked.stream().collect(Collectors.toMap(OrderLineEntity::getId, x -> x));
        var out = new HashMap<Long, String>();
        for (var line : rows) {
            var source = sourceLines.get(line.getRequisitionLineId());
            if (source != null && heads.containsKey(source.getOrderId()) && Objects.equals(source.getItemId(), line.getItemId())) {
                out.put(line.getId(), heads.get(source.getOrderId()).getOrderNo());
            }
        }
        return out;
    }

    /** 按生产明细 ID 读取可见行，禁止将跨单或未授权款号作为分摊明细。 */
    private Map<String, OrderLineEntity> productionLines(Set<Long> orders) {
        if (orders.isEmpty()) return Map.of();
        var rows = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getPositionNo, OrderLineEntity::getPo)
                .in(OrderLineEntity::getOrderId, orders));
        var styles = references.sourceStyles(rows.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet()), false);
        return rows.stream().filter(v -> styles.containsKey(v.getItemId()))
                .collect(Collectors.toMap(v -> v.getId().toString(), v -> v));
    }

    /** 在途抵扣必须仍然能查到实际计划、原 BOM、物料和生产款号，不能仅凭采购行查询权放行。 */
    Set<Long> transit(Set<Long> ids, List<SupplyRecord> docs, OrderKind kind) {
        if (ids.isEmpty() || !see("materialPlan", "orderNo", "lines")
                || !see("materialPlanLine", "itemId", "plannedQty", "offsetQty")
                || !references.productionSourceKeys(true).containsAll(List.of("productionBom", "sourceStyle",
                        "bom.itemId", "bom.materialId", "bom.po", "bom.styleColor", "bom.styleSize",
                        "orderQty", "bom.quantity", "bom.lossRate"))) return Set.of();
        var styles = productionLines(ids);
        var bomIds = docs.stream().map(SupplyRecord::getBomId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (styles.isEmpty() || bomIds.isEmpty()) return Set.of();
        var materials = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                        .select(ProductionBomEntity::getId, ProductionBomEntity::getOrderId,
                                ProductionBomEntity::getMaterialId, ProductionBomEntity::getItemId)
                        .eq(ProductionBomEntity::getAccessoryFlag, kind.accessory())
                        .in(ProductionBomEntity::getOrderId, ids).in(ProductionBomEntity::getId, bomIds))
                .stream().collect(Collectors.toMap(ProductionBomEntity::getId, Function.identity()));
        var result = new HashSet<Long>();
        for (var doc : docs) {
            var style = styles.get(String.valueOf(doc.styleLineId));
            var material = materials.get(doc.bomId);
            if (style != null && material != null && style.getOrderId().equals(doc.orderId)
                    && material.getOrderId().equals(doc.orderId) && Objects.equals(style.getItemId(), material.getItemId())
                    && Objects.equals(material.getMaterialId(), doc.materialId)) result.add(doc.id);
        }
        return result;
    }

    /** 每个采购行始终只创建一条结果；分摊按生产明细主键展示一次。 */
    Map<Long, PurchaseProgressVO> rows(OrderKind kind, Map<Long, TradeOrderEntity> heads, List<OrderLineEntity> rows,
                                       Set<Long> writable) {
        String key = kind.resource + "Line";
        var supplierIds = suppliers(kind, heads.values());
        var req = requests(kind, rows);
        var sourceIds = rows.stream().map(OrderLineEntity::getSourceOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
        var production = documents(PRODUCTION_ORDER, sourceIds);
        var productionRows = productionLines(production.keySet());
        var sourceKeys = sourceIds.isEmpty() ? Set.<String>of() : references.productionSourceKeys(true);
        var result = new LinkedHashMap<Long, PurchaseProgressVO>();
        for (var line : rows) {
            var head = heads.get(line.getOrderId());
            var view = new PurchaseProgressVO();
            view.setId(line.getId());
            view.setOrderId(head.getId());
            view.setCanOperate(writable.contains(head.getId()));
            view.setVersion(head.getVersion());
            view.setRevision(0);
            view.setReviewed(false);
            view.setAccessoryFlag(kind.accessory());
            view.setStatus(head.getStatus());
            view.setOrderNo(head.getOrderNo());
            if (head.getPartyId() != null && supplierIds.contains(head.getPartyId())) view.setSupplierName(head.getPartyName());
            if (see(kind.resource, "orderDate")) view.setOrderDate(head.getOrderDate());
            if (see(key, "itemCode")) view.setItemCode(line.getItemCode());
            if (see(key, "itemName")) view.setItemName(line.getItemName());
            if (see(key, "color")) view.setColor(line.getColor());
            if (see(key, "spec")) view.setSpec(line.getSpec());
            if (see(key, "unitName")) view.setUnitName(line.getUnitName());
            if (see(key, "quantity")) view.setQuantity(plain(line.getQuantity()));
            if (see(key, "dueDate")) {
                if (line.getDueDate() != null) view.setDueDate(line.getDueDate());
                else if (see(kind.resource, "deliveryDate")) view.setDueDate(head.getDeliveryDate());
            }
            view.setRequisitionNo(req.get(line.getId()));
            if (line.getRequisitionLineId() == null || view.getRequisitionNo() != null) {
                if (line.getSourceOrderId() == null) {
                    if (see(key, "po")) view.setPo(line.getPo());
                    if (see(key, "plannedQty")) view.setPlannedQty(plain(line.getPlannedQty()));
                } else if (production.containsKey(line.getSourceOrderId()) && see(key, "productionNo")) {
                    view.setProductionNo(production.get(line.getSourceOrderId()).getOrderNo());
                    bindProduction(view, line, key, sourceKeys, productionRows);
                }
            }
            result.put(line.getId(), view);
        }
        return result;
    }

    /** 复核订单 BOM、款号和生产行 -> 按持久化分摊呈现，缺值不猜测均摊。 */
    void bindProduction(PurchaseProgressVO view, OrderLineEntity line, String key, Set<String> sourceKeys,
                        Map<String, OrderLineEntity> rows) {
        if (line.getSourceLineIds() == null || line.getSourceLineIds().isEmpty()
                || !sourceKeys.containsAll(List.of("productionBom", "sourceStyle", "orderQty"))) return;
        boolean bom = line.getSourceBomId() != null;
        if (!sourceKeys.contains(bom ? "bom.materialId" : "styleBom")) return;
        var ids = new LinkedHashSet<>(line.getSourceLineIds());
        if (line.getDemandShares() != null) ids.addAll(line.getDemandShares().portions().keySet());
        if (!ids.stream().allMatch(id -> rows.containsKey(id) && line.getSourceOrderId().equals(rows.get(id).getOrderId()))) return;
        boolean po = see(key, "po") && sourceKeys.contains("po") && see("purchaseProgress", "po");
        if (po) view.setPo(line.getPo());
        if (!see(key, "quantity") || bom && !sourceKeys.containsAll(List.of("bom.quantity", "bom.lossRate"))) return;
        if (see(key, "plannedQty")) view.setPlannedQty(plain(line.getPlannedQty()));
        if (line.getDemandShares() == null || !see(key, "demandShares")) return;
        var shares = new StringJoiner("；");
        for (String id : ids) {
            String quantity = line.getDemandShares().get(id);
            if (quantity == null) continue;
            var parent = rows.get(id);
            String label = "第" + parent.getPositionNo() + "行";
            if (po && parent.getPo() != null) label += " " + parent.getPo();
            shares.add(label + " × " + plain(new BigDecimal(quantity)));
        }
        if (shares.length() > 0) view.setShares(shares.toString());
    }
}
