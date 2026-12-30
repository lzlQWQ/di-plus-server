package com.diluxue.diplus.boot.module.business.finance.monthcost.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.finance.monthcost.controller.admin.MonthCostController.*;
import com.diluxue.diplus.boot.module.business.finance.monthcost.dao.MonthCostDao;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.entity.MonthCostEntity;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.entity.MonthCostEntity.*;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostExcelVO;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostVO;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostVO.Period;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO.History;
import com.diluxue.diplus.boot.module.business.stock.service.StockMonthService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 先锁仓再读取数量期间和授权批次，封存时只追加金额快照，反结不修改来源。
 * @author DiPlus
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class MonthCostService {
    private static final String RESOURCE = "financeMonthCost";
    private static final String PREFIX = "finance:monthCost:";
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.FINANCE_MONTH_COST;
    private static final int AUDIT = DataChangeLogBusinessTypeEnum.FINANCE_MONTH_COST_VALUE;
    /** 保持原有月调价及结账授权不变，新增的加权测算按独立字段查看。 */
    private static final List<String> CORE_COLUMNS = List.of("itemCode", "batch", "opening", "inbound", "outbound",
            "closing", "openingAmount", "price", "amount", "difference");
    /** 固定列顺序同时用于权限校验和导出。 */
    private static final List<String> COLUMNS = Stream.concat(CORE_COLUMNS.stream(),
            Stream.of("inboundAmount", "weightedPrice", "weightedOutboundAmount")).toList();
    /** 月加权单价与手填月成本单价同为四位小数。 */
    private static final int PRICE_SCALE = 4;
    private static final List<String> LABELS = List.of("货品编码", "批号", "期初数量", "入库数量", "出库数量",
            "期末数量", "期初金额", "月成本单价", "期末金额", "调价差额", "入库成本金额", "月加权单价", "加权出库金额");
    private final MonthCostDao dao;
    private final StockMonthService stock;
    private final BasicWarehouseDao warehouses;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final ReportNotes notes;
    private final DataChangeLogDao logs;
    private final AuditEventPublisher publisher;

    /** 固定动作映射。强制反结也不跨越后续已审核期间。 */
    public enum Action {
        ADJUST("月调价", Status.DRAFT, Status.DRAFT),
        APPROVE("盘点审核", Status.DRAFT, Status.APPROVED),
        REVOKE("撤销盘点审核", Status.APPROVED, Status.DRAFT),
        CLOSE("金额月结", Status.APPROVED, Status.CLOSED),
        REOPEN("金额反月结", Status.CLOSED, Status.DRAFT),
        LOCK("锁定财务期间", Status.CLOSED, Status.LOCKED),
        UNLOCK("解锁财务期间", Status.LOCKED, Status.CLOSED),
        FORCE("强制反月结", Status.LOCKED, Status.DRAFT);

        private final String label;
        private final Status before, after;
        Action(String label, Status before, Status after) {
            this.label = label;
            this.before = before;
            this.after = after;
        }
    }

    /** 只在数量域已独占同一仓库后检查，无权查看财务数据也不能绕开锁期。 */
    public void requireOpen(String category, Long warehouseId, String month) {
        check(!dao.exists(Wrappers.lambdaQuery(MonthCostEntity.class)
                .eq(MonthCostEntity::getBook, category).eq(MonthCostEntity::getWarehouseId, warehouseId)
                .ge(MonthCostEntity::getPeriodStart, YearMonth.parse(month).atDay(1))
                .ne(MonthCostEntity::getStatus, Status.DRAFT)), "本期或后续成本已审核，请先按倒序处理财务期间");
    }

    /** 调用身份包含应用和代办权限交集。 */
    private static void permission(String code) {
        var actor = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        require(actor != null && (Boolean.TRUE.equals(actor.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(code)));
    }

    /**
     * 从对应数量账簿重查期间和批次，禁止用客户端数量、行号或金额建账。
     * 执行流程：核对财务与仓库权限 -> 读取已授权库存批次 -> 仅为管理端查询附加可见档案键。
     * @param book 数量账簿类别
     * @param warehouse 盘点仓库
     * @param month 盘点月份
     * @param display 是否为页面查询，导出及写操作不使用档案键
     * @return 当前资料范围内可用于计价的完整期间
     * @throws BusinessException 账簿来源或必需字段不可见
     */
    private Period source(String book, Long warehouse, String month, boolean display) {
        permission(PREFIX + "query");
        permission("basic:warehouse:query");
        require(List.of("book", "warehouseName", "month", "stockClosed", "status", "itemCode", "batch")
                .stream().allMatch(key -> fields.canView(RESOURCE, key)));
        // 开放应用、无入口上下文及写操作沿用原响应，历史批次键只用于计价和备注。
        boolean references = display && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN
                && RequestUtil.getOpenAccount() == null;
        var page = new Period();
        page.month = month;
        page.list = new ArrayList<>();
        if ("material".equals(book)) {
            var data = stock.materialForCost(warehouse, month);
            // 面辅料可能使用相同主键，必须同时取得仓库、可见类别与真实档案类型。
            boolean materialReferences = references && StringUtils.isNotBlank(data.warehouseName)
                    && fields.canView("stockMaterialMonth", "category");
            page.book = "物料";
            page.canOperate = data.canOperate;
            page.stockClosed = data.closed;
            page.stockVersion = data.version;
            page.warehouseName = data.warehouseName;
            for (var item : data.list) {
                var row = new MonthCostVO();
                row.id = item.id;
                // 分组只来自物料数量账簿，调用端不能指定。
                row.costGroup = item.costGroup;
                row.itemCode = item.itemCode;
                if (materialReferences && item.materialId != null && item.materialId > 0 && item.accessoryFlag != null
                        && StringUtils.isNotBlank(row.itemCode) && StringUtils.isNotBlank(item.category)) {
                    row.materialId = item.materialId.toString();
                    row.accessoryFlag = item.accessoryFlag;
                }
                row.batch = item.batch;
                row.opening = item.opening;
                row.inbound = item.inbound;
                row.outbound = item.outbound;
                row.closing = item.closing;
                page.list.add(row);
            }
        } else {
            var data = stock.finishedForCost(warehouse, month);
            // 库存已按同仓同款核准规格，整仓只复核一次可见字段，不在批次循环中另查档案。
            boolean styleReferences = references && StringUtils.isNotBlank(data.warehouseName);
            boolean skuReferences = styleReferences && fields.canView("stockMonth", "skuId");
            page.book = "成品";
            page.canOperate = data.canOperate;
            page.stockClosed = data.closed;
            page.stockVersion = data.version;
            page.warehouseName = data.warehouseName;
            for (var item : data.list) {
                var row = new MonthCostVO();
                row.id = item.id;
                // 成品按款号及批次单位分组，不使用展示编码聚合。
                row.costGroup = item.costGroup;
                row.itemCode = item.itemCode;
                if (styleReferences && item.styleId != null && item.styleId > 0 && StringUtils.isNotBlank(row.itemCode)) {
                    row.styleId = item.styleId.toString();
                    if (skuReferences && StringUtils.isNotBlank(item.skuId)) row.skuId = item.skuId;
                }
                row.batch = item.batch;
                row.opening = item.opening;
                row.inbound = item.inbound;
                row.outbound = item.outbound;
                row.closing = item.closing;
                page.list.add(row);
            }
        }
        require(page.stockClosed != null && page.list.stream().allMatch(row -> row.opening != null
                && row.closing != null && row.inbound != null && row.outbound != null));
        return page;
    }

    /** 首次盘点和首次盘点前的备注都按当前财务范围复核建档部门，不沿用仓库操作范围。 */
    private boolean canCreate(Long departmentId) {
        if (departmentId == null || departmentId <= 0) return false;
        var scope = resolver.resolve(SCOPE);
        return switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || departmentId.equals(scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(departmentId);
            default -> false;
        };
    }

    /** 所有期间读取均复核部门与本人权限，不把不可见期间当作可新建的空白期。 */
    private MonthCostEntity load(String book, Long warehouse, LocalDate start) {
        var q = Wrappers.lambdaQuery(MonthCostEntity.class).eq(MonthCostEntity::getWarehouseId, warehouse)
                .eq(MonthCostEntity::getBook, book).eq(MonthCostEntity::getPeriodStart, start);
        if (!dao.exists(q)) return null;
        var state = dao.selectOne(scopes.query(q, SCOPE, MonthCostEntity::getDepartmentId));
        require(state != null);
        return state;
    }

    /** 重新结转上月已封存的批次成本，新增批次不能用采购价或零值兜底。 */
    static void calculate(Period page, MonthCostEntity state, MonthCostEntity prior) {
        var current = lines(state);
        var previous = prior != null && (prior.status == Status.CLOSED || prior.status == Status.LOCKED)
                ? lines(prior) : Map.<String, Line>of();
        page.version = Math.addExact(state == null ? 0 : state.version, prior == null ? 0 : prior.version);
        page.status = state == null ? "未盘点" : state.status.label;
        boolean frozen = state != null && state.status != Status.DRAFT;
        for (var row : page.list) {
            var saved = current.get(row.id);
            var previousLine = previous.get(row.id);
            // 数量反结后入库数有变须重新核定，旧版封存没有该字段时留空。
            row.inboundAmount = saved != null && saved.inboundAmount() != null
                    && saved.inbound().compareTo(row.inbound) == 0 ? saved.inboundAmount() : null;
            if (frozen) {
                // 数量域锁期与快照不一致时拒绝静默改写历史。
                check(saved != null && saved.closing().compareTo(row.closing) == 0
                        && saved.opening().compareTo(row.opening) == 0 && saved.inbound().compareTo(row.inbound) == 0
                        && saved.outbound().compareTo(row.outbound) == 0, "成本盘点与数量月结不一致，请核查来源");
                row.price = saved.price();
                row.openingAmount = saved.openingAmount();
                row.amount = saved.amount();
            } else {
                // 上期封存的期末数量必须与本期期初一致，不能把旧金额套在变化后的数量上。
                boolean carried = previousLine != null && previousLine.closing().compareTo(row.opening) == 0;
                row.openingAmount = carried ? previousLine.amount()
                        : previousLine == null && row.opening.signum() == 0 ? BigDecimal.ZERO : null;
                row.price = saved != null && saved.adjusted() ? saved.price() : carried ? previousLine.price() : null;
                row.amount = amount(row.closing, row.price);
            }
            var base = previousLine == null ? null : amount(row.closing, previousLine.price());
            row.difference = base == null || row.amount == null ? null : row.amount.subtract(base);
        }
    }

    /** 数量为零时金额确定为零；有余量却缺价的批次必须补录。 */
    private static BigDecimal amount(BigDecimal quantity, BigDecimal price) {
        if (quantity.signum() == 0) return BigDecimal.ZERO;
        return price == null ? null : quantity.multiply(price).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 按仓月内完整可见的货品和单位测算出库成本。
     * 执行流程：排除残缺期间 -> 汇总每组期初及本期入库 -> 缺成本或零分母时整组留空，否则按四位单价计算逐批出库金额。
     * @param page 未经表头筛选或分页的数量账簿
     * @param state 核对封存期间是否完整可见，草稿仅整仓操作人可试算
     */
    private static void weightedCosts(Period page, MonthCostEntity state) {
        // 已审核期间已逐批复核数量和主键。部分来源不可见时不可用剩余批次计算局部均价。
        boolean complete = state != null && state.status != Status.DRAFT
                ? state.valuation.current().size() == page.list.size() : page.canOperate;
        if (!complete || page.list.stream().anyMatch(row -> row.costGroup == null
                && (row.opening.signum() != 0 || row.inbound.signum() != 0 || row.outbound.signum() != 0))) return;
        // 全部批次按稳定主键及单位区分，不跨仓、不跨账簿，也不按批号归并。
        var groups = page.list.stream().filter(row -> row.costGroup != null).collect(Collectors.groupingBy(row -> row.costGroup));
        for (var rows : groups.values()) {
            // 本期有入库而未核定金额时，不能把历史采购价或本月期末单价当入库成本。
            if (rows.stream().anyMatch(row -> row.openingAmount == null || row.opening.signum() < 0
                    || row.inbound.signum() > 0 && row.inboundAmount == null)) continue;
            // 分母只含期初和正向入库，不以期末数量扣减出库。
            var available = rows.stream().map(row -> row.opening.add(row.inbound))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (available.signum() <= 0) continue;
            // 零入库批次只贡献上期封存金额。整组汇总后才舍入。
            var cost = rows.stream().map(row -> row.inbound.signum() == 0
                    ? row.openingAmount : row.openingAmount.add(row.inboundAmount)).reduce(BigDecimal.ZERO, BigDecimal::add);
            // 单价沿用四位，小数累计后出库额仍按批次舍入到分。
            var price = cost.divide(available, PRICE_SCALE, RoundingMode.HALF_UP);
            for (var row : rows) {
                row.weightedPrice = price;
                // 加权出库仅供财务核对，不更新库存出库、现价或历史已结记录。
                row.weightedOutboundAmount = amount(row.outbound, price);
            }
        }
    }

    /** 批次键由库存账簿生成，不用可重复的批号。 */
    private static Map<String, Line> lines(MonthCostEntity state) {
        return state == null ? Map.of() : state.valuation.current().stream()
                .collect(Collectors.toMap(Line::lotId, Function.identity()));
    }

    /** 复用原数量来源的记录授权，筛选与汇总均先按行裁剪。 */
    public Period page(Query query) {
        return result(query, false);
    }

    /** 总计基于筛选后所有行，存在未计价期末余额时不显示部分合计。 */
    private Period result(Query query, boolean export) {
        PageUtil.validateHeaders(query);
        var book = query.getBook();
        var warehouse = query.getWarehouseId();
        var month = query.getMonth();
        var start = YearMonth.parse(month).atDay(1);
        var page = source(book, warehouse, month, !export);
        var state = load(book, warehouse, start);
        if (state == null) page.canOperate &= canCreate(RequestUtil.getRequestUser().getDepartmentId());
        calculate(page, state, load(book, warehouse, start.minusMonths(1)));
        if (!export && state != null && fields.canView(RESOURCE, "history")) {
            var filter = new DataChangeLogQueryDTO();
            filter.setBusinessType(AUDIT);
            filter.setTargetDataId(state.id);
            page.history = logs.queryByTarget(new Page<>(1, 100, false), filter).stream()
                    .map(row -> new History(DateUtil.format(row.getOccurTime(), DateFormatterEnum.YMD_HMS), row.getOperation())).toList();
        }
        // 字段约束同样用于空结果、排序、汇总和导出。
        var keys = visible();
        // 排序、筛选与翻页不能改变计价分母；无授权时不执行跨行聚合。
        if (keys.contains("weightedPrice")) weightedCosts(page, state);
        if (query.getHeaderFilters() != null) {
            for (var filter : query.getHeaderFilters()) {
                require(keys.contains(filter.getField()));
                page.list.removeIf(row -> !StringUtils.containsIgnoreCase(text(cell(row, filter.getField())), filter.getValue().strip()));
            }
        }
        var order = query.getHeaderSort();
        if (order != null) {
            require(keys.contains(order.getField()) && query.getNoteSort() == null);
            Comparator<Object> compare = (left, right) -> left instanceof BigDecimal number
                    ? number.compareTo((BigDecimal) right) : String.CASE_INSENSITIVE_ORDER.compare(left.toString(), right.toString());
            page.list.sort(Comparator.comparing(row -> cell(row, order.getField()),
                    Comparator.nullsLast(order.getAsc() ? compare : compare.reversed())));
        }
        var prefix = book + ":" + warehouse + ":" + month + ":";
        var values = notes.read(RESOURCE, page.list.stream().map(row -> prefix + row.id).toList());
        page.list.forEach(row -> row.note = values.get(prefix + row.id));
        notes.restrict(RESOURCE, page.list, row -> row.note, query.getNoteFilter(), query.getNoteSort(), query.getNoteAsc());
        page.total = page.list.size();
        if (keys.contains("amount") && fields.canView(RESOURCE, "totalAmount")
                && page.list.stream().allMatch(row -> row.amount != null)) {
            page.totalAmount = page.list.stream().map(row -> row.amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        if (keys.contains("difference") && fields.canView(RESOURCE, "totalDifference")
                && page.list.stream().allMatch(row -> row.amount != null)) {
            page.totalDifference = page.list.stream().map(row -> row.difference).filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        if (!export) {
            int from = (int) Math.min(page.total, (query.getPageNum() - 1) * query.getPageSize());
            page.list = page.list.subList(from, (int) Math.min(page.total, from + query.getPageSize()));
        }
        for (var row : page.list) {
            if (!keys.contains("opening")) row.opening = null;
            if (!keys.contains("inbound")) row.inbound = null;
            if (!keys.contains("outbound")) row.outbound = null;
            if (!keys.contains("closing")) row.closing = null;
            if (!keys.contains("openingAmount")) row.openingAmount = null;
            if (!keys.contains("price")) row.price = null;
            if (!keys.contains("amount")) row.amount = null;
            if (!keys.contains("difference")) row.difference = null;
            if (!keys.contains("inboundAmount")) row.inboundAmount = null;
            if (!keys.contains("weightedOutboundAmount")) row.weightedOutboundAmount = null;
        }
        return page;
    }

    /** 成本衍生列同时要求可查看对应的数量和价格。 */
    private Set<String> visible() {
        var keys = COLUMNS.stream().filter(key -> fields.canView(RESOURCE, key)).collect(Collectors.toSet());
        if (!keys.contains("price") || !keys.contains("opening")) keys.remove("openingAmount");
        if (!keys.contains("price") || !keys.contains("closing")) keys.remove("amount");
        if (!keys.contains("amount") || !keys.contains("openingAmount")) keys.remove("difference");
        // 不能从加权值反推原本不可见的期初金额、入库成本或出库数量。
        if (!keys.containsAll(List.of("price", "inbound"))) keys.remove("inboundAmount");
        if (!keys.containsAll(List.of("inboundAmount", "openingAmount"))) keys.remove("weightedPrice");
        if (!keys.containsAll(List.of("weightedPrice", "outbound"))) keys.remove("weightedOutboundAmount");
        return keys;
    }

    /** 仅允许已登记的业务列进入表头或导出，技术键不参与。 */
    private static Object cell(MonthCostVO row, String key) {
        return switch (key) {
            case "itemCode" -> row.itemCode;
            case "batch" -> row.batch;
            case "opening" -> row.opening;
            case "inbound" -> row.inbound;
            case "outbound" -> row.outbound;
            case "closing" -> row.closing;
            case "openingAmount" -> row.openingAmount;
            case "price" -> row.price;
            case "amount" -> row.amount;
            case "difference" -> row.difference;
            case "inboundAmount" -> row.inboundAmount;
            case "weightedPrice" -> row.weightedPrice;
            case "weightedOutboundAmount" -> row.weightedOutboundAmount;
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "成本盘点列无效");
        };
    }

    /** 高精度值统一使用普通十进制字符串。 */
    private static String text(Object value) {
        return value instanceof BigDecimal n ? n.stripTrailingZeros().toPlainString() : Objects.toString(value, "");
    }

    /** 期间固定列及动态批次列。 */
    public record Sheet(List<MonthCostExcelVO> rows, List<DynamicColumn> columns) {}

    /** 导出按筛选后全部明细，不导出内部批次键。 */
    public Sheet export(Query query) {
        permission(PREFIX + "export");
        var page = result(query, true);
        var keys = visible();
        var columns = new ArrayList<DynamicColumn>();
        for (int i = 0; i < COLUMNS.size(); i++) {
            String key = COLUMNS.get(i);
            if (keys.contains(key)) columns.add(new DynamicColumn(LABELS.get(i),
                    page.list.stream().<Object>map(row -> text(cell(row, key))).toList()));
        }
        columns.addAll(notes.columns(RESOURCE, page.list.stream().map(row -> row.note).toList()));
        return new Sheet(Collections.nCopies(page.total, new MonthCostExcelVO(page)), columns);
    }

    /** 业务动作均需匹配数量和盘点版本，先锁实际仓库再检查，拒绝旧请求和部分整仓权限。 */
    private Period locked(Change body) {
        var warehouse = body.getWarehouseId();
        permission(PREFIX + "query");
        require(warehouses.lockByIds(List.of(warehouse)).size() == 1);
        RequestUtil.verifyCurrentSession();
        var page = source(body.getBook(), warehouse, body.getMonth(), false);
        require(page.canOperate);
        check(body.getStockVersion() == page.stockVersion, "数量月结版本已变化，请刷新");
        return page;
    }

    /** 备注独立授权和版本，不属于金额，不会更改已结成本。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void note(Note body) {
        var page = locked(body);
        var book = body.getBook();
        var warehouse = body.getWarehouseId();
        var start = YearMonth.parse(body.getMonth()).atDay(1);
        var current = load(book, warehouse, start);
        if (current == null) require(canCreate(RequestUtil.getRequestUser().getDepartmentId()));
        check(current == null || current.status == Status.DRAFT, "已审核期间不能修改盘点备注");
        calculate(page, current, load(book, warehouse, start.minusMonths(1)));
        require(page.list.stream().anyMatch(row -> row.id.equals(body.getLotId().toString())));
        check(body.getVersion() == page.version, "成本盘点版本已变化，请刷新");
        notes.save(RESOURCE, book + ":" + warehouse + ":" + body.getMonth() + ":" + body.getLotId(),
                body.getNoteVersion(), body.getExtensions());
        RequestUtil.verifyCurrentSession();
    }

    /** 先复核完整来源和月份顺序，再原子地写入状态与逐批成本。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void change(Change body, Action action) {
        permission(PREFIX + action.name().toLowerCase(Locale.ROOT));
        require(visible().containsAll(CORE_COLUMNS));
        var page = locked(body);
        var book = body.getBook();
        var warehouse = body.getWarehouseId();
        var start = YearMonth.parse(body.getMonth()).atDay(1);
        var current = load(book, warehouse, start);
        var previous = load(book, warehouse, start.minusMonths(1));
        calculate(page, current, previous);
        check(body.getVersion() == page.version, "成本盘点或上期已变化，请刷新");
        check(Boolean.TRUE.equals(page.stockClosed) && !page.list.isEmpty(), "请先完成本期整仓数量月结");
        check((current == null ? Status.DRAFT : current.status) == action.before, "盘点状态不允许该操作，请刷新");
        if (action == Action.REOPEN || action == Action.FORCE) {
            requireOpen(book, warehouse, YearMonth.from(start.plusMonths(1)).toString());
        }
        if (action == Action.APPROVE || action == Action.CLOSE) {
            check(!stock.priorQuantityClosed(book, warehouse, start) || previous != null
                    && (previous.status == Status.CLOSED || previous.status == Status.LOCKED), "请先完成上期金额月结");
            check(page.list.stream().allMatch(row -> row.closing.signum() >= 0 && row.opening.signum() >= 0
                    && row.openingAmount != null && row.amount != null), "存在负结存、未结转期初或缺价余量，请核查后再审核");
        }
        var changes = action == Action.ADJUST ? adjustments((Adjustment) body, page.list) : Set.<String>of();
        var priorLines = lines(current);
        if (current != null && current.status != Status.DRAFT) {
            check(priorLines.size() == page.list.size(), "盘点明细与已封存批次不一致");
        }
        var result = page.list.stream().map(row -> {
            var saved = priorLines.get(row.id);
            return new Line(row.id, row.opening, row.inbound, row.outbound, row.closing, row.openingAmount,
                    row.price, row.amount, changes.contains(row.id) || saved != null && saved.adjusted(), row.inboundAmount);
        }).toList();
        var history = current == null ? new ArrayList<Snapshot>() : new ArrayList<>(current.valuation.history());
        if (action == Action.CLOSE) history.add(new Snapshot(page.stockVersion, result));
        var state = new MonthCostEntity();
        state.book = book;
        state.warehouseId = warehouse;
        state.periodStart = start;
        state.status = action.after;
        state.valuation = new Valuation(result, history);
        if (current == null) {
            state.version = 1;
            state.departmentId = RequestUtil.getRequestUser().getDepartmentId();
            check(state.departmentId != null, "请先设置盘点人员所属部门");
            require(canCreate(state.departmentId));
            check(dao.insert(state) == 1, "创建成本盘点失败");
        } else {
            state.id = current.id;
            state.version = current.version;
            var update = Wrappers.lambdaUpdate(MonthCostEntity.class).eq(MonthCostEntity::getId, current.id)
                    .eq(MonthCostEntity::getWarehouseId, warehouse).eq(MonthCostEntity::getBook, book)
                    .eq(MonthCostEntity::getPeriodStart, start).eq(MonthCostEntity::getStatus, action.before);
            check(dao.update(state, scopes.update(update, SCOPE, MonthCostEntity::getDepartmentId)) == 1,
                    "成本盘点已变化，请刷新");
        }
        RequestUtil.verifyCurrentSession();
        // 价格和入库成本在同一个调价入口内分别授权，审计动作也必须能区分。
        boolean receipts = action == Action.ADJUST && body instanceof Adjustment adjustment
                && adjustment.getPrices().stream().anyMatch(item -> item.inboundAmount() != null);
        audit(state, action, current == null, receipts ? changes.isEmpty() ? "核定入库成本" : "月调价与核定入库成本" : action.label);
    }

    /** 新填与改价分开授权。重复、越仓或未修改的行均导致整批回滚。 */
    private Set<String> adjustments(Adjustment body, List<MonthCostVO> rows) {
        var batch = rows.stream().collect(Collectors.toMap(row -> row.id, Function.identity()));
        var changed = new HashSet<String>();
        // 只补录入库金额不应将上月结转单价变为手工调整价。
        var submitted = new HashSet<String>();
        for (var item : body.getPrices()) {
            String id = item.lotId().toString();
            var row = batch.get(id);
            require(row != null);
            // 按实际批次去重，不允许拆成两行绕过变更校验。
            check(submitted.add(id), "同一批次不能重复调价");
            check(item.price() != null || item.inboundAmount() != null, "请填写月成本单价或入库成本金额");
            if (item.inboundAmount() != null) {
                // 入库金额与期末单价授权互不替代，零成本必须显式录入。
                require(fields.canView(RESOURCE, "inboundAmount")
                        && fields.canEdit(row.inboundAmount == null ? RESOURCE + "Create" : RESOURCE, "inboundAmount"));
                check(row.inbound.signum() > 0, "本月未入库的批次不能录入入库成本金额");
                check(row.inboundAmount == null || row.inboundAmount.compareTo(item.inboundAmount()) != 0,
                        "请仅提交已变化的入库成本金额");
                row.inboundAmount = item.inboundAmount();
            }
            if (item.price() != null) {
                // 金额补录不触碰已定月成本单价，只有明确调价才重算期末金额。
                require(fields.canEdit(row.price == null ? RESOURCE + "Create" : RESOURCE, "price"));
                check(row.price == null || row.price.compareTo(item.price()) != 0, "请仅提交已变化的单价");
                row.price = item.price();
                row.amount = amount(row.closing, row.price);
                changed.add(id);
            }
        }
        return changed;
    }

    /**
     * 审计只记业务动作和版本，保留价格在已授权的盘点快照内。
     * 执行流程：区分重结和当次核价类型 -> 记录状态版本 -> 提交成功后发布审计事件。
     * @param state 已写入的财务期间
     * @param action 当次状态变更
     * @param create 是否首次建账
     * @param label 当次核价或状态动作的名称
     */
    private void audit(MonthCostEntity state, Action action, boolean create, String label) {
        // 封存两次及以上属于重结，其他状态按本次实际动作记录。
        String operation = action == Action.CLOSE && state.valuation.history().size() > 1 ? "金额重结" : label;
        var change = AuditFieldChange.builder().field("status").label("盘点状态")
                .before(create ? "未盘点" : action.before.label + " · " + (state.version - 1))
                .after(state.status.label + " · " + state.version).build();
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var type = create ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), state.id, AUDIT, type.getValue(),
                source.getValue(), null, operation, null, null, null, null, operation, List.of(change));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.publish(event);
            }
        });
    }

    /** 授权失败不回显被拒绝的记录和成本。 */
    private static void require(boolean ok) {
        if (ok) return;
        log.error("成本盘点 - 权限校验失败");
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对来源、仓库、部门和字段权限");
    }

    /** 状态校验失败使整批事务回滚。 */
    private static void check(boolean ok, String message) {
        if (ok) return;
        log.error("成本盘点 - 操作失败，原因 {}", message);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
}
