package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.WarningPurchaseDao;
import com.diluxue.diplus.boot.module.business.order.dao.WarningPurchaseDao.Purchase;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao.Safety;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockWarningPurchaseVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockWarningPurchaseVO.History;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.warning;
import static com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.require;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.check;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.granted;
import static java.math.BigDecimal.ZERO;

/**
 * 同仓、同物料、同单位的安全库存采购。转单按生效单据及仓库串行，当前采购入口仍负责整单建档与审计。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class StockWarningPurchaseService {
    private final StockReportSources sources;
    private final StockReferences references;
    private final StockLots lots;
    private final StockDocumentDao documents;
    private final StockLotDao lotDao;
    private final WarningPurchaseDao purchases;
    private final SupplyDao supply;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final ObjectProvider<TradeOrderService> orders;

    /** 仓库和物料必须来自已授权的生效设置。 */
    private record Source(Safety rule, Item item, String warehouse, OrderKind kind) {}

    /**
     * 执行流程：复核预警与物料 -> 在同一快照计算可用、采购占用及历史。
     * @param id 原预警行主键
     * @return 测算及转单历史
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StockWarningPurchaseVO preview(Long id) {
        // 预览不申请写锁，不预先占用额度。
        return calculate(source(id), null);
    }

    /**
     * 执行流程：复核新增权与来源 -> 锁内重算 -> 原采购服务创建草稿 -> 同事务保存唯一关联。
     * @param id 原预警行主键
     * @param input 按对应采购单字段授权提交的完整草稿
     * @return 新建采购主键，保存任一步失败则整体回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(Long id, TradeOrderAddDTO input) {
        // 使用真实控制器对应的采购类型，不接受请求中的资源代码。
        var kind = OrderKind.current();
        require(granted("order:" + kind.resource.toLowerCase(Locale.ROOT) + ":add"));
        fields.requireEdit(kind.resource + "Create", "warehouse");
        fields.requireEdit(kind.resource + "Create", "lines");
        for (var key : List.of("itemId", "unitName", "quantity")) {
            fields.requireEdit(kind.resource + "LineCreate", key);
        }
        // 持锁重读避免两个并发请求同时消费同一缺口。
        var source = locked(id);
        require(source.kind == kind);
        var result = calculate(source, null);
        validate(input, result);
        // 复用采购单号、阶梯价、调价授权、扩展字段、审核与变更审计。
        var orderId = orders.getObject().create(input);
        var rule = source.rule;
        check(purchases.bind(Long.valueOf(orderId), id, rule.warehouseId(), source.warehouse, rule.materialId(),
                rule.unit(), new BigDecimal(result.suggestedQuantity()), RequestUtil.getRequestUserId()) == 1,
                "采购实际保存结果与预警不一致，请检查采购字段授权");
        return orderId;
    }

    /** 执行流程：复核页面和来源字段 -> 找出有效且有权的规则 -> 按实际物料类型复核采购权限。 */
    private Source source(Long id) {
        require(granted("stock:warning:purchase"));
        var keys = sources.access(warning, false);
        for (var key : List.of("transitQuantity", "draftQuantity", "suggestedQuantity", "purchaseHistory")) {
            require(fields.canView(warning.resource, key));
        }
        // 与库存预警相同的仓库、建档部门、创建人和物料可见范围。
        var warehouses = sources.warehouses(null);
        var rule = sources.safety(warehouses.keySet()).stream()
                .filter(r -> r.id().equals(id) && r.materialId() != null && r.styleId() == null).findFirst().orElse(null);
        require(rule != null && warehouses.containsKey(rule.warehouseId()));
        var product = new Product(rule.materialId(), null);
        var item = sources.items(warning, keys, Set.of(product)).get(product);
        require(item != null && item.visible().containsAll(List.of("warehouseName", "category", "itemCode", "itemName",
                "unit", "balance", "reserved", "available", "lowerQuantity", "upperQuantity", "warningStatus")));
        check(StringUtils.isNotBlank(rule.unit()), "请先为安全库存设置采购单位");
        // 采购单号、状态、物料和数量采用采购进度同一套来源权限。
        var kind = "辅料".equals(item.category()) ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        require(SupplyService.canReadPurchase(kind, fields) && fields.canView(kind.resource, "warehouse")
                && fields.canView(kind.resource + "Line", "unitName"));
        var label = warehouses.get(rule.warehouseId());
        return new Source(rule, item, label.length() <= 160 ? label : sources.purchaseWarehouseName(rule.warehouseId()), kind);
    }

    /** 保持与安全库存审核一致的锁顺序，等待完成后重新读取权限和来源。 */
    private Source locked(Long id) {
        var before = source(id);
        var rule = before.rule;
        references.lockWarningWarehouse(rule.warehouseId());
        require(documents.lock(rule.documentId()) != null);
        var after = source(id);
        check(rule.equals(after.rule) && before.kind == after.kind, "安全库存已变更，请重新测算");
        return after;
    }

    /** 执行流程：沿用预警的批次可用量 -> 核对采购与过账范围 -> 一次计算草稿、在途与转单历史。 */
    private StockWarningPurchaseVO calculate(Source source, Long reopening) {
        var rule = source.rule;
        var warehouse = source.warehouse;
        // 与库存预警按仓库、物料和单位分组合计，预占已从可用量中扣减，不能二次扣减。
        var stock = lots.list(Set.of(rule.warehouseId()), false).stream()
                .filter(l -> rule.materialId().equals(l.materialId) && rule.warehouseId().equals(l.warehouseId)
                        && l.styleId == null && rule.unit().equals(l.unit)).toList();
        var balance = stock.stream().map(l -> l.balance).reduce(ZERO, BigDecimal::add);
        var available = stock.stream().map(l -> l.available).reduce(ZERO, BigDecimal::add);
        // 普通采购可用名称、编码或完整标签，重名时不能将同一采购抵扣到多个仓库。
        var rows = purchases.purchases(source.kind.name(), rule.warehouseId(), rule.materialId(), rule.unit(), rule.id(),
                resolver.resolve(source.kind.scope));
        require(rows.stream().allMatch(p -> p != null && p.visible()));
        check(rows.stream().noneMatch(Purchase::ambiguous), "普通采购的仓库名称或编码存在歧义，请确认仓库后重新测算");
        var executed = executed(rows, rule, reopening);
        var quantities = totals(rows, executed, rule, available, reopening);
        var item = source.item;
        return new StockWarningPurchaseVO(rule.id().toString(), item.category(), rule.materialId().toString(),
                item.code(), item.name(), warehouse, rule.unit(), number(balance), number(balance.subtract(available)),
                number(available), number(rule.lowerQuantity()), number(rule.upperQuantity()), number(quantities.draft),
                number(quantities.transit), number(quantities.suggestion), quantities.history);
    }

    /**
     * 已入库和不良退货不再是未来可到货量。在途预留已分摊到实存的部分由批次可用量体现。
     * 执行流程：批量核验参与计算的进度行范围 -> 按采购明细净额归集，缺权限时不提供部分结果。
     */
    private Map<Long, BigDecimal> executed(List<Purchase> rows, Safety rule, Long reopening) {
        var ids = rows.stream().filter(p -> "APPROVED".equals(p.status()) || "FINANCED".equals(p.status())
                || "CLOSED".equals(p.status()) && p.id().equals(reopening)).map(Purchase::lineId).toList();
        var amounts = new HashMap<Long, BigDecimal>();
        if (ids.isEmpty()) return amounts;
        // 同仓普通采购及转单都按采购明细追踪，防止同物料多行互相冲抵。
        for (var kind : List.of(SupplyKind.Inbound, SupplyKind.Reject, SupplyKind.Transit)) {
            var query = Wrappers.lambdaQuery(SupplyRecord.class)
                    .select(SupplyRecord::getId, SupplyRecord::getPurchaseId, SupplyRecord::getWarehouseId,
                            SupplyRecord::getMaterialId, SupplyRecord::getQuantity)
                    .eq(SupplyRecord::getKind, kind.name()).in(SupplyRecord::getPurchaseId, ids);
            if (kind == SupplyKind.Transit) query.in(SupplyRecord::getStatus, "DRAFT", "APPROVED");
            else query.eq(SupplyRecord::getStatus, kind.posting ? "POSTED" : "APPROVED");
            var records = supply.selectList(query);
            if (records.isEmpty()) continue;
            require(granted(kind.permission + "query") && fields.canView(kind.resource, "status")
                    && fields.canView(kind.resource, "quantity") && fields.canView(kind.resource, "purchaseId")
                    && fields.canView(kind.resource, "materialId") && fields.canView(kind.resource, "warehouseId"));
            var filter = Wrappers.lambdaQuery(SupplyRecord.class)
                    .in(SupplyRecord::getId, records.stream().map(r -> r.id).toList());
            require(supply.selectCount(scopes.query(filter, kind.scope, SupplyRecord::getDepartmentId)) == records.size());
            // 分仓收货必须具备每个实际仓的权限，不能把其他仓已到货的数量继续视作本仓待补。
            var warehouses = sources.warehouses(null);
            require(records.stream().allMatch(r -> rule.materialId().equals(r.materialId)
                    && (r.warehouseId == null ? kind == SupplyKind.Transit : warehouses.containsKey(r.warehouseId))));
            if (kind == SupplyKind.Transit) {
                records = lotDao.pendingTransit(records.stream().map(r -> r.purchaseId).distinct().toList());
            }
            for (var r : records) amounts.merge(r.purchaseId, r.quantity, BigDecimal::add);
        }
        return amounts;
    }

    /** 转单过程不允许客户端提供抵扣额。 */
    record Totals(BigDecimal draft, BigDecimal transit, BigDecimal suggestion, List<History> history) {}

    /** 先过滤已释放单据，再分行截断在途余量。可用加有效补货低于下限时补到上限，无上限补到下限。 */
    static Totals totals(List<Purchase> purchases, Map<Long, BigDecimal> executed, Safety rule, BigDecimal available,
                         Long reopening) {
        var draft = ZERO;
        var transit = ZERO;
        var history = new ArrayList<History>();
        for (var p : purchases) {
            if (rule.id().equals(p.safetyLineId())) {
                history.add(new History(p.id().toString(), p.orderNo(), p.status(), number(p.quantity())));
            }
            if ("DRAFT".equals(p.status())) draft = draft.add(p.quantity());
            if ("APPROVED".equals(p.status()) || "FINANCED".equals(p.status())) {
                transit = transit.add(remaining(p, executed));
            }
        }
        var projected = available.add(draft).add(transit);
        var target = rule.upperQuantity() == null ? rule.lowerQuantity() : rule.upperQuantity();
        var suggestion = projected.compareTo(rule.lowerQuantity()) < 0 ? target.subtract(projected).max(ZERO) : ZERO;
        // 恢复草稿和反结案需重新取得当前余量，避免作废释放后被新草稿占用又重复恢复。
        if (reopening != null) {
            var prior = purchases.stream().filter(p -> p.id().equals(reopening)
                    && rule.id().equals(p.safetyLineId())).findFirst().orElse(null);
            check(prior != null && remaining(prior, executed).compareTo(suggestion) <= 0,
                    "预警缺口不足以恢复原采购，请核对已转采购及库存");
        }
        return new Totals(draft, transit, suggestion, List.copyOf(history));
    }

    /** 按行截断，超收行不能消耗其他行的剩余额度。 */
    private static BigDecimal remaining(Purchase row, Map<Long, BigDecimal> executed) {
        return row.quantity().subtract(executed.getOrDefault(row.lineId(), ZERO)).max(ZERO);
    }

    /** 单条完整采购明细须与本次测算严格一致，禁止带入其他需求来源。 */
    static void validate(TradeOrderAddDTO input, StockWarningPurchaseVO expected) {
        check(input != null && expected.warehouseName().equals(input.getWarehouse()) && input.getLines() != null
                && input.getLines().size() == 1, "预警转单仅允许原仓库及一条采购明细");
        var line = input.getLines().getFirst();
        check(line != null && line.getRequisitionLineId() == null && line.getProcessingLineId() == null
                && line.getSourceOrderId() == null && line.getSourceOrderVersion() == null && line.getSourceBomId() == null
                && (line.getSourceLineIds() == null || line.getSourceLineIds().isEmpty()), "预警转单不能混用其他业务来源");
        var qty = new BigDecimal(expected.suggestedQuantity());
        check(qty.signum() > 0 && line.getQuantity() != null && qty.compareTo(line.getQuantity()) == 0
                && expected.itemId().equals(String.valueOf(line.getItemId())) && expected.unit().equals(line.getUnitName()),
                "库存预警已满足或采购需求有变化，请重新测算");
    }

    /**
     * 已授权采购单详情仅提示来源约束，不返回生效设置或仓库主键。
     * @param orderId 当前采购单主键
     * @return 是否为预警转单
     */
    public boolean linked(Long orderId) {
        return purchases.source(orderId) != null;
    }

    /**
     * 执行流程：确认存在预警关联 -> 限制编辑维度，保留供应商、价格及正常补充资料的修改能力。
     * @param row 合并字段后的采购单
     * @param old 原采购单
     * @param lines 合并后的明细
     * @param existing 原明细
     */
    public void guardUpdate(TradeOrderEntity row, TradeOrderEntity old, List<OrderLineEntity> lines,
                            List<OrderLineEntity> existing) {
        if (!linked(old.getId())) return;
        check(Objects.equals(row.getWarehouse(), old.getWarehouse()) && lines.size() == 1 && existing.size() == 1,
                "预警采购不能换仓或增删明细");
        var before = existing.getFirst();
        var after = lines.getFirst();
        check(Objects.equals(before.getId(), after.getId()) && Objects.equals(before.getItemId(), after.getItemId())
                && Objects.equals(before.getUnitName(), after.getUnitName()) && after.getQuantity() != null
                && before.getQuantity().compareTo(after.getQuantity()) == 0 && after.getRequisitionLineId() == null
                && after.getProcessingLineId() == null && after.getSourceOrderId() == null && after.getSourceBomId() == null
                && after.getSourceOrderVersion() == null && (after.getSourceLineIds() == null || after.getSourceLineIds().isEmpty()),
                "预警采购不能变更物料、单位、数量或来源，请作废后重新转单");
    }

    /**
     * 执行流程：从已核权采购单解析预警来源 -> 在原规则锁内重新核定可恢复的额度。
     * @param orderId 待恢复或反结案的采购单
     */
    public void guardRestore(Long orderId) {
        var sourceId = purchases.source(orderId);
        if (sourceId == null) return;
        var source = locked(sourceId);
        require(source.kind == OrderKind.current());
        calculate(source, orderId);
    }

    /** 不使用科学计数法，保留未设上限的空值。 */
    private static String number(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}
