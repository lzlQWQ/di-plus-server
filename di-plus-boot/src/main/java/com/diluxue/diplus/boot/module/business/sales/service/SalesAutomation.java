package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesProductionDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesClosingTransferVO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesProductionVO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.PRODUCTION_ORDER;
import static com.diluxue.diplus.boot.module.business.sales.service.SalesPolicies.*;
import static com.diluxue.diplus.boot.module.business.sales.service.SalesService.check;
import static com.diluxue.diplus.boot.module.business.sales.service.SalesService.permit;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.allocate;

/** 销售单头锁内执行，目标始终走原生产、库存服务及权限；不提交独立事务。 */
@Service
@RequiredArgsConstructor
public class SalesAutomation {
    private static final String PRODUCTION_PERMISSION = "order:productionorder:";
    private final AutomationService policies;
    private final SalesService sales;
    private final TradeOrderService trade;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final SalesProductionDao links;
    private final SalesLineDao salesLines;
    private final StockService stock;
    private final StockReferences references;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final Validator validator;
    private final ProductItemMaterialDao materials;

    /** 整单直审前读取公司开关，已提交的订单不受后续切换影响。 */
    public boolean submissionRequired() {
        // 使用自动化中心统一的租户配置和缺省值。
        return policies.get(SUBMIT);
    }

    /** 读取当前公司策略 -> 复核转单及来源 -> 在同一审核事务生成下游。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void approved(SalesOrder doc, List<SalesLine> rows) {
        if (policies.get(PRODUCTION)) {
            sales.require("production");
            // 首批已审款可能已手工转产。按真实销售行一次取回仍有效的关联，作废的目标不占用。
            var occupied = new HashSet<>(salesLines.activeProductionLines(doc.id));
            var remaining = rows.stream().filter(row -> !occupied.contains(row.id)).toList();
            // 手工草稿保持原状态，自动审核仅作用于本次新生单据。配货仍按完整销售订单处理。
            if (!remaining.isEmpty()) generate(doc, remaining, true, null, null);
        }
        if (policies.get(ALLOCATE)) allocateStock(doc, rows);
    }

    /**
     * 明细结案按公司策略处理未发配货。
     * 执行流程：关闭配置时保留配货 -> 启用时核实来源与调入仓 -> 按原配货行生成调拨草稿并记录真实关联。
     * @param targets 通过销售单锁、版本和归属检查的本次明细
     * @throws BusinessException 来源、配货或仓库校验失败时回滚结案
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeAllocations(List<SalesLine> targets) {
        // 未启用时沿用只关行的业务语义，不能因新增下游权限影响历史流程。
        if (!policies.get(CLOSE_TRANSFER)) return;
        sales.requireTransfer();
        // 配货按批次及 PO 执行，不能用隐藏规格或价格推断库存。
        permit(sales.authorized("po"));
        // 仅使用公司配置中的接收仓，不接受明细请求传入目标仓。
        Long warehouse = policies.get(CLOSE_WAREHOUSE);
        check(warehouse != null, "请先配置明细结案调入仓库");
        // 反查只用稳定的销售行标识，所有候选都在目标服务按操作范围再次锁定。
        var selected = targets.stream().map(SalesLine::getId).collect(Collectors.toSet());
        var direct = salesLines.deliveryDocuments(StockKind.sale.name(), selected, List.of());
        var allocations = salesLines.deliveryDocuments(allocate.name(), selected, List.of());
        // 关闭已过账配货的未发部分，不能触动仅同款或同客户的其他来源。
        var transfers = stock.closeSalesAllocations(selected, direct, allocations, warehouse);
        for (var row : targets) {
            // 仅保存本次实际产生的调拨，避免重新打开时撤销手工单。
            row.closeTransferIds = transfers.get(row.id);
        }
    }

    /**
     * 恢复已关闭的销售明细时按原关联恢复配货。
     * 执行流程：读取本次所选行原关联 -> 不受公司开关后续变化影响 -> 校验并撤销原调拨草稿。
     * @param links 服务端读取的调拨主键及共同占用该调拨的销售明细
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void restoreAllocations(Map<Long, Set<Long>> links) {
        // 恢复会占用原销售额度，原销售转单、来源和配货操作权需重新验证。
        sales.requireTransfer();
        permit(sales.authorized("po"));
        // 原调拨如果已由人工处理，库存侧拦截并回滚本次恢复。
        stock.restoreSalesAllocations(links);
    }

    /** 手工或生产通知转产。先锁定授权销售订单，精确校验关联行及占用，始终只生成草稿。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Long> produceSelected(Long salesId, Integer version, List<Long> lineIds) {
        return produceSelected(salesId, version, lineIds, null, null);
    }

    /**
     * 生产通知选定一组销售行，可在转产时显式指定加工厂、生产周期方案。
     * 行归属、可下达数量和厂商、周期授权均在事务内复核。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Long> produceSelected(Long salesId, Integer version, List<Long> lineIds, Long factoryId, Long periodId) {
        sales.require("produce");
        permit(sales.authorized("lineClosed"));
        var doc = sales.lockApproved(salesId, version);
        check(lineIds != null && !lineIds.isEmpty() && lineIds.size() <= 500, "请选择销售明细");
        var rows = SalesService.selection(doc.lines, lineIds, null);
        return produceLocked(doc, rows, factoryId, periodId);
    }

    /**
     * 同一销售头锁下复核完整目标集合，记录销售版本后按款生成草稿。调用方负责验证业务状态和来源归属。
     *
     * @param doc 本次已锁定的销售订单
     * @param rows 已按目标款或生产通知范围核验的销售行
     * @param factoryId 生产通知指定的加工厂，手工下达为空
     * @param periodId 生产通知指定的周期方案，手工下达为空
     * @return 新建生产草稿主键
     * @throws BusinessException 任一行已关闭、重复下达或目标创建失败时整批回滚
     */
    @Transactional(propagation = Propagation.MANDATORY)
    List<Long> produceLocked(SalesOrder doc, List<SalesLine> rows, Long factoryId, Long periodId) {
        var keys = rows.stream().map(SalesLine::getId).toList();
        check(!keys.isEmpty() && rows.stream().noneMatch(row -> Boolean.TRUE.equals(row.lineClosed)), "销售明细已关闭");
        check(!salesLines.hasProduction(doc.id, keys), "所选销售明细已转生产，请勿重复下达");
        sales.recordProduction(doc, false);
        return generate(doc, rows, false, factoryId, periodId);
    }

