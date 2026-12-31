package com.diluxue.diplus.boot.module.business.progress.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseTraceVO;
import com.diluxue.diplus.boot.module.business.supply.constant.InboundMode;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import static com.diluxue.diplus.boot.module.business.progress.service.PurchaseProgressService.*;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.*;
import static java.math.BigDecimal.ZERO;

/**
 * 按采购明细一次归集供货记录。供应商送货、仓库收货和已过账库存互不替代。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
class ProgressExecution {
    private final SupplyDao supply;
    private final TradeOrderDao orders;
    private final ProgressSources sources;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;

    /** 每个环节的可见性与真实来源取交集，避免部分合计。 */
    record Access(boolean quantity, boolean date, boolean batch) {}

    /** 确定来源字段授权 -> 仅允许当前采购类别和实际的检验入口。 */
    private Map<SupplyKind, Access> grants(OrderKind order) {
        var result = new EnumMap<SupplyKind, Access>(SupplyKind.class);
        for (var k : List.of(order.accessory() ? AccessoryDelivery : FabricDelivery, Receipt, Quality,
                order.accessory() ? AccessoryQuality : FabricQuality, Inbound, Reject, Return, Transit)) {
            String resource = k.resource;
            boolean view = allowed(k.permission + "query") && fields.canView(resource, "status")
                    && fields.canView(resource, "purchaseId") && fields.canView(resource, "materialId")
                    && fields.canView(resource, "quantity") && fields.canView(resource, "number")
                    && (k.sources.isEmpty() || fields.canView(resource, "sourceId"))
                    && (!k.quality() || fields.canView(resource, "rejected"))
                    && (!k.delivery() || fields.canView(order.resource + "Line", "itemName"))
                    && (!k.inspection() || fields.canView(resource, "accepted") && fields.canView(resource, "sourceType")
                            && SupplyService.canReadInspectionSources(order, fields))
                    && (k != Transit || fields.canView(resource, "demand") && allowed("order:materialplan:query")
                            && allowed("order:productionorder:query") && fields.canView("productionOrder", "orderNo")
                            && fields.canView("materialPlanLine", "plannedQty"));
            result.put(k, new Access(view, fields.canView(resource, "bizDate"), fields.canView(resource, "batch")));
        }
        return result;
    }

    /** 先批量读取业务维度 -> 批量核对各自范围和仓库 -> 单行独立归集。 */
    void fill(OrderKind order, Map<Long, PurchaseProgressVO> rows, boolean detail, LocalDate today) {
        if (rows.isEmpty()) return;
        var grants = grants(order);
        var warehouse = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        // 不能先过滤掉不可见单据再把剩下的数作为总量。仅保留判定来源、状态和授权所需的字段。
        var records = supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getKind, SupplyRecord::getStatus,
                        SupplyRecord::getNumber, SupplyRecord::getBizDate, SupplyRecord::getBatch,
                        SupplyRecord::getWarehouseId, SupplyRecord::getPurchaseId, SupplyRecord::getPurchaseOrderId,
                        SupplyRecord::getSourceId, SupplyRecord::getSourceType, SupplyRecord::getQuantity,
                        SupplyRecord::getRejected, SupplyRecord::getOrderId, SupplyRecord::getStyleLineId,
                        SupplyRecord::getInboundMode, SupplyRecord::getLotId,
                        SupplyRecord::getMaterialId, SupplyRecord::getBomId)
                .in(SupplyRecord::getKind, grants.keySet().stream().map(Enum::name).toList())
                .in(SupplyRecord::getPurchaseId, rows.keySet())
                .orderByAsc(SupplyRecord::getBizDate, SupplyRecord::getId));
        var byKind = records.stream().collect(Collectors.groupingBy(row -> SupplyKind.valueOf(row.kind)));
        var visible = new HashSet<Long>();
        byKind.forEach((kind, docs) -> {
            if (!grants.get(kind).quantity) return;
            var query = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId)
                    .eq(SupplyRecord::getKind, kind.name()).in(SupplyRecord::getPurchaseId, rows.keySet());
            var ids = supply.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy))
                    .stream().map(SupplyRecord::getId).collect(Collectors.toSet());
            if (ids.isEmpty()) return;
            // 检验与送货和原入口复用同一采购、物料、收货范围；本人关联不得扩大间接来源权限。
            if (kind.inspection()) {
                ids.retainAll(supply.inspectionReferences(order.accessory(), resolver.resolve(Receipt.scope),
                        resolver.resolve(order.scope), resolver.resolve(MaterialArchive.of(order.accessory()).scope), List.copyOf(ids)));
            } else if (kind.delivery()) {
                ids.retainAll(supply.deliveryReferences(order.accessory(), resolver.resolve(order.scope),
                        resolver.resolve(MaterialArchive.of(order.accessory()).scope), List.copyOf(ids)));
            }
            var plans = kind == Transit ? sources.transit(plans(docs), docs, order) : Set.of();
            // 未入仓的送货和在途记录没有仓库；有关联仓库的单据必须有对应授权。
            // 特殊入库按原入库的方式字段授权，不能通过采购进度恢复不可见的来源关系。
            boolean mode = kind != Inbound || fields.canView(Inbound.resource, "inboundMode");
            for (var doc : docs) {
                if (!mode && doc.inboundMode != null) continue;
                if (kind == Transit && !plans.contains(doc.id)) continue;
                if (kind == Receipt && doc.sourceId != null && !fields.canView(kind.resource, "sourceId")) continue;
                if (ids.contains(doc.id) && (doc.warehouseId == null || warehouse.kind() == ResolvedDataScope.Kind.ALL
                        || warehouse.warehouseIds().contains(doc.warehouseId))) visible.add(doc.id);
            }
        });
        var grouped = records.stream().collect(Collectors.groupingBy(SupplyRecord::getPurchaseId));
        // 保持采购原执行进度的字段授权，避免通过进度报表绕过已隐藏的指标。
        var readable = new HashSet<String>();
        for (var key : List.of("quantity", "receivedQty", "transitQty", "qualifiedQty", "stockInQty",
                "returnedQty", "rejectedReturnQty")) {
            if (fields.canView(order.resource + "Line", key)) readable.add(key);
        }
        rows.forEach((id, row) -> calculate(row, grouped.getOrDefault(id, List.of()), grants, visible, readable, detail, today));
    }

    /** 在途抵扣还必须能查询对应生产单的用料计划，不能借采购单号越权。 */
    private Set<Long> plans(List<SupplyRecord> docs) {
        var ids = docs.stream().map(SupplyRecord::getOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Set.of();
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED").in(TradeOrderEntity::getId, ids);
        return orders.selectList(scopes.query(q, OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))
                .stream().map(TradeOrderEntity::getId).collect(Collectors.toSet());
    }

    /** 归集前验证链条。跨采购行、链条断裂或已撤销的上游不能为有效下游背书。 */
    static boolean linked(SupplyRecord row, Map<Long, SupplyRecord> byId, Set<Long> visible) {
        // 采购退货可以多次合法回引。按真实主键判环，不用固定层数截断收货来源。
        var visited = new HashSet<Long>();
        while (row != null && visible.contains(row.id) && visited.add(row.id)) {
            var kind = SupplyKind.valueOf(row.kind);
            if (kind.delivery() || kind == Transit || kind == Receipt && row.sourceId == null) return true;
            var parent = byId.get(row.sourceId);
            if (parent == null) return false;
            if (kind == Inbound) {
                // 历史普通入库的方式为空。未检入库直接查收货，回引沿退货追至原批次。
                if (row.inboundMode != null && !validMode(row.inboundMode)) return false;
                if (!SupplyService.inboundSources(row).contains(parent.kind)) return false;
            } else if (kind == Receipt ? !SupplyKind.valueOf(parent.kind).delivery() : !kind.sources.contains(parent.kind)) {
                return false;
            }
            if ((kind == Return || kind == Inbound) && (!Objects.equals(row.warehouseId, parent.warehouseId)
                    || !Objects.equals(row.materialId, parent.materialId))) return false;
            if (kind == Return && row.lotId != null && !parent.id.equals(row.lotId)) return false;
            if (effective(row) && !effective(parent)) return false;
            row = parent;
        }
        return false;
    }

    /** 异常方式只遮蔽当前来源链，不中断其余采购行的查询。 */
    private static boolean validMode(String mode) {
        return Arrays.stream(InboundMode.values()).anyMatch(value -> value.equalsValue(mode));
    }

    /** 有过账要求的单据在过账后才形成库存，不良退货单则在审核通过后生效。 */
    static boolean effective(SupplyRecord row) {
        var kind = SupplyKind.valueOf(row.kind);
        return (kind.posting ? "POSTED" : "APPROVED").equals(row.status)
                && (!kind.quality() || InspectionSource.receipt(row.sourceType));
    }

    /** 先去重核验 -> 同一采购行独立累加 -> 隐藏缺少任一实际来源的指标和派生项。 */
    static void calculate(PurchaseProgressVO result, List<SupplyRecord> docs, Map<SupplyKind, Access> grants,
                          Set<Long> visible, Set<String> readable, boolean detail, LocalDate today) {
        var totals = new EnumMap<SupplyKind, BigDecimal>(SupplyKind.class);
        grants.forEach((k, a) -> {
            if (a.quantity) totals.put(k.quality() ? Quality : k, ZERO);
        });
        var byId = new LinkedHashMap<Long, SupplyRecord>();
        for (var row : docs) {
            if (Objects.equals(row.purchaseId, result.getId()) && Objects.equals(row.purchaseOrderId, result.getOrderId())
                    && (!SupplyKind.valueOf(row.kind).quality() || InspectionSource.receipt(row.sourceType))) {
                byId.putIfAbsent(row.id, row);
            }
        }
        var traces = new ArrayList<PurchaseTraceVO>();
        LocalDate last = null;
        BigDecimal rejected = ZERO;
        for (var doc : byId.values()) {
            var kind = SupplyKind.valueOf(doc.kind);
            var group = kind.quality() ? Quality : kind;
            boolean readableDoc = grants.get(kind).quantity && linked(doc, byId, visible);
            if (detail && readableDoc) traces.add(trace(doc, grants, byId));
            if (!effective(doc)) continue;
            if (!readableDoc || doc.quantity == null) {
                totals.remove(group);
                continue;
            }
            totals.computeIfPresent(group, (k, v) -> v.add(doc.quantity));
            if (group == Quality && doc.rejected != null) rejected = rejected.add(doc.rejected);
            if (kind == Receipt && doc.bizDate != null && (last == null || last.isBefore(doc.bizDate))) last = doc.bizDate;
        }
        if (!readable.contains("quantity")) return;
        if (detail) result.setTraces(traces);
        var received = readable.contains("receivedQty") ? totals.get(Receipt) : null;
        var inbound = readable.contains("stockInQty") ? totals.get(Inbound) : null;
        var returned = readable.contains("returnedQty") ? totals.get(Return) : null;
        var inspected = readable.contains("qualifiedQty") ? totals.get(Quality) : null;
        result.setDeliveredQty(plain(totals.getOrDefault(FabricDelivery, totals.get(AccessoryDelivery))));
        result.setReceivedQty(plain(received));
        result.setReservedQty(plain(totals.get(Transit)));
        if (readable.contains("rejectedReturnQty")) result.setRejectedReturnQty(plain(totals.get(Reject)));
        if (inspected != null) {
            result.setInspectedQty(plain(inspected));
            result.setRejectedQty(plain(rejected));
            result.setQualifiedQty(plain(inspected.subtract(rejected)));
        }
        if (received != null && grants.get(Receipt).date) result.setLastReceiptDate(last);
        BigDecimal ordered = result.getQuantity() == null ? null : new BigDecimal(result.getQuantity());
        if (ordered != null && received != null && readable.contains("transitQty")) {
            result.setTransitQty(plain(ordered.subtract(received).max(ZERO)));
        }
        result.setStockInQty(plain(inbound));
        result.setReturnedQty(plain(returned));
        if (inbound == null || returned == null) return;
        var net = inbound.subtract(returned);
        result.setNetQty(plain(net));
        if (ordered == null) return;
        var pending = ordered.subtract(net).max(ZERO);
        result.setPendingQty(plain(pending));
        LocalDate end = pending.signum() > 0 ? today : result.getLastReceiptDate();
        if (result.getDueDate() != null && end != null) {
            result.setDelayDays(Math.toIntExact(ChronoUnit.DAYS.between(result.getDueDate(), end)));
        }
    }

    /** 只取本环节可见字段；继承的批次还要逐级核验原字段。 */
    private static PurchaseTraceVO trace(SupplyRecord doc, Map<SupplyKind, Access> grants, Map<Long, SupplyRecord> byId) {
        var row = new PurchaseTraceVO();
        row.setId(doc.id);
        row.setKind(doc.kind);
        row.setStatus(doc.status);
        row.setNumber(doc.number);
        row.setQuantity(plain(doc.quantity));
        row.setRejected(plain(doc.rejected));
        if (grants.get(SupplyKind.valueOf(doc.kind)).date) row.setBizDate(doc.bizDate);
        for (var source = doc; source != null; source = byId.get(source.sourceId)) {
            var kind = SupplyKind.valueOf(source.kind);
            if (!grants.get(kind).batch) return row;
            if (kind.delivery() || kind == Transit) break;
        }
        row.setBatch(doc.batch);
        return row;
    }
}
