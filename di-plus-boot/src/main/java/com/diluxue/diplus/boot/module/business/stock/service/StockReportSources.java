package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao.Safety;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.*;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.*;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.granted;

/**
 * 报表来源授权。在聚合及分页前限制可读批次及维度，仓库查询权不能代替商品、库位或预警来源授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
class StockReportSources {
    @org.springframework.beans.factory.annotation.Autowired
    private MpsService mps;

    /** 按批量来源范围裁剪制单号，其他维度仍按仓库及商品授权。 */
    Map<Long, String> mpsNumbers(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return mps.historyLines(ids).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().number()));
    }

    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final BasicWarehouseDao warehouses;
    private final BasicLocationDao locations;
    private final ProductItemDao styles;
    private final MaterialItemDao materials;
    private final StockDocumentDao documents;
    private final StockReportDao dao;
    private final SupplyService supply;
    private final StockSkuCatalog catalog;

    /** 控制单次查询的 IN 参数数量，整仓月结时仍使用同一事务。 */
    private static final int SKU_CHUNK = 1000;
    /** 货品维度属于成品，面辅料和无来源权的角色不展示这些列。 */
    static final Set<String> SKU_KEYS = Set.of("skuId", "brandName", "subItemCode", "subItemName");

    /** 进入分组、搜索、API 与 Excel 的均是已裁剪值。旧批次不推断规格。 */
    record Sku(String id, String brandName, String subItemCode, String subItemName) {
        /** 无规格的历史批次和商品级预警不含任何规格标签。 */
        static final Sku UNKNOWN = new Sku(null, null, null, null);

        /** 区分无关联的旧批次和已有规格但来源拒绝访问的批次，后者整批跳过。 */
        static Sku read(Lot lot, Item item, Map<Long, StockSkuCatalog.Entry> labels) {
            if (lot.skuId == null) return UNKNOWN;
            // 复核批次款号，拒绝将异常数据关联到其他款号的货品。
            var entry = labels.get(lot.skuId);
            if (entry == null || lot.styleId == null || !lot.styleId.equals(entry.styleId())) return null;
            var keys = item.visible();
            return new Sku(keys.contains("skuId") ? lot.skuId.toString() : null,
                    keys.contains("brandName") ? entry.brandName() : null,
                    keys.contains("subItemCode") ? entry.subItemCode() : null,
                    keys.contains("subItemName") ? entry.subItemName() : null);
        }

        /** 无筛选时允许未分配品牌或子款的批次。 */
        boolean matches(String brand, String code, String name) {
            return matchesPart(brand, brandName) && matchesPart(code, subItemCode) && matchesPart(name, subItemName);
        }

        /** 仅可见的来源文字参与关键词搜索。 */
        boolean contains(String keyword) {
            return matchesPart(keyword, brandName) || matchesPart(keyword, subItemCode) || matchesPart(keyword, subItemName);
        }

        /** 文字条件按普通子串匹配，不支持通配符。 */
        private static boolean matchesPart(String query, String value) {
            return StringUtils.isBlank(query)
                    || StringUtils.containsIgnoreCase(value, query.trim());
        }
    }

    /** 只为通过商品范围校验的批次收集规格，按规格主键去重后批量核对来源。 */
    Map<Long, StockSkuCatalog.Entry> skus(Collection<? extends Lot> lots, Map<Product, Item> items) {
        // 旧批次和面辅料无需货品档案权限，不应因此阻塞查询。
        var ids = lots.stream().filter(l -> l.skuId != null && items.containsKey(new Product(null, l.styleId)))
                .map(l -> l.skuId).distinct().toList();
        if (ids.isEmpty() || !catalog.allowed()) return Map.of();
        // 一批历史记录可能包含多个品牌和子款。不可见的规格不填充，也不从当前款色反推。
        var labels = new HashMap<Long, StockSkuCatalog.Entry>();
        for (int offset = 0; offset < ids.size(); offset += SKU_CHUNK) {
            labels.putAll(catalog.labels(ids.subList(offset, Math.min(offset + SKU_CHUNK, ids.size()))));
        }
        return labels;
    }

    /** 不同档案的主键即使恰巧相同也不互相代替。 */
    record Product(Long materialId, Long styleId) {}

    /** 权限按商品类别计算一次，避免按每一行反复查询。 */
    record Item(String category, String code, String name, Set<String> visible) {}

    /** 不以无权限来源是否存在作为错误提示。 */
    static void require(boolean condition) {
        if (!condition) {
            log.error("库存报表 - 访问被拒绝，操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对报表操作、仓库、商品及字段查看权限");
        }
    }

    /** 每个关联标签所需的来源字段必须全部可读。 */
    private boolean see(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 入口按类型检查 -> 获得报表字段 -> 收紧派生值、库位及安全库存来源。 */
    Set<String> access(StockReportKind kind, boolean export) {
        require(granted(kind.permission + "query") && (!export || granted(kind.permission + "export"))
                && granted("basic:warehouse:query") && see("basicWarehouse", "code", "name"));
        var keys = new HashSet<>(kind.columns);
        keys.addAll(kind.eventFields);
        keys.removeIf(key -> !fields.canView(kind.resource, key));
        if (keys.contains("mpsNo") && (!granted("mps:order:query") || !mps.authorized("number")
                || !mps.authorized("productionId") || !mps.authorized("productionLineId") || !mps.authorized("status"))) {
            keys.remove("mpsNo");
        }
        // 独立筛选、导出表头和空列表都必须受规格来源及成品台账约束。
        keys.removeIf(key -> SKU_KEYS.contains(key) && (!catalog.canRead(key)
                || kind != finished && (!granted(finished.permission + "query") || !see(finished.resource, key))));
        if (!granted("basic:location:query") || !see("basicLocation", "code", "name")) keys.remove("binName");
        if (!keys.containsAll(List.of("balance", "available"))) keys.remove("reserved");
        if (!keys.contains("lastInboundTime")) keys.remove("ageDays");
        if (kind == warning) {
            var safety = StockKind.safety;
            require(granted(safety.permission + "query") && see(safety.resource, "warehouseId", "lines"));
            if (!see(safety.resource, "quantity")) keys.remove("lowerQuantity");
            if (!see(safety.resource, "upperQuantity")) keys.remove("upperQuantity");
            if (!see(safety.resource, "unit")) keys.remove("unit");
            if (!keys.containsAll(List.of("available", "lowerQuantity", "upperQuantity"))) keys.remove("warningStatus");
        }
        return keys;
    }

    /** 范围与指定仓求交 -> 只加载真实仓库。停用不影响历史报表。 */
    Map<Long, String> warehouses(Long warehouseId) {
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        var q = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                .isNotNull(BasicWarehouseEntity::getParentId)
                .eq(warehouseId != null, BasicWarehouseEntity::getId, warehouseId)
                .orderByAsc(BasicWarehouseEntity::getCode);
        if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            if (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty()) return Map.of();
            q.in(BasicWarehouseEntity::getId, scope.warehouseIds());
        }
        var labels = new LinkedHashMap<Long, String>();
        warehouses.selectList(q).forEach(row -> labels.put(row.getId(), row.getCode() + " · " + row.getName()));
        return labels;
    }

    /** 采购单仓库文字上限为 160。超长标签使用已核验仓库的完整名称，转单关联仍保存仓库主键。 */
    String purchaseWarehouseName(Long warehouseId) {
        require(warehouses(warehouseId).containsKey(warehouseId));
        var warehouse = warehouses.selectOne(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getName).eq(BasicWarehouseEntity::getId, warehouseId)
                .isNotNull(BasicWarehouseEntity::getParentId));
        require(warehouse != null && StringUtils.isNotBlank(warehouse.getName()) && warehouse.getName().length() <= 160);
        return warehouse.getName();
    }

    /** 库位主键还必须与该批次仓库匹配，避免串仓。 */
    Map<Long, String> bins(List<Lot> lots) {
        var ids = lots.stream().map(l -> l.binId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        var bins = locations.selectList(Wrappers.lambdaQuery(BasicLocationEntity.class)
                .select(BasicLocationEntity::getId, BasicLocationEntity::getCode, BasicLocationEntity::getName,
                        BasicLocationEntity::getWarehouseId)
                .in(BasicLocationEntity::getId, ids)).stream().collect(Collectors.toMap(BasicLocationEntity::getId, v -> v));
        var labels = new HashMap<Long, String>();
        for (var lot : lots) {
            var bin = bins.get(lot.binId);
            if (bin != null && lot.warehouseId.equals(bin.getWarehouseId())) {
                labels.put(lot.id, bin.getCode() + " · " + bin.getName());
            }
        }
        return labels;
    }

    /** 生效设置按仓库、建档部门和创建人复核，未入库商品也能触发低库存。 */
    List<Safety> safety(Set<Long> warehouseIds) {
        if (warehouseIds.isEmpty()) return List.of();
        var safety = StockKind.safety;
        var query = Wrappers.lambdaQuery(StockDocument.class).select(StockDocument::getId)
                .eq(StockDocument::getKind, safety.name()).eq(StockDocument::getStatus, "APPROVED")
                .in(StockDocument::getWarehouseId, warehouseIds);
        var ids = documents.selectList(scopes.query(query, safety.scope, StockDocument::getDepartmentId,
                StockDocument::getCreateBy)).stream().map(StockDocument::getId).collect(Collectors.toSet());
        if (ids.isEmpty()) return List.of();
        boolean style = see(safety.resource, "styleId");
        boolean material = see(safety.resource, "materialId");
        return dao.limits(warehouseIds).stream().filter(r -> ids.contains(r.documentId()))
                .filter(r -> r.styleId() != null ? style : material).toList();
    }

    /** 在仓库和结果数可知前验证表头来源权。混合类别按来源并集允许请求，实际行仍逐类裁剪。 */
    void requireHeaderAccess(StockReportKind kind, String category, Set<String> keys, Set<String> requested) {
        if (requested.isEmpty()) return;
        var visible = new HashSet<String>();
        var safety = StockKind.safety;
        if ((StringUtils.isBlank(category) || "成品".equals(category))
                && (kind != warning || see(safety.resource, "styleId")) && canReadStyles(kind)) {
            visible.addAll(styleKeys(kind, keys));
        }
        if (kind != finished && !"成品".equals(category) && !visible.containsAll(requested)
                && (kind != warning || see(safety.resource, "materialId")) && supply.canReadLots()) {
            for (var type : MaterialArchive.values()) {
                if (StringUtils.isNotBlank(category) && !category.equals(type.accessory() ? "辅料" : "面料")) continue;
                if (granted(type.permission + "query") && see(type.resource, "code", "name")) {
                    visible.addAll(materialKeys(type, keys));
                }
            }
        }
        require(visible.containsAll(requested));
    }

    /** 成品来源的查询前置条件同时用于表头和逐款复核。 */
    private boolean canReadStyles(StockReportKind kind) {
        return granted("product:item:query") && see("productItem", "code", "name")
                && (kind == finished || granted(finished.permission + "query")
                    && see(finished.resource, "warehouseName", "itemCode", "itemName", "batch"));
    }

    /** 按成品、面料和辅料分别核验入口、记录范围及字段授权。 */
    Map<Product, Item> items(StockReportKind kind, Set<String> keys, Set<Product> products) {
        var out = new HashMap<Product, Item>();
        var styleIds = products.stream().map(Product::styleId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!styleIds.isEmpty() && canReadStyles(kind)) {
            var visible = styleKeys(kind, keys);
            var q = Wrappers.lambdaQuery(ProductItemEntity.class)
                    .select(ProductItemEntity::getId, ProductItemEntity::getCode, ProductItemEntity::getName)
                    .isNull(ProductItemEntity::getOwnerSetId).in(ProductItemEntity::getId, styleIds);
            styles.selectList(scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId))
                    .forEach(row -> out.put(new Product(null, row.getId()),
                            new Item("成品", row.getCode(), row.getName(), visible)));
            // 内建子件仅允许按真实库存引用回查，仍需核对子件、所属套装及配码授权。
            var missing = styleIds.stream().filter(id -> !out.containsKey(new Product(null, id))).toList();
            if (!missing.isEmpty()) catalog.embeddedStyles(missing, false)
                    .forEach(row -> out.put(new Product(null, row.getId()), new Item("成品", row.getCode(), row.getName(), visible)));
        }
        var materialIds = products.stream().map(Product::materialId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (kind == finished || materialIds.isEmpty() || !supply.canReadLots()) return out;
        for (var type : MaterialArchive.values()) {
            if (!granted(type.permission + "query") || !see(type.resource, "code", "name")) continue;
            var visible = materialKeys(type, keys);
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .eq(MaterialItemEntity::getAccessoryFlag, type.accessory()).in(MaterialItemEntity::getId, materialIds);
            materials.selectList(scopes.query(q, type.scope, MaterialItemEntity::getDepartmentId))
                    .forEach(row -> out.put(new Product(row.getId(), null),
                            new Item(type.accessory() ? "辅料" : "面料", row.getCode(), row.getName(), visible)));
        }
        return out;
    }

    /** 其他报表只可读取成品台账已授权的批次维度和变动信息。 */
    private Set<String> styleKeys(StockReportKind kind, Set<String> keys) {
        var visible = new HashSet<>(keys);
        if (kind != finished) {
            visible.removeIf(key -> (finished.columns.contains(key) || finished.eventFields.contains(key))
                    && !see(finished.resource, key));
            restrictQuantities(visible, see(finished.resource, "balance"), see(finished.resource, "available"));
        }
        if (!see("productItem", "colors")) visible.remove("color");
        if (!see("productItem", "sizes")) visible.remove("size");
        if (!visible.contains("lastInboundTime")) visible.remove("ageDays");
        return visible;
    }

    /** 核实台账及仓库授权，只有可见面辅料档案的字段才可用作物料月结筛选或表头。 */
    Set<String> materialMonthKeys(List<String> columns) {
        // 实存和出入量的来源与采购入库流水一致。
        require(supply.canReadLots() && see("supplyInbound", "balance", "quantity"));
        Set<String> keys = new HashSet<>();
        // 不把一种物料的授权套在另一种上。这里仅决定可提供的列，输出每行仍由 items 复核。
        for (var type : MaterialArchive.values()) {
            if (granted(type.permission + "query") && see(type.resource, "code", "name")) {
                keys.addAll(materialKeys(type, new HashSet<>(columns)));
            }
        }
        if (!granted("basic:location:query") || !see("basicLocation", "code", "name")) keys.remove("binName");
        keys.removeIf(key -> !fields.canView("stockMaterialMonth", key));
        require(keys.contains("warehouseName") && see("stockMaterialMonth", "month"));
        return keys;
    }

    /** 面辅料沿用采购入库库存台账及各自档案的维度授权。 */
    private Set<String> materialKeys(MaterialArchive type, Set<String> keys) {
        var visible = new HashSet<>(keys);
        visible.removeAll(SKU_KEYS);
        String source = "supplyInbound";
        if (!see(source, "binId")) visible.remove("binName");
        if (!see(source, "spec") || !see(type.resource, "specifications")) visible.remove("spec");
        if (!see(source, "color") || !see(type.resource, "colors")) visible.remove("color");
        if (!see(source, "unit") || !see(type.resource, "purchaseUnitId")) visible.remove("unit");
        restrictQuantities(visible, see(source, "balance"), see(source, "available"));
        return visible;
    }

    /** 来源台账隐藏实存或可用量时，不得通过预占差额、预警状态和流水反推。 */
    private static void restrictQuantities(Set<String> keys, boolean balance, boolean available) {
        if (!balance) keys.removeAll(List.of("balance", "reserved", "opening", "inbound", "outbound", "closing",
                "delta", "runningBalance", "lastInboundTime", "lastOutboundTime", "ageDays", "actionName", "eventTime"));
        if (!available) keys.removeAll(List.of("available", "reserved", "warningStatus"));
    }
}