    /** 校验通知持有的销售转产关联，按目标主键顺序逐单作废草稿。原关联保留备查。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reverseSelected(Long salesId, List<Long> productionIds) {
        sales.require("produce");
        requireProduction("cancel");
        RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/cancel");
        permit(fields.canView("productionOrder", "status"));
        var doc = sales.lockApproved(salesId, null);
        check(productionIds != null && !productionIds.isEmpty() && productionIds.size() <= 500, "缺少生产通知目标");
        var keys = productionIds.stream().distinct().sorted().toList();
        var linked = links.selectList(Wrappers.lambdaQuery(SalesProduction.class)
                .eq(SalesProduction::getSalesId, salesId).in(SalesProduction::getProductionId, keys));
        check(keys.size() == productionIds.size() && linked.stream().map(SalesProduction::getProductionId)
                .distinct().count() == keys.size(), "通知目标与销售转产关系不符");
        PRODUCTION_ORDER.withTarget(() -> {
            for (var key : keys) {
                var query = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getId, key)
                        .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name());
                // 仅在生产订单写入范围内锁定目标，撤回时以锁内的状态和版本为准。
                var row = orders.selectOne(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)
                        .last("FOR UPDATE"));
                check(row != null && "DRAFT".equals(row.getStatus()), "仅可撤销本人操作范围内的生产草稿");
                var action = new OrderActionDTO();
                action.setId(key);
                action.setVersion(row.getVersion());
                trade.transition(action, "cancel");
            }
            return null;
        });
        sales.recordProduction(doc, true);
    }

    /** 只按来源真实款主键生成，自动审单权限不能被手工或通知转产复用。 */
    private List<Long> generate(SalesOrder doc, List<SalesLine> rows, boolean automatic,
                                Long factoryId, Long periodId) {
        permit(List.of("number", "date", "dueDate", "customerId", "skuId", "po", "quantity", "price")
                .stream().allMatch(sales::authorized));
        var products = sales.products(rows.stream().map(SalesLine::getSkuId).distinct().sorted().toList(),
                null, true, true, false).stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId, v -> v));
        permit(rows.stream().allMatch(row -> products.containsKey(row.skuId)));
        var result = new ArrayList<Long>();
        PRODUCTION_ORDER.withTarget(() -> {
            requireProduction("add");
            RequestUtil.requireOpenRoute("POST /openapi/order/production-order");
            RequestUtil.requireOpenRoute("GET /openapi/order/production-order/snapshots");
            // 只在经办人确实指定时核对可写权；传统整单和销售审核自动转产不新增必填字段。
            if (factoryId != null) {
                fields.requireEdit("productionOrderCreate", "factoryId");
                permit(fields.canView("productionOrder", "factoryId") && sales.granted("partner:factory:query")
                        && fields.canView("partnerFactory", "code") && fields.canView("partnerFactory", "name"));
            }
            if (periodId != null) {
                fields.requireEdit("productionOrderCreate", "periodName");
                permit(fields.canView("productionOrder", "periodName") && sales.granted("order:productionorder:apsSelect")
                        && sales.granted("aps:period:query") && sales.granted("aps:workflow:query") && fields.canView("apsPeriod", "name"));
            }
            for (var group : byStyle(rows, products).values()) {
                result.add(produce(doc, group, products, automatic, factoryId, periodId));
            }
            return null;
        });
        return result;
    }

    /** 按款主键稳定分组 -> 组内保持销售行顺序以建立一对一映射。 */
    static Map<Long, List<SalesLine>> byStyle(List<SalesLine> rows, Map<Long, ProductCustomerPriceVO> products) {
        return rows.stream().collect(Collectors.groupingBy(row -> products.get(row.skuId).getItemId(),
                TreeMap::new, Collectors.toList()));
    }

    /** 查询权与动作权均必备，不能仅凭销售审核权代替。 */
    private void requireProduction(String action) {
        permit(sales.granted(PRODUCTION_PERMISSION + "query") && sales.granted(PRODUCTION_PERMISSION + action));
    }

    /**
     * 已授权并锁定的款号 -> 核对原用料与可用快照逐行一致 -> 验证来源及写入列。
     * 手工预填会略过停用和无权查看的物料，自动转产遇到这类缺行须整单失败。
     */
    List<ProductionBomAddDTO> productionBom(Long itemId) {
        permit(sales.granted("product:item:query") && fields.canView("productItem", "materials"));
        var original = materials.selectList(Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
                .select(ProductItemMaterialEntity::getMaterialId, ProductItemMaterialEntity::getQuantity)
                .eq(ProductItemMaterialEntity::getItemId, itemId)
                .orderByAsc(ProductItemMaterialEntity::getSortOrder).last("FOR SHARE"));
        if (original.isEmpty()) return null;
        permit(fields.canView("productionOrder", "productionBom"));
        fields.requireEdit("productionOrderCreate", "productionBom");
        var visible = trade.productionSnapshots(itemId).getProductionBom();
        check(visible != null && visible.size() == original.size(), "款号用料不完整，请核对物料状态及权限");
        var rows = new ArrayList<ProductionBomAddDTO>();
        for (int i = 0; i < original.size(); i++) {
            var source = original.get(i);
            var line = visible.get(i);
            check(itemId.equals(line.getItemId()) && Objects.equals(source.getMaterialId(), line.getMaterialId())
                    && source.getQuantity() != null && source.getQuantity().signum() > 0
                    && line.getQuantity() != null && source.getQuantity().compareTo(line.getQuantity()) == 0,
                    "款号用料缺少有效单耗或来源已变化");
            var archive = MaterialArchive.of(line.getAccessoryFlag());
            permit(sales.granted(archive.permission + "query")
                    && List.of("code", "name", "specifications", "colors", "purchasePrice", "processUnitId")
                    .stream().allMatch(key -> fields.canView(archive.resource, key)));
            var value = BeanUtil.copy(line, ProductionBomAddDTO.class);
            // 只映射标准用料列，不能按同名代码跨资源搬运动态列。
            value.setRowExtensions(null);
            var properties = new BeanWrapperImpl(value);
            for (String key : List.of("itemId", "materialId", "usageName", "specName", "colorNumber",
                    "styleColor", "styleSize", "unitName", "quantity", "lossRate", "price", "remark")) {
                if (properties.getPropertyValue(key) == null) continue;
                permit(fields.canView("productionOrderBom", key));
                fields.requireEdit("productionOrderBomCreate", key);
            }
            rows.add(value);
        }
        return rows;
    }

    /** 显式检查全部映射列 -> 生产服务创建草稿 -> 持久化真实行键 -> 独立审核。 */
    private Long produce(SalesOrder doc, List<SalesLine> rows, Map<Long, ProductCustomerPriceVO> products,
                         boolean automatic, Long factoryId, Long periodId) {
        for (var key : List.of("orderDate", "deliveryDate", "partyId", "externalNo", "lines")) {
            fields.requireEdit("productionOrderCreate", key);
            permit(fields.canView("productionOrder", key));
        }
        for (var key : List.of("itemId", "color", "sizeName", "po", "quantity", "price")) {
            fields.requireEdit("productionOrderLineCreate", key);
            permit(fields.canView("productionOrderLine", key));
        }
        var input = new TradeOrderAddDTO();
        input.setPartyId(doc.customerId);
        input.setFactoryId(factoryId);
        input.setPeriodId(periodId);
        input.setOrderDate(doc.date);
        input.setDeliveryDate(doc.dueDate);
        input.setExternalNo(doc.number);
        input.setProductionBom(productionBom(products.get(rows.getFirst().skuId).getItemId()));
        boolean copyDate = fields.canView("productionOrderLine", "dueDate")
                && fields.canEdit("productionOrderLineCreate", "dueDate");
        boolean copyCode = fields.canView("productionOrderLine", "colorCode")
                && fields.canEdit("productionOrderLineCreate", "colorCode");
        input.setLines(rows.stream().map(row -> {
            var sku = products.get(row.skuId);
            var line = new OrderLineAddDTO();
            line.setItemId(sku.getItemId());
            line.setColor(sku.getColorName());
            // 销售单只有表头交期；来源色号直接取锁内有效 SKU 的款色编码。
            if (copyDate) line.setDueDate(doc.dueDate);
            if (copyCode) line.setColorCode(sku.getSourceColorCode());
            line.setSizeName(sku.getSizeName());
            line.setPo(row.po);
            line.setQuantity(row.quantity);
            line.setPrice(row.price);
            return line;
        }).toList());
        check(validator.validate(input).isEmpty(), "销售单数据不满足生产订单的长度或精度要求");
        Long target = Long.valueOf(trade.create(input));
        var saved = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .eq(OrderLineEntity::getOrderId, target).orderByAsc(OrderLineEntity::getPositionNo));
        check(saved.size() == rows.size(), "生产明细数量不一致");
        for (int index = 0; index < rows.size(); index++) {
            var line = saved.get(index);
            // 只在目标行键、归属、行序及原授权值都吻合时建立两端关系。
            verifyProductionLine(target, index + 1, input.getLines().get(index), line);
            var link = new SalesProduction();
            link.setId(line.getId());
            link.setSalesId(doc.id);
            link.setSalesVersion(doc.version);
            link.setSalesLineId(rows.get(index).id);
            link.setProductionId(target);
            check(links.insert(link) == 1, "转产关联保存失败");
        }
        if (automatic && policies.get(APPROVE_PRODUCTION)) {
            requireProduction("approve");
            RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/approve");
            var action = new OrderActionDTO();
            action.setId(target);
            action.setVersion(0);
            trade.transition(action, "approve");
        }
        return target;
    }

    /** 即使同款同色同码，也不得把不同 PO 或交期的销售行静默串到别的生产行。 */
    static void verifyProductionLine(Long orderId, int position, OrderLineAddDTO source, OrderLineEntity saved) {
        check(saved.getId() != null && orderId.equals(saved.getOrderId()) && Objects.equals(saved.getPositionNo(), position)
                && Objects.equals(source.getItemId(), saved.getItemId()) && Objects.equals(source.getPo(), saved.getPo())
                && Objects.equals(source.getColor(), saved.getColor()) && Objects.equals(source.getColorCode(), saved.getColorCode())
                && Objects.equals(source.getSizeName(), saved.getSizeName()) && Objects.equals(source.getDueDate(), saved.getDueDate())
                && source.getQuantity() != null && saved.getQuantity() != null && source.getQuantity().compareTo(saved.getQuantity()) == 0,
                "生产明细与来源销售行不一致，请核对款色、尺码、PO、交期及数量");
    }

    /** 锁定目标仓 -> 取可见的完整候选集 -> 复用配货单保存及独立流转。 */
    private void allocateStock(SalesOrder doc, List<SalesLine> rows) {
        sales.require("autoAllocate");
        sales.requireTransfer();
        permit(sales.authorized("po") && sales.authorized("date"));
        stock.require(allocate, "add");
        stock.require(allocate, "transfer");
        RequestUtil.requireOpenRoute("POST /openapi/stock/allocate");
        for (var key : List.of("warehouseId", "salesLineId", "skuId", "po", "lotId", "quantity", "available")) {
            permit(stock.authorized(allocate, key));
        }
        permit(fields.canView("stockFinished", "po") && fields.canView("stockFinished", "available"));
        Long warehouse = policies.get(WAREHOUSE);
        check(warehouse != null, "请先配置销售自动配货仓库");
        var input = new StockUpdateDTO();
        input.put("date", doc.date.toString());
        input.put("warehouseId", warehouse.toString());
        input.put("customerId", doc.customerId.toString());
        input.setLines(distribute(rows, references.allocationLots(warehouse)));
        if (input.getLines().isEmpty()) return;
        check(validator.validate(input).isEmpty(), "自动配货超过单据允许行数，请分单处理");
        Long target = Long.valueOf(stock.save(allocate, input, true));
        if (policies.get(APPROVE_ALLOCATION)) {
            RequestUtil.requireOpenRoute("POST /openapi/stock/allocate/transitions/approve");
            stock.transition(allocate, "approve", new StockUpdateDTO.Transition(target, 0));
            if (policies.get(POST_ALLOCATION)) {
                RequestUtil.requireOpenRoute("POST /openapi/stock/allocate/transitions/post");
                stock.transition(allocate, "post", new StockUpdateDTO.Transition(target, 1));
            }
        }
    }

    /** 有 PO 的订单行优先匹配 -> 批次按主键依次扣减 -> 同仓同规格共享余额，保留未配余量。 */
    static List<StockUpdateDTO.Item> distribute(List<SalesLine> rows, List<Map<String, Object>> candidates) {
        var lots = candidates.stream().filter(lot -> lot.get("skuId") != null && lot.get("available") != null)
                .sorted(Comparator.comparingLong(lot -> Long.parseLong(lot.get("value").toString())))
                .collect(Collectors.groupingBy(lot -> lot.get("skuId").toString()));
        var remaining = new HashMap<String, BigDecimal>();
        var result = new ArrayList<StockUpdateDTO.Item>();
        for (var row : rows.stream().sorted(Comparator.comparing((SalesLine line) -> line.po == null)).toList()) {
            var needed = row.quantity;
            for (var lot : lots.getOrDefault(row.skuId.toString(), List.of())) {
                if (row.po != null && !row.po.equals(lot.get("po"))) continue;
                var id = lot.get("value").toString();
                var free = remaining.computeIfAbsent(id, key -> new BigDecimal(lot.get("available").toString()));
                if (free.signum() <= 0) continue;
                var amount = needed.min(free);
                var item = new StockUpdateDTO.Item();
                item.put("lotId", id);
                item.put("salesLineId", row.id.toString());
                item.put("quantity", amount.toPlainString());
                result.add(item);
                remaining.put(id, free.subtract(amount));
                needed = needed.subtract(amount);
                if (needed.signum() == 0) break;
            }
        }
        return result;
    }

    /** 已审销售调整 -> 锁定唯一有效生产来源 -> 复核生产授权并调用原金额、下游及版本校验。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void synchronize(SalesOrder doc, SalesLine row, boolean quantity) {
        if (!policies.get(quantity ? SYNC_QTY : SYNC_PRICE)) return;
        var link = salesLines.activeProduction(doc.id, row.id);
        if (link == null) return;
        sales.require("production");
        requireProduction("update");
        RequestUtil.requireOpenRoute("PUT /openapi/order/production-order");
        PRODUCTION_ORDER.withTarget(() -> {
            var q = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getId, link.getProductionId())
                    .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name());
            var order = orders.selectOne(scopes.query(q, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId));
            permit(order != null && fields.canView("productionOrder", "status"));
            if ("APPROVED".equals(order.getStatus())) {
                check(policies.get(SYNC_APPROVED), "未启用已审核生产单同步，请先办理生产单反审核");
                requireProduction("adjust");
                requireProduction("acceptadjustment");
                RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/adjustments");
                RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/adjustments/accept");
            }
            var action = new OrderActionDTO();
            action.setId(order.getId());
            action.setVersion(order.getVersion());
            trade.synchronizeSale(action, link.getId(), quantity ? row.quantity : row.price, quantity);
            return null;
        });
    }

    /**
     * 复核销售原单与明细 -> 汇总本次关闭保存的关联 -> 交由库存侧按原单权限逐组核对。
     * @param id 当前销售订单主键
     * @return 调拨及同张配货的全部销售明细主键，不暗示拥有恢复权限
     */
    @Transactional(readOnly = true)
    public List<SalesClosingTransferVO> closingTransfers(Long id) {
        sales.require("delivery");
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/{id}");
        permit(List.of("number", "status", "customerId", "lines", "lineClosed", "quantity", "skuId", "po", "used", "available")
                .stream().allMatch(sales::authorized));
        var doc = sales.get(id, false);
        var rows = sales.children(id);
        sales.verifySources(doc, rows, false, false);
        // 不按公司当前开关、款号或客户倒推历史关闭。无关联时仍要验证库存查看权限。
        var links = new LinkedHashMap<Long, Map<Long, StockService.ClosingSource>>();
        var invalid = new HashSet<Long>();
        for (var row : rows) {
            if (row.closeTransferIds == null) continue;
            for (var key : row.closeTransferIds) {
                // 已恢复、跨单或同一行重复存档的键均不可拼成看似完整的组。
                if (key == null || key <= 0) continue;
                if (!Boolean.TRUE.equals(row.lineClosed) || !id.equals(row.orderId) || row.id == null
                        || row.skuId == null || links.computeIfAbsent(key, ignored -> new LinkedHashMap<>())
                        .putIfAbsent(row.id, new StockService.ClosingSource(row.skuId, row.po)) != null) {
                    invalid.add(key);
                }
            }
        }
        invalid.forEach(links::remove);
        return stock.salesClosingTransfers(doc.customerId, doc.version, links);
    }

    /** 已授权的销售行依次追溯配货、直接或承接销售、客户退货。任一阶段失权不沿其继续下钻。 */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> delivery(Long id) {
        sales.require("delivery");
        permit(List.of("number", "status", "quantity", "skuId", "customerId").stream().allMatch(sales::authorized));
        var doc = sales.get(id, false);
        var rows = sales.children(id);
        sales.verifySources(doc, rows, false, false);
        var salesIds = rows.stream().map(SalesLine::getId).collect(Collectors.toSet());
        var result = new ArrayList<Map<String, Object>>();
        var allocations = movement(allocate, salesIds, Map.of(), result);
        var shipments = movement(StockKind.sale, salesIds, allocations, result);
        movement(StockKind.salereturn, Set.of(), shipments, result);
        return result;
    }

    /** 查询候选后重新套用库存部门、人员、仓库及字段授权。只返回当前阶段已核实的原行映射。 */
    private Map<Long, Long> movement(StockKind kind, Set<Long> direct, Map<Long, Long> sources,
                                    List<Map<String, Object>> target) {
        if (!sales.granted(kind.permission + "query") || direct.isEmpty() && sources.isEmpty()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/stock/" + kind.name() + "/{id}");
        if (!List.of("number", "status", "lines", "warehouseId", "quantity").stream().allMatch(key -> stock.authorized(kind, key))) {
            return Map.of();
        }
        // 一次最多取二十张可见单据进入原库存投影，避免按销售明细逐行查询。
        var result = new LinkedHashMap<Long, Long>();
        var ids = salesLines.deliveryDocuments(kind.name(), direct, sources.keySet());
        // 仓库仅供管理端定位扩展；不得把管理员代办的开放请求视为管理端。
        boolean admin = RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
        for (int from = 0; from < ids.size(); from += 20) {
            for (var doc : stock.salesTrace(kind, ids.subList(from, Math.min(from + 20, ids.size())))) {
                var header = doc.fields();
                if (!header.containsKey("warehouseName") || !header.containsKey("number")
                        || !(header.get("lines") instanceof List<?> items)) continue;
                for (var item : items) {
                    if (!(item instanceof Map<?, ?> row) || row.get("quantity") == null) continue;
                    Long source = null;
                    if (row.get("salesLineId") != null) {
                        Long key = Long.valueOf(row.get("salesLineId").toString());
                        if (direct.contains(key)) source = key;
                    } else if (row.get("sourceLineId") != null) {
                        source = sources.get(Long.valueOf(row.get("sourceLineId").toString()));
                    }
                    if (source == null) continue;
                    var entry = new LinkedHashMap<String, Object>();
                    entry.put("id", row.get("id"));
                    entry.put("documentId", header.get("id"));
                    entry.put("kind", kind.name());
                    entry.put("salesLineId", source.toString());
                    // 只使用经库存单据范围、仓库范围和来源字段授权后的同一组键与名称。
                    if (admin && header.get("warehouseName") instanceof String name && !name.isBlank()
                            && header.get("warehouseId") instanceof String warehouseId && !warehouseId.isBlank()) {
                        entry.put("warehouseId", warehouseId);
                    }
                    entry.put("quantity", row.get("quantity"));
                    for (var key : List.of("number", "status", "warehouseName", "date")) {
                        if (header.containsKey(key)) entry.put(key, header.get(key));
                    }
                    result.put(Long.valueOf(row.get("id").toString()), source);
                    target.add(entry);
                }
            }
        }
        return result;
    }

    /** 校验销售单来源与生产查看权限 -> 按目标可读范围过滤 -> 只返回授权单号和状态。 */
    @Transactional(readOnly = true)
    public List<SalesProductionVO> trace(Long id) {
        var doc = sales.get(id, false);
        var children = sales.children(id);
        sales.verifySources(doc, children, false, false);
        requireProduction("query");
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        permit(sales.authorized("number") && fields.canView("productionOrder", "orderNo")
                && fields.canView("productionOrder", "status"));
        var relations = links.selectList(Wrappers.lambdaQuery(SalesProduction.class).eq(SalesProduction::getSalesId, id));
        var targets = relations.stream().map(SalesProduction::getProductionId).distinct().toList();
        if (targets.isEmpty()) return List.of();
        // 历史作废单可能关联已删除的销售行；保留原单追溯但不展示失效行键。
        var current = children.stream().map(SalesLine::getId).collect(Collectors.toSet());
        Map<Long, List<String>> groups = fields.canView("productionOrder", "lines")
                ? relations.stream().filter(link -> current.contains(link.getSalesLineId()))
                .collect(Collectors.groupingBy(SalesProduction::getProductionId,
                        Collectors.mapping(link -> link.getSalesLineId().toString(), Collectors.toList())))
                : Map.of();
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class).in(TradeOrderEntity::getId, targets)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).orderByDesc(TradeOrderEntity::getId);
        return orders.selectList(scopes.read(q, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)).stream()
                .map(order -> new SalesProductionVO(order.getId(), order.getOrderNo(), order.getStatus(),
                        groups.getOrDefault(order.getId(), List.of()))).toList();
    }

    /**
     * 执行流程：从当前事务的公司配置读取授信开关 -> 未配置时沿用默认关闭值。
     * @return 本次审批或调整是否启用授信校验
     */
    public boolean creditControlled() {
        // 仅使用本模块登记的布尔策略，不采信单据参数。
        return policies.get(CREDIT);
    }
}
