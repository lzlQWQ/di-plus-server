package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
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
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.Change;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.Query;
import com.diluxue.diplus.boot.module.business.stock.dao.StockMonthDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockMonthDao.Batch;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockMonth;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Sku;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.finished;
import static com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.require;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.granted;

/**
 * 按成品实际过账时间重算各月。只持久化仓库封账状态，绝不改写库存或复制余额。
 * 过账和冲销共享仓库锁，结账和反结独占同一仓库，锁后再次读取期间。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class StockMonthService {
    /** 成品批次的导出顺序，保留独立的来源权限。 */
    private static final List<String> COLUMNS = List.of("warehouseName", "itemCode", "itemName",
            "skuId", "brandName", "subItemCode", "subItemName", "batch",
            "binName", "unit", "po", "color", "size", "spec", "opening", "inbound", "outbound", "closing");
    /** 每批明细使用相同历史窗口，限制单次 IN 参数数量。 */
    private static final int CHUNK = 1000;
    /** 预留一行表头后的 Excel 上限。 */
    private static final int EXPORT_LIMIT = 1_048_575;
    /** 业务详情只呈现最近操作摘要。 */
    private static final int HISTORY_LIMIT = 100;

    private final StockMonthDao months;
    private final StockReportDao reports;
    private final StockReportSources sources;
    private final BasicWarehouseDao warehouses;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final UserDao users;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 受控期间表头及已应用来源列授权的明细。 */
    public record Sheet(List<StockMonthExcelVO> rows, List<DynamicColumn> columns) {}

    /** 复核本页和上游入口 -> 取字段权限的交集，款号和仓库标签缺失时禁止按 ID 旁路。 */
    private Set<String> access() {
        // 所有档案均使用当前调用身份及代办范围。
        require(granted("stock:month:query") && granted("product:item:query")
                && fields.canView("productItem", "code") && fields.canView("productItem", "name")
                && fields.canView("stockMonth", "month"));
        // 实际过账期间和数量不能通过其他报表间接读取。
        var origin = sources.access(finished, false);
        require(origin.containsAll(List.of("warehouseName", "itemCode", "itemName", "batch", "balance", "eventTime")));
        // 月结专属指标以成品台账实存与时间为来源。
        var keys = new HashSet<>(COLUMNS);
        keys.removeIf(key -> !fields.canView("stockMonth", key)
                || finished.columns.contains(key) && !origin.contains(key));
        require(keys.contains("warehouseName"));
        // 款号颜色、尺码影响筛选和导出表头，必须在无数据时也执行授权。
        if (!fields.canView("productItem", "colors")) keys.remove("color");
        if (!fields.canView("productItem", "sizes")) keys.remove("size");
        return keys;
    }

    /** 复核入口 -> 只按可查询仓库的编码和名称查找，不泄漏仓库树根节点。 */
    public List<SelectOptionVO> options(String keyword) {
        // 仓库字段与来源同样适用于下拉框。
        access();
        return sources.warehouses(null).entrySet().stream()
                .filter(e -> StringUtils.isBlank(keyword) || StringUtils.containsIgnoreCase(e.getValue(), keyword.trim()))
                .limit(100).map(e -> new SelectOptionVO(e.getKey(), e.getValue())).toList();
    }

    /** 取得报表权限 -> 在单一事务快照内核对仓库、期间、批次和数量。 */
    public StockMonthVO.Page page(Query query) {
        // 查询包含权限内的当月变更摘要。
        return result(query, access(), false);
    }

    /** 独立检查导出 -> 使用相同条件查询全部行 -> 生成明细及期间表头。 */
    public Sheet export(Query query) {
        // 导出权不能替代查询权。
        require(granted("stock:month:export"));
        // 固定列和动态列均不得包含不可见的来源字段。
        var keys = access();
        // 导出范围不取当前分页。
        var page = result(query, keys, true);
        // 固定列在同一仓库和同一月份下完全相同。
        var rows = Collections.nCopies(page.total, new StockMonthExcelVO(page));
        return new Sheet(rows, StockMonthExcelVO.columns(COLUMNS.stream().filter(keys::contains).toList(), page.list));
    }

    /** 核实可见筛选 -> 复核来源和月份 -> 按流水重算 -> 过滤零结余后分页或导出。 */
    private StockMonthVO.Page result(Query q, Set<String> keys, boolean export) {
        // 禁止借筛选或计数推断隐藏字段。
        require((StringUtils.isBlank(q.po()) || keys.contains("po"))
                && (StringUtils.isBlank(q.color()) || keys.contains("color"))
                && (StringUtils.isBlank(q.size()) || keys.contains("size"))
                && (StringUtils.isBlank(q.brandName()) || keys.contains("brandName"))
                && (StringUtils.isBlank(q.subItemCode()) || keys.contains("subItemCode"))
                && (StringUtils.isBlank(q.subItemName()) || keys.contains("subItemName"))
                && (!Boolean.TRUE.equals(q.hideZero()) || keys.contains("closing")));
        // 试算允许当前自然月，未来月份没有可核对期间。
        var start = YearMonth.parse(q.month()).atDay(1);
        check(!start.isAfter(DateUtil.today()), "不能试算未来月份");
        // 页头仓库来自当前查询权限，确认和导出均不信任客户端文字。
        var page = new StockMonthVO.Page();
        page.month = q.month();
        page.warehouseName = sources.warehouses(q.warehouseId()).get(q.warehouseId());
        require(page.warehouseName != null);
        // 只有可读款号参加首期推算及明细分页，不能由隐藏记录改变总数。
        var batches = months.batches(q.warehouseId());
        var items = items(batches, keys);
        var skus = visibleSkus(batches, items);
        var visible = batches.stream().filter(b -> skus.containsKey(b.id)).toList();
        // 状态与试算的范围是整仓，不受关键字和分页影响。
        page.canOperate = visible.size() == batches.size() && canOperate(q.warehouseId());
        status(page, states(q.warehouseId()), start, visible, export);
        // 批次尚未首次过账时，不应出现空行或计入汇总。
        var end = start.plusMonths(1).atStartOfDay();
        var selected = visible.stream().filter(b -> b.firstEvent.isBefore(end))
                .filter(b -> matches(q, b, items.get(new Product(null, b.styleId)), skus.get(b.id))).toList();
        // 复用收发存的有符号流水聚合，跨期冲销计入实际发生月。
        var amounts = new HashMap<String, StockReportVO>();
        for (int i = 0; i < selected.size(); i += CHUNK) {
            // 仅已授权且匹配当前条件的批次进入聚合。
            var ids = selected.subList(i, Math.min(i + CHUNK, selected.size())).stream().map(b -> b.id).toList();
            reports.periods(ids, start.atStartOfDay(), end).forEach(row -> amounts.put(row.id, row));
        }
        // 非零流水批次必须与期间聚合一一匹配，避免来源冲突被悄悄忽略。
        check(amounts.size() == selected.size(), "成品批次流水不一致，请核对来源");
        var filtered = Boolean.TRUE.equals(q.hideZero()) ? selected.stream()
                .filter(b -> amounts.get(b.id.toString()).closing.signum() != 0).toList() : selected;
        page.total = filtered.size();
        if (export) check(page.total <= EXPORT_LIMIT, "月结明细超过 Excel 容量，请缩小筛选范围");
        // 分页之后一次性回填库位，避免跨仓读取或逐批访问。
        int offset = export ? 0 : Math.min((q.pageNum() - 1) * q.pageSize(), page.total);
        var rows = filtered.subList(offset, export ? page.total : Math.min(offset + q.pageSize(), page.total));
        var bins = keys.contains("binName") ? sources.bins(new ArrayList<>(rows)) : Map.<Long, String>of();
        // 库位来源按批次主键保存已核准标签，无库位或不可见时仍使用非空批次键。
        page.list = rows.stream().map(b -> row(b, items.get(new Product(null, b.styleId)), skus.get(b.id), page.warehouseName,
                bins.get(b.id), amounts.get(b.id.toString()))).toList();
        return page;
    }

    /** 取成品款号集合 -> 按来源档案和当前人员范围批量复核。 */
    private Map<Product, Item> items(List<Batch> batches, Set<String> keys) {
        // 集合去重，避免多批次重复鉴权。
        var products = batches.stream().map(b -> new Product(null, b.styleId)).collect(Collectors.toSet());
        return sources.items(finished, keys, products);
    }

    /** 试算、导出及整仓封账必须复核相同的款号与规格范围。 */
    private Map<Long, Sku> visibleSkus(List<Batch> batches, Map<Product, Item> items) {
        // 对仓内已通过款号范围的批次只执行一次来源查询。
        var labels = sources.skus(batches, items);
        var visible = new HashMap<Long, Sku>();
        for (var batch : batches) {
            // 旧批次不补造规格，已有规格但来源无权时不能读到其数量。
            var item = items.get(new Product(null, batch.styleId));
            if (item == null) continue;
            var sku = Sku.read(batch, item, labels);
            if (sku != null) visible.put(batch.id, sku);
        }
        return visible;
    }

    /** 先按独立筛选项匹配 -> 再在可见款号、款名、批号、品牌、子款与 PO 内搜索。 */
    private static boolean matches(Query q, Batch b, Item item, Sku sku) {
        // 调用方已经复核独立参数的字段权。
        if (!sku.matches(q.brandName(), q.subItemCode(), q.subItemName())) return false;
        if (!matchesPart(q.po(), b.po) || !matchesPart(q.size(), b.size) || !matchesPart(q.color(), b.color)) return false;
        // 隐藏的标签不参加关键词查找。
        return StringUtils.isBlank(q.keyword()) || sku.contains(q.keyword())
                || item.visible().contains("itemCode") && matchesPart(q.keyword(), item.code())
                || item.visible().contains("itemName") && matchesPart(q.keyword(), item.name())
                || item.visible().contains("batch") && matchesPart(q.keyword(), b.batch)
                || item.visible().contains("po") && matchesPart(q.keyword(), b.po);
    }

    /** 空查询不限制 -> 其余作为字面文本匹配。 */
    private static boolean matchesPart(String query, String value) {
        // 不把通配符当作特殊表达式。
        return StringUtils.isBlank(query) || StringUtils.containsIgnoreCase(value, query.trim());
    }

    /** 构造授权批次行 -> 只填写独立可读的标签和期间数量。 */
    private static StockMonthVO row(Batch batch, Item item, Sku sku, String warehouse, String bin, StockReportVO amounts) {
        // 权限由月结、台账和款号三者共同决定。
        var keys = item.visible();
        // 唯一行键来自服务端批次。
        var row = new StockMonthVO();
        row.id = amounts.id;
        row.warehouseName = warehouse;
        // 标签不泄漏被隐藏的编码、名称或规格。
        if (keys.contains("itemCode")) row.itemCode = item.code();
        if (keys.contains("itemName")) row.itemName = item.name();
        row.skuId = sku.id();
        row.brandName = sku.brandName();
        row.subItemCode = sku.subItemCode();
        row.subItemName = sku.subItemName();
        if (keys.contains("batch")) row.batch = batch.batch;
        if (keys.contains("binName")) row.binName = bin;
        if (keys.contains("unit")) row.unit = batch.unit;
        if (keys.contains("po")) row.po = batch.po;
        if (keys.contains("color")) row.color = batch.color;
        if (keys.contains("size")) row.size = batch.size;
        if (keys.contains("spec")) row.spec = batch.spec;
        // 正向、反向及净结存分列授权。
        if (keys.contains("opening")) row.opening = amounts.opening;
        if (keys.contains("inbound")) row.inbound = amounts.inbound;
        if (keys.contains("outbound")) row.outbound = amounts.outbound;
        if (keys.contains("closing")) row.closing = amounts.closing;
        return row;
    }

    /** 已校验的仓库 -> 按创建时间读取全部月结状态，包括反结后的月份。 */
    private Map<LocalDate, StockMonth> states(Long warehouseId) {
        // 按仓唯一的月份键可直接定位重结目标。
        return months.selectList(Wrappers.lambdaQuery(StockMonth.class).eq(StockMonth::getWarehouseId, warehouseId)
                .orderByDesc(StockMonth::getCreateTime, StockMonth::getId)).stream()
                .collect(Collectors.toMap(StockMonth::getPeriodStart, state -> state));
    }

    /** 以不可删除的各期状态版本和作为整仓版本 -> 即使反结重结后状态相同也能识别旧请求。 */
    private static int revision(Map<LocalDate, StockMonth> states) {
        // 初次月结版本为一，后续每个动作增加一。
        return states.values().stream().mapToInt(StockMonth::getVersion).reduce(0, Math::addExact);
    }

    /** 找出最后已结月 -> 已结则顺延一个月，否则从首笔成品流水开始，无流水不得封账。 */
    private static LocalDate next(Map<LocalDate, StockMonth> states, List<Batch> batches) {
        // 反月结保留行，不计入最后已结月。
        return states.values().stream().filter(StockMonth::getClosed).map(StockMonth::getPeriodStart)
                .max(LocalDate::compareTo).map(d -> d.plusMonths(1)).orElseGet(() ->
                        batches.stream().map(b -> b.firstEvent.toLocalDate().withDayOfMonth(1))
                                .min(LocalDate::compareTo).orElse(null));
    }

    /** 填写整仓版本 -> 独立裁剪结账人、状态和时间 -> 页面按当月记录读取操作摘要。 */
    private void status(StockMonthVO.Page page, Map<LocalDate, StockMonth> states, LocalDate start,
                        List<Batch> visible, boolean export) {
        // 状态权不包含历史变更摘要权限。
        var state = states.get(start);
        page.version = revision(states);
        if (fields.canView("stockMonth", "closed")) {
            // 没有状态记录或已经反结时均显示试算。
            page.closed = state != null && state.closed;
            var next = next(states, visible);
            if (next != null) page.nextMonth = DateUtil.format(next, DateFormatterEnum.YM);
        }
        if (state == null) return;
        if (state.closed && fields.canView("stockMonth", "closedTime")) {
            // 初结和重结的时间都来自审计自动填充。
            page.closedTime = DateUtil.format(state.getUpdateTime(), DateFormatterEnum.YMD_HMS);
        }
        if (state.closed && fields.canView("stockMonth", "closedBy")) {
            // 审计姓名按当前用户目录解析，人员已删除时不得以主键代替。
            var user = users.selectOne(Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getRealName).eq(UserEntity::getId, state.getUpdateBy()));
            if (user != null) page.closedBy = user.getRealName();
        }
        if (!export && fields.canView("stockMonth", "history")) {
            // 仅由本仓本月的持久化主键定位，不接受外部传入日志目标。
            var query = new DataChangeLogQueryDTO();
            query.setBusinessType(DataChangeLogBusinessTypeEnum.STOCK_MONTH_VALUE);
            query.setTargetDataId(state.id);
            page.history = logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                    .map(row -> new StockMonthVO.History(DateUtil.format(row.getOccurTime(), DateFormatterEnum.YMD_HMS),
                            row.getOperation())).toList();
        }
    }

    /** 获取独立操作范围 -> 限定整仓写入，查询授权不能代替操作授权。 */
    private boolean canOperate(Long warehouseId) {
        // 独立的仓库授权范围由统一解析器计算。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        return scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(warehouseId);
    }

    /**
     * 在过账原事务内锁定源仓及目标仓 -> 当前读检查封账边界 -> 已封账则整单回滚。
     * @param warehouseId 受控单据的实际仓库
     * @param targetWarehouseId 调拨目标仓，其余操作传空
     * @param date 原单业务日期，不能以当前过账时间绕过历史单据封账
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void requireOpen(Long warehouseId, Long targetWarehouseId, LocalDate date) {
        // 原单缺失仓库或日期时禁止继续变更实存。
        check(warehouseId != null && date != null, "成品记账需要有效仓库和单据日期");
        // 与原单验证相同的主键顺序，双向跨仓调拨不会逆序等待。
        var ids = Stream.of(warehouseId, targetWarehouseId).filter(Objects::nonNull).distinct().sorted().toList();
        require(warehouses.shareByIds(ids).size() == ids.size());
        // 共享锁保持至过账完成，不能在检查和记账之间封账。
        var latest = months.latest(ids);
        if (latest == null) return;
        // 业务日期和实际过账日期都不能落到已封账区间。
        var open = latest.plusMonths(1);
        check(!date.isBefore(open) && !DateUtil.today().isBefore(open), "成品库存期间已月结，请先反月结");
    }

    /**
     * 复核操作与整仓范围 -> 独占仓库并读取版本 -> 顺序封账或反结最后一月 -> 提交后逐月记审计。
     * @param change 页面确认的仓库、月份、版本和补结指示
     * @param close 由独立路由确定动作，不能从请求覆盖
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void change(Change change, boolean close) {
        // 独立操作权与状态字段查看权均不可缺失。
        require(granted(close ? "stock:month:close" : "stock:month:reopen") && fields.canView("stockMonth", "closed"));
        var keys = access();
        var id = change.warehouseId();
        require(sources.warehouses(id).containsKey(id) && canOperate(id));
        // 不允许通过补结参数反结多月。
        boolean catchUp = Boolean.TRUE.equals(change.catchUp());
        check(close || !catchUp, "反月结必须从最后已结月逐月进行");
        var target = YearMonth.parse(change.month()).atDay(1);
        check(target.isBefore(DateUtil.today().withDayOfMonth(1)), "仅允许操作已结束的自然月");
        // 独占仓库，等待已开始的成品记账结束后再确定整仓期间。
        require(warehouses.lockByIds(List.of(id)).size() == 1);
        RequestUtil.verifyCurrentSession();
        var states = states(id);
        check(revision(states) == change.version(), "仓库月结状态已变化，请刷新");
        // 操作影响整个仓库，不能只按操作者可见的一部分商品完成封账。
        var batches = months.batches(id);
        var items = items(batches, keys);
        require(visibleSkus(batches, items).size() == batches.size());
        var next = next(states, batches);
        check(next != null, "本仓没有成品流水，无法月结");
        if (close) {
            // 默认仅允许顺序结一月，显式补结才可跨月，任一失败全程回滚。
            check(target.equals(next) || catchUp && target.isAfter(next), "请从待结月开始按顺序月结");
            for (LocalDate month = next; !month.isAfter(target); month = month.plusMonths(1)) {
                persist(id, month, states.get(month), true, catchUp);
            }
        } else {
            // 只恢复最新封账期，更早期间仍受封账约束。
            check(target.plusMonths(1).equals(next) && states.containsKey(target) && states.get(target).closed,
                    "只允许反月结最后已结月");
            persist(id, target, states.get(target), false, false);
        }
        // 补结耗时期间会话发生撤权时，撤销整批状态变更。
        RequestUtil.verifyCurrentSession();
    }

    /** 首结依赖仓月唯一键 -> 重结或反结同时限制原状态、版本、仓库和期间 -> 登记提交后事件。 */
    private void persist(Long warehouseId, LocalDate month, StockMonth prior, boolean closed, boolean catchUp) {
        // 新建干净的实体，避免旧更新人和时间覆盖自动填充。
        var state = new StockMonth();
        state.warehouseId = warehouseId;
        state.periodStart = month;
        state.closed = closed;
        if (prior == null) {
            // 仅首次封账创建记录。
            state.version = 1;
            check(closed && months.insert(state) == 1, "月结记录创建失败，请刷新");
        } else {
            // 由 MyBatis-Plus 的版本插件推进版本并校验旧值。
            state.id = prior.id;
            state.version = prior.version;
            check(months.update(state, Wrappers.lambdaUpdate(StockMonth.class)
                    .eq(StockMonth::getId, prior.id).eq(StockMonth::getWarehouseId, warehouseId)
                    .eq(StockMonth::getPeriodStart, month).eq(StockMonth::getClosed, !closed)) == 1,
                    "月结记录已变化，请刷新");
        }
        // 各月动作单独记录，失败回滚不产生成功审计。
        audit(state, prior == null, catchUp);
    }

    /** 固化当次身份与状态 -> 只在整笔事务提交后发布统一审计，不保存商品、仓库名和库存数量。 */
    private void audit(StockMonth state, boolean create, boolean catchUp) {
        // 动作来自受控路由，保留补结与普通月结的区别。
        String operation = !state.closed ? "成品反月结" : catchUp ? "成品补月结" : "成品月结";
        // 只保留封账状态差异，禁止整仓流水进入通用日志。
        var field = AuditFieldChange.builder().field("closed").label("月结状态")
                .before(state.closed ? "试算" : "已月结").after(state.closed ? "已月结" : "试算").build();
        // 第三方调用与网页账号分开标识。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var action = create ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), state.id,
                DataChangeLogBusinessTypeEnum.STOCK_MONTH_VALUE, action.getValue(), source.getValue(), null,
                operation, null, null, null, null, operation, List.of(field));
        // 不得在提交前写入成功记录。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 提交成功 -> 由统一发布器持久化。 */
            @Override
            public void afterCommit() {
                // 队列处理及失败重试由平台负责。
                publisher.publish(event);
            }
        });
    }

    /** 业务条件不成立 -> 由统一异常链处理并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
}
