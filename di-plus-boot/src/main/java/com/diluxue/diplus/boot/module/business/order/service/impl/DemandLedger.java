package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.boot.module.business.order.service.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeSourceDao;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import org.springframework.beans.factory.annotation.Autowired;
import static java.math.BigDecimal.ZERO;

/**
 * 以生产用料行和成衣行的组合为需求键。分摊与业务行同事务保存。
 * 生产单头串行化直采和申购，申购单头串行化分批转单。数量约束覆盖全部占用，
 * 不将其他部门单据内容带入当前单据。作废、删除通过有效单据条件释放占用。
 */
@Component
@RequiredArgsConstructor
class DemandLedger {
    /** 仅用于生产单反向检查，任务本身不占用配码或物料。 */
    @Autowired
    private OrderTaskDao tasks;
    /** 生产订单转报价须保留来源，撤审或删除不得留下失效关联。 */
    @Autowired
    private SampleDocumentDao sampleDocuments;

    /** 结案也与指派串行，在办任务需先完成或撤销。 */
    void guardCloseTasks(Long id) {
        supply.lockOrder(id);
        check(!tasks.references(id, false), "请先完成或撤销在办订单任务");
    }
    /** 生产需求锁内复核通知占用，避免审批中的通知在重算后引用失效行。 */
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao noticeDocuments;
    private final com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao supply;
    private final CooperationDocumentDao cooperation;
    private final FinanceDocumentDao finance;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final ProductionBomDao bom;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final OrderReferences refs;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.business.automation.service.AutomationService planSettings;
    /** 锁单后仍要复核未过账领料，不能只看已过账用量。 */
    @Autowired
    private NoticeSourceDao noticeSources;
    private final MpsOrderDao mps;
    @Autowired
    private ObjectProvider<CuttingService> cutting;

    /** 裁剪计划已持有行锁。跨部门只检查是否有引用，作废释放、删除保留历史约束。 */
    void guardExcess(Long planId, Long mpsId, boolean deleting) {
        var order = mps.selectById(mpsId);
        if (order == null || order.getProductionId() == null) return;
        var used = excessClaims(Set.of(order.getProductionId()), Set.of(planId), null, deleting);
        check(used.isEmpty(), deleting ? "裁剪计划已有补料申购历史，不能删除" : "裁剪计划已有补料申购，请先处理关联申购");
    }

