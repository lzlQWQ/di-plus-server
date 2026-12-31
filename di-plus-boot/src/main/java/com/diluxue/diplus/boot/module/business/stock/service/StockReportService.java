package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.FinishedLotController.SkcQuery;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Query;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Note;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Change;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao.Safety;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Sku;
import com.diluxue.diplus.boot.module.business.supply.domain.bo.MaterialMovementBO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.*;
import static com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.require;

/**
 * 现存查询采用共用预占口径，期间收发只看实际过账流水。一次读取使用同一事务快照。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class StockReportService {
    /** 看板必须先核对入库来源。延迟加载使库存单查询无需先初始化跨模块写入流程。 */
    @Autowired
    @Lazy
    private FinishedLotService finishedLots;
    /** 历史流水按批次集合分段查询，限制每条 SQL 的参数数。 */
    private static final int CHUNK = 1000;
    /** 仅在批次模式显示的字段。 */
    private static final Set<String> LOT_COLUMNS = Set.of("binName", "batch", "lastInboundTime", "lastOutboundTime", "ageDays");
    /** 仅在预警汇总模式展示的设置和结果。 */
    private static final Set<String> ALERT_COLUMNS = Set.of("lowerQuantity", "upperQuantity", "warningStatus", "materialBarcode");
    /** 可单独筛选的批次维度。 */
    private static final Set<String> LOT_VARIANTS = Set.of("po", "size");
    /** 款色汇总只展示分组维度及组内合计值，不能按某一批次的其他属性筛选汇总。 */
    private static final Set<String> SKC_COLUMNS = Set.of("warehouseName", "itemCode", "itemName", "color", "unit",
            "balance", "reserved", "available");
    /** 钻取后在同一组内额外开放的批次列，仍要复核每列的来源权限。 */
    private static final Set<String> SKC_LOT_COLUMNS = Set.of("batch", "size", "binName", "po", "mpsNo");
    /** 区间和状态均不可通过任意文字绕过。 */
    private static final Set<String> STATUSES = Set.of("低于下限", "高于上限", "正常", "全部");
    @Autowired
    private StockReferences inventorySources;
    /** 仅在管理端专账核实当前页原单，沿用库存单据的字段、数据范围及批次授权。 */
    @Autowired
    @Lazy
    private StockService movementDocuments;
    private final StockReportSources sources;
    private final StockLots lots;
    private final StockReportDao dao;
    private final ReportNotes notes;

    /** 授权后的列及数据行，导出不直接读取实体或未裁剪的聚合结果。 */
    public record Sheet(List<String> columns, List<StockReportVO> rows, List<StockReportVO.SourceColumn> extensionColumns,
                        List<DynamicColumn> noteColumns) {}

    /** 仅保留批次流水获准导出的字段，不导出流水主键。 */
    public record EventSheet(List<String> columns, List<StockReportVO.Event> rows, long total) {}

    /** 安全库存按仓库和商品的实际计量单位匹配。不同单位绝不相加。 */
    private record Stock(Long warehouse, Product product, String unit) {}

    /** 同仓同商品再按有权查看的货品、品牌、子款、款色尺码、规格和 PO 分组。 */
    private record Group(Stock stock, Sku sku, String po, String color, String size, String spec) {}

    /** 内部保留商品可见字段，用于分页后回填库位和日期。 */
    private record Entry(Lot lot, Item item, Sku sku, StockReportVO row) {}

    /** 仅用命中行的实际可见字段生成导出列，避免导出整列未获来源授权的空白。 */
    private record Result(StockReportVO.Page page, Set<String> visible) {}

    /** 查询时期按左闭右开处理，不依赖数据库时间精度。 */
    record Window(LocalDateTime start, LocalDateTime end) {}

    /** 执行流程：核验权限 -> 筛选并聚合 -> 只对当前页补齐库位和库龄。 */
    public StockReportVO.Page page(StockReportKind kind, Query query) {
        return results(kind, query, false, sources.access(kind, false)).page();
    }

    /** 执行流程：复核查询和导出权限 -> 计算适用列 -> 读取完整筛选结果。 */
    public Sheet export(StockReportKind kind, Query query) {
        var keys = sources.access(kind, true);
        var data = results(kind, query, true, keys);
        // 规格主键只供客户端定位，不在工作簿中展示。
        var headers = columns(kind, query.groupKey() != null, data.visible()).stream()
                .filter(key -> !"skuId".equals(key)).toList();
        var rows = data.page().list();
        var extra = supportsNotes(kind, query, keys) ? notes.columns(kind.resource + "Note",
                rows.stream().map(row -> row.note).toList()) : List.<DynamicColumn>of();
        return new Sheet(headers, rows, data.page().extensionColumns(), extra);
    }

    /** 仅允许实际批次明细。汇总行的最小批次键绝不能直接充当可写行。 */
    private static boolean supportsNotes(StockReportKind kind, Query query, Set<String> keys) {
        return kind.materialKind() == null && (kind == finished || query.groupKey() != null)
                && keys.containsAll(List.of("warehouseName", "itemCode", "itemName", "batch"));
    }

    /** 重读批次与实际仓库 -> 复核来源及分组归属 -> 只写当前报表的备注版本。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveNote(StockReportKind kind, Note body) {
        var keys = sources.access(kind, false);
        require(kind.materialKind() == null && (kind == finished) == (body.groupKey() == null));
        require(keys.containsAll(List.of("warehouseName", "itemCode", "itemName", "batch")));
        if (kind == finished) {
            saveFinishedNotes(body, keys);
            return;
        }
        require(body.additional() == null);
        // 汇总及收发存的分组键是组内某个可见批次。预警的分组键是安全库存设置行。
        var ids = new LinkedHashSet<Long>();
        ids.add(body.lotId());
        if (kind == summary || kind == report) ids.add(body.groupKey());
        var found = lots.byIds(ids, kind == report);
        require(found.size() == ids.size() && found.stream().map(row -> row.id).collect(Collectors.toSet()).equals(ids));
        var lot = found.stream().filter(row -> body.lotId().equals(row.id)).findFirst().orElseThrow();
        sources.requireNoteWarehouse(lot.warehouseId);
        var product = stock(lot).product();
        var items = sources.items(kind, keys, Set.of(product));
        var item = items.get(product);
        require(item != null && item.visible().containsAll(List.of("warehouseName", "itemCode", "itemName", "batch")));
        // 预警的数量必须覆盖规则下的完整授权库存，不允许只匹配某一条 SKU。
        if (kind == warning) {
            require(sources.safety(Set.of(lot.warehouseId)).stream().anyMatch(limit -> limit.id().equals(body.groupKey())
                    && stock(limit).equals(stock(lot)) && limit.matches(lot.color, lot.spec)
                    && (limit.color() == null || item.visible().contains("color"))
                    && (limit.spec() == null || item.visible().contains("spec"))));
            var members = lots.list(Set.of(lot.warehouseId), false).stream()
                    .filter(row -> stock(row).equals(stock(lot))).toList();
            var labels = sources.skus(members, items);
            require(members.stream().anyMatch(row -> lot.id.equals(row.id))
                    && members.stream().allMatch(row -> Sku.read(row, item, labels) != null));
        } else {
            // 批次归属只能使用可见维度复核，不能把其他 SKU、仓库或商品的组键交叉提交。
            var labels = sources.skus(found, items);
            var groups = new HashSet<Group>();
            for (var row : found) {
                require(stock(lot).equals(stock(row)));
                var sku = Sku.read(row, item, labels);
                require(sku != null);
                var cells = dimensions(row, item, sku, null);
                groups.add(new Group(stock(row), sku, cells.po, cells.color, cells.size, cells.spec));
            }
            require(groups.size() == 1);
        }
        notes.save(kind.resource + "Note", lot.id.toString(), body.version(), body.extensions());
    }

    /** 成品批次逐条校验仓库和商品归属，再按批次主键升序更新，任一版本冲突回滚整批。 */
    private void saveFinishedNotes(Note body, Set<String> keys) {
        var changes = new TreeMap<Long, Change>();
        changes.put(body.lotId(), new Change(body.lotId(), body.version(), body.extensions()));
        if (body.additional() != null) {
            check(!body.additional().isEmpty() && body.additional().size() <= 99, "每次最多保存 100 条批次备注");
            for (var entry : body.additional()) {
                check(changes.putIfAbsent(entry.lotId(), entry) == null, "请勿重复提交同一批次备注");
            }
        }
        var found = lots.byIds(changes.keySet(), false);
        require(found.size() == changes.size() && found.stream().map(row -> row.id).collect(Collectors.toSet()).equals(changes.keySet()));
        found.stream().map(row -> row.warehouseId).distinct().forEach(sources::requireNoteWarehouse);
        var items = sources.items(finished, keys, found.stream().map(row -> stock(row).product()).collect(Collectors.toSet()));
        var labels = sources.skus(found, items);
        for (var row : found) {
            var item = items.get(stock(row).product());
            require(item != null && item.visible().containsAll(List.of("warehouseName", "itemCode", "itemName", "batch"))
                    && Sku.read(row, item, labels) != null);
        }
        changes.forEach((id, change) -> notes.save(finished.resource + "Note", id.toString(), change.version(), change.extensions()));
    }

    /** 执行流程：筛选有效授权仓库 -> 按标签搜索，停用仓库允许查历史。 */
    public List<SelectOptionVO> options(StockReportKind kind, String keyword) {
        require(sources.access(kind, false).contains("warehouseName"));
        return sources.warehouses(null).entrySet().stream()
                .filter(entry -> StringUtils.isBlank(keyword) || contains(entry.getValue(), keyword))
                .limit(100).map(entry -> new SelectOptionVO(entry.getKey(), entry.getValue())).toList();
    }

    /** 执行流程：通过主键重查来源和仓库 -> 预警复核生效设置 -> 在窗口求和后过滤日期并裁剪字段。 */
    public StockReportVO.Events events(StockReportKind kind, Long lotId, int page, int size,
            LocalDate dateStart, LocalDate dateEnd, String endTime) {
        var sheet = eventRows(kind, lotId, page, size, dateStart, dateEnd, endTime, false);
        return new StockReportVO.Events(sheet.rows(), sheet.total());
    }

    /** 复核导出权限及批次来源 -> 全量读取当前期间，窗口前余额仍计入结存。 */
    public EventSheet exportEvents(StockReportKind kind, Long lotId, LocalDate dateStart, LocalDate dateEnd, String endTime) {
        return eventRows(kind, lotId, 1, 1_048_575, dateStart, dateEnd, endTime, true);
    }

    /** 流水分页与导出共享授权和日期条件，次数和记录取自同一快照。 */
    private EventSheet eventRows(StockReportKind kind, Long lotId, int page, int size,
            LocalDate dateStart, LocalDate dateEnd, String endTime, boolean export) {
        var keys = sources.access(kind, export);
        var range = window(kind, dateStart, dateEnd, endTime, keys);

        // 单独请求批次流水时同样按来源单和仓库复核。
        var found = kind.materialKind() == null ? lots.byIds(List.of(lotId), kind == report)
                : inventorySources.dedicatedSources(kind, lots.dedicated(kind, null, List.of(lotId), false));
        require(found.size() == 1);
        var lot = found.getFirst();
        require(lot.warehouseId != null && sources.warehouses(lot.warehouseId).containsKey(lot.warehouseId));
        var product = new Product(lot.materialId, lot.styleId);
        var item = sources.items(kind, keys, Set.of(product)).get(product);
        require(item != null && !Collections.disjoint(kind.eventFields, item.visible()));
        // 禁止通过直接传入批次主键绕过品牌及货品来源授权。
        require(Sku.read(lot, item, sources.skus(found, Map.of(product, item))) != null);
        if (dateStart != null || dateEnd != null) require(item.visible().contains("eventTime"));
        if (kind == warning) {
            require(sources.safety(Set.of(lot.warehouseId)).stream().anyMatch(r -> stock(r).equals(stock(lot))
                    && (r.color() == null || item.visible().contains("color"))
                    && (r.spec() == null || item.visible().contains("spec")) && r.matches(lot.color, lot.spec)));
        }
        long count = dao.eventCount(lotId, range.start(), range.end());
        if (export) check(count <= size, "流水行数超过 Excel 容量，请缩小筛选范围");
        var list = dao.events(lotId, range.start(), range.end(), (long) (page - 1) * size, size);
        for (var event : list) {
            if (!item.visible().contains("eventTime")) event.eventTime = null;
            if (!item.visible().contains("actionName")) event.actionName = null;
            if (!item.visible().contains("delta")) event.delta = null;
            if (!item.visible().contains("runningBalance")) event.runningBalance = null;
            // 单号只可从本次请求的授权结果补入，不能继承复用对象的已有展示值。
            event.movementSource = null;
        }
        // 普通台账、开放应用及导出仍只返回原授权动作、时间与数量。
        if (!export && kind.materialKind() != null && StockReportSources.adminReferences()
                && lot.dedicatedLedger() == kind && item.visible().containsAll(
                        List.of("warehouseName", "itemCode", "itemName", "batch", "actionName", "delta"))) {
            dedicatedLabels(kind, lot, list);
        }
        return new EventSheet(kind.eventFields.stream().filter(item.visible()::contains).toList(), list, count);
    }

    /**
     * 执行流程：按本页事件键分段 -> 分专账原单类别验权 -> 按流水键回填已授权的文字。
     * @param ledger 当前工具或易耗品台账
     * @param lot 已通过建批、物料和仓库范围的专用批次
     * @param events 已按本次字段权限裁剪的当前页流水
     */
    private void dedicatedLabels(StockReportKind ledger, Lot lot, List<StockReportVO.Event> events) {
        // 仅按完整的数值主键关联，同秒过账、同一行多次冲销都不按日期或数量配对。
        for (int start = 0; start < events.size(); start += MaterialMovementBO.LOOKUP_SIZE) {
            var page = events.subList(start, Math.min(start + MaterialMovementBO.LOOKUP_SIZE, events.size()));
            var byId = page.stream().filter(row -> row.id != null && row.actionName != null && row.delta != null)
                    .collect(Collectors.toMap(row -> Long.valueOf(row.id), row -> row));
            if (byId.isEmpty()) continue;
            // 仅按所属专账的库存单类别反查。错误类别、删除和断链只保留原流水。
            var groups = dao.dedicatedSources(lot.id, lot.materialId, byId.keySet()).stream()
                    .filter(row -> byId.containsKey(row.eventId()) && row.recordId() != null && row.kind() != null)
                    .collect(Collectors.groupingBy(StockReportDao.DedicatedSource::kind));
            for (var kind : StockKind.values()) {
                if (kind.dedicatedLedger() != ledger) continue;
                var rows = groups.get(kind.name());
                if (rows == null) continue;
                // 同一行的过账和冲销单号一致，原单按行去重查询。
                var ids = rows.stream().map(StockReportDao.DedicatedSource::recordId).distinct().toList();
                var labels = movementDocuments.dedicatedMovementNumbers(kind, lot, ids);
                for (var row : rows) byId.get(row.eventId()).movementSource = labels.get(row.recordId());
            }
        }
    }

    /** 列表和导出共同的数据管线。聚合前完成来源鉴权，聚合后再做零库存、预警和下钻过滤。 */
    private Result results(StockReportKind kind, Query q, boolean export, Set<String> keys) {
        return results(kind, q, export, keys, null);
    }

    /** 款号详情下的成品批次必须通过原成品台账和仓库授权。 */
    public StockReportVO.Page styleUsage(Long styleId, PageParam input) {
        var keys = sources.access(finished, false);
        require(styleId != null && keys.contains("itemCode") && keys.contains("itemName"));
        var query = new Query(input.getPageNum().intValue(), input.getPageSize().intValue(),
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                input.getHeaderFilters(), input.getHeaderSort());
        return results(finished, query, false, keys, styleId).page();
    }

    /** 反查列沿用成品台账的来源字段复核，即使结果为空也不推断列权限。 */
    public Set<String> styleUsageColumns() {
        return Set.copyOf(sources.access(finished, false));
    }

    /** 精确过滤发生于台账来源校验、分页及总数计算之前，禁止按可能重名的款名匹配。 */
    private Result results(StockReportKind kind, Query q, boolean export, Set<String> keys, Long styleId) {
        // 通用台账与款号反查不改变原分组口径。
        return results(kind, q, export, keys, styleId, null);
    }

    /**
     * 复核台账和款色权限，先按台账条件汇总或下钻，再对整个窗口查排并分页。
     * @param query 原台账条件、当前窗口页码及下钻键
     * @param drill 明细入口必须带分组键，汇总入口不能带分组键
     * @param view 当前层独立的表头筛选和排序
     * @return 筛选后的总行数和当前页
     * @throws BusinessException 缺少查看权或分组键与层级不符
     */
    public StockReportVO.Page skc(Query query, boolean drill, SkcQuery view) {
        // 下钻键只匹配本次可见分组，不能作为无条件的批次主键查询。
        var keys = sources.access(finished, false);
        require(StockService.granted("stock:finished:skc")
                && keys.containsAll(List.of("warehouseName", "itemCode", "unit", "color", "balance", "available", "reserved")));
        check(drill == (query.groupKey() != null), "请从当前款色看板重新选择分组");
        // 只接受当前层级已获授权且实际输出的固定列，空结果也不允许试探缺权字段。
        var allowed = keys.stream().filter(key -> SKC_COLUMNS.contains(key) || drill && SKC_LOT_COLUMNS.contains(key)).toList();
        // 两个入口分别构造表头，与台账的动态列及批次备注条件相互独立。
        var window = new StockReportHeaders(view.viewFilters(), view.viewSort(), allowed, List.of());
        return results(finished, query, false, keys, null, window).page();
    }

    /** 按仓复核真实入库单，来源无权的批次不读取备注，也不参与款色筛选和分组。 */
    private void restrictOrigins(List<Entry> rows) {
        // 全仓筛选按仓拆批回查真实入库单，无法读取的原批不参与组键、数量和下钻。
        var visible = new HashSet<Long>();
        var warehouses = rows.stream().map(Entry::lot).collect(Collectors.groupingBy(l -> l.warehouseId));
        for (var batches : warehouses.values()) {
            for (int start = 0; start < batches.size(); start += CHUNK) {
                visible.addAll(finishedLots.origins(batches.subList(start, Math.min(start + CHUNK, batches.size())), true));
            }
        }
        rows.removeIf(entry -> !visible.contains(entry.lot.id));
    }

    /**
     * 执行流程：按仓、款、颜色、单位分组 -> 下钻返回匹配批次，汇总仅带分组维度和同款档案值。
     * @param rows 已经来源、仓库、商品及字段授权的批次
     * @param groupKey 下钻的可见分组键，汇总时为空
     * @param references 仅在管理端显示同款来源扩展
     * @return 无确定款色的批次仍在原台账查看，失效分组返回空列表
     */
    private static List<Entry> byColor(List<Entry> rows, Long groupKey, boolean references) {
        // 授权先于分组，颜色缺权不能通过汇总数量推算。
        var groups = new LinkedHashMap<List<Object>, List<Entry>>();
        for (var row : rows) {
            require(row.item.visible().contains("color"));
            if (StringUtils.isBlank(row.row.color) || StringUtils.isBlank(row.row.unit)) continue;
            // 规格档案已复核款色来源。历史无规格的批次按可见颜色文字单独成组，不猜测对应的款色键。
            Object colorKey = row.lot.itemColorId == null ? row.row.color : row.lot.itemColorId;
            groups.computeIfAbsent(List.of(row.lot.warehouseId, row.lot.styleId, colorKey, row.row.unit),
                    ignored -> new ArrayList<>()).add(row);
        }
        // 分组以最小可见批次作为钻取键，无关批次排序变化不影响分组。
        var totals = new ArrayList<Entry>();
        for (var members : groups.values()) {
            var first = Collections.min(members, Comparator.comparing(e -> e.lot.id));
            if (groupKey != null) {
                if (groupKey.equals(first.lot.id)) return members;
                continue;
            }
            // 仅复制分组维度，不把首行批号、尺码或来源当作整组的值。
            var total = new StockReportVO();
            total.id = first.row.id;
            total.warehouseName = first.row.warehouseName;
            total.itemCode = first.row.itemCode;
            total.itemName = first.row.itemName;
            total.color = first.row.color;
            total.unit = first.row.unit;
            // 同一款号的授权主档值由全部批次共享，不带入首批的备注、库位或制单。
            if (references && first.item.visible().containsAll(List.of("itemCode", "itemName"))) {
                total.extensions = first.item.extensions();
            }
            for (var member : members) accumulate(total, member.row);
            totals.add(new Entry(first.lot, first.item, Sku.UNKNOWN, total));
        }
        return groupKey == null ? totals : List.of();
    }

    /** 查询已授权来源 -> 执行全部筛选 -> 按模式分组和分页，汇总不附带任意批的扩展值。 */
    private Result results(StockReportKind kind, Query q, boolean export, Set<String> keys, Long styleId, StockReportHeaders view) {
        // 只有经过款色操作权和字段白名单校验的入口才传入弹层表头。
        boolean skc = view != null;
        var range = validate(kind, q, keys, skc);
        var displayed = columns(kind, q.groupKey() != null, keys);
        // 嵌入款号反查有自己的字段契约，不额外开放主档列。
        Map<String, Visible> fields = styleId == null ? sources.archiveFields(kind, q.category(), keys, false) : Map.of();
        var archives = StockReportSources.archiveColumns(fields);
        // 台账表头必须先决定参与款色汇总的真实批次，包含已授权的主档动态列。
        var headers = new StockReportHeaders(q.headerFilters(), q.headerSort(), displayed, archives);
        // 款号反查不进入库存备注。款色看板沿用台账批次备注筛选，汇总行本身不带备注。
        boolean noteRows = styleId == null && supportsNotes(kind, q, keys);
        boolean noteQuery = q.noteFilter() != null || q.noteSort() != null || q.noteAsc() != null;
        require(!noteQuery || noteRows && (q.headerSort() == null || q.noteSort() == null));
        var noteResource = kind.resource + "Note";
        if (noteQuery) notes.restrict(noteResource, new ArrayList<StockReportVO>(), row -> row.note,
                q.noteFilter(), q.noteSort(), q.noteAsc());
        // 两层用到的固定列都先复核来源操作和字段权，无库存、无可见仓库也不例外。
        var requested = headers.requested();
        if (skc) requested.addAll(view.requested());
        sources.requireHeaderAccess(kind, q.category(), keys, requested);
        var warehouses = sources.warehouses(q.warehouseId());
        var empty = new Result(new StockReportVO.Page(List.of(), 0, archives), Set.of());
        if (warehouses.isEmpty()) return empty;
        var limits = kind == warning ? sources.safety(warehouses.keySet()) : List.<Safety>of();
        if (kind == warning && limits.isEmpty()) return empty;

        // 在汇总、计数和导出之前排除无权来源的专用批次。
        var stock = kind.materialKind() == null ? lots.list(warehouses.keySet(), kind == report)
                : inventorySources.dedicatedSources(kind, lots.dedicated(kind, warehouses.keySet(), null, false));
        if (styleId != null) stock = stock.stream().filter(lot -> styleId.equals(lot.styleId)).toList();
        var products = new HashSet<Product>();
        if (kind == warning) {
            limits.forEach(r -> products.add(stock(r).product()));
        } else {
            stock.forEach(l -> products.add(stock(l).product()));
        }
        var items = new HashMap<>(sources.items(kind, keys, products));
        // 不能用仅剩主键的空行泄露隐藏来源的数量或挤占可见记录的分页。
        items.values().removeIf(item -> Collections.disjoint(displayed, item.visible()));
        if (items.isEmpty()) return empty;
        // 批次、汇总和零库存预警均使用已授权的商品档案，不以任意一批的入库单替代。
        sources.fillArchives(items, fields);
        // 规格复核先于数量汇总、关键词、分页和导出。
        var skus = sources.skus(stock, items);
        // 只将已核准仓库和商品的批次交给制单服务，禁止按裸主键或无权编号匹配。
        var mpsOrders = kind == finished && keys.contains("mpsNo") ? sources.mpsOrders(stock.stream()
                .filter(l -> l.mpsLineId != null && items.containsKey(stock(l).product()))
                .map(l -> l.mpsLineId).collect(Collectors.toSet())) : Map.<Long, MpsService.Source>of();
        // 财务、导出、嵌入反查及开放接口不承接管理端的新增关联键。
        boolean references = !export && styleId == null && StockReportSources.adminReferences();
        // 安全库存以整仓商品判定，缺少任一规格时不能把部分余额误报为低库存。
        var incomplete = new HashSet<Stock>();
        var entries = new ArrayList<Entry>();
        for (var lot : stock) {
            var item = items.get(stock(lot).product());
            if (item == null || !warehouses.containsKey(lot.warehouseId)) continue;
            // 同一物料可能分别来自入库和调拨，按真实来源裁剪后再筛选、分组和导出。
            if (!lot.hiddenSourceFields.isEmpty()) {
                var visible = new HashSet<>(item.visible());
                visible.removeAll(lot.hiddenSourceFields);
                if (lot.hiddenSourceFields.contains("binId")) visible.remove("binName");
                if (Collections.disjoint(displayed, visible)) continue;
                item = new Item(item.category(), item.code(), item.name(), visible, item.extensions(), item.accessoryFlag());
            }
            var sku = Sku.read(lot, item, skus);
            if (sku == null) {
                if (kind == warning) incomplete.add(stock(lot));
                continue;
            }
            var row = dimensions(lot, item, sku, warehouses.get(lot.warehouseId));
            // 按真实执行行取已授权的单头，历史记录缺失或隐藏编号时不得暴露单头键。
            if (lot.mpsLineId != null && item.visible().contains("mpsNo")) {
                // 可见单头和编号共用一次批量回查。
                var order = mpsOrders.get(lot.mpsLineId);
                if (order != null) {
                    // 保留原有制单号显示及筛选口径。
                    row.mpsNo = order.number();
                    if (references && StringUtils.isNotBlank(row.mpsNo)) row.mpsId = order.id().toString();
                }
            }
            // 预警先按完整规则归集，再筛规则颜色和规格，避免将通配规则的库存截断。
            if (kind != warning && !matches(kind, q, row, sku)) continue;
            if (kind == report) {
                if ((q.dateStart() != null || q.dateEnd() != null) && !item.visible().contains("eventTime")) continue;
            } else {
                current(row, lot.balance, lot.available, item.visible());
            }
            entries.add(new Entry(lot, item, sku, row));
        }
        if (!incomplete.isEmpty()) limits = limits.stream().filter(limit -> !incomplete.contains(stock(limit))).toList();
        if (kind == report) applyPeriod(entries, range);
        var rows = group(kind, q, entries, limits, warehouses, items, keys);
        if (skc) restrictOrigins(rows);
        rows.sort(Comparator.comparing((Entry e) -> StringUtils.defaultString(e.row.warehouseName))
                .thenComparing(e -> StringUtils.defaultString(e.row.itemCode))
                .thenComparing(e -> StringUtils.defaultString(e.row.batch)).thenComparing(e -> e.row.id));
        // 汇总数、预警和期间数量先完成计算。批号及库龄条件不得倒推到台账分组之前。
        boolean details = headers.needsDetails();
        if (details) fillDetails(rows);
        headers.apply(rows, Entry::row);
        // 仅备注参与筛选或排序时提前读取全部命中批次，其余查询只读取当前页。
        if (noteQuery) {
            fillNotes(noteResource, rows);
            notes.restrict(noteResource, rows, entry -> entry.row.note, q.noteFilter(), q.noteSort(), q.noteAsc());
        }
        // 先用台账的全部字段及备注筛选，再按款色汇总，禁止只在当前页合计。
        if (skc) {
            // 定位组键时不能提前按批次窗口过滤，否则排除最小批号会改变分组键。
            rows = byColor(rows, q.groupKey(), references);
            // 明细的库位查排只需补齐当前组，台账已批量读取时沿用原值。
            if (!details && view.needsDetails()) {
                fillDetails(rows);
                details = true;
            }
            // 失效分组返回不可变空列表。仅有行时才需筛选排序，计数和切页统一在此之后。
            if (!rows.isEmpty()) view.apply(rows, Entry::row);
        }
        if (export) check(rows.size() <= 1_048_575, "导出行数超过 Excel 容量，请缩小筛选范围");
        int start = export ? 0 : Math.min(rows.size(), (q.pageNum() - 1) * q.pageSize());
        int end = export ? rows.size() : Math.min(rows.size(), start + q.pageSize());
        var slice = rows.subList(start, end);
        if (!skc || q.groupKey() != null) {
            if (noteRows && !noteQuery) fillNotes(noteResource, slice);
            if (!details && (kind == finished || q.groupKey() != null)) fillDetails(slice);
        }
        // 在分组和分页之后只用当前可见行的标签定位仓库、库位和生效规则。
        if (references) {
            fillReferences(slice, kind == warning && q.groupKey() == null ? limits : List.of());
        }
        Set<String> visible = export ? slice.stream().map(e -> e.item.visible()).distinct()
                .flatMap(Set::stream).collect(Collectors.toSet()) : Set.of();
        return new Result(new StockReportVO.Page(slice.stream().map(Entry::row).toList(), rows.size(), archives), visible);
    }

    /**
     * 执行流程：核验当前行的仓库及同仓库位标签 -> 仅为可见的预警主行匹配已授权的安全库存单头。
     * @param rows 管理端已完成分组和分页的展示行
     * @param limits 预警汇总的有效且有权规则，其他视图为空
     */
    private void fillReferences(List<Entry> rows, List<Safety> limits) {
        // 仅按当前页规则行键关联，避免将下钻批次或最小批次键当作单头键。
        var warnings = new HashMap<Long, StockReportVO>();
        // 安全库存单号和规则字段拆分授权，上限可以没有实际值。
        boolean safety = !limits.isEmpty() && sources.canReferenceSafety();
        for (var entry : rows) {
            // 仓库标签已通过仓库查询范围，库位标签还须由同仓批次回查得到。
            var row = entry.row;
            if (StringUtils.isNotBlank(row.warehouseName)) row.warehouseId = entry.lot.warehouseId.toString();
            if (entry.lot.binId != null && StringUtils.isNotBlank(row.binName)) row.binId = entry.lot.binId.toString();
            // 仅在商品身份明确且仓库、类别、编码、名称和两条安全线均可读时关联规则单头。
            if (safety && row.warehouseId != null && StringUtils.isNotBlank(row.category)
                    && StringUtils.isNotBlank(row.itemCode) && StringUtils.isNotBlank(row.itemName)
                    && entry.item.visible().containsAll(List.of("lowerQuantity", "upperQuantity"))) {
                warnings.put(entry.lot.id, row);
            }
        }
        if (warnings.isEmpty()) return;
        for (var limit : limits) {
            // 安全库存明细键只用于匹配，最终关联键必须来自所属安全库存单头。
            var warning = warnings.get(limit.id());
            if (warning != null) warning.safetyId = limit.documentId().toString();
        }
    }

    /** 从授权后的批次建立输出行，筛选和分组不使用隐藏字段。 */
    private static StockReportVO dimensions(Lot lot, Item item, Sku sku, String warehouse) {
        var keys = item.visible();
        var row = new StockReportVO();
        row.id = lot.id.toString();
        row.extensions = item.extensions();
        if (keys.contains("warehouseName")) row.warehouseName = warehouse;
        if (keys.contains("category")) row.category = item.category();
        if (keys.contains("itemCode")) row.itemCode = item.code();
        if (keys.contains("itemName")) row.itemName = item.name();
        row.skuId = sku.id();
        row.brandName = sku.brandName();
        row.subItemCode = sku.subItemCode();
        row.subItemName = sku.subItemName();
        if (keys.contains("unit")) row.unit = lot.unit;
        if (keys.contains("po")) row.po = lot.po;
        if (keys.contains("size")) row.size = lot.size;
        if (keys.contains("spec")) row.spec = lot.spec;
        if (keys.contains("color")) row.color = lot.color;
        if (keys.contains("batch")) row.batch = lot.batch;
        return row;
    }

    /** 读取已核验的实际批次，来源字段仍逐行复核。 */
    private void fillNotes(String resource, List<Entry> rows) {
        var eligible = rows.stream().filter(e -> e.item.visible().containsAll(List.of("warehouseName", "itemCode", "itemName", "batch"))).toList();
        var values = notes.read(resource, eligible.stream().map(e -> e.row.id).toList());
        eligible.forEach(entry -> entry.row.note = values.get(entry.row.id));
    }

    /** 占用量严格由同一快照的实存和可用量相减。 */
    private static void current(StockReportVO row, BigDecimal balance, BigDecimal available, Set<String> keys) {
        if (keys.contains("balance")) row.balance = balance;
        if (keys.contains("available")) row.available = available;
        if (keys.contains("reserved")) row.reserved = balance.subtract(available);
    }

    /** 使用实际入出而非单据日期；截止期末尚未发生过的批次不进入结果。 */
    private void applyPeriod(List<Entry> entries, Window range) {
        var periods = new HashMap<String, StockReportVO>();
        var ids = entries.stream().map(e -> e.lot.id).toList();
        for (int i = 0; i < ids.size(); i += CHUNK) {
            dao.periods(ids.subList(i, Math.min(i + CHUNK, ids.size())), range.start(), range.end())
                    .forEach(r -> periods.put(r.id, r));
        }
        entries.removeIf(e -> !periods.containsKey(e.row.id));
        for (var entry : entries) {
            var period = periods.get(entry.row.id);
            var keys = entry.item.visible();
            if (keys.contains("opening")) entry.row.opening = period.opening;
            if (keys.contains("inbound")) entry.row.inbound = period.inbound;
            if (keys.contains("outbound")) entry.row.outbound = period.outbound;
            if (keys.contains("closing")) entry.row.closing = period.closing;
        }
    }

    /** 一页内批量回填，避免每个批次各跑一次流水统计。 */
    private void fillDetails(List<Entry> rows) {
        var bins = new HashMap<Long, String>();
        for (int i = 0; i < rows.size(); i += CHUNK) {
            bins.putAll(sources.bins(rows.subList(i, Math.min(i + CHUNK, rows.size())).stream()
                    .filter(e -> e.item.visible().contains("binName")).map(Entry::lot).toList()));
        }
        var ids = rows.stream().filter(e -> e.item.visible().contains("lastInboundTime")
                || e.item.visible().contains("lastOutboundTime")).map(e -> e.lot.id).toList();
        var dates = new HashMap<String, StockReportVO>();
        var today = DateUtil.today();
        for (int i = 0; i < ids.size(); i += CHUNK) {
            dao.ages(ids.subList(i, Math.min(i + CHUNK, ids.size())), today).forEach(r -> dates.put(r.id, r));
        }
        for (var entry : rows) {
            var visible = entry.item.visible();
            if (visible.contains("binName")) entry.row.binName = bins.get(entry.lot.id);
            var datesForLot = dates.get(entry.row.id);
            if (datesForLot == null) continue;
            if (visible.contains("lastInboundTime")) entry.row.lastInboundTime = datesForLot.lastInboundTime;
            if (visible.contains("lastOutboundTime")) entry.row.lastOutboundTime = datesForLot.lastOutboundTime;
            if (visible.contains("ageDays")) entry.row.ageDays = datesForLot.ageDays;
        }
    }

    /** 授权后重建分组及钻取范围。即使伪造行键，也只能打开本次筛选可见的分组。 */
    private static List<Entry> group(StockReportKind kind, Query q, List<Entry> entries, List<Safety> limits,
            Map<Long, String> warehouses, Map<Product, Item> items, Set<String> keys) {
        var result = new ArrayList<Entry>();
        if (kind == finished) {
            for (var e : entries) if (keep(kind, q, e.row)) result.add(e);
        } else if (kind == warning) {
            var byStock = entries.stream().collect(Collectors.groupingBy(e -> stock(e.lot)));
            for (var limit : limits) {
                var key = stock(limit);
                var item = items.get(key.product());
                if (item == null || !warehouses.containsKey(limit.warehouseId())) continue;
                var lot = new Lot();
                lot.id = limit.id();
                // 零库存规则同样属于已核准的真实仓库，不能从首个命中批次推断。
                lot.warehouseId = limit.warehouseId();
                if (limit.color() != null && !item.visible().contains("color")
                        || limit.spec() != null && !item.visible().contains("spec")) continue;
                lot.unit = limit.unit();
                lot.color = limit.color();
                lot.spec = limit.spec();
                var row = dimensions(lot, item, Sku.UNKNOWN, warehouses.get(limit.warehouseId()));
                if (item.visible().contains("materialBarcode")) row.materialBarcode = limit.materialBarcode();
                if (!matches(kind, q, row, Sku.UNKNOWN)) continue;
                var members = byStock.getOrDefault(key, List.of()).stream()
                        .filter(e -> limit.matches(e.lot.color, e.lot.spec)).toList();
                var balance = members.stream().map(e -> e.lot.balance).reduce(BigDecimal.ZERO, BigDecimal::add);
                var available = members.stream().map(e -> e.lot.available).reduce(BigDecimal.ZERO, BigDecimal::add);
                current(row, balance, available, item.visible());
                if (item.visible().contains("lowerQuantity")) row.lowerQuantity = limit.lowerQuantity();
                if (item.visible().contains("upperQuantity")) row.upperQuantity = limit.upperQuantity();
                if (item.visible().contains("warningStatus")) row.warningStatus = warningStatus(available, limit);
                if (!showWarning(q.warningStatus(), row.warningStatus, keys)) continue;
                if (q.groupKey() == null) result.add(new Entry(lot, item, Sku.UNKNOWN, row));
                else if (limit.id().equals(q.groupKey())) result.addAll(members);
            }
        } else {
            var groups = entries.stream().collect(Collectors.groupingBy(e -> new Group(stock(e.lot), e.sku,
                    e.row.po, e.row.color, e.row.size, e.row.spec)));
            for (var members : groups.values()) {
                var first = Collections.min(members, Comparator.comparing(e -> e.lot.id));
                if (q.groupKey() != null && !first.lot.id.equals(q.groupKey())) continue;
                var row = dimensions(first.lot, first.item, first.sku, first.row.warehouseName);
                row.batch = null;
                for (var member : members) accumulate(row, member.row);
                if (!keep(kind, q, row)) continue;
                if (q.groupKey() == null) result.add(new Entry(first.lot, first.item, first.sku, row));
                else result.addAll(members);
            }
        }
        return result;
    }

    /** 未授权列始终为空，不能将其聚合成零。 */
    private static void accumulate(StockReportVO total, StockReportVO row) {
        total.balance = add(total.balance, row.balance);
        total.reserved = add(total.reserved, row.reserved);
        total.available = add(total.available, row.available);
        total.opening = add(total.opening, row.opening);
        total.inbound = add(total.inbound, row.inbound);
        total.outbound = add(total.outbound, row.outbound);
        total.closing = add(total.closing, row.closing);
    }

    /** 精确累加库存数量。 */
    private static BigDecimal add(BigDecimal total, BigDecimal value) {
        return total == null ? value : value == null ? total : total.add(value);
    }

    /** 零库存按汇总值判断，下钻时仍完整保留该组的历史批次。 */
    private static boolean keep(StockReportKind kind, Query q, StockReportVO row) {
        var value = kind == report ? row.closing : row.balance;
        return !Boolean.TRUE.equals(q.hideZero()) || value != null && value.signum() != 0;
    }

    /** 无上限时只报告下限，等于阈值为正常。 */
    static String warningStatus(BigDecimal available, Safety r) {
        if (available.compareTo(r.lowerQuantity()) < 0) return "低于下限";
        if (r.upperQuantity() != null && available.compareTo(r.upperQuantity()) > 0) return "高于上限";
        return "正常";
    }

    /** 没有状态权限时必须显示全部已授权设置，不能从默认筛选推测状态。 */
    private static boolean showWarning(String requested, String actual, Set<String> keys) {
        if (!keys.contains("warningStatus") || "全部".equals(requested)) return true;
        // 混合商品授权下，状态未知的商品不能被判定为异常；选择“全部”仍可看到获准字段。
        return StringUtils.isBlank(requested) ? actual != null && !"正常".equals(actual) : requested.equals(actual);
    }

    /** 批次按仓库、商品和单位定位。 */
    private static Stock stock(Lot l) {
        return new Stock(l.warehouseId, new Product(l.materialId, l.styleId), l.unit);
    }

    /** 预警使用与批次相同的单位和档案身份。 */
    private static Stock stock(Safety limit) {
        return new Stock(limit.warehouseId(), new Product(limit.materialId(), limit.styleId()), limit.unit());
    }

    /** 只有可见字段才进入候选词和筛选条件。 */
    private static boolean matches(StockReportKind kind, Query q, StockReportVO r, Sku sku) {
        return (StringUtils.isBlank(q.category()) || q.category().equals(r.category))
                && (StringUtils.isBlank(q.color()) || contains(r.color, q.color()))
                && (StringUtils.isBlank(q.size()) || contains(r.size, q.size()))
                && (StringUtils.isBlank(q.spec()) || contains(r.spec, q.spec()))
                && (StringUtils.isBlank(q.po()) || contains(r.po, q.po()))
                && sku.matches(q.brandName(), q.subItemCode(), q.subItemName())
                && (StringUtils.isBlank(q.keyword()) || contains(r.itemCode, q.keyword()) || contains(r.itemName, q.keyword())
                    || kind == finished && contains(r.mpsNo, q.keyword())
                    || kind != warning && (contains(r.batch, q.keyword()) || contains(r.po, q.keyword())
                        || sku.contains(q.keyword())));
    }

    /** 中文原样匹配，英文忽略大小写。 */
    private static boolean contains(String value, String pattern) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(pattern.trim().toLowerCase(Locale.ROOT));
    }

    /** 按当前报表模式选列，汇总不混入某一个批次的标识。 */
    static List<String> columns(StockReportKind kind, boolean drill, Set<String> keys) {
        return kind.columns.stream().filter(keys::contains)
                .filter(key -> drill || kind == finished || !LOT_COLUMNS.contains(key))
                .filter(key -> kind != warning || (drill ? !ALERT_COLUMNS.contains(key)
                        : !LOT_VARIANTS.contains(key) && !StockReportSources.SKU_KEYS.contains(key))).toList();
    }

    /** 拒绝无权条件，不能用汇总总数侧查隐藏字段。 */
    static Window validate(StockReportKind kind, Query q, Set<String> keys) {
        return validate(kind, q, keys, false);
    }

    /** 款色看板独立开放成品分组，常规台账仍拒绝伪造的下钻键。 */
    private static Window validate(StockReportKind kind, Query q, Set<String> keys, boolean skc) {
        require(!columns(kind, q.groupKey() != null, keys).isEmpty());
        if (q.warehouseId() != null) require(keys.contains("warehouseName"));
        if (StringUtils.isNotBlank(q.category())) require(keys.contains("category"));
        if (StringUtils.isNotBlank(q.keyword())) {
            require(!Collections.disjoint(keys, kind == warning ? List.of("itemCode", "itemName")
                    : List.of("itemCode", "itemName", "mpsNo", "po", "batch", "brandName", "subItemCode", "subItemName")));
        }
        if (StringUtils.isNotBlank(q.brandName())) require(kind != warning && keys.contains("brandName"));
        if (StringUtils.isNotBlank(q.subItemCode())) require(kind != warning && keys.contains("subItemCode"));
        if (StringUtils.isNotBlank(q.subItemName())) require(kind != warning && keys.contains("subItemName"));
        if (StringUtils.isNotBlank(q.po())) require(kind != warning && keys.contains("po"));
        if (StringUtils.isNotBlank(q.color())) require(keys.contains("color"));
        if (StringUtils.isNotBlank(q.size())) require(kind != warning && keys.contains("size"));
        if (StringUtils.isNotBlank(q.spec())) require(keys.contains("spec"));
        if (Boolean.TRUE.equals(q.hideZero())) require(kind != warning && keys.contains(kind == report ? "closing" : "balance"));
        if (StringUtils.isNotBlank(q.warningStatus())) {
            require(kind == warning && ("全部".equals(q.warningStatus()) || keys.contains("warningStatus")));
            check(STATUSES.contains(q.warningStatus()), "预警状态无效");
        }
        check(skc || kind != finished || q.groupKey() == null, "成品台账已经按批次展示");
        check(kind == report || q.dateStart() == null && q.dateEnd() == null, "仅收发存报表支持过账日期筛选");
        return window(kind, q.dateStart(), q.dateEnd(), q.endTime(), keys);
    }

    /** 汇总、批次及流水均统计至指定秒结束，原有整日查询以次日零点为上界。 */
    static Window window(StockReportKind kind, LocalDate start, LocalDate end, String endTime, Set<String> keys) {
        check(endTime == null || kind == report && end != null, "截止时刻仅用于收发存报表，请同时选择结束日期");
        if (start != null || end != null) require(keys.contains("eventTime"));
        check(start == null || end == null || !start.isAfter(end), "开始日期不能晚于结束日期");
        check((start == null || start.getYear() >= 1000 && start.getYear() <= 9999)
                && (end == null || end.getYear() >= 1000 && end.getYear() <= 9999), "日期超出有效范围");
        LocalDateTime until = null;
        if (end != null) {
            until = endTime == null ? end.plusDays(1).atStartOfDay()
                    : end.atTime(LocalTime.parse(endTime, DateFormatterEnum.HMS.getFormatter())).plusSeconds(1);
            // 最大可存日期的次日零点超出 MySQL 范围，省略上界即覆盖最后一秒。
            if (until.getYear() > 9999) until = null;
        }
        return new Window(start == null ? null : start.atStartOfDay(), until);
    }

    /** 对无效请求返回业务提示。 */
    private static void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
}
