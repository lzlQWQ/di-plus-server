package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockDeliveryMonthController;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockDeliveryMonthVO;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.finance.monthcost.service.MonthCostService;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Lazy;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.MonthQuery;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.Note;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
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
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMaterialMonthController.MaterialQuery;
import com.diluxue.diplus.boot.module.business.stock.dao.StockMonthDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockMonthDao.Batch;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockMonth;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportExcelVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Sku;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.finished;
import static com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.require;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.granted;

/**
 * 按成品和物料各自实际过账时间重算各月。只持久化仓库封账状态，绝不改写库存或复制余额。
 * 过账和冲销共享仓库锁，结账和反结独占同一仓库，锁后再次读取期间。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class StockMonthService {
    /** 只有受控路由可决定账簿，禁止把旧成品路由当作物料授权入口。 */
    private enum Book {
        FINISHED("finished", "成品", "stockMonth", "stock:month:", DataChangeLogBusinessTypeEnum.STOCK_MONTH_VALUE),
        MATERIAL("material", "物料", "stockMaterialMonth", "stock:materialMonth:", DataChangeLogBusinessTypeEnum.STOCK_MATERIAL_MONTH_VALUE);

        /** 封账类型、中文标题、字段授权资源、按钮前缀和审计业务类型。 */
        final String type, title, resource, prefix;
        final int auditType;

        Book(String type, String title, String resource, String prefix, int auditType) {
            this.type = type;
            this.title = title;
            this.resource = resource;
            this.prefix = prefix;
            this.auditType = auditType;
        }
    }

    /** 物料按来源仓库、批次、规格、颜色展示，不混用成品款色码字段。 */
    private static final List<String> MATERIAL_COLUMNS = List.of("warehouseName", "category", "itemCode", "itemName",
            "batch", "binName", "unit", "color", "spec", "opening", "inbound", "outbound", "closing");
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
    private final ReportNotes notes;
    @Resource
    private DataScopeOperations scopes;
    @Resource
    private AutomationService automation;
    @Resource
    @Lazy
    private MonthCostService monthCost;
    @Resource
    @Lazy
    private SupplyService supply;

    /** 单业务库共享的送货截止月，写入与送货单操作共用同一行。 */
    private static final Long DELIVERY_ID = 1L;
    /** 送货关期不能复用物料月结或成品月结授权。 */
    private static final String DELIVERY = "stockDeliveryMonth";

    /** 复核完整送货范围，按状态、单数和记录各自的字段权投影。 */
    public StockDeliveryMonthVO deliveryStatus(String month) {
        require(granted("stock:deliveryMonth:query") && fields.canView(DELIVERY, "month"));
        // 送货期间独立于仓库，只按单据日期取数。
        var start = YearMonth.parse(month).atDay(1);
        check(!start.isAfter(DateUtil.today()), "不能查询未来月份");
        var state = months.delivery(null);
        check(state != null, "送货月结尚未初始化");
        int count = supply.deliveryMonth(start, false, false);
        var page = new StockDeliveryMonthVO();
        page.month = month;
        page.version = state.version;
        if (fields.canView(DELIVERY, "count")) page.count = count;
        if (fields.canView(DELIVERY, "closed")) {
            page.closed = state.latest != null && !start.isAfter(state.latest);
            if (state.latest != null) page.latest = YearMonth.from(state.latest).toString();
        }
        // 仅返回有权读取的关期记录，不读取任意目标日志。
        if (fields.canView(DELIVERY, "history") && fields.canView(DELIVERY, "closed")) {
            var query = new DataChangeLogQueryDTO();
            query.setBusinessType(DataChangeLogBusinessTypeEnum.STOCK_DELIVERY_MONTH_VALUE);
            query.setTargetDataId(DELIVERY_ID);
            page.history = logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                    .map(row -> new StockMonthVO.History(DateUtil.format(row.getOccurTime(), DateFormatterEnum.YMD_HMS),
                            row.getOperation())).toList();
        }
        return page;
    }

    /** 独占关期行后重读所有送货单，防止待审记录与关期并发。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void changeDelivery(StockDeliveryMonthController.Change change, boolean close) {
        require(granted("stock:deliveryMonth:query") && granted("stock:deliveryMonth:" + (close ? "close" : "reopen"))
                && fields.canView(DELIVERY, "month") && fields.canView(DELIVERY, "closed"));
        // 限制已结束月份及页面确认过的最新状态。
        var start = YearMonth.parse(change.month()).atDay(1);
        check(start.isBefore(DateUtil.today().withDayOfMonth(1)), "仅允许操作已结束的自然月");
        var state = months.delivery(true);
        check(state != null && change.version().equals(state.version), "送货月结状态已变化，请刷新");
        var previous = state.latest;
        check(close ? previous == null || start.equals(previous.plusMonths(1)) : start.equals(previous),
                close ? "请从待结月开始按顺序月结" : "只允许反月结最后已结月");
        // 首结从最早有效送货月开始，后续允许连续结过零单月份。
        int count = supply.deliveryMonth(start, previous == null, close);
        check(previous != null || count > 0, "本月无有效送货单，不能作为首次月结");
        if (previous == null) state.firstPeriod = start;
        state.latest = close ? start : start.equals(state.firstPeriod) ? null : start.minusMonths(1);
        if (state.latest == null) state.firstPeriod = null;
        // 行版本和原截止月同时匹配才能更新。整个操作失败时不留成功事件。
        RequestUtil.verifyCurrentSession();
        check(months.changeDelivery(state, previous, RequestUtil.getRequestUserId()) == 1, "送货期间已变化，请刷新");
        var field = AuditFieldChange.builder().field("closed").label("送货截止月")
                .before(previous == null ? "未结" : YearMonth.from(previous).toString())
                .after(state.latest == null ? "未结" : YearMonth.from(state.latest).toString()).build();
        publish(DataChangeLogBusinessTypeEnum.STOCK_DELIVERY_MONTH_VALUE, DELIVERY_ID, false,
                change.month() + (close ? " 送货月结" : " 送货反月结"), List.of(field));
    }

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
        return warehouseOptions(keyword);
    }

    /** 物料和成品入口分别鉴权后，使用同一套实际仓库查询范围。 */
    private List<SelectOptionVO> warehouseOptions(String keyword) {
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
        var columns = StockMonthExcelVO.columns(COLUMNS.stream().filter(keys::contains).toList(), page.list);
        var all = new ArrayList<>(StockReportExcelVO.withArchives(columns, page.extensionColumns, page.list, row -> row.extensions));
        if (supportsNotes(keys)) all.addAll(notes.columns("stockMonthNote", page.list.stream().map(row -> row.note).toList()));
        return new Sheet(rows, all);
    }

    /** 核实可见筛选 -> 复核来源和月份 -> 按流水重算 -> 过滤零结余后分页或导出。 */
    private StockMonthVO.Page result(Query q, Set<String> keys, boolean export) {
        // 档案字段按当前权限投影，月结期间的数量仍完全来自流水。
        var fields = sources.archiveFields(finished, null, keys, false);
        var archives = StockReportSources.archiveColumns(fields);
        StockReportHeaders.validate(q, keys, archives);
        // 禁止借筛选或计数推断隐藏字段。
        require((StringUtils.isBlank(q.getPo()) || keys.contains("po"))
                && (StringUtils.isBlank(q.getColor()) || keys.contains("color"))
                && (StringUtils.isBlank(q.getSize()) || keys.contains("size"))
                && (StringUtils.isBlank(q.getBrandName()) || keys.contains("brandName"))
                && (StringUtils.isBlank(q.getSubItemCode()) || keys.contains("subItemCode"))
                && (StringUtils.isBlank(q.getSubItemName()) || keys.contains("subItemName"))
                && (!Boolean.TRUE.equals(q.getHideZero()) || keys.contains("closing"))
                && (!Boolean.TRUE.equals(q.getAbnormalOnly()) || keys.containsAll(List.of("opening", "closing"))));
        // 试算允许当前自然月，未来月份没有可核对期间。
        var start = YearMonth.parse(q.getMonth()).atDay(1);
        check(!start.isAfter(DateUtil.today()), "不能试算未来月份");
        // 页头仓库来自当前查询权限，确认和导出均不信任客户端文字。
        var page = new StockMonthVO.Page();
        page.extensionColumns = archives;
        page.month = q.getMonth();
        page.warehouseName = sources.warehouses(q.getWarehouseId()).get(q.getWarehouseId());
        require(page.warehouseName != null);
        // 只有可读款号参加首期推算及明细分页，不能由隐藏记录改变总数。
        var batches = months.batches(q.getWarehouseId());
        var items = items(batches, keys);
        sources.fillArchives(items, fields);
        var skus = visibleSkus(batches, items);
        var visible = batches.stream().filter(b -> skus.containsKey(b.id)).toList();
        // 状态与试算的范围是整仓，不受关键字和分页影响。
        page.canOperate = visible.size() == batches.size() && canOperate(q.getWarehouseId());
        var header = status(Book.FINISHED, q.getWarehouseId(), start, visible, export);
        page.locked = header.locked;
        page.version = header.version;
        page.closed = header.closed;
        page.nextMonth = header.nextMonth;
        page.closedTime = header.closedTime;
        page.closedBy = header.closedBy;
        page.history = header.history;
        // 批次尚未首次过账时，不应出现空行或计入汇总。
        var end = start.plusMonths(1).atStartOfDay();
        var selected = visible.stream().filter(b -> b.firstEvent.isBefore(end))
                .filter(b -> matches(q, b, items.get(new Product(null, b.styleId)), skus.get(b.id))).toList();
        var window = window(selected, start, keys, q, Boolean.TRUE.equals(q.getAbnormalOnly()), export, items, skus, page.warehouseName, archives);
        page.total = window.total();
        // 库位来源按批次主键保存已核准标签，无库位或不可见时仍使用非空批次键。
        page.list = window.rows().stream().map(b -> row(b, items.get(new Product(null, b.styleId)), skus.get(b.id),
                page.warehouseName, window)).toList();
        return page;
    }

    /** 财务按仓盘点，按原成品来源授权取全量，不接受外部筛选或客户端行值。 */
    public StockMonthVO.Page finishedForCost(Long warehouseId, String month) {
        var keys = access();
        require(keys.containsAll(List.of("itemCode", "batch", "opening", "inbound", "outbound", "closing"))
                && fields.canView("stockMonth", "closed"));
        var query = new Query(warehouseId, month, 1, 1, null, null, null, null, false, null, null, null);
        return result(query, keys, true);
    }

    /** 财务物料盘点复用面辅料混合来源逐行鉴权，不授予调用者数量月结或导出操作。 */
    public StockMaterialMonthVO.Page materialForCost(Long warehouseId, String month) {
        var keys = materialAccess();
        require(keys.containsAll(List.of("itemCode", "batch", "opening", "inbound", "outbound", "closing"))
                && fields.canView("stockMaterialMonth", "closed"));
        var query = new MaterialQuery(warehouseId, month, 1, 1, null, null, null, null, false, false);
        return materialResult(query, keys, true);
    }

    /** 已复核整仓操作权限后检查上月数量封账，防止跳过应结账的首期。 */
    public boolean priorQuantityClosed(String book, Long warehouseId, LocalDate period) {
        return months.exists(Wrappers.lambdaQuery(StockMonth.class).eq(StockMonth::getWarehouseId, warehouseId)
                .eq(StockMonth::getStockType, book).eq(StockMonth::getPeriodStart, period.minusMonths(1))
                .eq(StockMonth::getClosed, true));
    }

    /** 物料导出只含实际可见的来源列。 */
    public record MaterialSheet(List<StockMaterialMonthExcelVO> rows, List<DynamicColumn> columns) {}

    /** 查询入口、台账、仓库与面辅料档案缺一不可。 */
    private Set<String> materialAccess() {
        require(granted("stock:materialMonth:query"));
        return sources.materialMonthKeys(MATERIAL_COLUMNS);
    }

    /** 仓库候选与分页、试算复用同一授权。 */
    public List<SelectOptionVO> materialOptions(String keyword) {
        materialAccess();
        return warehouseOptions(keyword);
    }

    /** 按已授权仓库、物料档案与批次筛选，计算单月收发存。 */
    public StockMaterialMonthVO.Page materialPage(MaterialQuery query) {
        return materialResult(query, materialAccess(), false);
    }

    /** 独立复核导出权，按当前查询条件构造完整工作簿列。 */
    public MaterialSheet materialExport(MaterialQuery query) {
        require(granted("stock:materialMonth:export"));
        var keys = materialAccess();
        var page = materialResult(query, keys, true);
        var rows = Collections.nCopies(page.total, new StockMaterialMonthExcelVO(page));
        var columns = MATERIAL_COLUMNS.stream().filter(keys::contains).toList();
        var all = new ArrayList<>(StockReportExcelVO.withArchives(StockMaterialMonthExcelVO.columns(columns, page.list),
                page.extensionColumns, page.list, row -> row.extensions));
        if (supportsNotes(keys)) all.addAll(notes.columns("stockMaterialMonthNote", page.list.stream().map(row -> row.note).toList()));
        return new MaterialSheet(rows, all);
    }

    /** 复用收发存的面辅料授权，按档案去重，不把一个档案的字段权带到另一个档案。 */
    private Map<Product, Item> materialItems(List<Batch> batches, Set<String> keys) {
        var products = batches.stream().map(b -> new Product(b.materialId, null)).collect(Collectors.toSet());
        return sources.items(StockReportKind.report, keys, products);
    }

    /** 仓库、期间和筛选项鉴权，历史批次先裁剪再按流水计算。 */
    private StockMaterialMonthVO.Page materialResult(MaterialQuery q, Set<String> keys, boolean export) {
        // 面辅料仅限本账本，分别核验来源、记录范围和逐字段权限。
        var fields = sources.archiveFields(StockReportKind.report, q.getCategory(), keys, true);
        var archives = StockReportSources.archiveColumns(fields);
        StockReportHeaders.validate(q, keys, archives);
        // 缺少查询条件对应的列权限时拒绝，不允许通过条数推测隐藏值。
        require((StringUtils.isBlank(q.getCategory()) || keys.contains("category"))
                && (StringUtils.isBlank(q.getColor()) || keys.contains("color"))
                && (StringUtils.isBlank(q.getSpec()) || keys.contains("spec"))
                && (!Boolean.TRUE.equals(q.getHideZero()) || keys.contains("closing"))
                && (!Boolean.TRUE.equals(q.getAbnormalOnly()) || keys.containsAll(List.of("opening", "closing"))));
        var start = YearMonth.parse(q.getMonth()).atDay(1);
        check(!start.isAfter(DateUtil.today()), "不能试算未来月份");
        var page = new StockMaterialMonthVO.Page();
        page.extensionColumns = archives;
        page.month = q.getMonth();
        page.warehouseName = sources.warehouses(q.getWarehouseId()).get(q.getWarehouseId());
        require(page.warehouseName != null);
        // 不可见物料不参加试算和统计，整仓月结另需全部可见。
        var batches = months.materialBatches(q.getWarehouseId());
        var items = materialItems(batches, keys);
        sources.fillArchives(items, fields);
        var visible = batches.stream().filter(b -> items.containsKey(new Product(b.materialId, null))).toList();
        page.canOperate = visible.size() == batches.size() && canOperate(q.getWarehouseId());
        var header = status(Book.MATERIAL, q.getWarehouseId(), start, visible, export);
        page.locked = header.locked;
        page.version = header.version;
        page.closed = header.closed;
        page.nextMonth = header.nextMonth;
        page.closedTime = header.closedTime;
        page.closedBy = header.closedBy;
        page.history = header.history;
        // 先排除结算月末尚未产生流水的批次，再筛选可见维度。
        var end = start.plusMonths(1).atStartOfDay();
        var selected = visible.stream().filter(b -> b.firstEvent.isBefore(end))
                .filter(b -> matchesMaterial(q, b, items.get(new Product(b.materialId, null)))).toList();
        var window = window(selected, start, keys, q, Boolean.TRUE.equals(q.getAbnormalOnly()), export,
                items, Map.of(), page.warehouseName, archives);
        page.total = window.total();
        // 只向已通过本账本授权的批次提供当前页来源。
        page.list = window.rows().stream().map(b -> materialRow(b, items.get(new Product(b.materialId, null)),
                page.warehouseName, window)).toList();
        return page;
    }

    /** 混合查询只匹配该物料来源有权的列；不允许使用面料颜色权限查辅料颜色。 */
    private static boolean matchesMaterial(MaterialQuery q, Batch batch, Item item) {
        var keys = item.visible();
        if (!StringUtils.isBlank(q.getCategory()) && (!keys.contains("category") || !q.getCategory().equals(item.category()))) return false;
        if (!StringUtils.isBlank(q.getColor()) && (!keys.contains("color") || !matchesPart(q.getColor(), batch.color))) return false;
        if (!StringUtils.isBlank(q.getSpec()) && (!keys.contains("spec") || !matchesPart(q.getSpec(), batch.spec))) return false;
        return StringUtils.isBlank(q.getKeyword())
                || keys.contains("itemCode") && matchesPart(q.getKeyword(), item.code())
                || keys.contains("itemName") && matchesPart(q.getKeyword(), item.name())
                || keys.contains("batch") && matchesPart(q.getKeyword(), batch.batch);
    }

    /**
     * 执行流程：取当批期间数量 -> 按物料来源权限显示标签及管理端关联 -> 裁剪本账本统计。
     * @param batch 物料过账批次
     * @param item 通过对应面料或辅料授权的档案
     * @param warehouse 可见仓库标签
     * @param window 按批次匹配的期间数量与库位信息
     * @return 仅包含当批次有权维度和数量的物料月结行
     */
    private static StockMaterialMonthVO materialRow(Batch batch, Item item, String warehouse, Window window) {
        // 库位和数量均以实际批次键匹配。
        var amounts = window.amounts().get(batch.id.toString());
        // 来源物料类型与目标账本的字段权限取交集。
        var keys = item.visible();
        var row = new StockMaterialMonthVO();
        row.note = amounts.note;
        row.extensions = item.extensions();
        row.id = amounts.id;
        row.warehouseName = warehouse;
        if (keys.contains("category")) row.category = item.category();
        // 核算以物料稳定键和该批次单位分组，禁止同名归并或用无权查看的单位归组。
        if (keys.contains("unit") && keys.contains("itemCode") && StringUtils.isNotBlank(batch.unit)) {
            row.costGroup = batch.materialId + ":" + batch.unit;
        }
        if (keys.contains("itemCode")) row.itemCode = item.code();
        if (keys.contains("itemName")) row.itemName = item.name();
        if (keys.contains("batch")) row.batch = batch.batch;
        // 库位标签仅来自批量核准的同仓映射，仓库键与实际批次不符时禁止联动。
        if (keys.contains("binName")) row.binName = window.bins().get(batch.id);
        if (window.referenceWarehouse() != null && window.referenceWarehouse().equals(batch.warehouseId)) {
            // 财务端的全量业务读取只附内部键。分类取既有物料查询的过滤值，缺一项即不提供。
            if (batch.materialId != null && batch.styleId == null && item.accessoryFlag() != null
                    && StringUtils.isNotBlank(row.itemCode) && StringUtils.isNotBlank(row.category)) {
                row.materialId = batch.materialId;
                row.accessoryFlag = item.accessoryFlag();
            }
            if (!window.export()) {
                // 关联键和原展示标签同步裁剪，隐藏库位时不下发库位键。
                if (keys.contains("warehouseName")) row.warehouseId = batch.warehouseId.toString();
                if (batch.binId != null && StringUtils.isNotBlank(row.binName)) row.binId = batch.binId.toString();
            }
        }
        if (keys.contains("unit")) row.unit = batch.unit;
        if (keys.contains("color")) row.color = batch.color;
        if (keys.contains("spec")) row.spec = batch.spec;
        if (keys.contains("opening")) row.opening = amounts.opening;
        if (keys.contains("inbound")) row.inbound = amounts.inbound;
        if (keys.contains("outbound")) row.outbound = amounts.outbound;
        if (keys.contains("closing")) row.closing = amounts.closing;
        return row;
    }

    /** 两本账共用同一流水计算及分页口径，批次已在调用处按各自来源授权。 */
    private record Window(int total, List<Batch> rows, Map<Long, String> bins, Map<String, StockReportVO> amounts,
                          Long referenceWarehouse, boolean export) {}

    /** 月结明细按已授权的批次及其档案取值，未授权的面料或辅料维度始终为空。 */
    private record Cells(Batch batch, Item item, Sku sku, String warehouse, String bin, StockReportVO amounts) {
        /** 表头仅允许读取可见标签和期间统计，不从库存实体反射路径或读取内部主键。 */
        Object value(String field) {
            if (!item.visible().contains(field)) return item.extensions().get(field);
            return switch (field) {
                case "warehouseName" -> warehouse;
                case "category" -> item.category();
                case "itemCode" -> item.code();
                case "itemName" -> item.name();
                case "brandName" -> sku.brandName();
                case "subItemCode" -> sku.subItemCode();
                case "subItemName" -> sku.subItemName();
                case "batch" -> batch.batch;
                case "binName" -> bin;
                case "unit" -> batch.unit;
                case "po" -> batch.po;
                case "color" -> batch.color;
                case "size" -> batch.size;
                case "spec" -> batch.spec;
                case "opening" -> amounts.opening;
                case "inbound" -> amounts.inbound;
                case "outbound" -> amounts.outbound;
                case "closing" -> amounts.closing;
                default -> throw new IllegalArgumentException("未知月结表头");
            };
        }

        /** 数量按与导出一致的普通十进制文本匹配，多个条件同时成立才保留批次。 */
        boolean matches(List<PageParam.HeaderFilter> filters) {
            for (var filter : filters) {
                Object raw = value(filter.getField());
                if (raw == null) return false;
                String text = raw instanceof BigDecimal number ? number.stripTrailingZeros().toPlainString() : raw.toString();
                if (!StringUtils.containsIgnoreCase(text, filter.getValue().strip())) return false;
            }
            return true;
        }
    }

    /** 聚合已授权批次，过滤零结存及表头条件后按全量排序，最后分页。导出复用同一执行路径。 */
    private Window window(List<Batch> selected, LocalDate start, Set<String> keys, MonthQuery query,
                          boolean abnormalOnly, boolean export, Map<Product, Item> items, Map<Long, Sku> skus, String warehouse,
                          List<StockReportVO.SourceColumn> archives) {
        var end = start.plusMonths(1).atStartOfDay();
        // 复用收发存的有符号流水聚合，跨期冲销计入实际发生月。
        var amounts = new HashMap<String, StockReportVO>();
        for (int i = 0; i < selected.size(); i += CHUNK) {
            // 仅已授权且匹配当前条件的批次进入聚合。
            var ids = selected.subList(i, Math.min(i + CHUNK, selected.size())).stream().map(b -> b.id).toList();
            reports.periods(ids, start.atStartOfDay(), end).forEach(row -> amounts.put(row.id, row));
        }
        // 非零流水批次必须与期间聚合一一匹配，避免来源冲突被悄悄忽略。
        check(amounts.size() == selected.size(), "库存批次流水不一致，请核对来源");
        var filtered = selected.stream().filter(b -> {
            var row = amounts.get(b.id.toString());
            // 异常查询保留月初为负、月末已归零的批次，优先于隐藏零结存。
            if (abnormalOnly) return row.opening.signum() < 0 || row.closing.signum() < 0;
            return !Boolean.TRUE.equals(query.getHideZero()) || row.closing.signum() != 0;
        }).toList();
        // 仅当库位参与表头查询时提前批量查询。其余请求继续只加载当前页的库位。
        var filters = query.getHeaderFilters() == null ? List.<PageParam.HeaderFilter>of() : query.getHeaderFilters();
        var order = query.getHeaderSort();
        boolean byBin = filters.stream().anyMatch(filter -> "binName".equals(filter.getField()))
                || order != null && "binName".equals(order.getField());
        var labels = byBin ? sources.bins(new ArrayList<>(filtered)) : Map.<Long, String>of();
        if (order != null || !filters.isEmpty()) {
            // 每个批次的商品和规格均来自已授权字典，严禁用原始库位编号、商品编号替代无权标签。
            var cells = filtered.stream().map(batch -> new Cells(batch,
                    items.get(new Product(batch.materialId, batch.styleId)), skus.getOrDefault(batch.id, Sku.UNKNOWN),
                    warehouse, labels.get(batch.id), amounts.get(batch.id.toString()))).filter(row -> row.matches(filters));
            if (order != null) {
                // 数量按实际精度比较，空值永远置后，同值保持原批次查询顺序，保证分页稳定。
                var numeric = archives.stream().anyMatch(c -> c.numeric() && c.key().equals(order.getField()));
                Comparator<Object> comparator = numeric ? Comparator.comparing(value -> new BigDecimal(value.toString()))
                        : (a, b) -> a instanceof BigDecimal number
                        ? number.compareTo((BigDecimal) b) : String.CASE_INSENSITIVE_ORDER.compare(a.toString(), b.toString());
                cells = cells.sorted(Comparator.comparing(row -> row.value(order.getField()),
                        Comparator.nullsLast(order.getAsc() ? comparator : comparator.reversed())));
            }
            filtered = cells.map(Cells::batch).toList();
        }
        // 备注查排在全仓状态和期间数量计算之后执行，不得影响封账口径。
        boolean noteQuery = query.getNoteFilter() != null || query.getNoteSort() != null || query.getNoteAsc() != null;
        var noteResource = query instanceof MaterialQuery ? "stockMaterialMonthNote" : "stockMonthNote";
        if (noteQuery) {
            require(supportsNotes(keys) && (order == null || query.getNoteSort() == null));
            filtered = new ArrayList<>(filtered);
            fillNotes(query, noteResource, filtered, amounts, items);
            notes.restrict(noteResource, filtered, batch -> amounts.get(batch.id.toString()).note,
                    query.getNoteFilter(), query.getNoteSort(), query.getNoteAsc());
        }
        int total = filtered.size();
        if (export) check(total <= EXPORT_LIMIT, "月结明细超过 Excel 容量，请缩小筛选范围");
        // 分页之后一次性回填库位，避免跨仓读取或逐批访问。
        int offset = export ? 0 : (int) Math.min((query.getPageNum() - 1) * query.getPageSize(), total);
        var rows = filtered.subList(offset, export ? total : (int) Math.min(offset + query.getPageSize(), total));
        if (!noteQuery && supportsNotes(keys)) fillNotes(query, noteResource, rows, amounts, items);
        var bins = !byBin && keys.contains("binName") ? sources.bins(new ArrayList<>(rows)) : labels;
        // 先核本仓和真实仓库标签。分页可展示仓库及库位，财务全量读取仅保留服务内部的商品键。
        Long referenceWarehouse = StockReportSources.adminReferences() && StringUtils.isNotBlank(warehouse)
                ? query.getWarehouseId() : null;
        return new Window(total, rows, bins, amounts, referenceWarehouse, export);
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
        if (!sku.matches(q.getBrandName(), q.getSubItemCode(), q.getSubItemName())) return false;
        if (!matchesPart(q.getPo(), b.po) || !matchesPart(q.getSize(), b.size) || !matchesPart(q.getColor(), b.color)) return false;
        // 隐藏的标签不参加关键词查找。
        return StringUtils.isBlank(q.getKeyword()) || sku.contains(q.getKeyword())
                || item.visible().contains("itemCode") && matchesPart(q.getKeyword(), item.code())
                || item.visible().contains("itemName") && matchesPart(q.getKeyword(), item.name())
                || item.visible().contains("batch") && matchesPart(q.getKeyword(), b.batch)
                || item.visible().contains("po") && matchesPart(q.getKeyword(), b.po);
    }

    /** 空查询不限制 -> 其余作为字面文本匹配。 */
    private static boolean matchesPart(String query, String value) {
        // 不把通配符当作特殊表达式。
        return StringUtils.isBlank(query) || StringUtils.containsIgnoreCase(value, query.trim());
    }

    /**
     * 执行流程：取当批期间数量 -> 按成品来源权限投影标签及管理端关联 -> 裁剪期间统计。
     * @param batch 成品过账批次
     * @param item 通过款号授权的档案
     * @param sku 已复核款号归属的规格
     * @param warehouse 可见仓库标签
     * @param window 按批次匹配的期间数量与库位信息
     * @return 仅包含本批次可见维度和数量的成品月结行
     */
    private static StockMonthVO row(Batch batch, Item item, Sku sku, String warehouse, Window window) {
        // 同批次关联期间数量和库位，不根据批号或标签反查。
        var amounts = window.amounts().get(batch.id.toString());
        // 权限由月结、台账和款号三者共同决定。
        var keys = item.visible();
        // 唯一行键来自服务端批次。
        var row = new StockMonthVO();
        row.note = amounts.note;
        row.extensions = item.extensions();
        row.id = amounts.id;
        row.warehouseName = warehouse;
        // 标签不泄漏被隐藏的编码、名称或规格。
        // 同款不同 SKU 沿用款号计价口径，单位不同的批次独立核算。
        if (keys.contains("unit") && keys.contains("itemCode") && StringUtils.isNotBlank(batch.unit)) {
            row.costGroup = batch.styleId + ":" + batch.unit;
        }
        if (keys.contains("itemCode")) row.itemCode = item.code();
        if (keys.contains("itemName")) row.itemName = item.name();
        row.skuId = sku.id();
        row.brandName = sku.brandName();
        row.subItemCode = sku.subItemCode();
        row.subItemName = sku.subItemName();
        if (keys.contains("batch")) row.batch = batch.batch;
        // 库位标签仅来自批量核准的同仓映射，仓库键与实际批次不符时禁止联动。
        if (keys.contains("binName")) row.binName = window.bins().get(batch.id);
        if (window.referenceWarehouse() != null && window.referenceWarehouse().equals(batch.warehouseId)) {
            // 仅保留已核验批次且款号字段可见的内部商品键，整仓核算与页面共用同一来源。
            if (batch.materialId == null && StringUtils.isNotBlank(row.itemCode)) row.styleId = batch.styleId;
            if (!window.export()) {
                // 关联键和原展示标签同步裁剪，隐藏库位时不下发库位键。
                if (keys.contains("warehouseName")) row.warehouseId = batch.warehouseId.toString();
                if (batch.binId != null && StringUtils.isNotBlank(row.binName)) row.binId = batch.binId.toString();
            }
        }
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
    private Map<LocalDate, StockMonth> states(Book book, Long warehouseId) {
        // 按仓唯一的月份键可直接定位重结目标。
        return months.selectList(Wrappers.lambdaQuery(StockMonth.class).eq(StockMonth::getWarehouseId, warehouseId)
                .eq(StockMonth::getStockType, book.type)
                .orderByDesc(StockMonth::getCreateTime, StockMonth::getId)).stream()
                .collect(Collectors.toMap(StockMonth::getPeriodStart, state -> state));
    }

    /** 以不可删除的各期状态版本和作为整仓版本 -> 即使反结重结后状态相同也能识别旧请求。 */
    private static int revision(Map<LocalDate, StockMonth> states) {
        // 初次月结版本为一，后续每个动作增加一。
        return states.values().stream().mapToInt(StockMonth::getVersion).reduce(0, Math::addExact);
    }

    /** 找出最后已结月 -> 已结则顺延一个月，否则从本账簿首笔流水开始，无流水不得封账。 */
    private static LocalDate next(Map<LocalDate, StockMonth> states, List<Batch> batches) {
        // 反月结保留行，不计入最后已结月。
        return states.values().stream().filter(StockMonth::getClosed).map(StockMonth::getPeriodStart)
                .max(LocalDate::compareTo).map(d -> d.plusMonths(1)).orElseGet(() ->
                        batches.stream().map(b -> b.firstEvent.toLocalDate().withDayOfMonth(1))
                                .min(LocalDate::compareTo).orElse(null));
    }

    /** 填写整仓版本 -> 独立裁剪结账人、状态和时间 -> 页面按当月记录读取操作摘要。 */
    private StockMonthVO.Page status(Book book, Long warehouseId, LocalDate start, List<Batch> visible, boolean export) {
        var page = new StockMonthVO.Page();
        var states = states(book, warehouseId);
        // 状态权不包含历史变更摘要权限。
        var state = states.get(start);
        page.version = revision(states);
        if (fields.canView(book.resource, "locked")) page.locked = state != null && Boolean.TRUE.equals(state.locked);
        if (fields.canView(book.resource, "closed")) {
            // 没有状态记录或已经反结时均显示试算。
            page.closed = state != null && state.closed;
            var next = next(states, visible);
            if (next != null) page.nextMonth = DateUtil.format(next, DateFormatterEnum.YM);
        }
        if (state == null) return page;
        if (state.closed && fields.canView(book.resource, "closedTime")) {
            // 初结和重结的时间都来自审计自动填充。
            page.closedTime = DateUtil.format(state.getUpdateTime(), DateFormatterEnum.YMD_HMS);
        }
        if (state.closed && fields.canView(book.resource, "closedBy")
                && granted("system:user:query") && fields.canView("systemUser", "realName")) {
            // 审计姓名按当前用户目录解析，人员已删除时不得以主键代替。
            var person = Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getRealName).eq(UserEntity::getId, state.getUpdateBy());
            var user = users.selectOne(scopes.query(person, DataScopeTypeEnum.USER,
                    UserEntity::getDepartmentId, UserEntity::getId));
            if (user != null) page.closedBy = user.getRealName();
        }
        if (!export && fields.canView(book.resource, "history")) {
            // 仅由本仓本月的持久化主键定位，不接受外部传入日志目标。
            var query = new DataChangeLogQueryDTO();
            query.setBusinessType(book.auditType);
            query.setTargetDataId(state.id);
            page.history = logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                    .map(row -> new StockMonthVO.History(DateUtil.format(row.getOccurTime(), DateFormatterEnum.YMD_HMS),
                            row.getOperation())).toList();
        }
        return page;
    }

    /** 获取独立操作范围 -> 限定整仓写入，查询授权不能代替操作授权。 */
    private boolean canOperate(Long warehouseId) {
        // 独立的仓库授权范围由统一解析器计算。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        return scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(warehouseId);
    }

    /** 备注会指向本仓的确切商品和批次，必须同时具备这些维度的权限。 */
    private static boolean supportsNotes(Set<String> keys) {
        return keys.containsAll(List.of("warehouseName", "itemCode", "itemName", "batch"));
    }

    /** 月结按实际仓库、期间和明细主键定位，不同账簿再按资源码分离。 */
    private static String noteKey(Long warehouseId, String month, Long lotId) {
        return warehouseId + ":" + month + ":" + lotId;
    }

    /** 批量查询选中行对应的独立备注，随实际试算明细传递，不写回收发数量。 */
    private void fillNotes(MonthQuery query, String resource, List<Batch> rows, Map<String, StockReportVO> amounts,
                           Map<Product, Item> items) {
        var eligible = rows.stream().filter(row -> {
            var item = items.get(new Product(row.materialId, row.styleId));
            return item != null && supportsNotes(item.visible());
        }).toList();
        var keys = eligible.stream().map(row -> noteKey(query.getWarehouseId(), query.getMonth(), row.id)).toList();
        var values = notes.read(resource, keys);
        eligible.forEach(row -> amounts.get(row.id.toString()).note =
                values.get(noteKey(query.getWarehouseId(), query.getMonth(), row.id)));
    }

    /** 在同一事务复核仓库、锁期和历史批次来源，独立备注不影响整仓状态版本。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveNote(Note body, boolean material) {
        var keys = material ? materialAccess() : access();
        var book = material ? Book.MATERIAL : Book.FINISHED;
        var warehouse = body.warehouseId();
        require(supportsNotes(keys) && fields.canView(book.resource, "closed")
                && canOperate(warehouse) && sources.warehouses(warehouse).containsKey(warehouse));
        var period = YearMonth.parse(body.month()).atDay(1);
        check(!period.isAfter(DateUtil.today()), "不能填写未来月份备注");
        // 共享仓库锁与整仓月结独占锁互斥，复核最后已结月，禁止写入已封账期间。
        var ids = List.of(warehouse);
        require(warehouses.shareByIds(ids).size() == 1);
        var latest = material ? months.latestMaterial(ids) : months.latest(ids);
        check(latest == null || period.isAfter(latest), "已月结期间不能修改批次备注");
        var batches = (material ? months.materialBatches(warehouse) : months.batches(warehouse)).stream()
                .filter(b -> body.lotId().equals(b.id) && warehouse.equals(b.warehouseId)
                        && b.firstEvent.isBefore(period.plusMonths(1).atStartOfDay())).toList();
        require(batches.size() == 1);
        var batch = batches.getFirst();
        var items = material ? materialItems(batches, keys) : items(batches, keys);
        var item = items.get(new Product(batch.materialId, batch.styleId));
        require(item != null && supportsNotes(item.visible()) && (material || visibleSkus(batches, items).containsKey(batch.id)));
        notes.save(book.resource + "Note", noteKey(warehouse, body.month(), batch.id), body.version(), body.extensions());
    }

    /**
     * 复核操作与整仓范围 -> 独占仓库并读取版本 -> 顺序封账或反结最后一月 -> 提交后逐月记审计。
     * @param change 页面确认的仓库、月份、版本和补结指示
     * @param close 由独立路由确定动作，不能从请求覆盖
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void change(Change change, boolean close) {
        change(Book.FINISHED, change, close);
    }

    /** 独立物料月结或反结，复用成品的锁仓、顺序、版本及审计机制。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void changeMaterial(Change change, boolean close) {
        change(Book.MATERIAL, change, close);
    }

    /** 控制器固定选择操作，不允许客户端传任意动作或权限键。 */
    public enum Revision {
        LOCK("lock", "锁月"), UNLOCK("unlock", "解锁月份"), RECALCULATE("recalculate", "重算月结");
        final String action, title;

        Revision(String action, String title) {
            this.action = action;
            this.title = title;
        }
    }

    /** 同月多仓，依主键顺序独占，任一来源、状态或财务期间异常时整批回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void batchClose(List<Change> rows, boolean material) {
        var book = material ? Book.MATERIAL : Book.FINISHED;
        require(granted(book.prefix + "batchClose"));
        check(rows.stream().map(Change::warehouseId).distinct().count() == rows.size()
                && rows.stream().map(Change::month).distinct().count() == 1, "批量月结须为同一月份且仓库不能重复");
        rows.stream().sorted(Comparator.comparing(Change::warehouseId)).forEach(row -> change(book, row, true));
    }

    /** 独立锁月或解锁，仅重算会从指定月起逐月核实流水并重建封账版本。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void revise(Change change, boolean material, Revision action) {
        var book = material ? Book.MATERIAL : Book.FINISHED;
        require(granted(book.prefix + action.action) && fields.canView(book.resource, "locked"));
        change(book, change, false, action);
    }

    private void change(Book book, Change change, boolean close) {
        change(book, change, close, null);
    }

    /** 受控账簿内独占整仓，锁后重查本账簿所有来源，不允许仅按筛选结果结账。 */
    private void change(Book book, Change change, boolean close, Revision action) {
        // 独立操作权与状态字段查看权均不可缺失。
        require((action != null || granted(book.prefix + (close ? "close" : "reopen"))) && fields.canView(book.resource, "closed"));
        var keys = book == Book.MATERIAL ? materialAccess() : access();
        var id = change.warehouseId();
        require(sources.warehouses(id).containsKey(id) && canOperate(id));
        // 不允许通过补结参数反结多月。
        boolean catchUp = Boolean.TRUE.equals(change.catchUp());
        check(close || !catchUp, "反月结必须从最后已结月逐月进行");
        var target = YearMonth.parse(change.month()).atDay(1);
        check(target.isBefore(DateUtil.today().withDayOfMonth(1)), "仅允许操作已结束的自然月");
        // 独占仓库，等待已开始的记账结束后再确定整仓期间。
        require(warehouses.lockByIds(List.of(id)).size() == 1);
        RequestUtil.verifyCurrentSession();
        var states = states(book, id);
        check(revision(states) == change.version(), "仓库月结状态已变化，请刷新");
        // 操作影响整个仓库，不能只按操作者可见的一部分商品完成封账。
        List<Batch> batches;
        if (book == Book.MATERIAL) {
            batches = months.materialBatches(id);
            var materials = materialItems(batches, keys);
            require(batches.stream().allMatch(b -> materials.containsKey(new Product(b.materialId, null))));
        } else {
            batches = months.batches(id);
            require(visibleSkus(batches, items(batches, keys)).size() == batches.size());
        }
        var next = next(states, batches);
        check(next != null, "本仓没有" + book.title + "流水，无法月结");
        if (action != null) {
            var prior = states.get(target);
            check(prior != null && prior.closed, "只能操作已月结月份");
            if (action == Revision.RECALCULATE) {
                require(keys.containsAll(List.of("opening", "inbound", "outbound", "closing")));
                // 后续期间继承上月结余，逐月核对，不得跳过已锁月。
                for (var month = target; month.isBefore(next); month = month.plusMonths(1)) {
                    var row = states.get(month);
                    check(row != null && row.closed && !Boolean.TRUE.equals(row.locked), "重算范围内存在锁月或未结月份");
                    monthCost.requireOpen(book.type, id, YearMonth.from(month).toString());
                    recalculate(batches, month);
                    revise(book, row, action);
                }
            } else {
                check(Boolean.TRUE.equals(prior.locked) == (action == Revision.UNLOCK), "锁月状态已变化，请刷新");
                if (action == Revision.UNLOCK) monthCost.requireOpen(book.type, id, change.month());
                revise(book, prior, action);
            }
        } else if (close) {
            // 默认仅允许顺序结一月，显式补结才可跨月，任一失败全程回滚。
            check(target.equals(next) || catchUp && target.isAfter(next), "请从待结月开始按顺序月结");
            // 整仓锁内核验本账簿所有期间，任何中间月出现负结存，都不能用后续入库掩盖。
            var end = target.plusMonths(1).atStartOfDay();
            for (int i = 0; i < batches.size(); i += CHUNK) {
                var ids = batches.subList(i, Math.min(i + CHUNK, batches.size())).stream().map(b -> b.id).toList();
                check(!months.hasDeficit(ids, end), "存在月末数量为负的" + book.title + "批次，请逐月查询异常并核对流水");
            }
            for (LocalDate month = next; !month.isAfter(target); month = month.plusMonths(1)) {
                monthCost.requireOpen(book.type, id, YearMonth.from(month).toString());
                persist(book, id, month, states.get(month), true, catchUp);
            }
        } else {
            // 只恢复最新封账期，更早期间仍受封账约束。
            check(target.plusMonths(1).equals(next) && states.containsKey(target) && states.get(target).closed,
                    "只允许反月结最后已结月");
            check(!Boolean.TRUE.equals(states.get(target).locked), "期间已锁月，请先解锁");
            monthCost.requireOpen(book.type, id, change.month());
            persist(book, id, target, states.get(target), false, false);
        }
        // 补结耗时期间会话发生撤权时，撤销整批状态变更。
        RequestUtil.verifyCurrentSession();
    }

    /** 按授权批次重新聚合实际流水。数量报表实时计算，无历史采购价和库存回写。 */
    private void recalculate(List<Batch> batches, LocalDate month) {
        var end = month.plusMonths(1).atStartOfDay();
        var ids = batches.stream().filter(row -> row.firstEvent.isBefore(end)).map(row -> row.id).toList();
        for (int i = 0; i < ids.size(); i += CHUNK) {
            var part = ids.subList(i, Math.min(i + CHUNK, ids.size()));
            var pending = part.stream().map(Object::toString).collect(Collectors.toSet());
            for (var row : reports.periods(part, month.atStartOfDay(), end)) {
                check(pending.remove(row.id) && row.opening.signum() >= 0 && row.closing.signum() >= 0
                        && row.opening.add(row.inbound).subtract(row.outbound).compareTo(row.closing) == 0,
                        YearMonth.from(month) + " 存在负结存或收发存不平，请核对异常批次");
            }
            check(pending.isEmpty(), "月结批次流水缺失");
        }
    }

    /** 锁期版本条件更新，不改变原封账日期和经办人。 */
    private void revise(Book book, StockMonth state, Revision action) {
        boolean locked = action == Revision.LOCK;
        check(months.revise(state, locked) == 1, "月结记录已变化，请刷新");
        var field = action == Revision.RECALCULATE
                ? AuditFieldChange.builder().field("version").label("月结版本")
                    .before(state.version.toString()).after(Integer.toString(state.version + 1)).build()
                : AuditFieldChange.builder().field("locked").label("锁月状态")
                    .before(locked ? "未锁月" : "已锁月").after(locked ? "已锁月" : "未锁月").build();
        publish(book.auditType, state.id, false, book.title + action.title, List.of(field));
    }

    /** 首结依赖仓月唯一键 -> 重结或反结同时限制原状态、版本、仓库和期间 -> 登记提交后事件。 */
    private void persist(Book book, Long warehouseId, LocalDate month, StockMonth prior, boolean closed, boolean catchUp) {
        // 新建干净的实体，避免旧更新人和时间覆盖自动填充。
        var state = new StockMonth();
        state.warehouseId = warehouseId;
        state.stockType = book.type;
        state.periodStart = month;
        state.closed = closed;
        state.locked = closed && Boolean.TRUE.equals(automation.get(StockMonthPolicies.AUTO_LOCK));
        if (state.locked) require(granted(book.prefix + "lock") && fields.canView(book.resource, "locked"));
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
                    .eq(StockMonth::getStockType, book.type).eq(StockMonth::getPeriodStart, month)
                    .eq(StockMonth::getLocked, false).eq(StockMonth::getClosed, !closed)) == 1,
                    "月结记录已变化，请刷新");
        }
        // 各月动作单独记录，失败回滚不产生成功审计。
        audit(book, state, prior == null, catchUp);
    }

    /** 固化当次身份与状态 -> 只在整笔事务提交后发布统一审计，不保存商品、仓库名和库存数量。 */
    private void audit(Book book, StockMonth state, boolean create, boolean catchUp) {
        // 动作来自受控路由，保留补结与普通月结的区别。
        String operation = book.title + (!state.closed ? "反月结" : catchUp ? "补月结" : "月结");
        // 只保留封账状态差异，禁止整仓流水进入通用日志。
        var field = AuditFieldChange.builder().field("closed").label("月结状态")
                .before(state.closed ? "试算" : "已月结").after(state.closed ? "已月结" : "试算").build();
        var changes = new ArrayList<AuditFieldChange>();
        changes.add(field);
        if (state.locked) {
            changes.add(AuditFieldChange.builder().field("locked").label("锁月状态").before("未锁月").after("已锁月").build());
            operation += "并自动锁月";
        }
        publish(book.auditType, state.id, create, operation, changes);
    }

    /** 整笔事务提交后逐月发布，失败回滚不写成功记录。 */
    private void publish(int type, Long id, boolean create, String operation, List<AuditFieldChange> changes) {
        // 第三方调用与网页账号分开标识。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var action = create ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), id,
                type, action.getValue(), source.getValue(), null,
                operation, null, null, null, null, operation, changes);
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