    /** 按生产订单索引读取占用，勿把无关部门的单号或数量返回给当前用户。 */
    private List<OrderLineEntity> excessClaims(Set<Long> production, Set<Long> plans, Long except, boolean deleting) {
        var records = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getOrderId, OrderLineEntity::getCuttingPlanId,
                        OrderLineEntity::getSourceBomId, OrderLineEntity::getQuantity)
                .in(OrderLineEntity::getSourceOrderId, production).in(OrderLineEntity::getCuttingPlanId, plans)
                .ne(except != null, OrderLineEntity::getOrderId, except).last("FOR SHARE"));
        if (records.isEmpty()) return records;
        var active = orders.selectList(Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .in(TradeOrderEntity::getId, records.stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet()))
                .ne(!deleting, TradeOrderEntity::getStatus, "CANCELLED").last("FOR SHARE"))
                .stream().map(TradeOrderEntity::getId).collect(Collectors.toSet());
        return records.stream().filter(line -> active.contains(line.getOrderId())).toList();
    }

    /** 实裁量已在同制单配码下按批次冻结，额度再按每个生产用料行分别计算。 */
    static void validateExcess(OrderLineEntity row, CuttingService.Excess plan, ProductionBomEntity material,
                               BigDecimal used) {
        check(plan != null && Objects.equals(plan.id(), row.getCuttingPlanId())
                && Objects.equals(plan.version(), row.getCuttingPlanVersion())
                && plan.productionId() != null && plan.productionId().equals(row.getSourceOrderId())
                && plan.productionLineId() != null && List.of(plan.productionLineId().toString()).equals(row.getSourceLineIds()),
                "超裁来源或配码已变化，请重新选择");
        check(material != null && material.getOrderId().equals(plan.productionId())
                && material.getMaterialId().equals(row.getItemId()) && StringUtils.isNotBlank(material.getUnitName())
                && material.getUnitName().equals(row.getUnitName()),
                "超裁用料、计量单位或生产来源不一致");
        checkMaterialVariant(row, material);
        var gross = OrderRules.plannedQuantity(plan.quantity(), material.getQuantity(), material.getLossRate());
        check(gross != null && gross.signum() > 0 && row.getQuantity() != null && row.getQuantity().signum() > 0
                && used.add(row.getQuantity()).compareTo(gross) <= 0, "申购数量超过本批超裁可补用量");
    }

    /** 常规需求、超裁补料共用同一生产用料规格和色号约束。 */
    private static void checkMaterialVariant(OrderLineEntity row, ProductionBomEntity material) {
        check(StringUtils.isBlank(material.getSpecName()) || material.getSpecName().equals(row.getSpec()),
                "规格与订单用料不符");
        var code = StringUtils.defaultString(material.getColorNumber()).replaceFirst("^.*[(（]([^()（）]+)[)）]$", "$1");
        check(StringUtils.isBlank(code) || code.equals(row.getColorCode()) || code.equals(row.getColor()),
                "色号与订单用料不符");
    }

    /** 按来源主键顺序锁定，整单重算。补料不挤占正常生产用料，已作废单恢复时重新检查。 */
    void reserveExcess(TradeOrderEntity owner, List<OrderLineEntity> rows) {
        var linked = rows.stream().filter(line -> line.getCuttingPlanId() != null || line.getCuttingPlanVersion() != null).toList();
        if (linked.isEmpty()) return;
        check(current().requisition() && "SUPPLEMENT".equals(owner.getRequestType())
                && fields.canView("fabricPurchaseLine", "cuttingPlanId") && fields.canView("fabricPurchaseLine", "quantity")
                && fields.canView("fabricPurchaseLine", "productionNo") && fields.canView("fabricPurchaseLine", "itemId")
                && fields.canView("fabricPurchaseLine", "unitName")
                && refs.productionSourceKeys().containsAll(List.of("productionBom", "bom.materialId", "bom.quantity", "bom.lossRate", "bom.unitName")),
                "仅有权查看超裁和生产用料的补料申购可使用超裁来源");
        check(linked.stream().allMatch(row -> row.getCuttingPlanId() != null && row.getCuttingPlanVersion() != null
                && row.getSourceOrderId() != null && row.getSourceBomId() != null && row.getSourceOrderVersion() != null),
                "请重新选择超裁来源及其生产明细");
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/excesses");
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        var byPlan = new TreeMap<Long, CuttingService.Excess>();
        var production = linked.stream().map(OrderLineEntity::getSourceOrderId).collect(Collectors.toSet());
        for (var id : linked.stream().map(OrderLineEntity::getCuttingPlanId).distinct().sorted().toList()) {
            byPlan.put(id, cutting.getObject().excess(id, true));
        }
        var headers = lockHeaders(production, PRODUCTION_ORDER).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        var materials = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .in(ProductionBomEntity::getOrderId, production)
                .in(ProductionBomEntity::getId, linked.stream().map(OrderLineEntity::getSourceBomId).collect(Collectors.toSet()))
                .last("FOR SHARE")).stream().collect(Collectors.toMap(ProductionBomEntity::getId, Function.identity()));
        var used = new HashMap<Long, Map<Long, BigDecimal>>();
        for (var line : excessClaims(production, byPlan.keySet(), owner.getId(), false)) {
            used.computeIfAbsent(line.getCuttingPlanId(), key -> new HashMap<>())
                    .merge(line.getSourceBomId(), line.getQuantity(), BigDecimal::add);
        }
        for (var line : linked) {
            var head = headers.get(line.getSourceOrderId());
            check(head != null && Set.of("APPROVED", "FINANCED").contains(head.getStatus())
                    && head.getVersion().equals(line.getSourceOrderVersion()), "生产来源已变更或未审核");
            var totals = used.computeIfAbsent(line.getCuttingPlanId(), key -> new HashMap<>());
            validateExcess(line, byPlan.get(line.getCuttingPlanId()), materials.get(line.getSourceBomId()),
                    totals.getOrDefault(line.getSourceBomId(), ZERO));
            totals.merge(line.getSourceBomId(), line.getQuantity(), BigDecimal::add);
        }
    }

    /** 失去来源可见性时隐藏计划号、主键与版本，不能返回部分投影。 */
    private void decorateExcess(Map<Long, List<OrderLineVO>> views) {
        var linked = views.values().stream().flatMap(List::stream).filter(line -> line.getCuttingPlanId() != null).toList();
        if (linked.isEmpty()) return;
        var visible = fields.canView("fabricPurchaseLine", "cuttingPlanId") && fields.canView("fabricPurchaseLine", "productionNo")
                ? cutting.getObject().visibleExcesses(linked.stream().map(OrderLineVO::getCuttingPlanId).collect(Collectors.toSet()))
                : Map.<Long, CuttingService.Excess>of();
        for (var line : linked) {
            var plan = visible.get(line.getCuttingPlanId());
            if (plan == null || line.getSourceOrderId() == null || !line.getSourceOrderId().equals(plan.productionId())) {
                line.setCuttingPlanId(null);
                line.setCuttingPlanVersion(null);
            } else line.setCuttingPlanNo(plan.number());
        }
    }

    static boolean allowed(String permission) {
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        var grant = RequestUtil.getUserPermission();
        return grant != null && grant.getPermissionList() != null && grant.getPermissionList().contains(permission);
    }

    record Key(Long bomId, String lineId) {}

    /** 开放申购先占整笔，转单仅移动其归属。申购结案后按实际采购部分保留。 */
    static class Balances {
        final Map<Key,BigDecimal> issued = new HashMap<>();
        final Map<Key,BigDecimal> offsets = new HashMap<>();
        final Map<Key,BigDecimal> pending = new HashMap<>();
        final Map<Key,BigDecimal> purchased = new HashMap<>();

        BigDecimal occupied(Key key) {
            return pending.getOrDefault(key, ZERO).add(purchased.getOrDefault(key, ZERO)).add(offsets.getOrDefault(key,ZERO));
        }

        void apply(OrderLineEntity row, boolean request, boolean open) {
            if (row.getDemandShares() == null) return;
            row.getDemandShares().forEach((id, share) -> {
                var key = new Key(row.getSourceBomId(), id);
                var amount = new BigDecimal(share);
                if (request) {
                    if (open) pending.merge(key, amount, BigDecimal::add);
                } else {
                    purchased.merge(key, amount, BigDecimal::add);
                    if (open && row.getRequisitionLineId() != null) pending.merge(key, amount.negate(), BigDecimal::add);
                }
            });
        }
    }

    /** 仅内部汇总已授权生产需求的占用。查询显示使用一致读，写入必须在锁定生产单后当前读。 */
    Balances balances(Set<Long> ids, Long except, boolean lock) {
        return balances(ids, except, lock, false);
    }

    /** 采购阈值只按已审单据判断，防止其他草稿临时占量使尾数提前结案。普通计划及保存继续统计全部占用。 */
    Balances balances(Set<Long> ids, Long except, boolean lock, boolean approvedOnly) {
        var totals = new Balances();
        if (ids.isEmpty()) return totals;
        for (var offset:supply.offsets(ids,lock)) {
            var key = new Key(offset.bomId,offset.styleLineId.toString());
            switch (offset.kind) {
                case "Issue" -> totals.issued.merge(key,offset.quantity,BigDecimal::add);
                case "Refund" -> totals.issued.merge(key,offset.quantity.negate(),BigDecimal::add);
                default -> totals.offsets.merge(key,offset.quantity,BigDecimal::add);
            }
        }
        var claims = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getDemandShares,
                        OrderLineEntity::getRequisitionLineId, OrderLineEntity::getSourceBomId)
                .in(OrderLineEntity::getSourceOrderId, ids).isNotNull(OrderLineEntity::getDemandShares)
                .ne(except != null, OrderLineEntity::getOrderId, except).last(lock, "FOR SHARE"));
        if (claims.isEmpty()) return totals;
        var headers = orders.selectList(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getKind, TradeOrderEntity::getStatus)
                .in(TradeOrderEntity::getId, claims.stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet()))
                .in(approvedOnly, TradeOrderEntity::getStatus, "APPROVED", "FINANCED", "CLOSED")
                .ne(TradeOrderEntity::getStatus, "CANCELLED").last(lock, "FOR SHARE"))
                .stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        Set<Long> open = new HashSet<>();
        for (var row : claims) {
            var head = headers.get(row.getOrderId());
            if (head != null && valueOf(head.getKind()).requisition() && !"CLOSED".equals(head.getStatus())) open.add(row.getId());
        }
        for (var row : claims) {
            var head = headers.get(row.getOrderId());
            if (head == null) continue;
            boolean req = valueOf(head.getKind()).requisition();
            totals.apply(row, req, open.contains(req ? row.getId() : row.getRequisitionLineId()));
        }
        return totals;
    }

    /** 以各行当前剩余额度为权重，余差顺序回填，极小数量不丢失。 */
    static DemandShares split(BigDecimal qty, Map<String,BigDecimal> available) {
        var total = available.values().stream().reduce(ZERO, BigDecimal::add);
        check(qty.signum() > 0 && qty.compareTo(total) <= 0, "数量超过剩余可用量 " + total.stripTrailingZeros().toPlainString() + "，请刷新后调整");
        var result = new LinkedHashMap<String,String>();
        var left = qty;
        for (var entry : available.entrySet()) {
            var cap = entry.getValue();
            var part = total.signum() == 0 ? ZERO : left.multiply(cap).divide(total, 8, RoundingMode.HALF_UP).min(cap).min(left);
            result.put(entry.getKey(), part.toPlainString());
            left = left.subtract(part);
            total = total.subtract(cap);
        }
        check(left.signum() == 0, "分摊数量不平");
        return new DemandShares(result);
    }

    private OrderKind requisition() {
        return current().accessory() ? ACCESSORY_REQUISITION : FABRIC_REQUISITION;
    }

    private boolean sourcePermission(OrderKind req) {
        return allowed("order:" + req.resource.toLowerCase(Locale.ROOT) + ":query")
                && fields.canView(req.resource, "orderNo") && fields.canView(req.resource, "lines");
    }

    private Map<Long,TradeOrderEntity> requestHeads(Collection<OrderLineEntity> sources, boolean lock) {
        if (sources.isEmpty()) return Map.of();
        var req = requisition();
        if (!sourcePermission(req)) return Map.of();
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getKind, req.name())
                .in(TradeOrderEntity::getId, sources.stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet()))
                .orderByAsc(TradeOrderEntity::getId);
        return orders.selectList(scopes.query(filter, req.scope, TradeOrderEntity::getDepartmentId).last(lock, "FOR UPDATE"))
                .stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
    }

    List<OrderLineEntity> transfers(Set<Long> requestLines, Long except, boolean lock) {
        if (requestLines.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getRequisitionLineId, OrderLineEntity::getOrderId, OrderLineEntity::getQuantity,
                        OrderLineEntity::getDemandShares)
                .in(OrderLineEntity::getRequisitionLineId, requestLines)
                .ne(except != null, OrderLineEntity::getOrderId, except).last(lock, "FOR SHARE");
        var children = lines.selectList(query);
        if (children.isEmpty()) return children;
        var active = orders.selectList(Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .in(TradeOrderEntity::getId, children.stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet()))
                .ne(TradeOrderEntity::getStatus, "CANCELLED").last(lock, "FOR SHARE"))
                .stream().map(TradeOrderEntity::getId).collect(Collectors.toSet());
        return children.stream().filter(l -> active.contains(l.getOrderId())).toList();
    }

    /** 仅返回本申购所属的累计转出量或有权查看的申购单号。 */
    void decorate(List<OrderLineEntity> children, Map<Long,List<OrderLineVO>> views) {
        if (children.isEmpty()) return;
        if (!current().requisition()) decorateExecution(children,views);
        if (current() == PRODUCTION_ORDER) return;
        if (current().requisition()) {
            decorateExcess(views);
            // 结案状态与已转量分别授权，结案不篡改真实转单量。
            if (fields.canView("fabricPurchaseLine","requisitionClosed")) {
                var closed = children.stream().filter(row -> row.getClosedByPurchaseId() != null)
                        .map(OrderLineEntity::getId).collect(Collectors.toSet());
                views.values().forEach(list -> list.forEach(v -> v.setRequisitionClosed(closed.contains(v.getId()))));
            }
            if (!fields.canView("fabricPurchaseLine","purchasedQuantity")) return;
            var used = transfers(children.stream().map(OrderLineEntity::getId).collect(Collectors.toSet()), null, false)
                    .stream().collect(Collectors.toMap(OrderLineEntity::getRequisitionLineId, OrderLineEntity::getQuantity, BigDecimal::add));
            views.values().forEach(list -> list.forEach(v -> v.setPurchasedQuantity(used.getOrDefault(v.getId(), ZERO))));
            return;
        }
        var ids = children.stream().map(OrderLineEntity::getRequisitionLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return;
        var sources = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId).in(OrderLineEntity::getId, ids));
        var heads = requestHeads(sources, false);
        var numbers = new HashMap<Long,String>();
        for (var line : sources) {
            var head = heads.get(line.getOrderId());
            if (head != null) numbers.put(line.getId(), head.getOrderNo());
        }
        views.values().forEach(list -> list.forEach(v -> {
            var number = numbers.get(v.getRequisitionLineId());
            if (number == null) v.setRequisitionLineId(null);
            v.setRequisitionNo(number);
        }));
    }

    private void bindRequests(Long owner, List<OrderLineEntity> incoming) {
        var keys = incoming.stream().map(OrderLineEntity::getRequisitionLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (keys.isEmpty()) return;
        var req = requisition();
        check(!current().requisition() && current() != PRODUCTION_ORDER
                && allowed("order:" + req.resource.toLowerCase(Locale.ROOT) + ":transfer")
                && sourcePermission(req) && fields.canView(req.resource,"status")
                && fields.canView(req.resource + "Line","itemId") && fields.canView(req.resource + "Line","quantity")
                && fields.canView(req.resource + "Line","purchasedQuantity"), "没有申购转采购或来源查看权限");
        var headers = requestHeads(lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId).in(OrderLineEntity::getId, keys)), true);
        check(!headers.isEmpty(), "申购不存在或不在范围内");
        var requested = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class).in(OrderLineEntity::getId, keys)
                .in(OrderLineEntity::getOrderId, headers.keySet()).last("FOR SHARE"))
                .stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
        var used = transfers(keys, owner, true).stream().collect(Collectors.groupingBy(OrderLineEntity::getRequisitionLineId));
        var seen = new HashSet<Long>();
        for (var row : incoming) {
            var key = row.getRequisitionLineId();
            if (key == null) continue;
            check(seen.add(key), "同一申购行请合并录入");
            var source = requested.get(key);
            check(source != null && Set.of("APPROVED", "FINANCED").contains(headers.get(source.getOrderId()).getStatus()),
                    "仅可转入已审核、未结案且可见的申购");
            check(source.getClosedByPurchaseId() == null, "申购余料已结案，不能继续转采购");
            var original = new org.springframework.beans.BeanWrapperImpl(source);
            var actual = new org.springframework.beans.BeanWrapperImpl(row);
            for (var name : List.of("itemId","spec","color","colorCode","unitName","sourceOrderId","sourceOrderVersion","sourceBomId","sourceLineIds","po")) {
                var v = original.getPropertyValue(name);
                String field = name.startsWith("source") ? "productionNo" : name;
                check(v == null || fields.canView(req.resource + "Line", field), "缺少申购来源字段权限");
                var dest = actual.getPropertyValue(name);
                check(Objects.equals(v, dest) || StringUtils.isAllBlank(Objects.toString(v, null), Objects.toString(dest, null)),
                        "采购物料、规格、颜色、单位及生产来源须与申购一致");
            }
            var consumed = used.getOrDefault(key, List.of());
            var total = consumed.stream().map(OrderLineEntity::getQuantity).reduce(ZERO, BigDecimal::add);
            check(total.add(row.getQuantity()).compareTo(source.getQuantity()) <= 0, "采购数量超出申购剩余量，请重新选单");
            row.setDemandShares(null);
            if (source.getDemandShares() == null) continue;
            var free = new LinkedHashMap<String,BigDecimal>();
            for (String id : source.getSourceLineIds()) free.put(id, new BigDecimal(source.getDemandShares().get(id)));
            for (var purchase : consumed) purchase.getDemandShares().forEach((k,v) -> free.merge(k, new BigDecimal(v).negate(), BigDecimal::add));
            row.setDemandShares(split(row.getQuantity(), free));
        }
    }

    /**
     * 对已保存采购单复核申购来源。执行流程：取出已绑定申购行 -> 按来源范围锁定 -> 拒绝缺失或作废来源。
     * @param details 当前已授权的采购明细
     */
    void checkPurchaseSources(List<OrderLineEntity> details) {
        // 没有申购来源的采购不要求申购查询权。
        var ids = details.stream().map(OrderLineEntity::getRequisitionLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return;
        check(fields.canView("fabricPurchaseLine", "requisitionNo") && fields.canView(requisition().resource, "status"),
                "请核对申购来源和状态查看权");
        // 按行键读取原单归属，来源结案只释放剩余量，已审核的采购仍需允许财审。
        var sources = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId).in(OrderLineEntity::getId, ids));
        var heads = requestHeads(sources, true);
        check(sources.size() == ids.size() && sources.stream().allMatch(line -> heads.containsKey(line.getOrderId())
                        && Set.of("APPROVED", "FINANCED", "CLOSED").contains(heads.get(line.getOrderId()).getStatus())),
                "原申购单不可访问或状态已变化");
    }

    /** 申购结案只释放未转数量，先处理草稿避免后续更改单据无法平衡。 */
    void beforeClose(TradeOrderEntity owner,List<OrderLineEntity> children) {
        lockHeaders(Set.of(owner.getId()), current());
        var ids = transfers(children.stream().map(OrderLineEntity::getId).collect(Collectors.toSet()),null,true)
                .stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet());
        if (!ids.isEmpty()) check(orders.selectList(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .in(TradeOrderEntity::getId,ids).in(TradeOrderEntity::getStatus,"DRAFT","SUBMITTED").last("FOR SHARE")).isEmpty(),
                "存在待审核采购单，请先审核或作废再结案");
    }

    /**
     * 单据回退保护。执行流程：检查有效下游 -> 命中则拒绝回退，否则允许调用方继续。
     *
     * @param owner 已获授权的来源单
     * @param children 来源明细
     */
    void guard(TradeOrderEntity owner, List<OrderLineEntity> children) {
        // 反审、调整及作废仅检查活动占用。
        guard(owner, children, false);
    }

    /**
     * 在生产单锁内排除跨部门的执行和需求占用。制单由刷新事务按实际变化另行核对。
     * @param id 生产订单主键
     */
    void guardBomAdjustment(Long id) {
        supply.lockOrder(id);
        check(!supply.usedOrder(id) && !cooperation.referencesProduction(id, false)
                        && !noticeDocuments.inUseBySource("plan", id, false),
                "订单已有生产、仓储或领料业务，请先处理相关单据");
        // 草稿同样会占用需求，不按当前操作人的可见范围缩减检查。
        var usage = balances(Set.of(id), null, true);
        check(usage.pending.isEmpty() && usage.purchased.isEmpty(), "请先释放关联申购和直采占用");
    }

    /**
     * 执行流程：锁定单头 -> 检查库存、外协及异常费引用 -> 核验申购或直采占用，命中任一项则拒绝。
     *
     * @param owner 已获授权的来源单
     * @param children 来源明细
     * @param deleting 删除时额外保护作废外协单和作废或冲销费用单的历史关系
     */
    void guard(TradeOrderEntity owner, List<OrderLineEntity> children, boolean deleting) {
        guard(owner, children, deleting, false);
    }

    /**
     * 已审销售调量专用。锁生产单、检查全部原有执行占用，再锁定唯一待核对的制单。
     * @param owner 已通过销售来源、审核版本和调整权限核验的生产订单
     * @param children 调整前的完整生产配码
     * @return 待同步制单的真实主键和锁内版本，无有效制单时为空
     */
    MpsOrder guardSalesQuantity(TradeOrderEntity owner, List<OrderLineEntity> children) {
        check(current() == PRODUCTION_ORDER && "APPROVED".equals(owner.getStatus()) && !owner.planLocked(),
                "请核对生产订单状态及物料计划");
        return guard(owner, children, false, true);
    }

    /** 普通操作拒绝有效制单。销售调量还须在原事务内完成目标制单的独立核权和写入。 */
    private MpsOrder guard(TradeOrderEntity owner, List<OrderLineEntity> children, boolean deleting, boolean salesQuantity) {
        MpsOrder draft = null;
        // 只在生产订单入口追加外协来源校验，其他单据保留原有检查。
        var kind = current();
        if (!kind.requisition()) {
            // 与外协转单共用生产单锁，等待并发转单提交后再检查最新占用。
            supply.lockOrder(owner.getId());
            // 仓储及结算仍由原有业务链独立判断。
            check(!supply.usedOrder(owner.getId()),"已有仓储、生产或结算业务引用，请先撤销后续业务");
            if (kind == PRODUCTION_ORDER) {
                // 只返回有无引用，不泄露其他部门单号、人员或数量。
                check(!sampleDocuments.exists(Wrappers.lambdaQuery(SampleDocument.class)
                                .eq(SampleDocument::getProductionOrderId, owner.getId())
                                .ne(!deleting, SampleDocument::getStatus, "VOID")),
                        deleting ? "已关联报价或样品订单，不能删除生产订单" : "请先处理生产订单关联的报价或样品订单");
                check(!cooperation.referencesProduction(owner.getId(), deleting),
                        deleting ? "已有外协单据引用，不能删除" : "已有外协加工占用，请先作废或删除相关外协单");
                check(!noticeDocuments.inUseBySource("plan", owner.getId(), deleting),
                        "生产单已有领料通知引用，请先处理相关通知");
                check(!tasks.references(owner.getId(), deleting),
                        deleting ? "已有订单任务历史，不能删除" : "请先完成或撤销在办订单任务");
                // 已完成任务也可能进入绩效待审或关单。保留来源，正常订单结案不走该分支。
                check(deleting || !tasks.performanceOccupied(owner.getId()), "请先删除节点绩效或恢复绩效关单");
                // 来源锁与制单下达共用，变更时检查活动额度，删除时还保护历史。
                // 不按当前部门缩减引用集。销售调量只需读取前两张即可排除跨部门拆单，不向前端披露目标资料。
                var linked = mps.selectList(Wrappers.lambdaQuery(MpsOrder.class)
                        .select(MpsOrder::getId, MpsOrder::getVersion)
                        .eq(MpsOrder::getProductionId, owner.getId()).ne(!deleting, MpsOrder::getStatus, "VOID")
                        .orderByAsc(MpsOrder::getId).last(salesQuantity ? "LIMIT 2 FOR UPDATE" : "LIMIT 1 FOR UPDATE"));
                if (salesQuantity && linked.size() == 1) {
                    draft = linked.getFirst();
                    check(draft.id != null && draft.version != null, "制单状态异常，请先核对来源");
                } else {
                    check(linked.isEmpty(), deleting ? "已有生产制单引用，不能删除" : "存在有效生产制单，请先作废相关制单");
                }
            } else {
                check(!finance.prepaymentReferences(kind.name(), owner.getId(), deleting),
                        deleting ? "已有预付款记录，须保留采购单" : "请先作废或冲销关联预付款单");
                // 财务保存持有同一采购单锁。反向约束覆盖所有部门，只问是否存在，不读取或披露费用单详情。
                check(!finance.exists(Wrappers.lambdaQuery(FinanceDocument.class)
                        .eq(FinanceDocument::getKind, FinanceKind.payableexpense.name())
                        .eq(kind == FABRIC_PURCHASE, FinanceDocument::getFabricPurchaseId, owner.getId())
                        .eq(kind == ACCESSORY_PURCHASE, FinanceDocument::getAccessoryPurchaseId, owner.getId())
                        .notIn(!deleting, FinanceDocument::getStatus, FinanceKind.Status.VOID.name(), FinanceKind.Status.REVERSED.name())),
                        deleting ? "已有应付异常费用单引用，请保留采购单历史"
                                : "采购单仍被应付异常费用单引用，请先解除关联、作废或冲销费用单");
            }
        }
        if (!kind.requisition() && kind != PRODUCTION_ORDER) return null;
        lockHeaders(Set.of(owner.getId()),kind);
        if (kind.requisition()) {
            check(transfers(children.stream().map(OrderLineEntity::getId).collect(Collectors.toSet()), null, true).isEmpty(),
                    "已有采购占用，请先作废或删除相关采购单");
        } else {
            var usage = balances(Set.of(owner.getId()), null, true);
            check(usage.pending.isEmpty() && usage.purchased.isEmpty(), "订单已有有效需求占用，请先释放关联申购和直采");
            if (draft != null) {
                // 未启用料单审核时仍可能有库存或在途抵扣。保持与计划撤审一致的占用口径。
                check(usage.offsets.isEmpty() && usage.issued.values().stream().allMatch(qty -> qty.signum() == 0)
                        && noticeSources.pendingIssues(owner.getId()).isEmpty()
                        && orders.materialProcessingClaim(owner.getId(), null) == null,
                        "生产用料已有抵扣、领料或加工占用，请先处理相关单据");
                check(!orders.hasPhysical(owner.getId(), PhysicalEntity.Source.OrderColor.name()),
                        "请先处理生产配码关联的物测单");
            }
        }
        return draft;
    }

    List<TradeOrderEntity> lockHeaders(Set<Long> ids, OrderKind kind) {
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getKind, kind.name())
                .in(TradeOrderEntity::getId, ids).orderByAsc(TradeOrderEntity::getId);
        var result = orders.selectList(scopes.query(query, kind.scope, TradeOrderEntity::getDepartmentId).last("FOR UPDATE"));
        check(result.size() == ids.size(), "来源单据不存在或不在范围内");
        return result;
    }

    /**
     * 调整待批期间，仅允许同一条既有需求等量保留或释放。
     * 执行流程：核对不可换来源、恢复或反结案 -> 将每个款色码的上限收紧到原分摊 -> 沿用正常分摊校验。
     * @param old 修改前的已保存行，新增和作废恢复时为空
     * @param row 本次申购或直接采购行
     * @param reopening 反结案时将重新占用，必须拒绝
     * @param free 本次可用额度，按生产行收紧，禁止总量降低但单码扩大
     */
    static void limitPendingClaim(OrderLineEntity old, OrderLineEntity row, boolean reopening,
                                  Map<String, BigDecimal> free) {
        // 申购转采购本身只移动归属，不在此分支。原转单改直采也不得借用原先归属的份额。
        check(!reopening && old != null && old.getRequisitionLineId() == null && old.getDemandShares() != null
                && ProductionSourceBinding.unchanged(old, row)
                && old.getQuantity().compareTo(row.getQuantity()) >= 0, "生产订单正在调整审批，不能新增或扩大需求占用");
        // 即使总量减少，直接按全量剩余重算仍可能把有余量的尺码扩大到超过原分摊。
        free.replaceAll((id, amount) -> amount.min(new BigDecimal(old.getDemandShares().portions().getOrDefault(id, "0"))));
    }

    /** 重开申购先扣除本行已转出部分。恢复作废单重新分配，不能覆盖现有占用。 */
    void reserve(TradeOrderEntity owner, List<OrderLineEntity> rows, List<OrderLineEntity> prior, boolean reopening) {
        reserveExcess(owner, rows);
        if (current() == PRODUCTION_ORDER) {
            check(rows.stream().noneMatch(r -> r.getRequisitionLineId() != null), "生产单不可绑定申购");
            return;
        }
        var originals = prior.stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
        var fixed = new HashSet<Long>();
        var ids = new TreeSet<Long>();
        var transferred = new TreeSet<Long>();
        for (var row : rows) {
            var old = originals.get(row.getId());
            if (!reopening && old != null && ProductionSourceBinding.unchanged(old,row)
                    && Objects.equals(old.getRequisitionLineId(),row.getRequisitionLineId())
                    && Objects.equals(old.getSpec(),row.getSpec()) && Objects.equals(old.getColorCode(),row.getColorCode())
                    && Objects.equals(old.getColor(),row.getColor()) && Objects.equals(old.getUnitName(),row.getUnitName())
                    && old.getQuantity().compareTo(row.getQuantity()) == 0
                    && (!current().requisition() || ("ORDER".equals(owner.getRequestType()) == (old.getDemandShares()!=null)))) {
                fixed.add(row.getId());
                row.setDemandShares(old.getDemandShares());
                continue;
            }
            if (row.getRequisitionLineId() != null) {
                // 开启审核前已存在的申购也可能继续转采购，生产来源需要按当前规则复核。
                if (row.getSourceOrderId() != null && row.getSourceBomId() != null) transferred.add(row.getSourceOrderId());
                continue;
            }
            if (row.getSourceOrderId() == null || current().requisition() && !"ORDER".equals(owner.getRequestType())) {
                row.setDemandShares(null);
                continue;
            }
            if (row.getSourceBomId() == null && ProductionSourceBinding.unchanged(old,row)) continue;
            check(row.getSourceBomId() != null && row.getSourceLineIds() != null && !row.getSourceLineIds().isEmpty(),
                    "请选择生产订单中已保存的 BOM");
            ids.add(row.getSourceOrderId());
        }
        boolean needsApproval = (!ids.isEmpty() || !transferred.isEmpty()) && planSettings.get(OrderBomPolicies.APPROVAL);
        if (needsApproval) ids.addAll(transferred);
        if (!ids.isEmpty()) {
            check(allowed("order:materialplan:query") && allowed("order:materialplan:transfer")
                    && fields.canView("materialPlan","lines") && fields.canView("materialPlanLine","remainingQty")
                    && fields.canView("materialPlanLine","plannedQty") && fields.canView("materialPlanLine","itemId")
                    && refs.productionSourceKeys().containsAll(List.of("orderQty","sourceStyle","productionBom","bom.quantity",
                    "bom.lossRate","bom.materialId","bom.unitName")), "缺少计划转单或生产来源字段权限");
            // 只判断实际发生占用变更的生产订单。历史未变行沿用原分摊，删除、作废无需再占用。
            var pending = new HashSet<Long>();
            for (var source : lockHeaders(ids,PRODUCTION_ORDER)) {
                check("APPROVED".equals(source.getStatus()) || "FINANCED".equals(source.getStatus()), "请先审核生产订单，已结案不能新增需求");
                // 原有占用可以释放。新增及恢复与计划撤审使用同一生产单行锁。
                if (needsApproval) {
                    check(fields.canView("materialPlan", "approvalRequired") && fields.canView("materialPlan", "approved"),
                            "缺少物料计划审核状态查看权限");
                    // 仅整单审核可直接放行。汇总采购与旧申购继续转单都要逐一匹配配码行。
                    if (!Boolean.TRUE.equals(source.getMaterialPlanApproved())) {
                        check(fields.canView("materialPlanLine", "approved"), "缺少物料计划行审核状态查看权限");
                        for (var line : rows) {
                            if (fixed.contains(line.getId()) || !source.getId().equals(line.getSourceOrderId())
                                    || line.getSourceBomId() == null) continue;
                            check(line.getSourceLineIds() != null && !line.getSourceLineIds().isEmpty()
                                    && line.getSourceLineIds().stream().allMatch(id -> source.planApproved(line.getSourceBomId(), id)),
                                    "请先审核订单物料计划中对应的需求行");
                        }
                    }
                }
                // 与调整审批共用生产单头锁，防止本次分摊期间调整状态发生变化。
                if ("PENDING".equals(source.getAdjustmentStatus())) pending.add(source.getId());
            }
            var totals = balances(ids,owner.getId(),true);
            for (var kept : rows) if (kept.getId() != null && fixed.contains(kept.getId()))
                totals.apply(kept,current().requisition(),true);
            var items = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                    .in(ProductionBomEntity::getOrderId, ids).last("FOR SHARE"))
                    .stream().collect(Collectors.toMap(ProductionBomEntity::getId, Function.identity()));
            var details = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                    .in(OrderLineEntity::getOrderId, ids).last("FOR SHARE"))
                    .stream().collect(Collectors.toMap(l -> l.getId().toString(), Function.identity()));
            var existing = reopening ? transfers(rows.stream().map(OrderLineEntity::getId).collect(Collectors.toSet()),null,true)
                    : List.<OrderLineEntity>of();
            for (var row : rows) {
                if (fixed.contains(row.getId()) || row.getSourceBomId() == null || row.getRequisitionLineId() != null) continue;
                var material = items.get(row.getSourceBomId());
                check(material != null && Objects.equals(material.getOrderId(),row.getSourceOrderId())
                        && Objects.equals(material.getMaterialId(),row.getItemId()), "订单用料已变化，请重新选单");
                check(material.getClosedByPurchaseId() == null, "订单用料余量已结案，不可再占用");
                check(StringUtils.isNotBlank(material.getUnitName()) && material.getUnitName().equals(row.getUnitName()),
                        "占用需求须按生产 BOM 用量单位录入，请检查单位");
                checkMaterialVariant(row, material);
                var free = new LinkedHashMap<String,BigDecimal>();
                for (String id : row.getSourceLineIds()) {
                    var detail = details.get(id);
                    check(detail != null && detail.getOrderId().equals(row.getSourceOrderId())
                            && detail.getItemId().equals(material.getItemId()), "生产明细已变化，请重新选单");
                    var gross = OrderRules.plannedQuantity(detail.getQuantity(),material.getQuantity(),material.getLossRate());
                    var used = totals.occupied(new Key(material.getId(), id));
                    free.put(id,gross.subtract(used).max(ZERO));
                }
                // 同一张单可混用多个来源，仅锁定正在调整的部分。
                if (pending.contains(row.getSourceOrderId())) {
                    limitPendingClaim(originals.get(row.getId()), row, reopening, free);
                }
                if (reopening) {
                    for (var t : existing) if (t.getRequisitionLineId().equals(row.getId()))
                        t.getDemandShares().forEach((k,v) -> free.merge(k,new BigDecimal(v),BigDecimal::add));
                    row.getDemandShares().forEach((k,v) -> check(free.get(k).compareTo(new BigDecimal(v)) >= 0,
                            "原需求已被其他单据占用，无法反结案"));
                } else {
                    row.setDemandShares(split(row.getQuantity(), free));
                }
                totals.apply(row,current().requisition(),true);
            }
        }
        if (rows.stream().anyMatch(v -> v.getRequisitionLineId()!=null && !fixed.contains(v.getId())))
            bindRequests(owner.getId(),rows);
    }

    /** 逐项汇总已生效的执行量。来源不完整时整项留空，防止部分可见量被误读为真实在途。 */
    private void decorateExecution(List<OrderLineEntity> children,Map<Long,List<OrderLineVO>> views) {
        if (!fields.canView("fabricPurchaseLine","quantity")) return;
        boolean production=current()==PRODUCTION_ORDER;
        // 旧来料质检和同类新检验单共用采购行额度，汇总时缺少任一实际来源都不能显示部分合格量。
        var expected=production ? List.of(SupplyKind.Schedule,SupplyKind.Progress,SupplyKind.Outsource,SupplyKind.Accept)
                : List.of(SupplyKind.Receipt, SupplyKind.Quality,
                        current().accessory() ? SupplyKind.AccessoryQuality : SupplyKind.FabricQuality,
                        SupplyKind.Inbound, SupplyKind.Reject, SupplyKind.Return);
        // 跨两次质检归集保存不可见的采购行，不能由后续入口重新填入。
        var hiddenQuality = new HashSet<Long>();
        var permission=RequestUtil.getUserPermission();
        boolean admin=Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag());
        // 操作权已计入仓库查询范围，不能用旧的授权单据扩大可见集合。
        var warehouses=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        var ids=children.stream().map(OrderLineEntity::getId).toList();
        var key=production ? "production_id":"purchase_id";
        for (var k:expected) {
            // 每类检验分别校验操作和字段；无权时只查对应的采购行主键以禁止部分汇总。
            boolean query = admin || permission != null && permission.getPermissionList() != null
                    && permission.getPermissionList().contains(k.permission + "query");
            // 质检和生产验收均要减去不良数。
            boolean qualified=k.inputs.contains("rejected");
            if (!query || !fields.canView(k.resource,"quantity") || !fields.canView(k.resource,"status") ||
                    (qualified && !fields.canView(k.resource,"rejected")) || k.inspection()
                    && (!fields.canView(k.resource, "accepted") || !SupplyService.canReadInspectionSources(current(), fields))) {
                if (k.quality()) {
                    // 无权的新旧单若确实存在，不能把另一类检验量当作全部合格量。
                    supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getPurchaseId)
                            .eq(SupplyRecord::getKind, k.name()).eq(SupplyRecord::getStatus, "APPROVED")
                            // 前置和入库复检没有收货额度，不参与采购行的合格量遮蔽。
                            .and(q -> q.isNull(SupplyRecord::getSourceType).or().eq(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name()))
                            .in(SupplyRecord::getPurchaseId, ids)).forEach(row -> hiddenQuality.add(row.purchaseId));
                }
                continue;
            }
            var all=supply.selectList(Wrappers.query(SupplyRecord.class)
                    .select("id","production_id","purchase_id","warehouse_id","quantity","rejected")
                    // 仅原有收货和新标记为收货的检验单参与采购执行量。
                    .and(k.inspection(), q -> q.isNull("source_type").or().eq("source_type", InspectionSource.RECEIPT.name()))
                    .eq("kind",k.name()).eq("status",k.posting?"POSTED":"APPROVED").in(key,ids));
            // 两种检验入口共享遮蔽集合，其他执行量分别处理。
            var hidden = k.quality() ? hiddenQuality : new HashSet<Long>();
            if (!admin && !all.isEmpty()) {
                var filter=Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId)
                        .in(SupplyRecord::getId,all.stream().map(SupplyRecord::getId).toList());
                var visible=supply.selectList(scopes.query(filter,k.scope,SupplyRecord::getDepartmentId,SupplyRecord::getCreateBy))
                        .stream().map(SupplyRecord::getId).collect(Collectors.toSet());
                if (k.inspection() && !visible.isEmpty()) {
                    // 按收货、采购行及面辅料档案重新求交集，撤权的间接来源不能参与可见汇总。
                    visible.retainAll(supply.inspectionReferences(current().accessory(), resolver.resolve(SupplyKind.Receipt.scope),
                            resolver.resolve(current().scope), resolver.resolve(MaterialArchive.of(current().accessory()).scope),
                            List.copyOf(visible)));
                }
                for (var r:all) if (!visible.contains(r.id) || (r.warehouseId!=null
                        && warehouses.kind()!=ResolvedDataScope.Kind.ALL && !warehouses.warehouseIds().contains(r.warehouseId)))
                    hidden.add(production?r.productionId:r.purchaseId);
            }
            Map<Long,BigDecimal> totals=new HashMap<>();
            for (var r:all) totals.merge(production?r.productionId:r.purchaseId,
                    qualified?r.quantity.subtract(r.rejected):r.quantity,BigDecimal::add);
            for (var group:views.values()) for (var line:group) {
                if (line.getItemId()==null || hidden.contains(line.getId())) continue;
                var qty=totals.getOrDefault(line.getId(),ZERO);
                switch (k) {
                    case Receipt -> {
                        line.setReceivedQty(qty);
                        if (line.getQuantity()!=null) line.setTransitQty(line.getQuantity().subtract(qty).max(ZERO));
                    }
                    case Quality, FabricQuality, AccessoryQuality -> {
                        // 两类生效检验量相加，不能以最后查询到的数量覆盖历史合格量。
                        line.setQualifiedQty(line.getQualifiedQty() == null ? qty : line.getQualifiedQty().add(qty));
                    }
                    case Inbound -> line.setStockInQty(qty);
                    case Reject -> line.setRejectedReturnQty(qty);
                    case Return -> line.setReturnedQty(qty);
                    case Schedule -> line.setScheduledQty(qty);
                    case Progress -> line.setFinishedQty(qty);
                    case Outsource -> line.setOutsourcedQty(qty);
                    case Accept -> line.setAcceptedQty(qty);
                    default -> throw new IllegalStateException("未登记的执行进度");
                }
            }
        }
        if (!hiddenQuality.isEmpty()) {
            // 后一次查询发现无权来源时，清除上一轮可能已经填入的合格量。
            views.values().stream().flatMap(Collection::stream).filter(line -> hiddenQuality.contains(line.getId()))
                    .forEach(line -> line.setQualifiedQty(null));
        }
    }
}
