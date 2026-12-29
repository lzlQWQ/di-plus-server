package com.diluxue.diplus.boot.module.business.track.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackMaterialVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.*;
import static com.diluxue.diplus.boot.module.business.track.service.OrderTrackService.allowed;
import static com.diluxue.diplus.boot.module.business.track.service.OrderTrackService.plain;
import static java.math.BigDecimal.ZERO;

/**
 * 跨订单计划、制单、仓库和生产领退料追踪已落实的用料。仅统计能落到确切需求行的实物。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
class TrackReadiness {
    /** 已确认的库存抵扣处于已审状态，不再执行过账。 */
    private static final String APPROVED = "APPROVED";
    /** 实际领、退料的生效状态。 */
    private static final String POSTED = "POSTED";
    /** 待过账的领料也会占用已绑定的抵扣额度。 */
    private static final String DRAFT = "DRAFT";
    /** 同一采购与仓库业务的来源字段按各自资源取交集。 */
    private static final String PLAN = "materialPlanLine";

    private final MaterialPlanService plans;
    private final SupplyDao supply;
    private final SupplyService inventory;
    private final MpsService mps;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;

    /** 复核来源字段 -> 只在全组可见时计算派生指标。 */
    private boolean view(String resource, String... keys) {
        // 包括开放平台执行账号和应用授权的交集。
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 复核计划、库存与领退料入口 -> 即使结果为零也要求对应数量权限，防止借缺值判断单据是否存在。 */
    private boolean readable() {
        // 抵扣与净领料分别受原计划列控制。
        if (!allowed("order:materialplan:query") || !view(PLAN, "plannedQty", "issuedQty", "offsetQty")
                || !inventory.canReadLots()) return false;
        // 关联标识参与用料归属和抵扣去重，因此也需可见。
        for (var kind : List.of(Issue, Refund, Hold)) {
            if (!allowed(kind.permission + "query")
                    || !view(kind.resource, "status", "quantity", "materialId", "warehouseId", "sourceId")) return false;
        }
        return view(Issue.resource, "demand", "reservationId") && view(Hold.resource, "demand");
    }

    /**
     * 核验入口与仓库范围，缺权时保留未知 -> 按受控单头展开计划 -> 批量核验有效库存来源 ->
     * 按原生产行和用料行归集，任一来源不完整时整单保留未知。
     * @param rows 生产明细主键对应的行，同一批包含每张母单的全部行
     */
    void fill(Map<Long, OrderTrackVO> rows) {
        // 没有计划来源权时不查询计划，更不把缺权显示为未齐。
        if (rows.isEmpty() || !readable()) return;
        // 在查询发生量前固定仓库范围，避免无仓库权限时通过“零”和“未知”区分是否发生过领料。
        var warehouse = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (warehouse.kind() != ResolvedDataScope.Kind.ALL && warehouse.kind() != ResolvedDataScope.Kind.WAREHOUSES) return;
        // 来源范围即使在人员关联查看时也必须复核。
        var headers = plans.completeDemand(rows.values().stream().map(OrderTrackVO::getOrderId).collect(Collectors.toSet()));
        if (headers.isEmpty()) return;
        // 仅按生产明细和 BOM 组合查找，禁止按款号、PO、色码文本再匹配。
        var movements = verifiedMovements(headers.keySet(), warehouse);
        for (var header : headers.values()) {
            // 先整单验证，不让单中其余可见行构成不完整的齐料统计。
            var order = header.getId();
            if (!movements.containsKey(order)) continue;
            // 按生产行分桶，每条物料按原计划顺序展示。
            var byLine = new HashMap<Long, List<OrderTrackMaterialVO>>();
            for (var plan : header.getLines()) {
                // 原订单调整后如不再能追溯某项需求，不能视为无需用料。
                var lineId = Long.valueOf(plan.getSourceLineIds().getFirst());
                if (!rows.containsKey(lineId) || !order.equals(rows.get(lineId).getOrderId()) || plan.getPlannedQty() == null) {
                    movements.remove(order);
                    break;
                }
                // 没有对应供应记录的完整需求，已满足量为零。
                var key = key(plan.getSourceBomId(), lineId);
                var records = movements.get(order).remove(key);
                if (records == null) records = List.of();
                // 数量维度和物料档案不一致时禁止合计。
                if (records.stream().anyMatch(record -> !Objects.equals(record.materialId, plan.getItemId()))) {
                    movements.remove(order);
                    break;
                }
                // 仅保存核验过的用料值。
                byLine.computeIfAbsent(lineId, ignored -> new ArrayList<>()).add(material(plan, key, supplied(records)));
            }
            if (!movements.containsKey(order)) continue;
            // 调整后已不再匹配的历史领退料，不能被静默抹去或归给另一行。
            if (!movements.get(order).isEmpty()) {
                movements.remove(order);
                continue;
            }
            // 初始化空明细，区分无用料和来源不全。
            byLine.forEach((id, materials) -> rows.get(id).setMaterials(materials));
        }
        // 完整可见、无适用 BOM 的生产行保留空列表。
        rows.values().forEach(row -> {
            if (row.getMaterials() == null && movements.containsKey(row.getOrderId())) row.setMaterials(List.of());
        });
    }

    /** 组合稳定的矩阵主键 -> 即使同色同码有多条生产行也不混算。 */
    private static String key(Long bom, Long line) {
        return bom + ":" + line;
    }

    /** 提取已过账净领料 -> 按抵扣单逐笔减去已转领料 -> 加回剩余可用抵扣，不将采购草稿、在途或补料算成齐料。 */
    static BigDecimal supplied(List<SupplyRecord> records) {
        // 同一抵扣可以分批转领料，按预留主键归集已转量。
        var claimed = new HashMap<Long, BigDecimal>();
        // 净值保留来源精度。
        var delivered = ZERO;
        for (var row : records) {
            // 草稿和已审待过账只占原抵扣，不算实际领料。
            if (Issue.name().equals(row.kind) && List.of(DRAFT, APPROVED, POSTED).contains(row.status)) {
                if (row.reservationId != null) claimed.merge(row.reservationId, row.quantity, BigDecimal::add);
                if (POSTED.equals(row.status)) delivered = delivered.add(row.quantity);
            } else if (Refund.name().equals(row.kind) && POSTED.equals(row.status)) {
                // 原退料入库不会自动生成新的库存抵扣。
                delivered = delivered.subtract(row.quantity);
            }
        }
        for (var row : records) {
            // 只加未消耗的已审现货预留，未分摊的采购入库不代表已为某单留料。
            if (Hold.name().equals(row.kind) && APPROVED.equals(row.status)) {
                delivered = delivered.add(row.quantity.subtract(claimed.getOrDefault(row.id, ZERO)).max(ZERO));
            }
        }
        return delivered;
    }

    /** 复核计划明细字段 -> 计算精确缺口 -> 只返回具备来源查看权的计划属性。 */
    private OrderTrackMaterialVO material(MaterialPlanLineVO plan, String id, BigDecimal supplied) {
        // 原计划已按 BOM、面辅料属性和档案范围裁剪，此处再核对计划本身的可见列。
        var row = new OrderTrackMaterialVO();
        row.setId(id);
        if (view(PLAN, "itemCode")) row.setItemCode(plan.getItemCode());
        if (view(PLAN, "itemName")) row.setItemName(plan.getItemName());
        if (view(PLAN, "usageName")) row.setUsageName(plan.getUsageName());
        if (view(PLAN, "singleQty") && plan.getSingleQty() != null) {
            row.setSingleQty(plain(plan.getSingleQty()));
            row.setAvailableSets(plain(availableSets(supplied, plan.getSingleQty())));
        }
        if (view(PLAN, "spec")) row.setSpec(plan.getSpec());
        if (view(PLAN, "unitName")) row.setUnitName(plan.getUnitName());
        if (view(PLAN, "color") && plan.getColor() != null) row.setColor(plan.getColor());
        else if (view(PLAN, "colorCode")) row.setColor(plan.getColorCode());
        // 超出需求的实际领料保留原值，缺口最低为零。
        var shortage = plan.getPlannedQty().subtract(supplied).max(ZERO);
        row.setPlannedQty(plain(plan.getPlannedQty()));
        row.setSuppliedQty(plain(supplied));
        row.setShortageQty(plain(shortage));
        row.setReady(shortage.signum() == 0);
        return row;
    }

    /** 单耗为零时沿用旧报表的零件数，已满足量逐物料取整，不能合并不同规格的余数。 */
    static BigDecimal availableSets(BigDecimal supplied, BigDecimal single) {
        return single.signum() <= 0 ? ZERO : supplied.max(ZERO).divideToIntegralValue(single);
    }

    /**
     * 取需求归属和范围校验键 -> 已获仓库授权且无发生量时保留零 -> 有发生量时只查询授权行，排除不完整的订单。
     * @param ids 计划和生产订单均可见的单头主键
     * @param warehouse 本次计算已核准的全部或指定仓库范围
     * @return 按订单及用料组合键归集的完整发生量，缺失订单表示来源不可核实
     */
    private Map<Long, Map<String, List<SupplyRecord>>> verifiedMovements(Set<Long> ids, ResolvedDataScope warehouse) {
        // 无任何供应记录时仍可展示真实缺口。
        var result = new HashMap<Long, Map<String, List<SupplyRecord>>>();
        ids.forEach(id -> result.put(id, new HashMap<>()));
        // 仅取最小完整性检查键，先识别所有潜在参与行，防止在 SQL 中裁掉隐藏的退料后误判齐料。
        var candidates = supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getOrderId, SupplyRecord::getKind)
                .in(SupplyRecord::getOrderId, ids).isNotNull(SupplyRecord::getBomId)
                .and(q -> q.eq(SupplyRecord::getKind, Hold.name()).eq(SupplyRecord::getStatus, APPROVED)
                        .or(i -> i.eq(SupplyRecord::getKind, Issue.name()).and(a -> a.eq(SupplyRecord::getStatus, POSTED)
                                .or(d -> d.in(SupplyRecord::getStatus, DRAFT, APPROVED).isNotNull(SupplyRecord::getReservationId))))
                        .or(r -> r.eq(SupplyRecord::getKind, Refund.name()).eq(SupplyRecord::getStatus, POSTED))));
        if (candidates.isEmpty()) return result;
        // 仅从已授权的仓库和各类单据范围取值。
        var visible = new HashMap<Long, SupplyRecord>();
        for (var group : candidates.stream().collect(Collectors.groupingBy(row -> SupplyKind.valueOf(row.kind))).entrySet()) {
            // 真实类型由持久化记录给出，不依赖调用者传值。
            var query = Wrappers.lambdaQuery(SupplyRecord.class)
                    .select(SupplyRecord::getId, SupplyRecord::getKind, SupplyRecord::getOrderId, SupplyRecord::getBomId,
                            SupplyRecord::getStyleLineId, SupplyRecord::getMaterialId, SupplyRecord::getWarehouseId,
                            SupplyRecord::getSourceId, SupplyRecord::getReservationId, SupplyRecord::getStatus,
                            SupplyRecord::getQuantity, SupplyRecord::getMpsId, SupplyRecord::getPurchaseOrderId,
                            SupplyRecord::getPurchaseId, SupplyRecord::getLotId)
                    .eq(SupplyRecord::getKind, group.getKey().name())
                    .in(SupplyRecord::getId, group.getValue().stream().map(SupplyRecord::getId).toList());
            if (warehouse.kind() == ResolvedDataScope.Kind.WAREHOUSES) {
                // 指定仓库集合经过 ResolvedDataScope 非空校验。
                query.in(SupplyRecord::getWarehouseId, warehouse.warehouseIds());
            }
            // 不能仅凭仓库权查看其他部门领退数量。
            supply.selectList(scopes.query(query, group.getKey().scope, SupplyRecord::getDepartmentId))
                    .forEach(row -> visible.put(row.id, row));
        }
        // 附带制单和采购批次分别复核真实来源。
        var sources = executionSources(visible.values().stream().map(r -> r.mpsId).filter(Objects::nonNull).collect(Collectors.toSet()));
        var purchases = purchaseSources(visible.values().stream().map(r -> r.purchaseOrderId).filter(Objects::nonNull).collect(Collectors.toSet()));
        var lots = visibleLots(visible.values().stream().map(r -> r.lotId).filter(Objects::nonNull).collect(Collectors.toSet()));
        // 只追溯实际被领用的在途预留，不把它本身加到齐料数中。
        var transit = visible.values().stream().map(r -> r.reservationId)
                .filter(id -> id != null && !visible.containsKey(id)).collect(Collectors.toSet());
        if (!transit.isEmpty() && allowed(Transit.permission + "query")
                && view(Transit.resource, "status", "demand", "purchaseId", "materialId")) {
            // 已确认在途与领料必须对应同一采购行和生产需求。
            var query = Wrappers.lambdaQuery(SupplyRecord.class)
                    .select(SupplyRecord::getId, SupplyRecord::getKind, SupplyRecord::getOrderId,
                            SupplyRecord::getStyleLineId, SupplyRecord::getBomId, SupplyRecord::getPurchaseId,
                            SupplyRecord::getMaterialId)
                    .eq(SupplyRecord::getKind, Transit.name()).eq(SupplyRecord::getStatus, APPROVED)
                    .in(SupplyRecord::getId, transit);
            supply.selectList(scopes.query(query, Transit.scope, SupplyRecord::getDepartmentId))
                    .forEach(row -> visible.put(row.id, row));
        }
        for (var candidate : candidates) {
            // 任何缺失、撤权或断链均整单返回未知。
            var row = visible.get(candidate.id);
            if (row == null || !linked(row, visible, lots, sources, purchases)) {
                result.remove(candidate.orderId);
            } else if (result.containsKey(row.orderId)) {
                // 预留和领退料只在同一生产行、同一 BOM 内抵消。
                result.get(row.orderId).computeIfAbsent(key(row.bomId, row.styleLineId), ignored -> new ArrayList<>()).add(row);
            }
        }
        return result;
    }

    /** 排除空关联 -> 批量读取可见制单，不返回任何制单内容。 */
    private Map<Long, MpsService.Source> executionSources(Set<Long> ids) {
        if (ids.isEmpty() || !allowed("mps:order:query") || !mps.authorized("productionId") || !mps.authorized("lines")
                || !mps.authorized("number") || !mps.authorized("status")) return Map.of();
        // 制单自身核验来源生产单及款号范围。
        return mps.historySources(ids);
    }

    /** 按面辅料分别复核采购范围 -> 保留有权采购行的真实物料归属。 */
    private Map<Long, OrderLineEntity> purchaseSources(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        // 采购记录作为批次的来源，同原供应链查询按类别隔离。
        var heads = new HashSet<Long>();
        for (var kind : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
            if (!allowed("order:" + kind.resource.toLowerCase(Locale.ROOT) + ":query")
                    || !view(kind.resource, "orderNo", "status", "lines")
                    || !view(kind.resource + "Line", "itemId", "itemName", "quantity")) continue;
            // 结案后仍保留已过账采购记录追溯。
            var query = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                    .eq(TradeOrderEntity::getKind, kind.name()).in(TradeOrderEntity::getId, ids)
                    .in(TradeOrderEntity::getStatus, APPROVED, "FINANCED", "CLOSED");
            orders.selectList(scopes.query(query, kind.scope, TradeOrderEntity::getDepartmentId))
                    .forEach(head -> heads.add(head.getId()));
        }
        if (heads.isEmpty()) return Map.of();
        // 不读取采购价或不相关的供应商资料。
        return lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                        .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId)
                        .in(OrderLineEntity::getOrderId, heads)).stream()
                .collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
    }

    /** 检查已授权仓库下的库存批次 -> 采购批次另核入库单，内部批次按原库存台账授权。 */
    private Map<Long, SupplyRecord> visibleLots(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        // 真实入库批次只需物料、仓库和采购关联，不输出单价。
        var result = new HashMap<Long, SupplyRecord>();
        for (boolean inbound : List.of(true, false)) {
            if (inbound && (!allowed(Inbound.permission + "query") || !view(Inbound.resource, "status", "purchaseId"))) continue;
            // 同一批次约束由后续与已裁剪领料行的仓库、物料联合校验。
            var q = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId, SupplyRecord::getWarehouseId,
                            SupplyRecord::getMaterialId, SupplyRecord::getPurchaseId)
                    .in(SupplyRecord::getId, ids).eq(SupplyRecord::getStatus, POSTED)
                    .eq(inbound, SupplyRecord::getKind, Inbound.name())
                    .in(!inbound, SupplyRecord::getKind, SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT);
            // 内部批次没有采购建档范围，入库单则必须复核。
            supply.selectList(inbound ? scopes.query(q, Inbound.scope, SupplyRecord::getDepartmentId) : q)
                    .forEach(row -> result.put(row.id, row));
        }
        return result;
    }

    /** 核对物料和仓库 -> 核对外部来源 -> 要求退料同源，不能跨行冲减。 */
    private boolean linked(SupplyRecord row, Map<Long, SupplyRecord> visible, Map<Long, SupplyRecord> lots,
                           Map<Long, MpsService.Source> sources, Map<Long, OrderLineEntity> purchases) {
        // 拒绝不完整或已失效的库存批次。
        if (row.lotId == null || row.styleLineId == null || row.quantity == null || row.sourceId == null) return false;
        var lot = lots.get(row.lotId);
        if (lot == null || row.warehouseId == null || !row.warehouseId.equals(lot.warehouseId)
                || !Objects.equals(row.materialId, lot.materialId) || !Objects.equals(row.purchaseId, lot.purchaseId)) return false;
        if (row.mpsId != null && (!view(SupplyKind.valueOf(row.kind).resource, "mpsId")
                || !sources.containsKey(row.mpsId) || !row.orderId.equals(sources.get(row.mpsId).productionId()))) return false;
        if (row.purchaseId != null) {
            // 引入采购来源时，必须属于对应采购单、物料和类别的可见行。
            var purchase = purchases.get(row.purchaseId);
            if (purchase == null || !view(SupplyKind.valueOf(row.kind).resource, "purchaseId")
                    || !purchase.getOrderId().equals(row.purchaseOrderId) || !Objects.equals(purchase.getItemId(), row.materialId)) return false;
        }
        if (row.reservationId != null) {
            // 只有同一需求的有效抵扣可用于扣减，其它需求的抵扣即使同色同码也不能代替。
            var hold = visible.get(row.reservationId);
            if (hold == null || !(Transit.name().equals(hold.kind) || Hold.name().equals(hold.kind)
                    && row.lotId.equals(hold.lotId)) || !row.orderId.equals(hold.orderId)
                    || !Objects.equals(row.styleLineId, hold.styleLineId) || !Objects.equals(row.bomId, hold.bomId)
                    || !Objects.equals(row.materialId, hold.materialId) || !Objects.equals(row.purchaseId, hold.purchaseId)) return false;
        }
        if (!Refund.name().equals(row.kind)) return Objects.equals(row.lotId, row.sourceId);
        // 退料跟随原领料行，不能抵减其他配码明细。
        var issue = visible.get(row.sourceId);
        return issue != null && Issue.name().equals(issue.kind) && POSTED.equals(issue.status)
                && row.orderId.equals(issue.orderId) && Objects.equals(row.lotId, issue.lotId)
                && Objects.equals(row.styleLineId, issue.styleLineId) && Objects.equals(row.bomId, issue.bomId);
    }
}
