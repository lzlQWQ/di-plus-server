package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAllocation;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.dao.SettlementLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.SettlementUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.SettlementLine;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.SettlementVO;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.*;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.sale;

/**
 * 财务结算附属行。原单锁与对账入口共享，所有变更追加历史。
 * 外协以原领料价和实耗扣费，内部登记与应付对账互斥。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
public class SettlementService {
    private static final String SALE = "SALE", COOP = "COOP", POSTED = "POSTED";
    private static final String OPEN = "OPEN", CLOSED = "CLOSED", PENDING = "PENDING", REVIEWED = "REVIEWED", PAID = "PAID";
    private static final String FEE = "generateFee", ADJUST = "adjustSettlement", TRANSFER = "transferSettlement";
    private static final Set<String> COMMON = Set.of("reviewSettlement", "unreviewSettlement", "cancelSettlement");
    private static final Set<String> SHIPPING = Set.of(TRANSFER, "closeSettlement", "reopenSettlement");
    private static final Set<String> OUTSIDE = Set.of(FEE, ADJUST, "paySettlement", "reversePayment");
    private final SettlementLineDao states;
    private final FinanceLineDao finance;
    private final StockService stock;
    private final StockReferences stockRefs;
    private final StockDocumentDao stockDocs;
    private final StockLineDao stockRows;
    private final CooperationService cooperation;
    private final CooperationReferences refs;
    private final CooperationAllocation allocation;
    private final CooperationDocumentDao docs;
    private final CooperationLineDao lines;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final BizNoUtil numbers;

    /** 只接受已经过原单范围校验的行键，反向保护直接检查全公司占用。 */
    Map<Long, SettlementLine> current(String type, Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return states.selectList(Wrappers.lambdaQuery(SettlementLine.class)
                .eq(SettlementLine::getSourceType, type).in(SettlementLine::getLineId, ids)
                .eq(SettlementLine::getCurrentFlag, true)).stream().collect(Collectors.toMap(SettlementLine::getLineId, s -> s));
    }

    /** 有结算历史时保留行键，解除全部占用后可冲销原单。 */
    void guard(String type, Collection<Long> ids, boolean deleting) {
        var used = current(type, ids);
        check(used.isEmpty() || !deleting && used.values().stream().allMatch(s -> OPEN.equals(s.status)),
                deleting ? "存在结算历史，请保留来源行" : "请先撤销结算或恢复待结明细");
    }

    /** 核销单反向动作在同一个核销单头锁下复核。 */
    void guardConsumption(Long id) {
        check(!states.exists(Wrappers.lambdaQuery(SettlementLine.class)
                .eq(SettlementLine::getConsumptionId, id).eq(SettlementLine::getCurrentFlag, true)),
                "请先撤销该核销单生成的结算扣费");
    }

    /** 从未转结、已取消或已财审且未登记内部支付的行方可对账。 */
    static boolean available(SettlementLine state) {
        return state == null || OPEN.equals(state.status) || REVIEWED.equals(state.status);
    }

    /** 释放后的旧快照不能覆盖再次过账的实际金额。 */
    static BigDecimal effective(SettlementLine state, BigDecimal original) {
        return state == null || OPEN.equals(state.status) ? original : state.amount;
    }

    /** 结算净额可反推调整和费用，参与计算的列及核销来源均须有权。 */
    Set<Long> readable(Collection<SettlementLine> rows) {
        boolean allowed = coopFields(settle, "settlementStatus", "settlementAmount", "settlementDelta", "settlementFee");
        var costs = allowed && coopFields(settle, "settlementConsumption")
                ? consumptions(chargeIds(rows), null, false) : Map.of();
        return rows.stream().filter(r -> OPEN.equals(r.status) || allowed
                        && (r.consumptionId == null || costs.containsKey(r.consumptionId)))
                .map(SettlementLine::getLineId).collect(Collectors.toSet());
    }

    /** 当前结算批次实际用到的核销记录。 */
    private List<Long> chargeIds(Collection<SettlementLine> rows) {
        return rows.stream().map(SettlementLine::getConsumptionId).filter(Objects::nonNull).distinct().toList();
    }

    /** 校验原单字段、原料来源及价格查看权。 */
    private boolean coopFields(CooperationKind kind, String... keys) {
        return granted(kind.permission + "query") && Arrays.stream(keys).allMatch(k -> cooperation.authorized(kind, k));
    }

    /** 只读视图始终按操作范围，不使用人员关联附带的额外只读权限。 */
    @Transactional(readOnly = true)
    public SettlementVO detail(boolean shipping, Long id) {
        if (shipping) {
            stock.require(sale, "settlement");
            return shipment(stockHead(id, false));
        }
        cooperation.require(settle, "settlement");
        return external(coopHead(settle, id, false), true);
    }

    /** 锁定已过账销售出库，仓库、客户及各行来源再按原单引用服务复核。 */
    private StockDocument stockHead(Long id, boolean lock) {
        permit(List.of("number", "status", "warehouseId", "customerId", "lines", "lotId", "amount",
                "settlementStatus", "settlementNumber", "settlementAmount").stream().allMatch(k -> stock.authorized(sale, k)));
        var query = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getId, id)
                .eq(StockDocument::getKind, sale.name()).eq(StockDocument::getStatus, POSTED);
        // 权限增强拒绝已有的 SQL 尾句。与对账选源相同，仅给增强后的查询追加固定行锁。
        var doc = stockDocs.selectOne(scopes.query(query, sale.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)
                .last(lock, "FOR UPDATE"));
        check(doc != null, "仅允许结算有权的已过账销售出库单");
        return doc;
    }

    /** 批量加载销售出库明细，只允许当前授权客户、仓库、批次及销售订单。 */
    private SettlementVO shipment(StockDocument doc) {
        var rows = stockRows.selectList(Wrappers.lambdaQuery(StockLine.class).eq(StockLine::getDocumentId, doc.id)
                .orderByAsc(StockLine::getSequence, StockLine::getId));
        stockRefs.preload(sale, List.of(doc), rows);
        permit(stockRefs.canSeeWarehouse(doc.warehouseId) && stockRefs.label(sale, "customerId", doc.customerId) != null);
        var existing = current(SALE, rows.stream().map(StockLine::getId).toList());
        var result = new ArrayList<SettlementVO.Row>();
        for (var item : rows) {
            if (!stockRefs.canSeeLot(item.lotId)
                    || item.salesLineId != null && stockRefs.label(sale, "salesLineId", item.salesLineId) == null
                    || item.sourceLineId != null && stockRefs.label(sale, "sourceLineId", item.sourceLineId) == null) continue;
            var line = existing.get(item.id);
            if (item.amount != null) result.add(row(item.id, item.sequence, item.amount, line, null));
        }
        return new SettlementVO(doc.id, doc.version, doc.number, result, List.of());
    }

    /** 指定业务、单头和部门创建人范围，读取对应外协单据。 */
    private CooperationDocument coopHead(CooperationKind kind, Long id, boolean lock) {
        permit(coopFields(kind, "number", "status"));
        var query = Wrappers.lambdaQuery(CooperationDocument.class).eq(CooperationDocument::getId, id)
                .eq(CooperationDocument::getKind, kind.name());
        var doc = docs.selectOne(scopes.query(query, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy)
                .last(lock, "FOR UPDATE"));
        check(doc != null && (kind == process || POSTED.equals(doc.status)), "原单未过账或来源已不可见");
        return doc;
    }

    /** 原结算行 -> 入库仓 -> 加工单及工厂，任意一级失权即拒绝。 */
    private SettlementVO external(CooperationDocument doc, boolean options) {
        permit(coopFields(settle, "sourceId", "sourceLineId", "amount", "settlementStatus", "settlementAmount",
                "settlementFee", "settlementDelta") && coopFields(processin, "sourceId", "warehouseId")
                && coopFields(process, "factoryId"));
        var receipt = coopHead(processin, doc.sourceId, false);
        var order = coopHead(process, receipt.sourceId, false);
        refs.preload(process, List.of(order), List.of());
        permit(refs.canSeeWarehouse(receipt.warehouseId) && refs.label(process, "factoryId", order.factoryId) != null);
        var rows = children(doc.id);
        allocation.preload(settle, List.of(doc), rows);
        permit(allocation.label(settle, "sourceId", receipt.id) != null);
        var existing = current(COOP, rows.stream().map(CooperationLine::getId).toList());
        var costs = coopFields(settle, "settlementConsumption")
                ? consumptions(chargeIds(existing.values()), order.id, false) : Map.<Long, SettlementVO.Consumption>of();
        var result = new ArrayList<SettlementVO.Row>();
        for (var item : rows) {
            if (allocation.label(settle, "sourceLineId", item.sourceLineId) == null || item.amount == null) continue;
            var line = existing.get(item.id);
            // 历史行也必须命中本次按工厂、加工单、仓库、领料和核销权限重读的结果。
            SettlementVO.Consumption cost = null;
            if (line != null && line.consumptionId != null) {
                cost = costs.get(line.consumptionId);
                if (cost == null) continue;
            }
            result.add(row(item.id, item.seq, item.amount, line, cost));
        }
        return new SettlementVO(doc.id, doc.version, doc.number, result, options ? choices(order.id) : List.of());
    }

    /** 由授权核销资料取得单号及管理端只读键 -> 按原有金额与内部支付字段权组装结算行。 */
    private SettlementVO.Row row(Long id, Integer sequence, BigDecimal gross, SettlementLine line, SettlementVO.Consumption cost) {
        // 无关联、无权或开放应用均不增加核销原档主键，禁止从未授权快照直接取值。
        String consumptionId = cost != null && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN
                && RequestUtil.getOpenAccount() == null ? cost.id().toString() : null;
        // 保留内部支付额的独立查看权和原行标识。
        return new SettlementVO.Row(id, sequence, money(gross).toPlainString(), line == null ? OPEN : line.status,
                line == null ? null : line.number, money(effective(line, gross)).toPlainString(),
                line == null || SALE.equals(line.sourceType) ? null : line.fee.toPlainString(),
                line == null || SALE.equals(line.sourceType) ? null : line.delta.toPlainString(),
                line == null || SALE.equals(line.sourceType) || !fields.canView(settle.resource, "settlementPayment")
                        ? null : line.payment.toPlainString(), cost == null ? null : cost.number(), consumptionId);
    }

    /** 核销实耗只取面辅料领料原行价，不含核销损耗，不使用当前物料价。 */
    private List<CooperationLine> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .eq(CooperationLine::getDocumentId, id).orderByAsc(CooperationLine::getSeq, CooperationLine::getId));
    }

    /** 获取同一加工单仍可扣费的核销单，查询阶段不锁定或占用。 */
    private List<SettlementVO.Consumption> choices(Long orderId) {
        if (!granted(settle.permission + FEE) || !coopFields(settle, "settlementConsumption")
                || !coopFields(consume, "quantity", "sourceLineId", "sourceId")) return List.of();
        var picks = new ArrayList<Long>();
        for (var kind : List.of(fabricpick, accessorypick)) {
            if (!coopFields(kind, "price", "sourceId", "warehouseId")) continue;
            var query = Wrappers.lambdaQuery(CooperationDocument.class).select(CooperationDocument::getId)
                    .eq(CooperationDocument::getKind, kind.name()).eq(CooperationDocument::getSourceId, orderId)
                    .eq(CooperationDocument::getStatus, POSTED);
            docs.selectList(scopes.query(query, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy))
                    .forEach(p -> picks.add(p.id));
        }
        if (picks.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(CooperationDocument.class).select(CooperationDocument::getId)
                .eq(CooperationDocument::getKind, consume.name()).in(CooperationDocument::getSourceId, picks)
                .eq(CooperationDocument::getStatus, POSTED).orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        var ids = docs.selectList(scopes.query(query, consume.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy))
                .stream().map(CooperationDocument::getId).toList();
        if (ids.isEmpty()) return List.of();
        var used = states.selectList(Wrappers.lambdaQuery(SettlementLine.class).select(SettlementLine::getConsumptionId)
                .eq(SettlementLine::getCurrentFlag, true).in(SettlementLine::getConsumptionId, ids))
                .stream().map(SettlementLine::getConsumptionId).collect(Collectors.toSet());
        return List.copyOf(consumptions(ids.stream().filter(id -> !used.contains(id)).toList(), orderId, false).values());
    }

    /** 按单头及领料类别批量校验核销，避免候选、对账及历史回显逐行查询。 */
    private Map<Long, SettlementVO.Consumption> consumptions(List<Long> ids, Long orderId, boolean lock) {
        if (ids.isEmpty() || !coopFields(consume, "quantity", "sourceLineId", "sourceId", "number", "status", "warehouseId")) {
            return Map.of();
        }
        var query = Wrappers.lambdaQuery(CooperationDocument.class).eq(CooperationDocument::getKind, consume.name())
                .in(CooperationDocument::getId, ids).eq(CooperationDocument::getStatus, POSTED)
                .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        var headers = docs.selectList(scopes.query(query, consume.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy)
                .last(lock, "FOR UPDATE"))
                .stream().filter(doc -> refs.canSeeWarehouse(doc.warehouseId)).toList();
        if (headers.isEmpty()) return Map.of();
        var requested = headers.stream().map(CooperationDocument::getSourceId).filter(Objects::nonNull).distinct().toList();
        if (requested.isEmpty()) return Map.of();
        var authorized = new HashMap<Long, CooperationDocument>();
        for (var kind : List.of(fabricpick, accessorypick)) {
            if (!coopFields(kind, "price", "warehouseId", "sourceId", "number", "status")) continue;
            var source = Wrappers.lambdaQuery(CooperationDocument.class)
                    .select(CooperationDocument::getId, CooperationDocument::getWarehouseId)
                    .eq(CooperationDocument::getKind, kind.name()).eq(CooperationDocument::getStatus, POSTED)
                    .eq(orderId != null, CooperationDocument::getSourceId, orderId).in(CooperationDocument::getId, requested);
            docs.selectList(scopes.query(source, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy))
                    .forEach(doc -> authorized.put(doc.id, doc));
        }
        if (authorized.isEmpty()) return Map.of();
        var original = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getPrice)
                .in(CooperationLine::getDocumentId, authorized.keySet()))
                .stream().collect(Collectors.toMap(CooperationLine::getId, row -> row));
        var details = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getDocumentId, CooperationLine::getSourceLineId, CooperationLine::getQuantity)
                .in(CooperationLine::getDocumentId, headers.stream().map(CooperationDocument::getId).toList()));
        allocation.preload(consume, headers, details);
        var grouped = details.stream().collect(Collectors.groupingBy(CooperationLine::getDocumentId));
        var result = new LinkedHashMap<Long, SettlementVO.Consumption>();
        for (var doc : headers) {
            var pick = authorized.get(doc.sourceId);
            if (pick == null || !Objects.equals(pick.warehouseId, doc.warehouseId)
                    || allocation.label(consume, "sourceId", doc.sourceId) == null) continue;
            var items = grouped.getOrDefault(doc.id, List.of());
            if (items.stream().anyMatch(r -> allocation.label(consume, "sourceLineId", r.sourceLineId) == null)) continue;
            var cost = charge(items, original, doc.sourceId);
            if (cost != null) result.put(doc.id, new SettlementVO.Consumption(doc.id, doc.version, doc.number, cost.toPlainString()));
        }
        return result;
    }

    /** 扣费以实际消耗计价，不含损耗。缺价、跨领料单或无正额时禁止生成费用。 */
    static BigDecimal charge(List<CooperationLine> items, Map<Long, CooperationLine> original, Long pickId) {
        var total = BigDecimal.ZERO;
        for (var item : items) {
            var row = original.get(item.sourceLineId);
            if (row == null || !pickId.equals(row.documentId) || row.price == null || row.price.signum() < 0) return null;
            total = total.add(item.quantity.multiply(row.price));
        }
        var value = money(total);
        return value.signum() > 0 && value.precision() <= 20 ? value : null;
    }

    /** 校验操作及来源 -> 锁原单 -> 检查对账占用 -> 原子写结算行、原单版本和脱敏审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String update(boolean shipping, String action, SettlementUpdateDTO input) {
        validate(shipping, action, input);
        StockDocument shipment = null;
        CooperationDocument outsourcing = null;
        SettlementVO view;
        if (shipping) {
            stock.require(sale, action);
            shipment = stockHead(input.id(), true);
            view = shipment(shipment);
        } else {
            cooperation.require(settle, action);
            outsourcing = coopHead(settle, input.id(), true);
            view = external(outsourcing, FEE.equals(action));
        }
        check(view.version().equals(input.version()), "原单或结算已更新，请刷新");
        var selected = view.rows().stream().filter(r -> input.lineIds().contains(r.lineId())).toList();
        check(selected.size() == input.lineIds().size(), "存在不可用的结算行，请刷新");
        String type = shipping ? SALE : COOP;
        check(finance.allocations(type, input.lineIds(), null).isEmpty(), "明细已被对账占用，请先撤销对账");
        var old = current(type, input.lineIds());
        // 外协沿用原单号，成品批转在全部行校验通过后才占用新号。
        var number = view.number();
        if (shipping && !SHIPPING.contains(action)) {
            // 同一张结算单必须整体流转，不能只申请其中一部分或跨结算单混审。
            var batch = selected.getFirst().number();
            check(batch != null && selected.stream().allMatch(r -> batch.equals(r.number()))
                    && states.selectCount(Wrappers.lambdaQuery(SettlementLine.class)
                    .eq(SettlementLine::getDocumentId, view.id()).eq(SettlementLine::getSourceType, SALE)
                    .eq(SettlementLine::getCurrentFlag, true).eq(SettlementLine::getNumber, batch)) == selected.size(),
                    "请勾选同一结算号的全部明细");
            number = batch;
        }
        BigDecimal fee = null;
        if (!shipping) {
            if (Set.of("paySettlement", "reversePayment").contains(action)) permit(fields.canView(settle.resource, "settlementPayment"));
            if (ADJUST.equals(action)) edit(old.get(input.lineIds().getFirst()), "settlementDelta");
            if (FEE.equals(action)) {
                edit(old.get(input.lineIds().getFirst()), "settlementConsumption");
                check(view.consumptions().stream().anyMatch(c -> c.id().equals(input.consumptionId())), "请选择本加工单未扣费的核销单");
                var receipt = coopHead(processin, outsourcing.sourceId, false);
                var source = consumptions(List.of(input.consumptionId()), receipt.sourceId, true).get(input.consumptionId());
                check(source != null && input.consumptionVersion().equals(source.version()) && view.consumptions().contains(source),
                        "核销来源已变更，请刷新");
                guardConsumption(input.consumptionId());
                fee = new BigDecimal(source.fee());
            }
        }
        // 整批核对状态、金额和支付条件。末行不合格时不应发号或提前替换前行快照。
        var changes = new ArrayList<SettlementLine>(selected.size());
        for (var item : selected) {
            // 逐行生成新快照，未写库前共同持有原单锁。
            changes.add(transition(shipping, action, item, input, fee));
        }
        // 等待原单和行占用校验期间会话可能失效。先复核再发号或替换快照，原单写入时仍须复核。
        RequestUtil.verifyCurrentSession();
        if (TRANSFER.equals(action)) {
            // 全部有效的出货行共用一个结算号，后续财审按该号整批流转。
            number = numbers.generateOrderNo(BizOrderTypeEnum.FINANCE_DISPATCH_SETTLE);
        }
        for (var next : changes) {
            // 释放或关闭待结时退出原批次，保留旧快照用于追溯。
            next.number = OPEN.equals(next.status) || CLOSED.equals(next.status) ? null : number;
            // 按同一个稳定来源行键切换当前快照，任何一次写入失败回滚整批。
            save(old.get(next.lineId), next);
        }
        if (shipping) stock.recordSettlement(shipment, action);
        else cooperation.recordSettlement(outsourcing, action);
        return input.id().toString();
    }

    /** 首次登记检查新增填写权，原记录变更检查修改权。 */
    private void edit(SettlementLine old, String key) {
        boolean create = old == null || OPEN.equals(old.status);
        permit(fields.canView(settle.resource, key) && fields.canEdit(settle.resource + (create ? "Create" : ""), key));
    }

    /** 动作与专用输入严格成对，拒绝混入其他动作字段。 */
    static void validate(boolean shipping, String action, SettlementUpdateDTO input) {
        check(COMMON.contains(action) || (shipping ? SHIPPING : OUTSIDE).contains(action), "结算动作与来源不相符");
        check(new HashSet<>(input.lineIds()).size() == input.lineIds().size(), "结算行不能重复");
        check(ADJUST.equals(action) == (input.delta() != null) && FEE.equals(action) == (input.consumptionId() != null)
                        && FEE.equals(action) == (input.consumptionVersion() != null),
                "本次动作的调整额或核销来源不正确");
        check(!Set.of(ADJUST, FEE).contains(action) || input.lineIds().size() == 1, "费用或调整须逐行处理");
    }

    /** 合法状态机。原金额不可改；修改已财审金额后必须重新财审，内部支付必须先冲销。 */
    static SettlementLine transition(boolean shipping, String action, SettlementVO.Row row, SettlementUpdateDTO input, BigDecimal fee) {
        var line = new SettlementLine();
        line.sourceType = shipping ? SALE : COOP;
        line.actionCode = action;
        line.documentId = input.id();
        line.lineId = row.lineId();
        line.currentFlag = true;
        line.version = 0;
        line.delta = row.delta() == null ? BigDecimal.ZERO : new BigDecimal(row.delta());
        line.fee = row.fee() == null ? BigDecimal.ZERO : new BigDecimal(row.fee());
        line.payment = BigDecimal.ZERO;
        var before = row.status();
        line.status = switch (action) {
            case "closeSettlement" -> OPEN.equals(before) ? CLOSED : null;
            case "reopenSettlement" -> CLOSED.equals(before) ? OPEN : null;
            case TRANSFER -> OPEN.equals(before) ? PENDING : null;
            case "cancelSettlement" -> PENDING.equals(before) ? OPEN : null;
            case "reviewSettlement" -> PENDING.equals(before) || !shipping && OPEN.equals(before) ? REVIEWED : null;
            case "unreviewSettlement" -> REVIEWED.equals(before) ? PENDING : null;
            case "paySettlement" -> REVIEWED.equals(before) ? PAID : null;
            case "reversePayment" -> PAID.equals(before) ? REVIEWED : null;
            case FEE, ADJUST -> Set.of(OPEN, PENDING, REVIEWED).contains(before) ? PENDING : null;
            default -> null;
        };
        check(line.status != null, "请检查所选明细的结算状态");
        if (ADJUST.equals(action)) {
            check(input.delta().compareTo(line.delta) != 0, "调整额没有变化");
            line.delta = input.delta();
        }
        if (FEE.equals(action)) {
            check(line.fee.signum() == 0, "已有扣费，请先撤销原扣费");
            line.fee = fee;
            line.consumptionId = input.consumptionId();
        }
        if (OPEN.equals(line.status)) {
            line.fee = BigDecimal.ZERO;
            line.delta = BigDecimal.ZERO;
        }
        line.amount = money(new BigDecimal(row.original()).add(line.delta).subtract(line.fee));
        check(line.amount.signum() >= 0 && line.amount.precision() <= 20, "结算净额不能为负数或超出金额上限");
        if (PAID.equals(line.status)) {
            check(line.amount.signum() > 0, "内部支付登记金额须大于零");
            line.payment = line.amount;
        }
        return line;
    }

    /** 历史记录退出当前占用后保留原值。唯一键与原单锁共同防止重复登记。 */
    private void save(SettlementLine prior, SettlementLine next) {
        if (prior != null) {
            if (next.fee.signum() > 0 && next.consumptionId == null) next.consumptionId = prior.consumptionId;
            // 状态与来源必须符合刚刚复核的记录，版本由乐观锁插件校验。
            var where = Wrappers.lambdaUpdate(SettlementLine.class).eq(SettlementLine::getDocumentId, next.documentId)
                    .eq(SettlementLine::getLineId, next.lineId).eq(SettlementLine::getId, prior.id)
                    .eq(SettlementLine::getSourceType, next.sourceType).eq(SettlementLine::getStatus, prior.status)
                    .eq(SettlementLine::getCurrentFlag, true).set(SettlementLine::getCurrentFlag, null);
            var revision = new SettlementLine();
            revision.version = prior.version;
            check(states.update(revision, where) == 1, "结算行已更新，请刷新后重试");
        }
        check(states.insert(next) == 1, "登记结算失败");
    }

    /** 与原往来对账按分入账的四舍五入口径保持一致。 */
    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
