package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.service.PricingPolicies;
import com.diluxue.diplus.boot.module.business.material.pricing.service.PricingWorkflowService;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import static com.diluxue.diplus.boot.module.business.order.service.impl.DemandLedger.allowed;
import static com.diluxue.diplus.boot.module.business.order.service.impl.PurchaseAutomation.prefix;
import static java.math.BigDecimal.ZERO;

/** 面辅采购审核、撤审、审核后拒绝共用的价格上限和余料结案规则。 */
@Service
@RequiredArgsConstructor
public class PurchaseReview {
    @Resource
    private PricingWorkflowService pricingWorkflow;
    private final AutomationService settings;
    private final FieldAccess fields;
    private final OrderReferences refs;
    private final DemandLedger ledger;
    private final ObjectProvider<MaterialPlanService> plans;
    private final ObjectProvider<StockReferences> stock;
    private final OrderLineDao lines;
    private final ProductionBomDao bom;
    private final MaterialItemDao materials;
    private final SampleDocumentDao quotes;
    private final SampleLineDao prices;
    private final DataScopeOperations scopes;
    private final AuditEventPublisher publisher;

    /** 读取公司节点要求 -> 原审批队列保留可直接审核的草稿，强制提交时仅看已提交采购。 */
    boolean requiresSubmit() {
        return settings.get(PurchasePolicies.SUBMIT);
    }

    /**
     * 执行流程：复核节点与公司要求 -> 核实已签批状态和字段可见性 -> 设置独立时间。
     * @param order 已按主表权限和版本核对的单据
     * @param action 控制器绑定的动作
     */
    void stage(TradeOrderEntity order, String action) {
        // 停用配置不取消已签批的保护，撤销不依赖原开关。
        switch (action) {
            case "submit" -> check(requiresSubmit(), "公司未启用采购提交");
            case "approve" -> check(!requiresSubmit() || "SUBMITTED".equals(order.getStatus()), "请先提交采购单");
            case "recheck", "unrecheck" -> {
                // 撤销必须已签批，复审要求公司启用且当前尚未签批。
                boolean reverse = "unrecheck".equals(action);
                check(fields.canView("fabricPurchase", "recheckedAt")
                        && reverse == (order.getRecheckedAt() != null) && (reverse || settings.get(PurchasePolicies.RECHECK)),
                        "请核对采购复审开关、复审时间查看权和当前状态");
                order.setRecheckedAt(reverse ? null : DateUtil.now());
            }
            case "factoryFinance", "unfactoryFinance" -> {
                // 工厂财审与采购复审相互独立，均不能在最终财审后更改。
                boolean reverse = "unfactoryFinance".equals(action);
                check(fields.canView("fabricPurchase", "factoryFinancedAt")
                        && reverse == (order.getFactoryFinancedAt() != null) && (reverse || settings.get(PurchasePolicies.FACTORY)),
                        "请核对工厂财审开关、工厂财审时间查看权和当前状态");
                order.setFactoryFinancedAt(reverse ? null : DateUtil.now());
            }
            case "finance" -> {
                // 两个启用的节点须全部完成，不能代替原单独立财审。
                check(!settings.get(PurchasePolicies.RECHECK) || order.getRecheckedAt() != null, "请先复审采购单");
                check(!settings.get(PurchasePolicies.FACTORY) || order.getFactoryFinancedAt() != null, "请先办理工厂财审");
            }
            case "unapprove", "reject", "reprice" -> check(order.getRecheckedAt() == null && order.getFactoryFinancedAt() == null,
                    "请先撤销采购复审及工厂财审");
            default -> { /* 其余状态仍走既有结案、作废与恢复校验。 */ }
        }
    }

    /** 保存勾选时复核公司策略和独立功能权。关闭公司策略后仍可清除勾选。 */
    void requireOddments(TradeOrderEntity order) {
        check(allowed(prefix(current()) + "autoClose") && fields.canView("fabricPurchase", "autoCloseOddments"),
                "缺少结案采购余料权限");
        check(!Boolean.TRUE.equals(order.getAutoCloseOddments()) || settings.get(PurchasePolicies.ODDMENTS),
                "请先启用按采购单结案余料");
    }

