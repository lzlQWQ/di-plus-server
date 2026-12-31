package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeAllocationDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeLineDao;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeAllocation;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeSource.Demand;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeSource.Source;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.notice.service.NoticeService.check;
import static com.diluxue.diplus.boot.module.business.notice.service.NoticeService.require;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.otherout;

/**
 * 独立领用选取真实库存批次或款号用料。来源、配库和转单共用其他出库的可选库存。
 * 单据只记本仓的物料领用，不占生产计划，不代填单价，也不派生生产成本归属。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
@Component
@RequiredArgsConstructor
class NoticeIndependent {
    private final StockService inventory;
    private final StockLotDao ancestry;
    private final SupplyDao lots;
    private final OrderLineDao purchases;
    private final ProductItemDao products;
    private final ProductItemMaterialDao materials;
    private final BasicWarehouseDao warehouses;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final NoticeLineDao details;
    private final NoticeAllocationDao claims;

    /** 已授权的其他出库候选、可用数和当前物料批次。 */
    private record Available(SupplyRecord lot, BigDecimal free) {}

    /** 可见款号按阶段和部门查询，仓库只能取当前入口可用的真实发料仓。 */
    Map<Long, String> headers(NoticeKind kind, String type, List<Long> ids, String keyword, boolean live, boolean lock) {
        Map<Long, String> found = new LinkedHashMap<>();
        if (ids != null && ids.isEmpty()) return found;
        if ("style".equals(type)) {
            RequestUtil.requireOpenRoute("GET /openapi/product/item/page");
            var query = Wrappers.lambdaQuery(ProductItemEntity.class)
                    .select(ProductItemEntity::getId, ProductItemEntity::getCode)
                    .in(ids != null, ProductItemEntity::getId, ids)
                    .eq(live, ProductItemEntity::getDisabledFlag, false)
                    .like(StringUtils.isNotBlank(keyword), ProductItemEntity::getCode, keyword)
                    .orderByAsc(ProductItemEntity::getCode, ProductItemEntity::getId);
            // 先按款号范围与阶段定位，写入再共享锁复核当前状态。
            var scoped = scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId);
            var rows = ids == null ? products.selectPage(new Page<>(1, 100, false), scoped).getRecords()
                    : products.selectList(scoped.last(lock, "FOR SHARE"));
            for (var row : rows) found.put(row.getId(), row.getCode());
        } else {
            require("stock".equals(type));
            // 工作簿带回完整仓库标签，先按编码查候选，再由导入器执行完整标签的唯一匹配。
            String term = StringUtils.substringBefore(keyword, " · ");
            var query = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                    .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                    .isNotNull(BasicWarehouseEntity::getParentId).in(ids != null, BasicWarehouseEntity::getId, ids)
                    .eq(live, BasicWarehouseEntity::getEnabled, true)
                    .in(live, BasicWarehouseEntity::getType, WarehouseUsage.types(kind.name() + "pick", null))
                    .in(live, BasicWarehouseEntity::getType, WarehouseUsage.types(otherout.name(), kind.name()))
                    .and(StringUtils.isNotBlank(term), q -> q.like(BasicWarehouseEntity::getCode, term)
                            .or().like(BasicWarehouseEntity::getName, term))
                    .orderByAsc(BasicWarehouseEntity::getCode);
            for (var key : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY, DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
                if (!live && key == DataScopeTypeEnum.WAREHOUSE_OPERATE) continue;
                var scope = resolver.resolve(key);
                if (scope.kind() == ResolvedDataScope.Kind.ALL) continue;
                if (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty()) return found;
                query.in(BasicWarehouseEntity::getId, scope.warehouseIds());
            }
            for (var row : warehouses.selectList(query))
                found.put(row.getId(), row.getCode() + " · " + row.getName());
        }
        return found;
    }

    /** 通知、制单和仓库键相互独立，库存来源必须锁定本仓。 */
    static void checkHeader(NoticeDocument doc) {
        check(doc.sourceId != null && doc.mpsId == null && doc.warehouseId != null
                && ("style".equals(doc.sourceType) || "stock".equals(doc.sourceType) && doc.sourceId.equals(doc.warehouseId)),
                "请核对独立领料的来源与发料仓，不能指定生产制单");
    }

    /** 独立来源键不复用生产或外协明细主键，版本更替后只能重新选择。 */
    static String key(NoticeDocument doc, NoticeLine line) {
        return doc.sourceType + "/" + ("stock".equals(doc.sourceType) ? line.stockLotId : line.itemMaterialId)
                + "/" + line.sourceRevision;
    }

    /** 切换来源时清空原类型的库存维度，防止历史行在不同类型间串用。 */
    static void reset(NoticeLine row) {
        row.stockLotId = null;
        row.itemMaterialId = null;
        row.sourceRevision = null;
        row.sourceBatch = null;
        row.sourceSpec = null;
        row.sourceColor = null;
        row.sourceUnit = null;
    }

    /** 按固定类型、原始正整数主键和乐观锁版本解析候选。 */
    static void bind(NoticeDocument doc, NoticeLine row, String[] parts) {
        check(parts.length == 3 && doc.sourceType.equals(parts[0])
                && parts[1].matches("[1-9][0-9]{0,18}") && parts[2].matches("0|[1-9][0-9]{0,9}"),
                "请重新选择本来源的物料");
        row.sourceLineId = null;
        row.bomId = null;
        row.styleLineId = null;
        if ("stock".equals(doc.sourceType)) row.stockLotId = Long.valueOf(parts[1]);
        else row.itemMaterialId = Long.valueOf(parts[1]);
        row.sourceRevision = Integer.valueOf(parts[2]);
    }

    /** 仅由服务端记录已核实的原始批号和库存维度，表单、导入及开放请求不可直接指定。 */
    static void retain(NoticeLine row, Demand demand) {
        if (row.sourceUnit != null) {
            check(Objects.equals(row.materialId, demand.materialId()) && row.sourceUnit.equals(demand.unit())
                    && Objects.equals(row.sourceBatch, demand.batch()) && Objects.equals(row.sourceSpec, demand.spec())
                    && Objects.equals(row.sourceColor, demand.color()), "独立领用来源已变化，请重新选择");
        }
        check(StringUtils.isNotBlank(demand.unit()), "独立领用需要有效库存单位");
        row.sourceBatch = demand.batch();
        row.sourceSpec = demand.spec();
        row.sourceColor = demand.color();
        row.sourceUnit = demand.unit();
    }

    /** 只有不受订单、加工或生产制单占用的库存才能独立领用。 */
    static boolean general(SupplyRecord lot, Long purchase, Map<Long, OrderLineEntity> orders) {
        if (lot == null || lot.orderId != null || lot.mpsId != null || lot.productionId != null
                || lot.mpsLineId != null || lot.bomId != null || lot.styleLineId != null) return false;
        if (purchase == null) return true;
        var line = orders.get(purchase);
        return line != null && line.getProcessingLineId() == null && line.getSourceOrderId() == null
                && line.getSourceBomId() == null && (line.getSourceLineIds() == null || line.getSourceLineIds().isEmpty());
    }

    /** 只在本单加锁复验时加回本单原配库数量，外部请求中的单据主键不能用作抵扣。 */
    private Map<Long, BigDecimal> held(NoticeDocument doc, boolean locked) {
        Map<Long, BigDecimal> held = new HashMap<>();
        if (!locked || doc.id == null || !NoticeKind.Status.ALLOCATED.name().equals(doc.status)) return held;
        for (var row : claims.selectList(Wrappers.lambdaQuery(NoticeAllocation.class)
                .select(NoticeAllocation::getLotId, NoticeAllocation::getQuantity)
                .eq(NoticeAllocation::getDocumentId, doc.id).isNull(NoticeAllocation::getTargetId))) {
            held.merge(row.lotId, row.quantity, BigDecimal::add);
        }
        return held;
    }

    /** 按原仓和类别取得有权批次，再穿透调拨、拆卷和装框的采购归属，不返回任何上游业务信息。 */
    private Map<Long, Available> pool(NoticeKind kind, NoticeDocument doc, Set<Long> ids, boolean lock) {
        var selected = inventory.noticeLots(doc.warehouseId, ids).stream()
                .filter(row -> kind.name().equals(row.get("materialType")))
                .collect(Collectors.toMap(row -> Long.valueOf(row.get("value").toString()), Function.identity()));
        if (selected.isEmpty()) return Map.of();
        var rows = lots.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getLotId, SupplyRecord::getKind, SupplyRecord::getVersion,
                        SupplyRecord::getMaterialId, SupplyRecord::getWarehouseId, SupplyRecord::getBatch,
                        SupplyRecord::getSpec, SupplyRecord::getColor, SupplyRecord::getUnit, SupplyRecord::getPurchaseId,
                        SupplyRecord::getOrderId, SupplyRecord::getMpsId, SupplyRecord::getProductionId,
                        SupplyRecord::getMpsLineId, SupplyRecord::getBomId, SupplyRecord::getStyleLineId)
                .in(SupplyRecord::getId, selected.keySet()).eq(SupplyRecord::getStatus, "POSTED")
                .eq(SupplyRecord::getWarehouseId, doc.warehouseId)
                .in(SupplyRecord::getKind, "Inbound", SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
                .orderByAsc(SupplyRecord::getId));
        var derived = rows.stream().filter(row -> SupplyRecord.STOCK_LOT.equals(row.kind)).map(row -> row.id).toList();
        Map<Long, Long> roots = new HashMap<>();
        for (var lot : rows) if (lot.purchaseId != null) roots.put(lot.id, lot.purchaseId);
        if (!derived.isEmpty()) {
            for (var row : ancestry.processingPurchases(derived)) roots.put(row.id, row.purchaseId);
        }
        var origin = roots.isEmpty() ? Map.<Long, OrderLineEntity>of()
                : purchases.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                        .select(OrderLineEntity::getId, OrderLineEntity::getProcessingLineId,
                                OrderLineEntity::getSourceOrderId, OrderLineEntity::getSourceBomId,
                                OrderLineEntity::getSourceLineIds)
                        .in(OrderLineEntity::getId, Set.copyOf(roots.values())))
                .stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
        var held = held(doc, lock);
        Map<Long, Available> result = new LinkedHashMap<>();
        for (var lot : rows) {
            var option = selected.get(lot.id);
            // 原入口对批次维度裁剪后，不得再由原始表补出隐藏值。
            if (!lot.id.equals(lot.lotId) || lot.version == null || lot.materialId == null
                    || !lot.materialId.toString().equals(option.get("materialId"))
                    || StringUtils.isBlank(lot.batch) || !lot.batch.equals(option.get("lotName"))
                    || StringUtils.isBlank(lot.unit) || !lot.unit.equals(option.get("unit"))
                    || !Objects.equals(lot.color, option.get("color")) || !Objects.equals(lot.spec, option.get("spec"))
                    || !general(lot, roots.get(lot.id), origin)) continue;
            var free = new BigDecimal(option.get("available").toString()).add(held.getOrDefault(lot.id, BigDecimal.ZERO));
            result.put(lot.id, new Available(lot, NoticeStock.usable(free)));
        }
        return result;
    }

    /** 实物批次只认原键和版本，款号用料按实际单位与指定规格、色号匹配。 */
    static boolean matches(Demand demand, SupplyRecord lot) {
        if (!NoticeStock.matches(demand, lot)) return false;
        if (demand.batch() == null) return demand.key().startsWith("style/");
        return demand.batch().equals(lot.batch) && demand.key().equals("stock/" + lot.id + "/" + lot.version);
    }

    /** 配库和转出时复用仓库授权，排除候选读取后出现的专供关系。 */
    BiPredicate<Demand, SupplyRecord> eligible(NoticeKind kind, NoticeDocument doc, Collection<SupplyRecord> candidates) {
        var allowed = pool(kind, doc, candidates.stream().map(row -> row.id).collect(Collectors.toSet()), false);
        return (demand, lot) -> allowed.containsKey(lot.id) && matches(demand, lot);
    }

    /** 手工配库的批次由同一库存集合裁剪，库存来源不能换到同名批次。 */
    List<Map<String, Object>> options(NoticeKind kind, NoticeDocument doc, Demand demand, String keyword) {
        return pool(kind, doc, null, false).values().stream()
                .filter(item -> item.free().signum() > 0 && matches(demand, item.lot()))
                .filter(item -> StringUtils.isBlank(keyword) || item.lot().batch.contains(keyword.strip()))
                .limit(100).map(item -> Map.<String, Object>of("value", item.lot().id.toString(),
                        "label", item.lot().batch, "remaining", item.free().stripTrailingZeros().toPlainString())).toList();
    }

    /** 固定历史维度按原来选取的实际来源显示，绝不按同名或当前版本反推旧单。 */
    private Source history(NoticeDocument doc, String header, Function<List<Long>, Map<Long, String>> labels) {
        var rows = details.selectList(Wrappers.lambdaQuery(NoticeLine.class)
                .eq(NoticeLine::getDocumentId, doc.id).orderByAsc(NoticeLine::getSortOrder));
        var names = labels.apply(rows.stream().map(row -> row.materialId).distinct().toList());
        Map<String, Demand> visible = new LinkedHashMap<>();
        for (var row : rows) {
            var material = names.get(row.materialId);
            if (material == null) continue;
            var label = row.sourceBatch != null ? row.sourceBatch : header;
            var key = key(doc, row);
            visible.put(key, new Demand(key, label + " · " + material, row.materialId, material, row.sourceSpec,
                    row.sourceColor, row.sourceUnit, null, null, row.sourceBatch));
        }
        return new Source(header, null, visible);
    }

    /** 库存选批或按款号的用料逐行计算本仓实有余量，BOM 单耗不作为领料数量。 */
    Source read(NoticeKind kind, NoticeDocument doc, boolean lock, boolean live,
                Function<List<Long>, Map<Long, String>> labels) {
        checkHeader(doc);
        var header = headers(kind, doc.sourceType, List.of(doc.sourceId), null, live, lock).get(doc.sourceId);
        require(header != null);
        if ("style".equals(doc.sourceType)) RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        if (!live) return history(doc, header, labels);
        // 仅取当前单已选键。首次浏览保留授权仓内的可用集合，不能把候选的分页限制用于写入。
        boolean stock = "stock".equals(doc.sourceType);
        Set<Long> selected = lock && stock ? doc.lines.stream().map(row -> row.stockLotId).collect(Collectors.toSet()) : null;
        if (selected != null) {
            check(!selected.contains(null), "请重新选择库存批次");
            // 锁定前先按有权仓库、类别和批次集合核实，禁止盲锁浏览者提交的任意批次。
            var allowed = inventory.noticeLots(doc.warehouseId, selected).stream()
                    .filter(row -> kind.name().equals(row.get("materialType")))
                    .map(row -> Long.valueOf(row.get("value").toString())).collect(Collectors.toSet());
            require(allowed.equals(selected));
            for (var id : selected.stream().sorted().toList()) require(lots.lock(id) != null);
        }
        var available = pool(kind, doc, selected, lock);
        var names = labels.apply(available.values().stream().map(item -> item.lot().materialId).distinct().toList());
        Map<String, Demand> found = new LinkedHashMap<>();
        if (stock) {
            for (var item : available.values()) {
                var lot = item.lot();
                var name = names.get(lot.materialId);
                if (name == null) continue;
                var key = "stock/" + lot.id + "/" + lot.version;
                found.put(key, new Demand(key, lot.batch + " · " + name, lot.materialId, name, lot.spec, lot.color,
                        lot.unit, item.free(), null, lot.batch));
            }
        } else {
            Map<Long, List<Available>> grouped = available.values().stream()
                    .collect(Collectors.groupingBy(item -> item.lot().materialId));
            for (var row : styleLines(doc, lock)) {
                var name = names.get(row.getMaterialId());
                var copy = row.getSnapshot();
                if (name == null || copy == null || row.getVersion() == null || StringUtils.isBlank(copy.getPurchaseUnit())
                        || !Objects.equals(kind == NoticeKind.accessory, copy.getAccessory())) continue;
                var key = "style/" + row.getId() + "/" + row.getVersion();
                var label = header + " · " + name + " · 用料行 " + row.getSortOrder();
                var demand = new Demand(key, label, row.getMaterialId(), name, row.getSpecName(),
                        row.getColorNumber(), copy.getPurchaseUnit(), BigDecimal.ZERO);
                var free = grouped.getOrDefault(row.getMaterialId(), List.of()).stream()
                        .filter(item -> matches(demand, item.lot())).map(Available::free)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                found.put(key, new Demand(key, label, row.getMaterialId(), name, row.getSpecName(),
                        row.getColorNumber(), copy.getPurchaseUnit(), free));
            }
        }
        return new Source(header, null, found);
    }

    /** 款号已核验阶段和数据范围，限定原款的用料行，不能借另一款使用同一物料。 */
    private List<ProductItemMaterialEntity> styleLines(NoticeDocument doc, boolean lock) {
        var query = Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
                .select(ProductItemMaterialEntity::getId, ProductItemMaterialEntity::getVersion,
                        ProductItemMaterialEntity::getMaterialId, ProductItemMaterialEntity::getSnapshot,
                        ProductItemMaterialEntity::getSpecName, ProductItemMaterialEntity::getColorNumber,
                        ProductItemMaterialEntity::getSortOrder)
                .eq(ProductItemMaterialEntity::getItemId, doc.sourceId);
        if (lock) {
            var selected = doc.lines.stream().map(row -> row.itemMaterialId).collect(Collectors.toSet());
            check(!selected.isEmpty() && !selected.contains(null), "请重新选择款号用料行");
            query.in(ProductItemMaterialEntity::getId, selected);
        }
        return materials.selectList(query.orderByAsc(ProductItemMaterialEntity::getSortOrder, ProductItemMaterialEntity::getId)
                .last(lock, "FOR SHARE"));
    }

    /** 每个配库行对应一张其他出库草稿，保留原转出目标唯一键及下游独立审批。 */
    Long transfer(NoticeDocument doc, NoticeAllocation allocation) {
        var command = new StockUpdateDTO();
        command.put("date", doc.date.toString());
        command.put("warehouseId", doc.warehouseId.toString());
        var line = new StockUpdateDTO.Item();
        line.put("lotId", allocation.lotId.toString());
        line.put("quantity", allocation.quantity.stripTrailingZeros().toPlainString());
        command.setLines(List.of(line));
        return Long.valueOf(inventory.save(otherout, command, true));
    }

    /** 详情、余料核验都必须再次通过真实的其他出库详情权限。 */
    Map<String, Object> target(Long id) {
        RequestUtil.requireOpenRoute("GET /openapi/stock/otherout/{id}");
        return inventory.detail(otherout, id);
    }
}
