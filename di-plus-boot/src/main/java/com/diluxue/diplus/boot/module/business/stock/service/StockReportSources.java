package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import org.springframework.beans.factory.annotation.Autowired;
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
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO.SourceColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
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
    @org.springframework.beans.factory.annotation.Autowired
    private PageDesignService design;

    /**
     * 执行流程：确认管理端入口 -> 排除开放应用身份及缺失上下文的内部调用。
     * @return 是否允许在管理端报表额外回显可见标签的档案关联键
     */
    static boolean adminReferences() {
        // 开放平台转发到同一控制器时仍需维持原响应范围。
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
    }

    /**
     * 执行流程：调用方先复核生效规则及报表字段 -> 另验单头编号查看权，缺权仅隐藏单头关联。
     * @return 是否可关联安全库存单头
     */
    boolean canReferenceSafety() {
        // 规则明细本身可见不等于可以按单头归组或查看其档案。
        return see(StockKind.safety.resource, "number");
    }

    /**
     * 执行流程：无制单行则跳过查询 -> 按已授权批次的执行行批量回查可见制单单头。
     * @param ids 来源执行行主键，已按商品和仓库收窄
     * @return 执行行到已授权制单单头的对应关系，缺权记录不返回
     */
    Map<Long, MpsService.Source> mpsOrders(Set<Long> ids) {
        // 单头主键和编号必须来自同一次制单及生产来源范围校验。
        return ids.isEmpty() ? Map.of() : mps.historyLines(ids);
    }

    /** 执行流程：批量复核执行行 -> 只为原批次追溯入口投影制单编号。 */
    Map<Long, String> mpsNumbers(Set<Long> ids) {
        // 批次追溯仍使用原有编号契约。
        return mpsOrders(ids).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().number()));
    }

    @Autowired
    private MaterialCategoryService stockCategories;
    @Autowired
    private DictService stockDictionary;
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
    record Item(String category, String code, String name, Set<String> visible, Map<String, String> extensions,
                Boolean accessoryFlag) {
        /** 其他商品未提供物料归属，不从分类文本推断真实类别。 */
        Item(String category, String code, String name, Set<String> visible, Map<String, String> extensions) {
            this(category, code, name, visible, extensions, null);
        }
        /** 同一商品的所有批次共享当前请求内的展示值，避免按批次重复加载。 */
        Item(String category, String code, String name, Set<String> visible) {
            this(category, code, name, visible, new LinkedHashMap<>());
        }
    }

    /** 仅从目标报表已允许辨认的商品来源取列表字段。空页同样核验，不信任前端指定的资源。 */
    Map<String, Visible> archiveFields(StockReportKind kind, String category, Set<String> keys, boolean materialMonth) {
        // 混合页的列标题和非空值也能指示类别，隐藏类别时整列不输出。
        if (!keys.containsAll(List.of("itemCode", "itemName")) || kind != finished && !keys.contains("category")) {
            return Map.of();
        }
        // 预警只接受获准查看的设置行类别，明确筛选时排除其他资源。
        var result = new LinkedHashMap<String, Visible>();
        if (!materialMonth && kind.materialKind() == null && (StringUtils.isBlank(category) || "成品".equals(category))
                && (kind != warning || see(StockKind.safety.resource, "styleId"))
                && (kind == finished || see(finished.resource, "category")) && canReadStyles(kind)) {
            appendFields("productItem", result);
        }
        if (kind != finished && !"成品".equals(category) && (kind != warning || see(StockKind.safety.resource, "materialId"))
                && supply.canReadLots()) {
            for (var type : MaterialArchive.values()) {
                if (kind.materialKind() != null && !type.accessory()) continue;
                if (StringUtils.isNotBlank(category) && !category.equals(type.accessory() ? "辅料" : "面料")) continue;
                if (granted(type.permission + "query") && see(type.resource, "code", "name")) appendFields(type.resource, result);
            }
        }
        return result;
    }

    /** schema 已校验逐字段与人员查看权限，明细字段不能提升为主表维度。 */
    private void appendFields(String resource, Map<String, Visible> result) {
        // 公司布局隐藏的字段不随档案同步到报表。
        var schema = design.schema(resource);
        var hidden = schema.appearance() == null ? List.<String>of() : schema.appearance().hidden();
        for (var field : schema.fields()) {
            if (!field.field().detail() && field.field().active() && field.field().inList() && !hidden.contains(field.field().code())) {
                result.put(resource + "_" + field.field().code(), field);
            }
        }
    }

    /** 按资源标识区分同名列，禁止向报表下发字典、人员目录和原始可写定义。 */
    static List<SourceColumn> archiveColumns(Map<String, Visible> fields) {
        return fields.entrySet().stream().map(entry -> {
            // 名称取当前已授权的定义，键带固定来源前缀。
            var field = entry.getValue().field();
            var key = entry.getKey();
            var prefix = key.startsWith("productItem_") ? "款号" : key.startsWith("materialItem_") ? "面料" : "辅料";
            return new SourceColumn(key, prefix + " · " + field.name(), field.searchable(), field.kind() == PageDesignService.Kind.NUMBER);
        }).toList();
    }

    /** 只接收来源授权服务已裁剪的当前档案值，人员与字典按工作簿统一口径展示。 */
    private record ArchiveRow(Long getId, Map<String, Visible> columns, Map<String, String> display) implements PageDesignService.Row {
        /**
         * 按已授权档案列读取 -> 跳过缺失值 -> 以只读报表口径写入带来源前缀的字段。
         * @param values 在当前档案范围内已授权的主表动态值
         */
        @Override
        public void setExtensions(Map<String, List<String>> values) {
            columns.forEach((key, column) -> {
                // 保留真实零值和文本井号，失效的字典项不回显内部键。
                var value = PageWorkbook.reportText(column, values.get(column.field().code()));
                if (!value.isEmpty()) display.put(key, value);
            });
        }
    }

    /** 在 items 已通过档案范围校验之后，按唯一商品主键、资源分批读取，拒绝双重或缺失身份。 */
    void fillArchives(Map<Product, Item> items, Map<String, Visible> fields) {
        if (fields.isEmpty() || items.isEmpty()) return;
        for (var resource : List.of("productItem", "materialItem", "materialAccessory")) {
            // 面辅料共表但字段、记录范围和设计分开。
            var columns = new LinkedHashMap<String, Visible>();
            fields.forEach((key, value) -> {
                if (key.startsWith(resource + "_")) columns.put(key, value);
            });
            if (columns.isEmpty()) continue;
            // 同一商品只读一次，不把批次键当作主档键。
            var rows = new ArrayList<ArchiveRow>();
            items.forEach((product, item) -> {
                if ((product.styleId() == null) == (product.materialId() == null)
                        || !item.visible().containsAll(List.of("itemCode", "itemName"))) return;
                // 成品键必须指向款号，面辅料键须对应实际档案类别。
                if (product.styleId() != null && resource.equals("productItem") && "成品".equals(item.category())) {
                    rows.add(new ArchiveRow(product.styleId(), columns, item.extensions()));
                } else if (product.materialId() != null && (resource.equals("materialItem") && "面料".equals(item.category())
                        || resource.equals("materialAccessory") && "辅料".equals(item.category()))) {
                    rows.add(new ArchiveRow(product.materialId(), columns, item.extensions()));
                }
            });
            // 批次较多时限制每次 IN 参数长度。
            for (int offset = 0; offset < rows.size(); offset += SKU_CHUNK) {
                design.fill(resource, rows.subList(offset, Math.min(offset + SKU_CHUNK, rows.size())));
            }
        }
    }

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
        // 查报表、流水与导出都需核对真实档案类型来源。
        if (kind.materialKind() != null) {
            require(granted("material:category:query") && see("materialCategory", "kindId")
                    && granted("material:accessory:query") && see("materialAccessory", "code", "name", "categoryId")
                    && supply.canReadLots());
        }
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
            if (!see(safety.resource, "color")) keys.remove("color");
            if (!see(safety.resource, "spec")) keys.remove("spec");
            if (!see(safety.resource, "materialBarcode") || !keys.containsAll(List.of("color", "spec"))) {
                keys.remove("materialBarcode");
            }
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

    /** 独立备注不变更库存数量，写入仍必须具备实际仓库的查询和操作范围。 */
    void requireNoteWarehouse(Long warehouseId) {
        require(warehouseId != null && warehouses(warehouseId).containsKey(warehouseId));
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        require(scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(warehouseId));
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
                if (kind.materialKind() != null && !type.accessory()) continue;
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
        return kind.materialKind() == null && granted("product:item:query") && see("productItem", "code", "name")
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
        // 先收窄档案再进行分组、筛选、分页及导出，禁止按名称猜测类型。
        var categoryIds = kind.materialKind() == null ? null : kind.categoryIds(stockDictionary, stockCategories, false);
        if (categoryIds != null && categoryIds.isEmpty()) return out;
        for (var type : MaterialArchive.values()) {
            if (!granted(type.permission + "query") || !see(type.resource, "code", "name")) continue;
            if (categoryIds != null && !type.accessory()) continue;
            var visible = materialKeys(type, keys);
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .eq(MaterialItemEntity::getAccessoryFlag, type.accessory()).in(MaterialItemEntity::getId, materialIds);
            if (categoryIds != null) q.in(MaterialItemEntity::getCategoryId, categoryIds);
            materials.selectList(scopes.query(q, type.scope, MaterialItemEntity::getDepartmentId))
                    .forEach(row -> out.put(new Product(row.getId(), null),
                            new Item(type.accessory() ? "辅料" : "面料", row.getCode(), row.getName(), visible,
                                    new LinkedHashMap<>(), type.accessory())));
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
        visible.remove("materialBarcode");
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
        if (!visible.containsAll(List.of("color", "spec")) || !see(type.resource, "barcodes")) visible.remove("materialBarcode");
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