    /**
     * 采购头条件更新成功 → 复核本次实际需要的权限 → 检查价格 → 锁来源结案或恢复。
     * @param order 采购单
     * @param details 采购明细
     * @param approving 本次为审核，撤审和审核后拒绝均为 false
     */
    void afterTransition(TradeOrderEntity order, List<OrderLineEntity> details, boolean approving) {
        // 原审核与撤审是唯一可以结案及恢复来源余量的入口。
        validate(order, details, approving, true);
        // 仅审核时读公司开关。反审和审后拒绝须按原单的真实衍生关系撤销，不受后来关闭开关影响。
        if (approving) {
            if (settings.get(PricingPolicies.IMPORT_PURCHASE)) pricingWorkflow.fromPurchase(order, details);
        } else {
            pricingWorkflow.revokePurchase(order);
        }
    }

    /**
     * 幂等预检。执行流程：检查采购与供应商范围 -> 检查明细、仓库和价格 -> 仅在原审核流转处理尾数。
     * @param order 已核对访问范围的采购单
     * @param details 真实采购明细
     * @param approving 正向核验
     * @param settle 由原审核或撤审变更尾数
     */
    void validate(TradeOrderEntity order, List<OrderLineEntity> details, boolean approving, boolean settle) {
        // 从数据库取真实来源，防止只传价格绕过原供应商范围。
        if (!settle) {
            refs.requireParty(order.getPartyId());
            ledger.checkPurchaseSources(details);
        }
        // 普审和调价均按持久化生产单键核权。旧关联没有 BOM 键也不能因限价关闭而跳过。
        lockProductionSources(details, approving);
        var direct = details.stream().filter(d -> d.getRequisitionLineId() == null && d.getSourceBomId() != null
                && d.getSourceOrderId() != null && d.getDemandShares() != null).toList();
        var requests = details.stream().map(OrderLineEntity::getRequisitionLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        var manual = Boolean.TRUE.equals(order.getAutoCloseOddments());
        var threshold = settle && approving && !direct.isEmpty() ? settings.get(PurchasePolicies.REMAIN) : ZERO;
        var mode = approving ? settings.get(PurchasePolicies.PRICE) : "0";
        var quote = approving && settings.get(PurchasePolicies.QUOTE);
        boolean close = settle && (approving ? manual || threshold.signum() > 0 : ownsClosure(order.getId(), direct, requests));
        if (settle && !close && !quote && "0".equals(mode)) return;
        check(allowed(prefix(current()) + "query") && fields.canView("fabricPurchase", "lines")
                && fields.canView("fabricPurchase", "warehouse") && fields.canView("fabricPurchaseLine", "itemId"),
                "缺少采购单查询、仓库或明细查看权限");
        // 撤销时仍需仓库范围，不把原仓后续停用当成禁止释放既有尾数的理由。
        stock.getObject().requirePurchaseWarehouse(order.getWarehouse(), approving);
        var itemIds = details.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        check(refs.items(itemIds, approving).size() == itemIds.size(), "存在不可见的采购物料");
        if (close) {
            check(allowed(prefix(current()) + "autoClose") && fields.canView("fabricPurchaseLine", "quantity"),
                    "请授予结案采购余料操作及数量查看权限");
            if (approving && manual) {
                requireOddments(order);
                check(!requests.isEmpty() || !direct.isEmpty(), "当前单据没有可结案的来源申购或订单用料");
            }
        }
        if ("2".equals(mode) || "1".equals(mode) || quote) {
            check(fields.canView("fabricPurchaseLine", "price"), "缺少采购单价查看权限");
            if ("2".equals(mode)) costLimit(details);
        }
        // 只有生产订单来源参与订单价和报价比较，不能用自由录入的款号文本定位价格。
        var linked = details.stream().filter(d -> d.getSourceOrderId() != null && d.getSourceBomId() != null).toList();
        boolean compare = !linked.isEmpty() && (quote || "1".equals(mode));
        if (compare || close && !direct.isEmpty() || !settle && !linked.isEmpty()) {
            var needed = compare || !settle ? linked : direct;
            var selected = lockBom(needed);
            if (compare && "1".equals(mode)) {
                check(fields.canView("productionOrderBom", "price"), "缺少订单用料单价查看权限");
                for (var line : linked) check(!exceeds(line.getPrice(), selected.get(line.getSourceBomId()).getPrice()),
                        "采购单价超过订单用料单价");
            }
            if (compare && quote) quoteLimit(order, linked, selected);
            if (close && !direct.isEmpty()) closeBom(order.getId(), direct, selected, approving, manual, threshold);
        }
        if (close && manual && !requests.isEmpty()) closeRequests(order.getId(), requests, approving);
    }

    /** 正数才是有效的用料或物料档案上限。 */
    static boolean exceeds(BigDecimal price, BigDecimal limit) {
        return price != null && limit != null && limit.signum() > 0 && price.compareTo(limit) > 0;
    }

    /** 旧关联与完整 BOM 关联按生产单键一起锁定，纯手填单号不匹配任何来源。 */
    void lockProductionSources(List<OrderLineEntity> rows, boolean approving) {
        var orders = rows.stream().map(OrderLineEntity::getSourceOrderId).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        if (orders.isEmpty()) return;
        check(allowed("order:productionorder:query") && fields.canView("productionOrder", "status")
                && refs.productionSourceKeys().contains("productionNo"), "缺少生产订单来源权限");
        for (var source : ledger.lockHeaders(orders, PRODUCTION_ORDER)) {
            if (approving) check(Set.of("APPROVED","FINANCED").contains(source.getStatus())
                    && !"PENDING".equals(source.getAdjustmentStatus()), "请核对生产单审核及调整状态");
        }
    }

    /** 只匹配带有稳定 BOM 行键的生产来源，不按同名物料推断旧关联的定价或额度。 */
    private Map<Long, ProductionBomEntity> lockBom(List<OrderLineEntity> rows) {
        check(refs.productionSourceKeys().containsAll(List.of("productionBom", "bom.materialId")), "缺少生产订单用料来源权限");
        var orders = rows.stream().map(OrderLineEntity::getSourceOrderId).collect(Collectors.toSet());
        var ids = rows.stream().map(OrderLineEntity::getSourceBomId).collect(Collectors.toSet());
        var result = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .in(ProductionBomEntity::getOrderId, orders).in(ProductionBomEntity::getId, ids)
                .orderByAsc(ProductionBomEntity::getId).last("FOR UPDATE"))
                .stream().collect(Collectors.toMap(ProductionBomEntity::getId, Function.identity()));
        for (var row : rows) {
            var match = result.get(row.getSourceBomId());
            check(match != null && row.getSourceOrderId().equals(match.getOrderId())
                    && row.getItemId().equals(match.getMaterialId()), "生产用料来源已变化");
        }
        return result;
    }

