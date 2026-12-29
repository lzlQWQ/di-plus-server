package com.diluxue.diplus.boot.module.business.product.item.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductUsageQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductUsagePageVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductUsageVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;

/**
 * 款号和面辅料的只读反查。使用精确主键，关联单按单头去重，数量及金额始终指整单。
 * 每次只加载一个业务页，不把原单、库存批次或底层档案实体直接交给调用者。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductUsageService {
    private static final Map<String,String> DOCUMENT_FIELDS = Map.of(
            "code", "number", "quantity", "totalQuantity", "amount", "totalAmount");
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final OrderReferences references;
    private final ProductItemDao styles;
    private final TradeOrderDao orders;
    private final ProductionBomDao bom;
    private final MaterialPlanService plans;
    private final ProductSkuService skus;
    private final SupplyService supply;
    private final CooperationService cooperation;
    private final StockService stock;
    private final StockReportService reports;
    private final SalesService sales;

    /**
     * 来源款号 -> 独立核对实际目标权限 -> 读取单个使用记录页。
     *
     * @param id 独立款号主键
     * @param q 关联业务及分页
     * @return 已授权的摘要
     */
    public ProductUsagePageVO queryStyle(Long id, ProductUsageQueryDTO q) {
        // 复用订单关联查询，套装内的隐藏子款不能脱离父款使用。
        require(references.items(Set.of(id), false, PRODUCTION_ORDER).containsKey(id));
        return switch (q.getTarget()) {
            case "productionOrder" -> trade(id, q, PRODUCTION_ORDER, null);
            case "supplyBom" -> supply(id, q, SupplyKind.Bom);
            case "cooperationProcess" -> documents(id, q, null);
            case "stockFinished" -> finished(id, q);
            case "salesOrder" -> salesOrders(id, q);
            case "stockSelfin" -> documents(id, q, StockKind.selfin);
            case "stockAllocate" -> documents(id, q, StockKind.allocate);
            case "stockSale" -> documents(id, q, StockKind.sale);
            case "stockSalereturn" -> documents(id, q, StockKind.salereturn);
            case "productBarcode", "productPrice" -> sku(id, q);
            default -> throw unsupported();
        };
    }

    /**
     * 固定来源类别 -> 校验档案范围 -> 按模块白名单分派，拒绝跨档案查询。
     *
     * @param archive 控制器固定的物料档案类型
     * @param id 物料主键
     * @param q 目标资源及分页
     * @return 已授权的使用记录
     */
    public ProductUsagePageVO queryMaterial(MaterialArchive archive, Long id, ProductUsageQueryDTO q) {
        // 面与辅各自限定允许的申购、采购和检验入口。
        var purchase = archive.accessory() ? ACCESSORY_PURCHASE : FABRIC_PURCHASE;
        // 申购按入口对应的同类物料限定，不支持跨类探测。
        var request = archive.accessory() ? ACCESSORY_REQUISITION : FABRIC_REQUISITION;
        // 面料和辅料的独立检验行共享表，但授权分别核验。
        var inspection = archive.accessory() ? SupplyKind.AccessoryQuality : SupplyKind.FabricQuality;
        // 按原历史来源选择逻辑校验，已停用仍能查阅。
        require(references.items(Set.of(id), false, purchase).containsKey(id));
        if (purchase.resource.equals(q.getTarget())) return trade(id, q, purchase, null);
        if (request.resource.equals(q.getTarget())) return trade(id, q, request, null);
        if (inspection.resource.equals(q.getTarget())) return supply(id, q, inspection);
        return switch (q.getTarget()) {
            case "productItem" -> products(id, q);
            case "productionOrder", "materialPlan" -> trade(id, q, PRODUCTION_ORDER, archive);
            default -> throw unsupported();
        };
    }

    /** 复核款号用料查看权 -> 匹配有效快照 -> 分页，未变更的物料也可查。 */
    private ProductUsagePageVO products(Long id, ProductUsageQueryDTO q) {
        if (!granted("product:item:query") || !see("productItem", "materials", "code", "name")) return empty(q);
        // 款号、款名同时可见才返回使用关系，状态另验。
        var columns = new ArrayList<>(List.of("code", "name"));
        if (fields.canView("productItem", "disabledFlag")) columns.add("status");
        // 同料多个规格或多个部位只命中一次，逻辑删除用料不再显示。
        var filter = Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getCode, ProductItemEntity::getName,
                        ProductItemEntity::getDisabledFlag)
                .isNull(ProductItemEntity::getOwnerSetId)
                .exists("SELECT 1 FROM product_item_material m WHERE m.item_id=product_item.id"
                        + " AND m.deleted=0 AND m.material_id={0}", id);
        var headers = q.project(new ProductUsageQueryDTO(), columns, Map.of());
        String statusTerm = removeStatusFilter(headers);
        if (statusTerm != null) {
            var states = List.of(false, true).stream().filter(v -> enabled(v).contains(statusTerm)).toList();
            if (states.isEmpty()) filter.isNull(ProductItemEntity::getId);
            else filter.in(ProductItemEntity::getDisabledFlag, states);
        }
        PageUtil.applyHeaders(headers, filter, Map.of("code", ProductItemEntity::getCode,
                "name", ProductItemEntity::getName, "status", ProductItemEntity::getDisabledFlag))
                .orderByAsc(ProductItemEntity::getCode, ProductItemEntity::getId);
        // 所有组织、本人和关联本人条件在计数前生效。
        var page = styles.selectPage(new Page<>(q.getPageNum(), q.getPageSize()),
                scopes.read(filter, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId));
        return page(q, columns, page.getTotal(), page.getRecords().stream().map(item ->
                row(columns, item.getId(), item.getCode(), item.getName(), null,
                        enabled(item.getDisabledFlag()), null, null, null, null)).toList());
    }

    /** 检查单据权限 -> 按款号查明细或按物料查冻结 BOM -> 计数后仅返回授权摘要。 */
    private ProductUsagePageVO trade(Long id, ProductUsageQueryDTO q, OrderKind kind, MaterialArchive archive) {
        // 生产、采购和申购独立授权，即使底层表相同也不能互借。
        var resource = kind.resource;
        if (!granted("order:" + resource.toLowerCase(Locale.ROOT) + ":query")
                || !see(resource, "orderNo", "lines") || !fields.canView(resource + "Line", "itemId")) return empty(q);
        // 计划只按原单范围，且不得泄露订单金额和数量。
        boolean plan = "materialPlan".equals(q.getTarget());
        // 物料反查会按面辅类型筛订单 BOM，入口本身不能替代该来源字段的查看权。
        if (archive != null && !see("productionOrderBom", "accessoryFlag")) return empty(q);
        // 必须有单号查看权才能展示，不预设其他列。
        var columns = new ArrayList<>(List.of("code"));
        // 单头只查询投影所需列，禁止加载单据全量内容。
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getOrderDate,
                        TradeOrderEntity::getDeliveryDate, TradeOrderEntity::getStatus, TradeOrderEntity::getTotalQty,
                        TradeOrderEntity::getTotalAmount)
                .eq(TradeOrderEntity::getKind, kind.name());
        if (plan) {
            // 计划只关联已审、已财审的生产单，沿用原计划的单头范围和订单授权。
            if (!granted("order:materialplan:query") || !see("materialPlan", "lines", "orderNo")
                    || !see("materialPlanLine", "itemId", "accessoryFlag") || !see(resource, "status")) return empty(q);
            if (see("materialPlan", "deliveryDate") && see(resource, "deliveryDate")) columns.add("date");
            filter.in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED");
        } else {
            if (see(resource, "orderDate")) columns.add("date");
            if (see(resource, "status")) columns.add("status");
            // 不能通过总量和总价反推隐藏的明细单价。
            if (see(resource, "totalQty") && see(resource + "Line", "quantity")) {
                columns.add("quantity");
                if (see(resource, "totalAmount") && see(resource + "Line", "price", "amount")) columns.add("amount");
            }
        }
        var headers = q.project(new ProductUsageQueryDTO(), columns, Map.of());
        var statusTerm = removeStatusFilter(headers);
        if (statusTerm != null) {
            var states = List.of("DRAFT", "APPROVED", "FINANCED", "CLOSED", "CANCELLED").stream()
                    .filter(s -> orderStatus(s, kind).contains(statusTerm)).toList();
            if (states.isEmpty()) filter.isNull(TradeOrderEntity::getId);
            else filter.in(TradeOrderEntity::getStatus, states);
        }
        PageUtil.applyHeaders(headers, filter, Map.of(
                "code", TradeOrderEntity::getOrderNo, "date", plan ? TradeOrderEntity::getDeliveryDate : TradeOrderEntity::getOrderDate,
                "status", TradeOrderEntity::getStatus, "quantity", TradeOrderEntity::getTotalQty, "amount", TradeOrderEntity::getTotalAmount));
        if (archive == null) {
            // 款号查生产单，物料查申购和采购单，均与单头类别条件取交集。
            filter.exists("SELECT 1 FROM trade_order_line d WHERE d.order_id=trade_order.id AND d.deleted=0 AND d.item_id={0}", id);
        } else if (plan) {
            // 只查存在实际计划行的生产单，排除与单内全部 PO、颜色或尺码不匹配的 BOM。
            var ids = plans.usageOrderIds(archive, id);
            if (ids.isEmpty()) return page(q, columns, 0, List.of());
            filter.in(TradeOrderEntity::getId, ids);
        } else {
            // 订单物料与款号主档独立冻结，撤销款号范围后不得透过物料反查其订单。
            var keys = references.productionSourceKeys(true);
            if (!keys.containsAll(List.of("sourceStyle", "productionBom", "bom.itemId", "bom.materialId"))) return empty(q);
            // 只收集冻结用料的原款与单头标识，不读取用量或成本。
            var candidates = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                    .select(ProductionBomEntity::getItemId, ProductionBomEntity::getOrderId)
                    .eq(ProductionBomEntity::getMaterialId, id)
                    .eq(ProductionBomEntity::getAccessoryFlag, archive.accessory()));
            // 批量核验款号范围，排除已删除及套装内部子款。
            var visible = references.sourceStyles(candidates.stream().map(ProductionBomEntity::getItemId)
                    .filter(Objects::nonNull).collect(Collectors.toSet()), false);
            // 同一订单只计一次，后续仍需与原单范围取交集。
            var ids = candidates.stream().filter(v -> visible.containsKey(v.getItemId()))
                    .map(ProductionBomEntity::getOrderId).distinct().toList();
            if (ids.isEmpty()) return page(q, columns, 0, List.of());
            filter.in(TradeOrderEntity::getId, ids);
        }
        // 计划服务使用原始生产范围。普通单据查看可额外命中显式授权的本人关联。
        filter.orderByDesc(TradeOrderEntity::getCreateTime, TradeOrderEntity::getId);
        var page = orders.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), plan
                ? scopes.query(filter, kind.scope, TradeOrderEntity::getDepartmentId)
                : scopes.read(filter, kind.scope, TradeOrderEntity::getDepartmentId));
        return page(q, columns, page.getTotal(), page.getRecords().stream().map(v ->
                row(columns, v.getId(), v.getOrderNo(), null, plan ? v.getDeliveryDate() : v.getOrderDate(),
                        orderStatus(v.getStatus(), kind), v.getTotalQty(), v.getTotalAmount(), null, null)).toList());
    }

    /** 先按摘要的中文状态匹配原值，避免把业务文案当作数据库状态码。 */
    private String removeStatusFilter(ProductUsageQueryDTO headers) {
        if (headers.getHeaderFilters() == null) return null;
        String term = headers.getHeaderFilters().stream().filter(v -> "status".equals(v.getField()))
                .map(v -> v.getValue().trim()).findFirst().orElse(null);
        if (term != null) headers.setHeaderFilters(headers.getHeaderFilters().stream()
                .filter(v -> !"status".equals(v.getField())).toList());
        return term;
    }

    /** 识别加工或库存入口 -> 核验仓库和业务字段 -> 由原服务完成来源可见性裁剪。 */
    private ProductUsagePageVO documents(Long id, ProductUsageQueryDTO q, StockKind kind) {
        // 此处未指定库存单类型时，只能使用外协加工单。
        boolean process = kind == null;
        // 目标固定为外协加工，不混查成品外购。
        var operation = CooperationKind.process;
        if (!granted((process ? operation.permission : kind.permission) + "query")) return empty(q);
        if (!process && !warehouseAccess()) return empty(q);
        // 复用单头、明细和计算列的组合授权，避免自行重算金额。
        Predicate<String> allowed = process
                ? key -> cooperation.authorized(operation, key) : key -> stock.authorized(kind, key);
        if (!allowed.test("styleId") || !allowed.test("number")) return empty(q);
        // 单号可见才可能进入此处，其他列分别核验。
        var columns = new ArrayList<>(List.of("code"));
        if (allowed.test("date")) columns.add("date");
        if (allowed.test("status")) columns.add("status");
        if (allowed.test("totalQuantity") && (process || allowed.test("unit"))) columns.add("quantity");
        if (allowed.test("totalAmount") && (process || kind.priced())) columns.add("amount");
        var query = q.project(new PageParam(), columns, DOCUMENT_FIELDS);
        if (process) {
            // 加工单按款号匹配明细，再按单头范围分页。
            var page = cooperation.styleUsage(id, query);
            return page(q, columns, page.total(), page.list().stream().map(v -> document(q.getTarget(), columns, v.fields())).toList());
        }
        // 库存单的无权批次及上游来源在总数计算前移除。
        var page = stock.styleUsage(kind, id, query);
        return page(q, columns, page.total(), page.list().stream().map(v -> document(q.getTarget(), columns, v.fields())).toList());
    }

    /** 只取单头摘要。明细受限导致的合计缺失不从实体回补。 */
    private ProductUsageVO document(String target, List<String> columns, Map<String, Object> item) {
        // 销售结案、库存关闭区分显示。调整状态只读外协原服务已授权的投影。
        var label = status(item.get("status"));
        if ("salesOrder".equals(target) && "CLOSED".equals(item.get("status"))) label = "已结案";
        if ("cooperationProcess".equals(target) && label != null && "PENDING".equals(item.get("adjustmentStatus"))) {
            label += " 调整待审";
        }
        return row(columns, item.get("id"), item.get("number"), null, item.get("date"),
                label, item.get("totalQuantity"), item.get("totalAmount"), null, null);
    }

    /** 单号和销售明细规格均可见才能查询，合计另验数量、价格和单头汇总字段。 */
    private ProductUsagePageVO salesOrders(Long id, ProductUsageQueryDTO q) {
        if (!granted("sales:order:query") || !sales.authorized("number") || !sales.authorized("skuId")) return empty(q);
        var columns = new ArrayList<>(List.of("code"));
        if (sales.authorized("date")) columns.add("date");
        if (sales.authorized("status")) columns.add("status");
        if (sales.authorized("totalQuantity")) columns.add("quantity");
        if (sales.authorized("totalAmount")) columns.add("amount");
        var page = sales.styleUsage(id, q.project(new SalesQueryDTO(), columns, DOCUMENT_FIELDS));
        return page(q, columns, page.total(), page.list().stream().map(v -> document(q.getTarget(), columns, v.fields())).toList());
    }

    /** 按原台账批次展示实存，未授权颜色、尺码不能从款号回推。 */
    private ProductUsagePageVO finished(Long id, ProductUsageQueryDTO q) {
        var kind = StockReportKind.finished;
        if (!granted(kind.permission + "query") || !warehouseAccess()
                || !see(kind.resource, "itemCode", "itemName", "warehouseName", "batch")) return empty(q);
        var columns = new ArrayList<>(List.of("code", "name"));
        if (see(kind.resource, "balance")) columns.add("quantity");
        if (see(kind.resource, "color") && see("productItem", "colors")) columns.add("color");
        if (see(kind.resource, "size") && see("productItem", "sizes")) columns.add("size");
        var keys = reports.styleUsageColumns();
        for (var key : List.of("brandName", "subItemCode", "subItemName")) {
            if (keys.contains(key) && see(kind.resource, key)) columns.add(key);
        }
        var page = reports.styleUsage(id, q.project(new PageParam(), columns, Map.of(
                "code", "batch", "name", "warehouseName", "quantity", "balance")));
        return page(q, columns, page.total(), page.list().stream().map(v ->
                new ProductUsageVO(v.id, v.batch, v.warehouseName, null, null,
                        columns.contains("quantity") ? text(v.balance) : null, null,
                        columns.contains("color") ? v.color : null,
                        columns.contains("size") ? v.size : null,
                        columns.contains("brandName") ? v.brandName : null,
                        columns.contains("subItemCode") ? v.subItemCode : null,
                        columns.contains("subItemName") ? v.subItemName : null)).toList());
    }

    /** 沿用 BOM 款号授权和每个检验来源的完整授权，不能由检验结果反推无权采购单。 */
    private ProductUsagePageVO supply(Long id, ProductUsageQueryDTO q, SupplyKind k) {
        boolean version = k == SupplyKind.Bom;
        if (!granted(k.permission + "query") || !see(k.resource, "number", version ? "styleId" : "materialId")) {
            return empty(q);
        }
        var columns = new ArrayList<>(List.of("code"));
        if (see(k.resource, "bizDate")) columns.add("date");
        if (see(k.resource, "status")) columns.add("status");
        if (version && see(k.resource, "name")) columns.add("name");
        if (!version && see(k.resource, "quantity")) columns.add("quantity");
        var page = supply.archiveUsage(k, id, q.project(new SupplyQueryDTO(), columns, Map.of(
                "code", "number", "date", "bizDate")));
        // 只对服务已经完成裁剪的投影取固定键，不暴露其他检验数据。
        var rows = ((List<?>) page.get("list")).stream().map(value -> {
            var item = (Map<?, ?>) value;
            return row(columns, item.get("id"), item.get("number"), item.get("name"), item.get("bizDate"),
                    status(item.get("status")), item.get("quantity"), null, null, null);
        }).toList();
        return page(q, columns, ((Number) page.get("total")).longValue(), rows);
    }

    /** 条码和价格共用原款号规格列表，品牌名称保留原服务的品牌记录范围检查。 */
    private ProductUsagePageVO sku(Long id, ProductUsageQueryDTO q) {
        boolean price = "productPrice".equals(q.getTarget());
        var resource = q.getTarget();
        if (!granted(price ? "product:price:query" : "product:barcode:query")
                || !see("productItem", "skus") || !see(resource, "itemId")) return empty(q);
        var columns = new ArrayList<String>();
        if (granted("product:barcode:query") && see(resource, "barcode") && see("productBarcode", "barcode")) {
            columns.add("code");
        }
        if (see(resource, "itemBrandId") && see("productItem", "brands")
                && granted("product:brand:query") && see("productBrand", "name")) columns.add("name");
        if (see(resource, "itemColorId") && see("productItem", "colors")) columns.add("color");
        if (see(resource, "itemSizeId") && see("productItem", "sizes")) columns.add("size");
        if (see(resource, price ? "priceApprovedFlag" : "disabledFlag")) columns.add("status");
        if (price && see(resource, "effectiveFrom")) columns.add("date");
        if (price && see(resource, "outPrice")) columns.add("amount");
        if (columns.isEmpty()) return empty(q);
        // 仅映射当前目标可见的摘要字段，关联款号由来源档案锁定。
        ProductSkuQueryDTO query = price ? new ProductSkuQueryDTO.Price() : new ProductSkuQueryDTO();
        query.setItemId(id);
        q.project(query, columns, Map.of("code", "barcode", "name", "brandName", "color", "colorName",
                "size", "sizeName", "amount", "outPrice", "date", "effectiveFrom",
                "status", price ? "priceApprovedFlag" : "disabledFlag"));
        if (query instanceof ProductSkuQueryDTO.Price prices) {
            var page = skus.queryPrices(prices, false);
            return page(q, columns, page.getTotal(), page.getList().stream().map(v ->
                    row(columns, v.getId(), v.getBarcode(), v.getBrandName(), v.getEffectiveFrom(),
                            Boolean.TRUE.equals(v.getPriceApprovedFlag()) ? "已审核" : "未审核",
                            null, v.getOutPrice(), v.getColorName(), v.getSizeName())).toList());
        }
        var page = skus.queryBarcodes(query, false);
        return page(q, columns, page.getTotal(), page.getList().stream().map(v ->
                row(columns, v.getId(), v.getBarcode(), v.getBrandName(), null, enabled(v.getDisabledFlag()),
                        null, null, v.getColorName(), v.getSizeName())).toList());
    }

    /** 类型异构的摘要列统一从服务端许可清单构建，禁止将被授权列名误当作操作授权。 */
    static ProductUsageVO row(List<String> columns, Object id, Object code, Object name, Object date, Object status,
                              Object quantity, Object amount, Object color, Object size) {
        return new ProductUsageVO(Objects.requireNonNull(id).toString(),
                columns.contains("code") ? text(code) : null,
                columns.contains("name") ? text(name) : null,
                columns.contains("date") ? text(date) : null,
                columns.contains("status") ? text(status) : null,
                columns.contains("quantity") ? text(quantity) : null,
                columns.contains("amount") ? text(amount) : null,
                columns.contains("color") ? text(color) : null,
                columns.contains("size") ? text(size) : null, null, null, null);
    }

    /** 保留十进制精度和前导零，空字段不造默认值。 */
    private static String text(Object value) {
        return value instanceof BigDecimal number ? number.stripTrailingZeros().toPlainString() : Objects.toString(value, null);
    }

    /** 申购单审核后无财审环节，其余单据按原单流程展示。 */
    private String orderStatus(String value, OrderKind kind) {
        return switch (Objects.toString(value, "")) {
            case "DRAFT" -> "待审核";
            case "APPROVED" -> kind.requisition() ? "已审核" : "待财审";
            case "FINANCED" -> "已财审";
            case "CLOSED" -> "已结案";
            case "CANCELLED" -> "已作废";
            default -> null;
        };
    }

    /** 使用原业务枚举含义，隐藏状态不能显示。 */
    private String status(Object value) {
        return switch (Objects.toString(value, "")) {
            case "DRAFT" -> "草稿";
            case "APPROVED" -> "已审核";
            case "POSTED" -> "已过账";
            case "CLOSED" -> "已关闭";
            case "VOID" -> "已作废";
            case "REVERSED" -> "已冲销";
            case "DISABLED" -> "已停用";
            default -> null;
        };
    }

    /** 兼容无状态的历史记录。 */
    private String enabled(Boolean disabled) {
        return disabled == null ? null : disabled ? "停用" : "启用";
    }

    /** 已授权的列与记录使用同一次只读事务计算。 */
    private ProductUsagePageVO page(ProductUsageQueryDTO q, List<String> columns, long total, List<ProductUsageVO> rows) {
        return new ProductUsagePageVO(q.getPageNum().intValue(), q.getPageSize().intValue(), total, rows, columns);
    }

    /** 目标字段未获准时不暴露数量及字段值。 */
    private ProductUsagePageVO empty(ProductUsageQueryDTO q) {
        return page(q, List.of(), 0, List.of());
    }

    /** 复用目标仓库查看条件，具体仓库由原服务控制。 */
    private boolean warehouseAccess() {
        return granted("basic:warehouse:query") && see("basicWarehouse", "code", "name");
    }

    /** 与原业务模块共享当前执行身份的字段权限。 */
    private boolean see(String resource, String... names) {
        for (var key : names) if (!fields.canView(resource, key)) return false;
        return true;
    }

    /** 非管理员只使用当前实际有效的操作权限。 */
    private boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 无权、档案不存在、档案类型错误返回相同消息，不允许探测其他档案。 */
    private static void require(boolean valid) {
        if (!valid) throw new BusinessException(UserErrorCode.NO_PERMISSION, "档案不可见或缺少关联字段权限");
    }

    /** 目标业务必须与服务端档案入口匹配。 */
    private static BusinessException unsupported() {
        return new BusinessException(UserErrorCode.PARAM_ERROR, "该档案不支持此类使用记录");
    }
}
