package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAllocation;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.check;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.granted;

/**
 * 普通往来对账来源。先按真实单头、仓库和字段裁剪，再从已过账行读取金额。
 * 写入和反向操作共用来源单头锁，检查占用时不受当前操作者可见范围限制。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class StatementSources {
    private static final String SALE = "SALE", SALE_RETURN = "SALE_RETURN", COOP = "COOP", SUPPLY = "SUPPLY";
    private static final List<String> ACTIVE = List.of("DRAFT", "APPROVED", "POSTED");
    private static final int LIMIT = 100;
    private final FinanceDocumentDao documents;
    private final FinanceLineDao lines;
    private final StockDocumentDao stock;
    private final StockLineDao stockLines;
    private final CooperationDocumentDao cooperation;
    private final CooperationLineDao cooperationLines;
    private final SupplyDao supply;
    private final TradeOrderDao purchases;
    private final DataScopeOperations scopes;
    private final BasicCurrencyDao currencies;
    private final FieldAccess fields;
    // 原业务也需反查对账引用，延迟获取服务，避免启动时互相依赖。
    private final ObjectProvider<StockService> stockService;
    private final ObjectProvider<StockReferences> stockReferences;
    private final ObjectProvider<CooperationService> cooperationService;
    private final ObjectProvider<CooperationReferences> cooperationReferences;
    private final ObjectProvider<CooperationAllocation> allocation;
    private final ObjectProvider<SupplyService> supplyService;
    private final ObjectProvider<SettlementService> settlement;

    /**
     * 财务内部来源。id 始终是选用、占用和保存用的原键。
     * documentId 仅记录已按原业务范围核实的销售出退库行、外协结算行所属单头。
     */
    public record Origin(Long id, String number, BigDecimal amount, Integer version, Long documentId) {
        /** 单头来源沿用既有业务键 -> 不把单头键、行键或标签推断成额外关联。 */
        public Origin(Long id, String number, BigDecimal amount, Integer version) {
            this(id, number, amount, version, null);
        }
    }

    /** 候选、单条复核和工作簿匹配复用同一组来源限制。 */
    private record Filter(Long partner, Long currency, Long id, boolean lock, String keyword, boolean exact, boolean history,
                          Long retainedLine, BigDecimal requested) {
        /** 常规查单不保留已结案采购来源。 */
        Filter(Long partner, Long currency, Long id, boolean lock, String keyword, boolean exact, boolean history) {
            this(partner, currency, id, lock, keyword, exact, history, null, null);
        }

        /** 带行号时仅按单号部分查库，行号在授权后比对。 */
        String number() { return StringUtils.substringBefore(keyword, "#"); }
    }

    /** 候选仅来自当前业务查询范围。 */
    public List<Origin> options(String type, String partnerType, Long partnerId, Long currencyId, String keyword) {
        return lookup(type, partnerType, new Filter(partnerId, currencyId, null, false, StringUtils.trimToNull(keyword), false, false));
    }

    /** 保存时先锁来源单头，随后复查行、金额和版本。 */
    public Origin resolve(String type, String partnerType, Long partnerId, Long currencyId, Long id, boolean lock) {
        if (id == null) return null;
        var matches = lookup(type, partnerType, new Filter(partnerId, currencyId, id, lock, null, false, false));
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    /** 结案采购单只允许先前已占用的同一预付行保留，禁止追加金额。 */
    Origin prepaymentOrigin(FinanceDocument doc, FinanceLine row, boolean lock, boolean history) {
        if (row.sourceId == null || !FinanceKind.prepayment.sourceTypes().contains(row.sourceType)) return null;
        var rows = lookup(row.sourceType, doc.partnerType,
                new Filter(doc.partnerId, doc.currencyId, row.sourceId, lock, null, false, history, row.id, row.amount));
        return rows.size() == 1 ? rows.getFirst() : null;
    }

    /** 作废及冲销后的只读追溯保留原标签，按原授权查询，永远不参与新选单。 */
    Origin history(String type, String partnerType, Long partnerId, Long currencyId, Long id) {
        if (id == null) return null;
        var rows = lookup(type, partnerType, new Filter(partnerId, currencyId, id, false, null, false, true));
        return rows.size() == 1 ? rows.getFirst() : null;
    }

    /** Excel 使用单号#行号，单号对应多行时拒绝猜测第一行。 */
    public Origin find(String type, String partnerType, Long partnerId, Long currencyId, String number) {
        if (StringUtils.isBlank(number)) return null;
        var matches = lookup(type, partnerType, new Filter(partnerId, currencyId, null, false, number.trim(), true, false));
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    /** 只认白名单内的单据与往来身份，未标币种的旧来源只接受可见的本位币。 */
    private List<Origin> lookup(String type, String partnerType, Filter filter) {
        if (filter.partner == null || filter.currency == null || type == null || !granted("basic:currency:query")
                || !see("basicCurrency", "name", "code")) return List.of();
        var currency = currencies.selectOne(Wrappers.lambdaQuery(BasicCurrencyEntity.class)
                .select(BasicCurrencyEntity::getBaseFlag, BasicCurrencyEntity::getCode,
                        BasicCurrencyEntity::getId, BasicCurrencyEntity::getStandardId).eq(BasicCurrencyEntity::getId, filter.currency)
                .last(filter.lock, "FOR SHARE"));
        if (currency == null) return List.of();
        boolean base = Boolean.TRUE.equals(currency.getBaseFlag()) && fields.canView("basicCurrency", "baseFlag");
        return switch (type) {
            case "FABRIC_PURCHASE", "ACCESSORY_PURCHASE" -> "SUPPLIER".equals(partnerType)
                    ? purchase(filter, OrderKind.valueOf(type), base, currency) : List.of();
            case "BUY" -> base && "SUPPLIER".equals(partnerType) ? contract(filter, CooperationKind.buy) : List.of();
            case "PROCESS", "MATERIAL" -> base && "FACTORY".equals(partnerType)
                    ? contract(filter, CooperationKind.valueOf(type.toLowerCase(Locale.ROOT))) : List.of();
            case SALE, SALE_RETURN -> base && "CUSTOMER".equals(partnerType)
                    ? stock(filter, SALE.equals(type) ? StockKind.sale : StockKind.salereturn) : List.of();
            case COOP -> base && "FACTORY".equals(partnerType) ? cooperation(filter) : List.of();
            case SUPPLY -> "FACTORY".equals(partnerType) || "SUPPLIER".equals(partnerType)
                    ? supply(filter, "FACTORY".equals(partnerType), base, currency) : List.of();
            default -> List.of();
        };
    }

    /** 聚合字段权限。 */
    private boolean see(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 先分页取单头，再批量校验上游，避免无权单据挤占候选名额。 */
    private <T> List<Origin> load(String type, BaseMapper<T> dao, LambdaQueryWrapper<T> query, Filter filter,
                              Function<List<T>, List<Origin>> expand) {
        List<Origin> result = new ArrayList<>();
        for (int page = 1; ; page++) {
            var rows = filter.id != null ? dao.selectList(query.last(filter.lock, "FOR UPDATE"))
                    : dao.selectPage(new Page<>(page, LIMIT, false), query).getRecords();
            if (rows.isEmpty()) break;
            var candidates = expand.apply(rows);
            // 仅下拉候选需提前排除当前全部占用。保存和精确导入由调用方排除本单后再判断。
            Set<Long> claimed = new HashSet<>();
            if (filter.id == null && !filter.exact && !candidates.isEmpty()) {
                var ids = candidates.stream().map(Origin::id).toList();
                var used = new HashMap<Long, BigDecimal>();
                lines.allocations(type, ids, null).forEach(line -> used.put(line.sourceId, line.amount));
                for (var item : candidates) {
                    var amount = used.get(item.id);
                    // 对账只能整行占用；预付按累计金额占用，尚有余额则继续展示。
                    if (amount != null && (!FinanceKind.prepayment.sourceTypes().contains(type)
                            || amount.compareTo(item.amount) >= 0)) claimed.add(item.id);
                }
            }
            for (var item : candidates) {
                if (claimed.contains(item.id)) continue;
                if (filter.keyword != null && !matches(item.number, filter.keyword, filter.exact)) continue;
                result.add(item);
                if (result.size() >= LIMIT) return result;
            }
            if (filter.id != null || rows.size() < LIMIT) break;
        }
        return result;
    }

    /** 数据库排序规则可能不区分大小写，导入时重新按导出的原文核对。 */
    static boolean matches(String number, String keyword, boolean exact) {
        return exact ? number.equals(keyword) || StringUtils.substringBefore(number, "#").equals(keyword)
                : StringUtils.containsIgnoreCase(number, keyword);
    }

    /** 财务行以分入账，先扣除未释放的付款再取整，客户退货按负额冲减。 */
    static BigDecimal net(BigDecimal gross, BigDecimal used, boolean returned) {
        if (gross == null || used == null || used.signum() < 0) return BigDecimal.ZERO;
        // 有旧付款占用时，余额不足一分的部分不可再分配，避免新旧两路合计超额。
        var balance = gross.subtract(used).setScale(2, used.signum() > 0 ? RoundingMode.DOWN : RoundingMode.HALF_UP);
        if (balance.signum() <= 0) return BigDecimal.ZERO;
        return returned ? balance.negate() : balance;
    }

    /**
     * 对账选源、历史追溯和出货结算按同一条库存明细核实来源。
     * 先复核原出库批次，退货还需本单批次权限，再核对配货、销售、实际规格和制单。
     * 无关联规格或制单的旧行不附加这两类授权。
     *
     * @param refs 本次按实际库存单据和明细预载的来源服务
     * @param kind 销售出库或客户退货
     * @param row 保留真实来源键的库存明细
     * @return 该行可用于当前授权下的财务业务
     */
    static boolean stockLineVisible(StockReferences refs, StockKind kind, StockLine row) {
        if (kind != StockKind.sale && kind != StockKind.salereturn) return false;
        if (row.lotId == null || !refs.canSeeLot(row.lotId)) return false;
        if (kind == StockKind.salereturn && (row.sourceLineId == null || !refs.canSeeLot(kind, row.lotId))) return false;
        if (row.salesLineId != null && refs.label(kind, "salesLineId", row.salesLineId) == null) return false;
        if (row.sourceLineId != null && refs.label(kind, "sourceLineId", row.sourceLineId) == null) return false;
        if (row.skuId != null && (!refs.canSeeDimension(kind, row, "skuId")
                || refs.label(kind, "skuId", row.skuId) == null)) return false;
        return row.mpsLineId == null || refs.canSeeDimension(kind, row, "mpsLineId")
                && refs.label(kind, "mpsLineId", row.mpsLineId) != null;
    }

    /** 销售出库和客户退货按行选择，必须可查看原客户、仓库、批次、来源及计算金额。 */
    private List<Origin> stock(Filter filter, StockKind kind) {
        if (!granted(kind.permission + "query")) return List.of();
        var services = stockService.getObject();
        if (!List.of("number", "status", "warehouseId", "customerId", "lines", "lotId", "amount")
                .stream().allMatch(key -> services.authorized(kind, key))) return List.of();
        // 退货金额取自真正的出库行，不能用本单退货授权绕过原出库金额的查看限制。
        if (kind == StockKind.salereturn && !services.authorized(StockKind.sale, "amount")) return List.of();
        var row = filter.id == null ? null : stockLines.selectOne(Wrappers.lambdaQuery(StockLine.class)
                .select(StockLine::getDocumentId).eq(StockLine::getId, filter.id));
        if (filter.id != null && row == null) return List.of();
        var query = Wrappers.lambdaQuery(StockDocument.class)
                .select(StockDocument::getId, StockDocument::getNumber, StockDocument::getVersion,
                        StockDocument::getWarehouseId, StockDocument::getCustomerId)
                .eq(StockDocument::getKind, kind.name()).eq(!filter.history, StockDocument::getStatus, "POSTED")
                .eq(StockDocument::getCustomerId, filter.partner)
                .eq(row != null, StockDocument::getId, row == null ? null : row.documentId)
                .eq(filter.exact, StockDocument::getNumber, filter.number())
                .like(!filter.exact && filter.number() != null, StockDocument::getNumber, filter.number())
                .orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
        scopes.query(query, kind.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy);
        return load(kind == StockKind.sale ? SALE : SALE_RETURN, stock, query, filter, docs -> {
            var rows = stockLines.selectList(Wrappers.lambdaQuery(StockLine.class)
                    .select(StockLine::getId, StockLine::getDocumentId, StockLine::getSequence, StockLine::getAmount,
                            StockLine::getLotId, StockLine::getSourceLineId, StockLine::getStyleId, StockLine::getSalesLineId,
                            StockLine::getSkuId, StockLine::getMpsLineId)
                    .in(StockLine::getDocumentId, docs.stream().map(StockDocument::getId).toList())
                    .eq(filter.id != null, StockLine::getId, filter.id)
                    .orderByAsc(StockLine::getSequence, StockLine::getId));
            var refs = stockReferences.getObject();
            refs.preload(kind, docs, rows);
            var grouped = rows.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
            var states = kind == StockKind.sale ? settlement.getObject().current(SALE, rows.stream().map(StockLine::getId).toList()) : null;
            var result = new ArrayList<Origin>();
            for (var doc : docs) {
                if (!refs.canSeeWarehouse(doc.warehouseId) || refs.label(kind, "customerId", doc.customerId) == null) continue;
                for (var item : grouped.getOrDefault(doc.id, List.of())) {
                    if (!stockLineVisible(refs, kind, item)) continue;
                    var value = net(item.amount, BigDecimal.ZERO, kind == StockKind.salereturn);
                    // 仅发起出货结算的行受独立财审控制，未参与的旧对账仍走原口径。
                    if (states != null && states.containsKey(item.id) && !filter.history
                            && !SettlementService.available(states.get(item.id))) continue;
                    // 实际行已按单头分组且通过仓库、客户、批次和原行校验，历史回显同样只用当前授权的单头。
                    if (filter.history || value.signum() != 0) {
                        result.add(new Origin(item.id, doc.number + "#" + item.sequence, value, doc.version, doc.id));
                    }
                }
            }
            return result;
        });
    }

    /** 外协结算没有独立工厂字段，沿结算、入库、加工单反查真实工厂。 */
    private List<Origin> cooperation(Filter filter) {
        var kind = CooperationKind.settle;
        var services = cooperationService.getObject();
        if (!permitted(services, kind, "sourceId", "sourceLineId", "amount")
                || !permitted(services, CooperationKind.processin, "warehouseId", "sourceId")
                || !permitted(services, CooperationKind.process, "factoryId")) return List.of();
        var row = filter.id == null ? null : cooperationLines.selectOne(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getDocumentId).eq(CooperationLine::getId, filter.id));
        if (filter.id != null && row == null) return List.of();
        var query = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getVersion,
                        CooperationDocument::getNumber, CooperationDocument::getSourceId)
                .eq(CooperationDocument::getKind, kind.name()).eq(!filter.history, CooperationDocument::getStatus, "POSTED")
                .eq(row != null, CooperationDocument::getId, row == null ? null : row.documentId)
                .eq(filter.exact, CooperationDocument::getNumber, filter.number())
                .like(!filter.exact && filter.number() != null, CooperationDocument::getNumber, filter.number())
                .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        scopes.query(query, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy);
        return load(COOP, cooperation, query, filter, docs -> {
            var receipts = receiptIds(docs, filter.partner, filter.history);
            var allowed = docs.stream().filter(d -> receipts.contains(d.sourceId)).toList();
            if (allowed.isEmpty()) return List.of();
            var rows = cooperationLines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                    .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getSeq,
                            CooperationLine::getAmount, CooperationLine::getSourceLineId)
                    .in(CooperationLine::getDocumentId, allowed.stream().map(CooperationDocument::getId).toList())
                    .eq(filter.id != null, CooperationLine::getId, filter.id)
                    .orderByAsc(CooperationLine::getSeq, CooperationLine::getId));
            var refs = allocation.getObject();
            refs.preload(kind, allowed, rows);
            var grouped = rows.stream().collect(Collectors.groupingBy(CooperationLine::getDocumentId));
            var states = settlement.getObject().current(COOP, rows.stream().map(CooperationLine::getId).toList());
            var visible = settlement.getObject().readable(states.values());
            var result = new ArrayList<Origin>();
            for (var doc : allowed) {
                if (refs.label(kind, "sourceId", doc.sourceId) == null) continue;
                for (var item : grouped.getOrDefault(doc.id, List.of())) {
                    if (refs.label(kind, "sourceLineId", item.sourceLineId) == null) continue;
                    var state = states.get(item.id);
                    if (!filter.history && !SettlementService.available(state)) continue;
                    // 扣费及调整只作用于财审后的应付净额，不回写入库价或原单价格。
                    if (state != null && !visible.contains(item.id)) continue;
                    var value = net(SettlementService.effective(state, item.amount), BigDecimal.ZERO, false);
                    // 本行及结算、入库、加工单归属都已核对，展示只引用结算单头，不能改用入库单键。
                    if (filter.history || value.signum() > 0) {
                        result.add(new Origin(item.id, doc.number + "#" + item.seq, value, doc.version, doc.id));
                    }
                }
            }
            return result;
        });
    }

    /** 各层的操作权限、单号状态和关联字段逐项复核。 */
    private boolean permitted(CooperationService service, CooperationKind kind, String... keys) {
        return granted(kind.permission + "query") && service.authorized(kind, "number") && service.authorized(kind, "status")
                && Arrays.stream(keys).allMatch(key -> service.authorized(kind, key));
    }

    /** 仅保留当前工厂且入库仓可见的来源。 */
    private Set<Long> receiptIds(List<CooperationDocument> docs, Long factory, boolean history) {
        var refs = cooperationReferences.getObject();
        var receipts = parents(CooperationKind.processin, docs, history).stream()
                .filter(doc -> refs.canSeeWarehouse(doc.warehouseId)).toList();
        var orders = parents(CooperationKind.process, receipts, history);
        refs.preload(CooperationKind.process, orders, List.of());
        var matches = orders.stream().filter(doc -> factory.equals(doc.factoryId)
                && refs.label(CooperationKind.process, "factoryId", doc.factoryId) != null)
                .map(CooperationDocument::getId).collect(Collectors.toSet());
        return receipts.stream().filter(doc -> matches.contains(doc.sourceId))
                .map(CooperationDocument::getId).collect(Collectors.toSet());
    }

    /** 上游各自按建档部门和创建人收窄，不能借用外协结算权限。 */
    private List<CooperationDocument> parents(CooperationKind kind, List<CooperationDocument> children, boolean history) {
        var ids = children.stream().map(CooperationDocument::getSourceId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getFactoryId,
                        CooperationDocument::getSourceId, CooperationDocument::getWarehouseId)
                .in(CooperationDocument::getId, ids).eq(CooperationDocument::getKind, kind.name())
                .eq(!history, CooperationDocument::getStatus, kind.posting ? "POSTED" : "APPROVED");
        return cooperation.selectList(scopes.query(query, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy));
    }

    /** 同币种跨汇率期认同一币别及本位币，不以名称或换算金额替代。 */
    private List<Long> compatibleCurrencies(BasicCurrencyEntity currency) {
        return currencies.selectList(Wrappers.lambdaQuery(BasicCurrencyEntity.class)
                .select(BasicCurrencyEntity::getId)
                .eq(BasicCurrencyEntity::getCode, currency.getCode())
                .eq(BasicCurrencyEntity::getBaseFlag, currency.getBaseFlag())
                .eq(currency.getStandardId() != null, BasicCurrencyEntity::getStandardId, currency.getStandardId())
                .isNull(currency.getStandardId() == null, BasicCurrencyEntity::getStandardId))
                .stream().map(BasicCurrencyEntity::getId).toList();
    }

    /** 预付款只按可见的采购单原币货款计算，不把税费、分期计划再相加。 */
    private List<Origin> purchase(Filter filter, OrderKind kind, boolean base, BasicCurrencyEntity currency) {
        if (!granted("order:" + kind.resource.toLowerCase(Locale.ROOT) + ":query")
                || !see(kind.resource, "orderNo", "status", "partyId", "currencyId", "totalAmount", "lines")
                || !see(kind.resource + "Line", "quantity", "price", "amount")) return List.of();
        var compatible = compatibleCurrencies(currency);
        if (compatible.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getVersion,
                        TradeOrderEntity::getStatus, TradeOrderEntity::getTotalAmount)
                .eq(TradeOrderEntity::getKind, kind.name()).eq(TradeOrderEntity::getPartyId, filter.partner)
                .eq(filter.id != null, TradeOrderEntity::getId, filter.id)
                .in(!filter.history, TradeOrderEntity::getStatus, filter.retainedLine == null
                        ? List.of("APPROVED", "FINANCED") : List.of("APPROVED", "FINANCED", "CLOSED"))
                .eq(filter.exact, TradeOrderEntity::getOrderNo, filter.number())
                .like(!filter.exact && filter.number() != null, TradeOrderEntity::getOrderNo, filter.number())
                .orderByDesc(TradeOrderEntity::getId);
        if (base) query.and(q -> q.in(TradeOrderEntity::getCurrencyId, compatible).or().isNull(TradeOrderEntity::getCurrencyId));
        else query.in(TradeOrderEntity::getCurrencyId, compatible);
        scopes.query(query, kind.scope, TradeOrderEntity::getDepartmentId, TradeOrderEntity::getCreateBy);
        return load(kind.name(), purchases, query, filter, docs -> {
            var result = new ArrayList<Origin>();
            for (var doc : docs) {
                var amount = limit(doc.getTotalAmount());
                if (!filter.history && "CLOSED".equals(doc.getStatus())) {
                    // 行 ID 在明细合并时已复核所属，新增、换绑、增加金额均不可借结案单扩大占用。
                    var original = lines.selectById(filter.retainedLine);
                    if (original == null || !kind.name().equals(original.sourceType) || !doc.getId().equals(original.sourceId)) continue;
                    if (filter.lock) check(filter.requested.compareTo(original.amount) <= 0, "结案采购单不能增加预付金额");
                }
                if (filter.history || amount.signum() > 0)
                    result.add(new Origin(doc.getId(), doc.getOrderNo(), amount, doc.getVersion()));
            }
            return result;
        });
    }

    /** 成品外购、外协和物料加工分别绑定真实供应商或工厂，源单无币别只接受本位币。 */
    private List<Origin> contract(Filter filter, CooperationKind kind) {
        var buy = kind == CooperationKind.buy;
        if (!permitted(cooperationService.getObject(), kind, buy ? "supplierId" : "factoryId", "totalAmount")) return List.of();
        var query = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getNumber,
                        CooperationDocument::getVersion, CooperationDocument::getTotalAmount)
                .eq(CooperationDocument::getKind, kind.name()).eq(!filter.history, CooperationDocument::getStatus, "APPROVED")
                .eq(buy, CooperationDocument::getSupplierId, filter.partner)
                .eq(!buy, CooperationDocument::getFactoryId, filter.partner)
                .eq(filter.id != null, CooperationDocument::getId, filter.id)
                .eq(filter.exact, CooperationDocument::getNumber, filter.number())
                .like(!filter.exact && filter.number() != null, CooperationDocument::getNumber, filter.number())
                .orderByDesc(CooperationDocument::getId);
        scopes.query(query, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy);
        return load(kind.name().toUpperCase(Locale.ROOT), cooperation, query, filter, docs -> docs.stream()
                .map(d -> new Origin(d.id, d.number, limit(d.totalAmount), d.version))
                .filter(d -> filter.history || d.amount.signum() > 0).toList());
    }

    /** 来源保留高精度，预付上限向下截到分，禁止多预付。 */
    static BigDecimal limit(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount.setScale(2, RoundingMode.DOWN);
    }

    /** 采购和外发应付结算按本单币种及往来单位匹配，原币缺失时只允许本位币。 */
    private List<Origin> supply(Filter filter, boolean factory, boolean base, BasicCurrencyEntity currency) {
        var kind = SupplyKind.Settlement;
        if (!granted(kind.permission + "query") || !see(kind.resource, "number", "status", "party", "currency",
                "sourceId", "price", "quantity", "amount")) return List.of();
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getAmount,
                        SupplyRecord::getVersion, SupplyRecord::getCurrencyId)
                .eq(SupplyRecord::getKind, kind.name()).in(SupplyRecord::getStatus, filter.history ? List.of("POSTED", "REVERSED") : List.of("POSTED"))
                .eq(filter.id != null, SupplyRecord::getId, filter.id)
                .eq(factory, SupplyRecord::getFactoryId, filter.partner)
                .isNull(factory, SupplyRecord::getPurchaseOrderId)
                .eq(!factory, SupplyRecord::getPartyId, filter.partner)
                .isNotNull(!factory, SupplyRecord::getPurchaseOrderId)
                .eq(filter.exact, SupplyRecord::getNumber, filter.number())
                .like(!filter.exact && filter.number() != null, SupplyRecord::getNumber, filter.number())
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 同一币种每月可能有新档案。币种编码和所属本位币必须匹配，旧汇率期不改写。
        var compatible = compatibleCurrencies(currency);
        if (compatible.isEmpty()) return List.of();
        if (base) query.and(c -> c.in(SupplyRecord::getCurrencyId, compatible).or().isNull(SupplyRecord::getCurrencyId));
        else query.in(SupplyRecord::getCurrencyId, compatible);
        scopes.query(query, kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy);
        return load(SUPPLY, supply, query, filter, docs -> {
            var payments = supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                    .select(SupplyRecord::getId, SupplyRecord::getSourceId, SupplyRecord::getAmount)
                    .eq(SupplyRecord::getKind, SupplyKind.Payment.name()).in(SupplyRecord::getStatus, ACTIVE)
                    .in(SupplyRecord::getSourceId, docs.stream().map(SupplyRecord::getId).toList()));
            var used = payments.stream().collect(Collectors.groupingBy(SupplyRecord::getSourceId));
            var result = new ArrayList<Origin>();
            for (var doc : docs) {
                var claims = used.getOrDefault(doc.id, List.of());
                if (!canSee(doc, claims)) continue;
                var paid = claims.stream().map(SupplyRecord::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
                var value = net(doc.amount, paid, false);
                if (filter.history || value.signum() > 0) result.add(new Origin(doc.id, doc.number, value, doc.version));
            }
            return result;
        });
    }

    /** 复用供给模块的仓库、来源范围和上游价格判断，不能利用剩余额度反推无权付款。 */
    private boolean canSee(SupplyRecord doc, List<SupplyRecord> claims) {
        try {
            var service = supplyService.getObject();
            var view = service.detail(SupplyKind.Settlement, doc.id);
            if (view.get("party") == null || view.get("sourceId") == null || view.get("amount") == null
                    || doc.currencyId != null && view.get("currency") == null) return false;
            if (claims.isEmpty()) return true;
            var kind = SupplyKind.Payment;
            if (!granted(kind.permission + "query") || !see(kind.resource, "sourceId", "status", "amount")) return false;
            for (var claim : claims) {
                if (claim.amount == null || claim.amount.signum() <= 0) return false;
                var payment = service.detail(kind, claim.id);
                if (payment.get("sourceId") == null || payment.get("amount") == null) return false;
            }
            return true;
        } catch (BusinessException unavailable) {
            // 供给模块对撤权、原单不可见采用业务异常，候选和导入均按不可用处理。
            return false;
        }
    }

    /** 已持有库存单头锁。历史单据允许冲销，但不能删除仍被引用的来源。 */
    public void guardStock(StockDocument doc, boolean deleting) {
        if (!StockKind.sale.name().equals(doc.kind) && !StockKind.salereturn.name().equals(doc.kind)) return;
        var ids = stockLines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .select(StockLine::getId).eq(StockLine::getDocumentId, doc.id)).stream().map(StockLine::getId).toList();
        guard(StockKind.sale.name().equals(doc.kind) ? SALE : SALE_RETURN, ids, deleting);
    }

    /** 已持有外协单头锁，按真实结算行反查。 */
    public void guardCooperation(CooperationDocument doc, boolean deleting) {
        if (!CooperationKind.settle.name().equals(doc.kind)) return;
        var ids = cooperationLines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getId).eq(CooperationLine::getDocumentId, doc.id)).stream().map(CooperationLine::getId).toList();
        guard(COOP, ids, deleting);
    }

    /** 反审核后编辑时也不得直接移除曾作为来源的销售或退货行。 */
    public void guardRemoved(StockKind kind, Collection<Long> removed) {
        if (kind == StockKind.sale || kind == StockKind.salereturn) guard(kind == StockKind.sale ? SALE : SALE_RETURN, removed, true);
    }

    /** 外协结算行历史引用保护。 */
    public void guardRemoved(CooperationKind kind, Collection<Long> removed) {
        if (kind == CooperationKind.settle) guard(COOP, removed, true);
    }

    /** 旧付款单作废或冲销前，必须锁定原结算单重新判断对账状态。 */
    public void guardSupply(SupplyRecord doc, boolean deleting) {
        Long id = doc.id;
        if (SupplyKind.Payment.name().equals(doc.kind)) {
            id = doc.sourceId;
            check(id != null && supply.lock(id) != null, "原结算单不存在，无法变更付款占用");
        } else if (!SupplyKind.Settlement.name().equals(doc.kind)) return;
        guard(SUPPLY, List.of(id), deleting);
    }

    /** 新付款或调额须校验结算占用，换单时同时防止旧结算被释放。 */
    public void guardPayment(SupplyRecord payment, SupplyRecord settlement) {
        var old = supply.selectById(payment.id);
        if (old != null && settlement.id.equals(old.sourceId) && old.amount != null && payment.amount != null
                && old.amount.compareTo(payment.amount) == 0) return;
        if (old != null && !settlement.id.equals(old.sourceId)) guardSupply(old, false);
        guardSupply(settlement, false);
    }

    /** 原核销单持锁后才可判断结算引用，冲销不能绕过费用快照。 */
    public void guardConsumption(Long id) {
        settlement.getObject().guardConsumption(id);
    }

    /** 所有部门合并检查占用，只返回统一提示，不泄露关联单号。 */
    private void guard(String type, Collection<Long> ids, boolean deleting) {
        if (ids.isEmpty()) return;
        if (SALE.equals(type) || COOP.equals(type)) settlement.getObject().guard(type, ids, deleting);
        var links = lines.selectList(Wrappers.lambdaQuery(FinanceLine.class).select(FinanceLine::getDocumentId)
                .eq(FinanceLine::getSourceType, type).in(FinanceLine::getSourceId, ids));
        if (links.isEmpty()) return;
        var parents = links.stream().map(FinanceLine::getDocumentId).collect(Collectors.toSet());
        check(!documents.exists(Wrappers.lambdaQuery(FinanceDocument.class).in(FinanceDocument::getId, parents)
                        .in(!deleting, FinanceDocument::getStatus, ACTIVE)),
                deleting ? "已有对账记录引用，不能删除来源" : "存在有效对账，请先撤销对账单");
    }
}