    /** 按物料主键与当前类别、部门和创建人范围读取档案成本。 */
    private void costLimit(List<OrderLineEntity> details) {
        var archive = MaterialArchive.of(current().accessory());
        check(fields.canView(archive.resource, "costPrice"), "缺少物料成本价查看权限");
        var ids = details.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        var filter = Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId, MaterialItemEntity::getCostPrice)
                .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory()).in(MaterialItemEntity::getId, ids);
        var entries = materials.selectList(scopes.query(filter, archive.scope, MaterialItemEntity::getDepartmentId).last("FOR SHARE"))
                .stream().collect(Collectors.toMap(MaterialItemEntity::getId, Function.identity()));
        check(entries.size() == ids.size(), "存在不可见的物料");
        for (var line : details) check(!exceeds(line.getPrice(), entries.get(line.getItemId()).getCostPrice()),
                "采购单价超过物料成本价");
    }

    /** 锁内取关联款号的已审报价，按物料和规格比较本币单价。无有效报价时正单价不得通过。 */
    private void quoteLimit(TradeOrderEntity order, List<OrderLineEntity> details, Map<Long, ProductionBomEntity> source) {
        var kind = SampleKind.quote;
        RequestUtil.requireOpenRoute("GET /openapi/sample/quote/{id}");
        check(allowed(kind.permission + "query") && List.of("status","styleId","lines","materialId","spec","price")
                .stream().allMatch(key -> fields.canView(kind.resource, key))
                && fields.canView("fabricPurchaseLine", "spec") && fields.canView("fabricPurchase", "exchangeRate")
                && fields.canView("productionOrderBom", "itemId"), "缺少报价单、汇率或规格查看权限");
        var styles = source.values().stream().map(ProductionBomEntity::getItemId).collect(Collectors.toSet());
        check(refs.sourceStyles(styles, false).size() == styles.size(), "缺少款号查看权限");
        var orderIds = source.values().stream().map(ProductionBomEntity::getOrderId).collect(Collectors.toSet());
        var approved = visibleQuotes(orderIds, true);
        // 只有没有已审订单报价的款号才进入第二轮，避免无关同款报价影响订单匹配。
        var quoted = approved.values().stream().map(SampleDocument::getProductionOrderId).collect(Collectors.toSet());
        var fallback = source.values().stream().filter(row -> !quoted.contains(row.getOrderId()))
                .map(ProductionBomEntity::getItemId).collect(Collectors.toSet());
        if (!fallback.isEmpty()) approved.putAll(visibleQuotes(fallback, false));
        var byQuote = new HashMap<Long,Map<QuoteKey,BigDecimal>>();
        if (!approved.isEmpty()) {
            var rows = prices.selectList(Wrappers.lambdaQuery(SampleLine.class)
                    .select(SampleLine::getDocumentId, SampleLine::getMaterialId, SampleLine::getSpec, SampleLine::getPrice)
                    .in(SampleLine::getDocumentId, approved.keySet())
                    .in(SampleLine::getMaterialId, details.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet()))
                    .last("FOR SHARE"));
            for (var row : rows) byQuote.computeIfAbsent(row.documentId, ignored -> new HashMap<>())
                    .merge(new QuoteKey(row.materialId, Objects.toString(row.spec,"")), Objects.requireNonNullElse(row.price, ZERO), BigDecimal::min);
        }
        for (var line : details) {
            var style = source.get(line.getSourceBomId()).getItemId();
            var key = new QuoteKey(line.getItemId(), Objects.toString(line.getSpec(),""));
            var limit = quoteLimit(line.getSourceOrderId(), style, key, approved.values(), byQuote);
            var local = Objects.requireNonNullElse(line.getPrice(), ZERO).multiply(Objects.requireNonNullElse(order.getExchangeRate(),BigDecimal.ONE))
                    .setScale(8, RoundingMode.HALF_UP);
            check(limit == null || local.compareTo(limit) <= 0, "采购超出报价或缺少适用的已审报价");
        }
    }

    /** 报价匹配使用物料主键与规格，不比较显示名称。 */
    record QuoteKey(Long itemId, String spec) {}

    /** 先读取有权报价，再仅查是否存在遗漏；不可见的低价不得被更高的可见报价覆盖。 */
    private Map<Long,SampleDocument> visibleQuotes(Set<Long> ids, boolean direct) {
        var filter = Wrappers.lambdaQuery(SampleDocument.class)
                .eq(SampleDocument::getKind, SampleKind.quote.name()).eq(SampleDocument::getStatus, "APPROVED")
                .in(direct, SampleDocument::getProductionOrderId, ids).in(!direct, SampleDocument::getStyleId, ids);
        var visible = filter.clone().select(SampleDocument::getId, SampleDocument::getStyleId, SampleDocument::getProductionOrderId);
        var current = quotes.selectList(scopes.query(visible, SampleKind.quote.scope, SampleDocument::getDepartmentId)
                        .orderByAsc(SampleDocument::getId).last("FOR SHARE"))
                .stream().collect(Collectors.toMap(SampleDocument::getId, Function.identity()));
        requireCompleteQuotes(current.size(), quotes.selectCount(filter));
        return current;
    }

    /** 报价范围不完整时只给出授权提示，不回显任何跨范围价格、数量、单号。 */
    static void requireCompleteQuotes(int visible, long total) {
        check(visible == total, "报价资料不完整，请核对报价查询范围");
    }

    /** 订单有已审报价时只比较该订单匹配的物料规格；无订单报价时按款号左连接，缺价视作零。 */
    static BigDecimal quoteLimit(Long orderId, Long styleId, QuoteKey key, Collection<SampleDocument> approved,
                                 Map<Long,Map<QuoteKey,BigDecimal>> byQuote) {
        boolean direct = approved.stream().anyMatch(quote -> orderId.equals(quote.productionOrderId));
        return approved.stream().filter(quote -> direct ? orderId.equals(quote.productionOrderId) : styleId.equals(quote.styleId))
                .map(quote -> byQuote.getOrDefault(quote.id, Map.of()).getOrDefault(key, direct ? null : ZERO))
                .filter(Objects::nonNull).min(BigDecimal::compareTo).orElse(direct ? null : ZERO);
    }

    /** 撤审以持久化归属为准，不受参数后续停用影响。 */
    private boolean ownsClosure(Long owner, List<OrderLineEntity> direct, Set<Long> requests) {
        return !direct.isEmpty() && bom.exists(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .in(ProductionBomEntity::getId, direct.stream().map(OrderLineEntity::getSourceBomId).collect(Collectors.toSet()))
                .eq(ProductionBomEntity::getClosedByPurchaseId, owner))
                || !requests.isEmpty() && lines.exists(Wrappers.lambdaQuery(OrderLineEntity.class)
                .in(OrderLineEntity::getId, requests).eq(OrderLineEntity::getClosedByPurchaseId, owner));
    }

    /** 正余量严格低于阈值时结案，单据勾选可对任意正余量结案。 */
    static boolean closeable(BigDecimal remaining, BigDecimal threshold, boolean manual) {
        return remaining.signum() > 0 && (manual || remaining.compareTo(threshold) < 0);
    }

    /** 生产 BOM 按整条用料的适用配码汇总，不能只用此次勾选的款色码计算余量。 */
    private void closeBom(Long owner, List<OrderLineEntity> direct, Map<Long, ProductionBomEntity> selected,
                          boolean closing, boolean manual, BigDecimal threshold) {
        RequestUtil.requireOpenRoute("GET /openapi/order/material-plan/page");
        check(allowed("order:materialplan:query") && allowed("order:materialplan:transfer")
                && fields.canView("materialPlanLine","remainingQty") && fields.canView("materialPlanLine","purchaseClosed"),
                "缺少订单物料计划查询、转单或余量查看权限");
        var linked = direct.stream().map(OrderLineEntity::getSourceBomId).collect(Collectors.toSet());
        var production = direct.stream().map(OrderLineEntity::getSourceOrderId).collect(Collectors.toSet());
        var remaining = new HashMap<Long,BigDecimal>();
        if (closing) {
            var demand = plans.getObject().completeDemand(production);
            check(demand.size() == production.size(), "无法完整读取生产订单用料，请检查范围和计划字段权限");
            var balances = ledger.balances(production, null, true, !manual);
            for (var head : demand.values()) {
                for (var line : head.getLines()) {
                    var id = line.getSourceBomId();
                    if (!linked.contains(id)) continue;
                    var key = new DemandLedger.Key(id, line.getSourceLineIds().getFirst());
                    remaining.merge(id, line.getPlannedQty().subtract(balances.occupied(key)).max(ZERO), BigDecimal::add);
                }
            }
            check(remaining.keySet().containsAll(linked), "用料的适用款色码已变化");
        }
        int count = 0;
        for (var id : linked) {
            var row = selected.get(id);
            if (closing ? row.getClosedByPurchaseId() != null || !closeable(remaining.get(id), threshold, manual)
                    : !owner.equals(row.getClosedByPurchaseId())) continue;
            RequestUtil.verifyCurrentSession();
            check(bom.update(null, Wrappers.lambdaUpdate(ProductionBomEntity.class)
                    .set(ProductionBomEntity::getClosedByPurchaseId, closing ? owner : null)
                    .set(ProductionBomEntity::getUpdateBy, RequestUtil.getRequestUserId())
                    .set(ProductionBomEntity::getUpdateTime, java.time.LocalDateTime.now())
                    .set(ProductionBomEntity::getVersion, row.getVersion() + 1)
                    .eq(ProductionBomEntity::getId, id).eq(ProductionBomEntity::getOrderId, row.getOrderId())
                    .eq(ProductionBomEntity::getVersion, row.getVersion())
                    .isNull(closing, ProductionBomEntity::getClosedByPurchaseId)
                    .eq(!closing, ProductionBomEntity::getClosedByPurchaseId, owner)) == 1, "生产用料已变更，请刷新");
            count++;
        }
        record(owner, "订单用料", closing, count);
    }

    /** 申购单按稳定来源行检查实际已转量。保留申购对生产计划原占用，整张申购结案后统一释放。 */
    private void closeRequests(Long owner, Set<Long> requests, boolean closing) {
        var source = current().accessory() ? ACCESSORY_REQUISITION : FABRIC_REQUISITION;
        RequestUtil.requireOpenRoute("GET /openapi/order/" + (source.accessory() ? "accessory" : "fabric") + "-requisition/{id}");
        check(allowed(prefix(source) + "query") && allowed(prefix(source) + "transfer")
                && fields.canView(source.resource,"lines") && fields.canView(source.resource,"status")
                && fields.canView("fabricPurchaseLine","requisitionLineId")
                && List.of("requisitionClosed","quantity","purchasedQuantity")
                .stream().allMatch(key -> fields.canView(source.resource + "Line", key)), "缺少申购、转单或结案状态查看权限");
        var heads = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class).select(OrderLineEntity::getOrderId)
                .in(OrderLineEntity::getId, requests)).stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet());
        check(!heads.isEmpty(), "申购来源不存在");
        for (var header : ledger.lockHeaders(heads, source)) {
            if (closing) check(Set.of("APPROVED", "FINANCED").contains(header.getStatus()), "申购来源已变更");
        }
        var records = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class).in(OrderLineEntity::getId, requests)
                .in(OrderLineEntity::getOrderId, heads).orderByAsc(OrderLineEntity::getId).last("FOR UPDATE"));
        check(records.size() == requests.size(), "申购来源已变更");
        var used = ledger.transfers(requests, null, true).stream()
                .collect(Collectors.toMap(OrderLineEntity::getRequisitionLineId, OrderLineEntity::getQuantity, BigDecimal::add));
        int count = 0;
        for (var row : records) {
            if (closing ? row.getClosedByPurchaseId() != null || row.getQuantity().compareTo(used.getOrDefault(row.getId(),ZERO)) <= 0
                    : !owner.equals(row.getClosedByPurchaseId())) continue;
            RequestUtil.verifyCurrentSession();
            check(lines.update(null, Wrappers.lambdaUpdate(OrderLineEntity.class)
                    .set(OrderLineEntity::getClosedByPurchaseId, closing ? owner : null)
                    .set(OrderLineEntity::getUpdateBy, RequestUtil.getRequestUserId())
                    .set(OrderLineEntity::getUpdateTime, java.time.LocalDateTime.now())
                    .set(OrderLineEntity::getVersion, row.getVersion() + 1)
                    .eq(OrderLineEntity::getId, row.getId()).eq(OrderLineEntity::getOrderId, row.getOrderId())
                    .eq(OrderLineEntity::getVersion, row.getVersion())
                    .isNull(closing, OrderLineEntity::getClosedByPurchaseId)
                    .eq(!closing, OrderLineEntity::getClosedByPurchaseId, owner)) == 1, "申购明细已变化，请刷新");
            count++;
        }
        record(owner, "申购", closing, count);
    }

    /** 结案和恢复单独留痕。仅记录影响行数，失败事务不发布日志。 */
    private void record(Long owner, String source, boolean closing, int count) {
        if (count == 0) return;
        var action = source + (closing ? "余料自动结案" : "余料撤销结案");
        var via = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var changes = List.of(AuditFieldChange.builder().field("closedRows").label("影响行数").after(Integer.toString(count)).build());
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), owner, DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
                DataChangeLogActionEnum.UPDATE.getValue(), via.getValue(), null, action, null, null, null, null, action, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.publish(event);
            }
        });
    }
}
