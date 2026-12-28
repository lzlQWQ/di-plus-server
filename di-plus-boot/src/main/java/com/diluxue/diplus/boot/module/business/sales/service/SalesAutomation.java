package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesProductionVO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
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

    /** 读取当前公司策略 -> 复核转单及来源 -> 在同一审核事务生成下游。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void approved(SalesOrder doc, List<SalesLine> rows) {
        if (policies.get(PRODUCTION)) {
            sales.require("production");
            permit(List.of("number", "date", "dueDate", "customerId", "skuId", "po", "quantity", "price")
                    .stream().allMatch(sales::authorized));
            // 只按授权规格中的真实款号分单，保留重复规格的独立销售行。
            var products = sales.products(rows.stream().map(SalesLine::getSkuId).distinct().sorted().toList(),
                    null, true, true, false).stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId, v -> v));
            permit(rows.stream().allMatch(row -> products.containsKey(row.skuId)));
            PRODUCTION_ORDER.withTarget(() -> {
                requireProduction("add");
                RequestUtil.requireOpenRoute("POST /openapi/order/production-order");
                RequestUtil.requireOpenRoute("GET /openapi/order/production-order/snapshots");
                for (var group : byStyle(rows, products).values()) produce(doc, group, products);
                return null;
            });
        }
        if (policies.get(ALLOCATE)) allocateStock(doc, rows);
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
    private void produce(SalesOrder doc, List<SalesLine> rows, Map<Long, ProductCustomerPriceVO> products) {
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
        input.setOrderDate(doc.date);
        input.setDeliveryDate(doc.dueDate);
        input.setExternalNo(doc.number);
        input.setProductionBom(productionBom(products.get(rows.getFirst().skuId).getItemId()));
        input.setLines(rows.stream().map(row -> {
            var sku = products.get(row.skuId);
            var line = new OrderLineAddDTO();
            line.setItemId(sku.getItemId());
            line.setColor(sku.getColorName());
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
            var link = new SalesProduction();
            link.setId(saved.get(index).getId());
            link.setSalesId(doc.id);
            link.setSalesVersion(doc.version);
            link.setSalesLineId(rows.get(index).id);
            link.setProductionId(target);
            check(links.insert(link) == 1, "转产关联保存失败");
        }
        if (policies.get(APPROVE_PRODUCTION)) {
            requireProduction("approve");
            RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/approve");
            var action = new OrderActionDTO();
            action.setId(target);
            action.setVersion(0);
            trade.transition(action, "approve");
        }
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

    /** 校验销售单来源与生产查看权限 -> 按目标可读范围过滤 -> 只返回授权单号和状态。 */
    @Transactional(readOnly = true)
    public List<SalesProductionVO> trace(Long id) {
        var doc = sales.get(id, false);
        sales.verifySources(doc, sales.children(id), false, false);
        requireProduction("query");
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        permit(sales.authorized("number") && fields.canView("productionOrder", "orderNo")
                && fields.canView("productionOrder", "status"));
        var targets = links.selectList(Wrappers.lambdaQuery(SalesProduction.class).eq(SalesProduction::getSalesId, id))
                .stream().map(SalesProduction::getProductionId).distinct().toList();
        if (targets.isEmpty()) return List.of();
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class).in(TradeOrderEntity::getId, targets)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).orderByDesc(TradeOrderEntity::getId);
        return orders.selectList(scopes.read(q, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)).stream()
                .map(order -> new SalesProductionVO(order.getId(), order.getOrderNo(), order.getStatus())).toList();
    }
}
