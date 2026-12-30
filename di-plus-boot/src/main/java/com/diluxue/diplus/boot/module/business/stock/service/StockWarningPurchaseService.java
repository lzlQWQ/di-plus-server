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
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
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
import java.util.stream.Collectors;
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
        var current = readSources(List.of(id)).getFirst();
        return calculate(current, null, lots.list(Set.of(current.rule.warehouseId()), false), StockReportSources.adminReferences());
    }

    /**
     * 执行流程：复核新增权与来源 -> 锁内重算 -> 原采购服务创建草稿 -> 同事务保存唯一关联。
     * @param id 原预警行主键
     * @param additionalIds 同仓同类的其余安全库存明细主键，顺序对应其余采购行
     * @param input 按对应采购单字段授权提交的完整草稿
     * @return 新建采购主键，保存任一步失败则整体回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(Long id, List<Long> additionalIds, TradeOrderAddDTO input) {
        // 使用真实控制器对应的采购类型，不接受请求中的资源代码。
        var kind = OrderKind.current();
        require(granted("order:" + kind.resource.toLowerCase(Locale.ROOT) + ":add"));
        fields.requireEdit(kind.resource + "Create", "warehouse");
        fields.requireEdit(kind.resource + "Create", "lines");
        for (var key : List.of("itemId", "unitName", "quantity")) {
            fields.requireEdit(kind.resource + "LineCreate", key);
        }
        var ids = new ArrayList<Long>();
        ids.add(id);
        if (additionalIds != null) ids.addAll(additionalIds);
        check(ids.size() <= 50 && ids.stream().allMatch(key -> key != null && key > 0)
                && ids.stream().distinct().count() == ids.size(), "最多选择 50 条预警，不能重复或为空");
        var selected = locked(ids);
        for (var source : selected) {
            if (source.rule.color() != null) {
                fields.requireEdit(kind.resource + "LineCreate", "color");
                if (source.rule.materialBarcode() != null) {
                    require(source.item.visible().contains("materialBarcode"));
                    fields.requireEdit(kind.resource + "LineCreate", "colorCode");
                }
            }
            if (source.rule.spec() != null) fields.requireEdit(kind.resource + "LineCreate", "spec");
        }
        // 批量读取本仓实存，逐行复核在途、占用、来源和数量。任何一条变化都终止整张草稿。
        var stock = lots.list(Set.of(selected.getFirst().rule.warehouseId()), false);
        var results = selected.stream().map(source -> calculate(source, null, stock, false)).toList();
        validate(input, results);
        // 复用采购单号、阶梯价、调价授权、扩展字段、审核与变更审计。
        var orderId = orders.getObject().create(input);
        for (int i = 0; i < selected.size(); i++) {
            var source = selected.get(i);
            var rule = source.rule;
            check(purchases.bind(Long.valueOf(orderId), rule.id(), rule.warehouseId(), source.warehouse,
                    rule.materialId(), rule.unit(), purchaseColorCode(results.get(i)), new BigDecimal(results.get(i).suggestedQuantity()),
                    RequestUtil.getRequestUserId()) == 1, "采购实际保存结果与预警不一致，请检查采购字段授权");
        }
        return orderId;
    }

    /** 执行流程：复核页面和来源字段 -> 找出有效且有权的规则 -> 按实际物料类型复核采购权限。 */
    private List<Source> readSources(List<Long> ids) {
        require(granted("stock:warning:purchase"));
        var keys = sources.access(warning, false);
        for (var key : List.of("transitQuantity", "draftQuantity", "suggestedQuantity", "purchaseHistory")) {
            require(fields.canView(warning.resource, key));
        }
        // 与库存预警相同的仓库、建档部门、创建人和物料可见范围。
        var warehouses = sources.warehouses(null);
        var requested = Set.copyOf(ids);
        var rules = sources.safety(warehouses.keySet()).stream()
                .filter(r -> requested.contains(r.id()) && r.materialId() != null && r.styleId() == null)
                .collect(Collectors.toMap(Safety::id, r -> r));
        require(rules.size() == ids.size() && !rules.isEmpty());
        var products = rules.values().stream().map(r -> new Product(r.materialId(), null)).collect(Collectors.toSet());
        var items = sources.items(warning, keys, products);
        var result = new ArrayList<Source>();
        for (var id : ids) {
            var rule = rules.get(id);
            var item = items.get(new Product(rule.materialId(), null));
            require(warehouses.containsKey(rule.warehouseId()) && item != null && item.visible().containsAll(
                    List.of("warehouseName", "category", "itemCode", "itemName", "unit", "balance", "reserved",
                            "available", "lowerQuantity", "upperQuantity", "warningStatus")));
            check(StringUtils.isNotBlank(rule.unit()), "请先为安全库存设置采购单位");
            var kind = "辅料".equals(item.category()) ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
            require(SupplyService.canReadPurchase(kind, fields) && fields.canView(kind.resource, "warehouse")
                    && fields.canView(kind.resource + "Line", "unitName"));
            if (rule.color() != null) require(item.visible().contains("color") && fields.canView(kind.resource + "Line", "color")
                    && fields.canView(kind.resource + "Line", "colorCode"));
            if (rule.spec() != null) require(item.visible().contains("spec") && fields.canView(kind.resource + "Line", "spec"));
            var label = warehouses.get(rule.warehouseId());
            result.add(new Source(rule, item, label.length() <= 160 ? label : sources.purchaseWarehouseName(rule.warehouseId()), kind));
        }
        return result;
    }

    /** 先锁仓库，再按主键顺序锁定各来源单据。重复读取核实权限、状态和安全线均未变化。 */
    private List<Source> locked(List<Long> ids) {
        var before = readSources(ids);
        var warehouseId = before.getFirst().rule.warehouseId();
        var kind = OrderKind.current();
        check(before.stream().allMatch(r -> r.kind == kind && warehouseId.equals(r.rule.warehouseId())),
                "只能合并同仓、同一采购类别的库存预警");
        references.lockWarningWarehouse(warehouseId);
        before.stream().map(r -> r.rule.documentId()).distinct().sorted().forEach(doc -> require(documents.lock(doc) != null));
        var after = readSources(ids);
        check(before.equals(after), "安全库存已变更，请重新测算");
        return after;
    }

    /**
     * 执行流程：沿用预警的批次可用量 -> 核对采购与过账范围 -> 计算草稿、在途与转单历史 -> 仅管理端预览关联来源。
     * @param source 已核准的安全库存规则、仓库、物料和采购类型
     * @param reopening 重新开启的采购单，普通测算为空
     * @param inventory 当前仓库可见的批次
     * @param references 只有管理端预览可携带额外档案键
     * @return 预警补货结果，无法完整核对采购范围时拒绝测算
     */
    private StockWarningPurchaseVO calculate(Source source, Long reopening, List<Lot> inventory, boolean references) {
        var rule = source.rule;
        var warehouse = source.warehouse;
        // 与库存预警按仓库、物料和单位分组合计，预占已从可用量中扣减，不能二次扣减。
        var stock = inventory.stream()
                .filter(l -> rule.materialId().equals(l.materialId) && rule.warehouseId().equals(l.warehouseId)
                        && l.styleId == null && rule.unit().equals(l.unit) && rule.matches(l.color, l.spec)).toList();
        var balance = stock.stream().map(l -> l.balance).reduce(ZERO, BigDecimal::add);
        var available = stock.stream().map(l -> l.available).reduce(ZERO, BigDecimal::add);
        // 普通采购可用名称、编码或完整标签，重名时不能将同一采购抵扣到多个仓库。
        var rows = purchases.purchases(source.kind.name(), rule.warehouseId(), rule.materialId(), rule.unit(), rule.id(),
                resolver.resolve(source.kind.scope));
        require(rows.stream().allMatch(p -> p != null && p.visible()));
        check(rows.stream().noneMatch(Purchase::ambiguous), "同物料采购仓库为空、已改名或存在歧义，无法抵扣，请核对后重新测算");
        var executed = executed(rows, rule, reopening);
        var quantities = totals(rows, executed, rule, available, reopening);
        var item = source.item;
        return new StockWarningPurchaseVO(rule.id().toString(), item.category(), rule.materialId().toString(),
                item.code(), item.name(), warehouse, rule.unit(), rule.color(), rule.spec(),
                item.visible().contains("materialBarcode") ? rule.materialBarcode() : null, number(balance), number(balance.subtract(available)),
                number(available), number(rule.lowerQuantity()), number(rule.upperQuantity()), number(quantities.draft),
                number(quantities.transit), number(quantities.suggestion), quantities.history,
                references ? rule.warehouseId().toString() : null,
                references && sources.canReferenceSafety() ? rule.documentId().toString() : null);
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
            if ("DRAFT".equals(p.status()) || "SUBMITTED".equals(p.status())) draft = draft.add(p.quantity());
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

    /** 只有档案条码明确对应色号时才填采购色号，手工颜色名不推断为色号。 */
    private static String purchaseColorCode(StockWarningPurchaseVO source) {
        return source.materialBarcode() == null ? null : source.color();
    }

    /** 每条采购明细都必须与对应的锁内测算严格一致，禁止换序、删行或混入别的来源。 */
    static void validate(TradeOrderAddDTO input, List<StockWarningPurchaseVO> results) {
        check(input != null && input.getLines() != null && input.getLines().size() == results.size() && !results.isEmpty(),
                "采购明细须与本次选择的预警逐行对应");
        for (int i = 0; i < results.size(); i++) {
            var expected = results.get(i);
            var line = input.getLines().get(i);
            check(expected.warehouseName().equals(input.getWarehouse()), "预警转单不能变更仓库");
            check(line != null && line.getRequisitionLineId() == null && line.getProcessingLineId() == null
                    && line.getSourceOrderId() == null && line.getSourceOrderVersion() == null && line.getSourceBomId() == null
                    && (line.getSourceLineIds() == null || line.getSourceLineIds().isEmpty()), "预警转单不能混用其他业务来源");
            // 入库优先使用色号，额外传入色号将改变实存归属，不能只校验颜色名。
            check(Objects.equals(purchaseColorCode(expected), StringUtils.trimToNull(line.getColorCode()))
                    && Objects.equals(expected.color(), StringUtils.trimToNull(line.getColor()))
                    && Objects.equals(expected.spec(), StringUtils.trimToNull(line.getSpec())),
                    "第 " + (i + 1) + " 行预警颜色、色号或规格发生变化，请重新测算");
            var qty = new BigDecimal(expected.suggestedQuantity());
            check(qty.signum() > 0 && line.getQuantity() != null && qty.compareTo(line.getQuantity()) == 0
                    && expected.itemId().equals(String.valueOf(line.getItemId())) && expected.unit().equals(line.getUnitName()),
                    "第 " + (i + 1) + " 行库存预警已满足或采购需求有变化，请重新测算");
        }
    }

    /**
     * 已授权采购单详情仅提示来源约束，不返回生效设置或仓库主键。
     * @param orderId 当前采购单主键
     * @return 是否为预警转单
     */
    public boolean linked(Long orderId) {
        return !purchases.sources(orderId).isEmpty();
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
        check(Objects.equals(row.getWarehouse(), old.getWarehouse()) && !existing.isEmpty() && lines.size() == existing.size(),
                "预警采购不能换仓或增删明细");
        var originals = existing.stream().collect(Collectors.toMap(OrderLineEntity::getId, line -> line));
        for (var after : lines) {
            var before = originals.remove(after.getId());
            check(before != null && Objects.equals(before.getItemId(), after.getItemId())
                    && Objects.equals(before.getColor(), after.getColor()) && Objects.equals(before.getSpec(), after.getSpec())
                    && Objects.equals(before.getColorCode(), after.getColorCode())
                    && Objects.equals(before.getUnitName(), after.getUnitName()) && after.getQuantity() != null
                    && before.getQuantity().compareTo(after.getQuantity()) == 0 && after.getRequisitionLineId() == null
                    && after.getProcessingLineId() == null && after.getSourceOrderId() == null && after.getSourceBomId() == null
                    && after.getSourceOrderVersion() == null && (after.getSourceLineIds() == null || after.getSourceLineIds().isEmpty()),
                    "预警采购不能变更物料、颜色、规格、单位、数量或来源，请作废后重新转单");
        }
    }

    /**
     * 执行流程：从已核权采购单解析预警来源 -> 在原规则锁内重新核定可恢复的额度。
     * @param orderId 待恢复或反结案的采购单
     */
    public void guardRestore(Long orderId) {
        var ids = purchases.sources(orderId);
        if (ids.isEmpty()) return;
        var selected = locked(ids);
        var stock = lots.list(Set.of(selected.getFirst().rule.warehouseId()), false);
        for (var source : selected) calculate(source, orderId, stock, false);
    }

    /** 不使用科学计数法，保留未设上限的空值。 */
    private static String number(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}
