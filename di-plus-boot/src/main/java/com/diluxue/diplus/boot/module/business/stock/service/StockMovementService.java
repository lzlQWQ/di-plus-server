package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.query.StockMovementQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMovementVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO.SourceColumn;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.*;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.*;

/**
 * 按单据当前状态核对收发。历史过账流水与冲销发生额仍由原收发存报表计算。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class StockMovementService {
    /** 只有真实收发和库存调整类单据可选。配货为占用，不计入销售待发。 */
    private static final Set<StockKind> SOURCES = Set.of(transfer, count, adjust, otherin, otherout, selfin,
            sale, salereturn, factoryreject, allocate);
    /** 单据分组和明细保留单头，商品汇总仅保留仓库和状态。 */
    private static final List<String> HEAD = List.of("number", "date", "status", "warehouseId", "targetWarehouseId",
            "customerId", "factoryId", "financeApproved");
    /** 商品来源投影为标签，分组键取相同授权下的真实主键。 */
    private static final List<String> ITEM = List.of("materialId", "styleId");
    /** 管理端只允许回显具备独立档案或单头身份的关联，批次和其他单据的行键不能用作单头。 */
    private static final Map<String, String> REFERENCES = Map.of(
            "warehouseName", "warehouseId", "targetWarehouseName", "targetWarehouseId",
            "customerName", "customerId", "factoryName", "factoryId",
            "styleName", "styleId", "materialName", "materialId", "skuName", "skuId",
            "binName", "binId", "targetBinName", "targetBinId", "progressName", "progressId");
    /** 只接受原单按档案归属生成的面料和辅料标识，缺失或未知归属时不提供物料键。 */
    private static final Set<String> MATERIAL_TYPES = Set.of(MaterialArchive.FABRIC.name().toLowerCase(Locale.ROOT),
            MaterialArchive.ACCESSORY.name().toLowerCase(Locale.ROOT));
    /** 专属明细列不可被任意一行带入汇总。 */
    private static final List<String> DETAIL = List.of("skuId", "po", "color", "size", "spec", "mpsLineId", "batch",
            "lotId", "binId", "targetBinId", "sourceLineId", "salesLineId", "progressId", "price", "lineRemark");
    /** 汇总仅合计可加数值，不能合计单价。 */
    private static final List<String> SUM = List.of("quantity", "rollCount", "bookQuantity", "difference", "amount",
            "pendingIn", "pendingOut", "unassigned");
    /** 仅匹配当前维度可见的业务标识。 */
    private static final Set<String> SEARCH = Set.of("number", "materialName", "styleName", "skuName", "po", "mpsLineName",
            "batch", "lotName", "warehouseName", "targetWarehouseName", "customerName", "factoryName");
    private final StockService stock;
    private final PackingService packing;
    private final FieldAccess fields;
    private final PageDesignService design;

    /** 按授权结果集分页，跨页分组的总量只出现一次。 */
    public StockMovementVO page(StockMovementQueryDTO query) {
        return read(query, false);
    }

    /** 只向工作簿传递可见展示值，禁止导出主键或原始动态值。 */
    public StockExcelVO export(StockMovementQueryDTO query) {
        var result = read(query, true);
        var rows = result.list().stream().<Map<String, String>>map(entry -> {
            var cells = new LinkedHashMap<String, String>();
            result.columns().forEach(column -> cells.put(column.key(), Objects.toString(entry.fields().get(column.key()), "")));
            return cells;
        }).toList();
        var columns = result.columns().stream().map(column -> new DynamicColumn(column.title(),
                rows.stream().<Object>map(row -> row.get(column.key())).toList())).toList();
        return new StockExcelVO(rows, columns);
    }

    /**
     * 执行流程：核对报表和原单权限 -> 按模式校验表头 -> 分段读取同一快照 ->
     * 仅后台列表按可见列附加关联键，导出及开放请求保留原投影 -> 汇总筛选后分页。
     * @param query 已校验的单据类型、维度和筛选条件
     * @param export 是否读取完整工作簿数据
     * @return 当前授权的展示列、记录及总数，越权或非法条件由原校验拒绝
     */
    private StockMovementVO read(StockMovementQueryDTO query, boolean export) {
        var kind = query.getKind();
        require(granted("stock:movement:query") && (!export || granted("stock:movement:export")));
        check(SOURCES.contains(kind), "请选择有效的收发单据");
        check(!"SUBMITTED".equals(query.getStatus()) || kind == count, "仅盘点单可查询已提交状态");
        check(!"CLOSED".equals(query.getStatus()) || kind == allocate, "仅配货单可查询已关闭状态");
        check(query.getPageNum() > 0 && query.getPageSize() > 0 && query.getPageNum() <= 1_000_000, "分页范围无效");
        check(query.getDateStart() == null || query.getDateEnd() == null
                || !query.getDateStart().isAfter(query.getDateEnd()), "开始日期不能晚于结束日期");
        check(query.getSortItemList() == null || query.getSortItemList().isEmpty(), "请使用表头排序");
        stock.require(kind, export ? "export" : "query");
        stock.requirePageQuery(kind);
        require(stock.authorized(kind, "lines"));
        var dynamic = new LinkedHashMap<String, Visible>();
        var columns = columns(kind, query.getMode(), dynamic);
        if (export && columns.stream().anyMatch(c -> c.key().equals("unassigned"))) stock.require(sale, "export");
        var keys = new LinkedHashSet<String>();
        columns.forEach(c -> keys.add(c.key()));
        require(keys.containsAll(List.of("warehouseName", "unit", "status", "quantity")));
        if (kind == transfer) require(keys.contains("targetWarehouseName"));
        if ("document".equals(query.getMode())) require(keys.contains("number"));
        if ("item".equals(query.getMode())) require(keys.contains("materialName") || keys.contains("styleName"));
        if (query.getDateStart() != null || query.getDateEnd() != null) require(keys.contains("date"));
        var fixed = new HashSet<>(keys);
        fixed.removeAll(dynamic.keySet());
        StockReportHeaders.validate(query, fixed, columns.stream().filter(c -> dynamic.containsKey(c.key())).toList());
        // 关联键仅用于管理端只读引用，不注册为表头、检索条件或工作簿列。
        boolean references = !export && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN
                && RequestUtil.getOpenAccount() == null;
        var groups = new LinkedHashMap<List<Object>, StockVO>();
        int size = 200;
        for (int n = 1; ; n++) {
            var docs = stock.movementPage(kind, new Query(n, size, null, query.getStatus(), null,
                    query.getDateStart(), query.getDateEnd(), null));
            var pending = fixed.contains("pendingPack") ? packing.remaining(kind,
                    docs.list().stream().map(doc -> Long.valueOf(doc.fields().get("id").toString())).toList()) : Map.<Long, Integer>of();
            var used = fixed.contains("unassigned") ? stock.allocatedUse(docs.list()) : Map.<String, BigDecimal>of();
            for (var doc : docs.list()) {
                if (!(doc.fields().get("lines") instanceof List<?> lines)) continue;
                for (var value : lines) {
                    var row = (Map<?, ?>) value;
                    var cells = project(doc.fields(), row, fixed);
                    // 必须在追加动态值前校验原单与报表共同可见的固定名称。
                    if (references) appendReferences(cells, doc.fields(), row);
                    // 装箱只有单头单一单位可用，分组后不累加同一计划的剩余量。
                    var remaining = pending.get(Long.valueOf(doc.fields().get("id").toString()));
                    if (remaining != null) cells.put("pendingPack", remaining.toString());
                    if (fixed.contains("unassigned")) allocation(cells, row, used.get(row.get("id")));
                    dynamic.forEach((key, column) -> append(cells, key, column, doc.fields(), row));
                    collect(groups, query, doc.fields(), row, cells);
                }
            }
            if ((long) n * size >= docs.total()) break;
            check(!docs.list().isEmpty(), "单据范围变化，请重新查询");
        }
        var rows = new ArrayList<>(groups.values());
        apply(rows, query, columns);
        long total = rows.size();
        if (export) check(total <= 1_048_575, "超过工作表容量，请缩小筛选范围");
        var page = export ? rows : rows.stream().skip((query.getPageNum() - 1) * query.getPageSize())
                .limit(query.getPageSize()).toList();
        return new StockMovementVO(page, total, columns);
    }

    /** 仅对下游完整可见的已过账配货计算未转数，冲销或关闭后不再给出可转量。 */
    static void allocation(Map<String, Object> cells, Map<?, ?> line, BigDecimal used) {
        if (used == null || line.get("quantity") == null) return;
        var remaining = new BigDecimal(line.get("quantity").toString()).subtract(used);
        check(remaining.signum() >= 0, "销售占用超过配货数量，请核对原单");
        cells.put("unassigned", remaining.stripTrailingZeros().toPlainString());
    }

    /** 原单字段与报表独立授权取交集，汇总不携带任意明细值。 */
    private List<SourceColumn> columns(StockKind kind, String mode, Map<String, Visible> dynamic) {
        var ordered = new ArrayList<String>();
        if ("item".equals(mode)) ordered.addAll(List.of("status", "warehouseId", "targetWarehouseId"));
        else ordered.addAll(HEAD);
        if (!"document".equals(mode)) ordered.addAll(ITEM);
        if ("detail".equals(mode)) ordered.addAll(DETAIL);
        ordered.add("unit");
        ordered.addAll(SUM);
        var result = new ArrayList<SourceColumn>();
        for (var source : ordered) {
            var key = source.endsWith("Id") ? source.substring(0, source.length() - 2) + "Name" : source;
            if (!fields.canView("stockMovement", key)) continue;
            if (key.equals("unassigned")) {
                if (kind == allocate && granted(sale.permission + "query") && granted(sale.permission + "transfer")
                        && stock.authorized(sale, "quantity") && stock.authorized(sale, "sourceLineId")
                        && stock.authorized(sale, "status") && stock.authorized(sale, "available")) {
                    result.add(new SourceColumn(key, "未转销售数量", true, true));
                }
                continue;
            }
            if (key.equals("rollCount")) {
                if (kind == selfin && stock.authorized(kind, key)) result.add(new SourceColumn(key, "匹数", true, true));
                continue;
            }
            if (key.equals("pendingIn") || key.equals("pendingOut")) {
                boolean inbound = key.equals("pendingIn");
                if (kind != transfer && !(inbound ? kind.receipt() || kind == salereturn
                        : kind == otherout || kind == sale || kind == factoryreject)) continue;
                result.add(new SourceColumn(key, inbound ? "待入数量" : "待出数量", true, true));
                continue;
            }
            if (key.equals("financeApproved")) {
                if ((kind == sale || kind == selfin) && stock.authorized(kind, source)) {
                    result.add(new SourceColumn(key, "财审", true, false));
                }
                continue;
            }
            if (!(kind.headers.contains(source) || kind.columns.contains(source) || kind.derived.contains(source)
                    || source.equals("number") || source.equals("status")) || !stock.authorized(kind, source)) continue;
            if (key.equals("amount") && !fields.canView("stockMovement", "price")) continue;
            if (key.equals("difference") && !fields.canView("stockMovement", "bookQuantity")) continue;
            result.add(new SourceColumn(key, StockExcelVO.title(kind, source), true, SUM.contains(key) || key.equals("price")));
        }
        if ("document".equals(mode) && Set.of(selfin, otherin, sale).contains(kind)
                && fields.canView("stockMovement", "pendingPack") && granted("stock:packing:query")
                && stock.authorized(kind, "skuId") && List.of("quantity", "status", "boxes", "pieces", "packed")
                .stream().allMatch(key -> fields.canView("stockPacking", key))) {
            result.add(new SourceColumn("pendingPack", "待装箱件数", true, true));
        }
        if (!"detail".equals(mode)) return result;
        var schema = design.schema(kind.resource);
        var hidden = schema.appearance() == null ? List.<String>of() : schema.appearance().hidden();
        for (var source : schema.fields()) {
            var field = source.field();
            if (!field.active() || !field.inList() || hidden.contains(field.code())) continue;
            var key = kind.name() + "_" + field.code();
            dynamic.put(key, source);
            result.add(new SourceColumn(key, (field.detail() ? "明细 · " : "单头 · ") + field.name(),
                    field.searchable(), field.kind() == PageDesignService.Kind.NUMBER));
        }
        return result;
    }

    /** 只对待过账业务计待收发，调拨两端各记一次，盘点与调整不参与。 */
    static Map<String, Object> project(Map<String, Object> head, Map<?, ?> line, Set<String> keys) {
        var row = new LinkedHashMap<String, Object>();
        for (var key : keys) {
            var value = line.containsKey(key) ? line.get(key) : head.get(key);
            if (key.equals("pendingIn") || key.equals("pendingOut")) {
                value = Set.of("DRAFT", "APPROVED").contains(head.get("status")) ? line.get("quantity") : "0";
            }
            if (value == null) continue;
            if (key.equals("financeApproved")) value = Boolean.parseBoolean(value.toString()) ? "已财审" : "未财审";
            row.put(key, StockExcelService.display(key, value));
        }
        return row;
    }

    /**
     * 执行流程：检查当前维度保留的名称 -> 在原单同一层级获取配对主键 ->
     * 物料另核对真实类别，无法确定时跳过该引用 -> 保留字符串主键。
     * @param cells 已按字段权限和分组维度裁剪的固定展示值
     * @param head 库存原单已授权的单头投影，商品汇总只使用其仓库键
     * @param line 原单已授权的明细投影，单据汇总不保留任何行标签
     */
    static void appendReferences(Map<String, Object> cells, Map<String, Object> head, Map<?, ?> line) {
        // 只补足原单已投影的引用，不按名称反查档案或下钻来源行。
        REFERENCES.forEach((label, key) -> {
            // 原单缺少可用标签或报表隐藏该列时连同键一起省略。
            if (!(cells.get(label) instanceof String name) || name.isBlank()) return;
            // 单头键与明细键只能从各自的授权层级读取。
            var source = HEAD.contains(key) ? head : line;
            // 原单将已授权的长整型关联键按字符串输出，不能使用行号或分组键补齐缺失值。
            if (!(source.get(key) instanceof String id) || id.isBlank() || !name.equals(source.get(label))) return;
            // 面料、辅料的字段和记录范围相互独立，不能缺省归到任一类。
            if ("materialId".equals(key)) {
                // 归属由库存原单通过实际物料档案确认。
                if (!(line.get("materialType") instanceof String type) || !MATERIAL_TYPES.contains(type)) return;
                // 当前明细或按物料主键分组的可见记录可复用该类别。
                cells.put("materialType", type);
            }
            // 名称和引用键使用相同授权，不新增可筛选或可写字段。
            cells.put(key, id);
        });
    }

    /**
     * 按动态列所属层级取值 -> 确认原单已授权 -> 使用只读报表显示规则写入。
     * @param cells 当前收发明细展示值
     * @param key 带原单类型前缀的列键
     * @param source 原单已授权的列
     * @param header 单头投影
     * @param line 明细投影
     */
    private static void append(Map<String, Object> cells, String key, Visible source, Map<String, Object> header, Map<?, ?> line) {
        // 单头和明细只读取各自的授权值。
        Object data = source.field().detail() ? line.get("rowExtensions") : header.get("extensions");
        if (!(data instanceof Map<?, ?> values) || !(values.get(source.field().code()) instanceof List<?> raw) || raw.isEmpty()) return;
        // 表格、筛选和导出共用显示文本，失效字典不再按内部键排序。
        cells.put(key, PageWorkbook.reportText(source, raw.stream().map(Object::toString).toList()));
    }

    /** 同名商品、同名仓库、不同状态或单位分别按原始业务标识归集。无可见来源的行不能参加统计。 */
    static void collect(Map<List<Object>, StockVO> groups, StockMovementQueryDTO query, Map<String, Object> doc,
                        Map<?, ?> line, Map<String, Object> cells) {
        if (!cells.keySet().containsAll(List.of("warehouseName", "status", "unit", "quantity"))
                || query.getKind() == transfer && !cells.containsKey("targetWarehouseName")) return;
        if (StringUtils.isNotBlank(query.getKeyword()) && SEARCH.stream()
                .noneMatch(key -> StringUtils.containsIgnoreCase((String) cells.get(key), query.getKeyword().strip()))) return;
        var group = new ArrayList<Object>();
        group.add(doc.get("warehouseId"));
        group.add(doc.get("targetWarehouseId"));
        group.add(cells.get("status"));
        group.add(cells.get("unit"));
        switch (query.getMode()) {
            case "detail" -> group.add(line.get("id"));
            case "document" -> group.add(doc.get("id"));
            case "item" -> {
                if (!cells.containsKey("styleName") && !cells.containsKey("materialName")) return;
                group.add(line.get("styleId"));
                group.add(line.get("materialId"));
            }
            default -> throw new IllegalArgumentException("未知分组");
        }
        var previous = groups.get(group);
        if (previous == null) {
            cells.put("id", "detail".equals(query.getMode()) ? line.get("id") : "g" + groups.size());
            groups.put(group, new StockVO(cells));
            return;
        }
        // 任一明细金额未知时整组不显示金额，避免把部分金额误作合计。
        for (var key : SUM) {
            var before = previous.fields().get(key);
            var value = cells.get(key);
            if (before == null || value == null) previous.fields().remove(key);
            else previous.fields().put(key, new BigDecimal(before.toString()).add(new BigDecimal(value.toString()))
                    .stripTrailingZeros().toPlainString());
        }
    }

    /** 表头依据最终展示值匹配，十进制按原精度排序，同值保留创建时间和主键次序。 */
    static void apply(List<StockVO> rows, StockMovementQueryDTO query, List<SourceColumn> columns) {
        if (query.getHeaderFilters() != null) {
            for (var filter : query.getHeaderFilters()) {
                rows.removeIf(row -> !StringUtils.containsIgnoreCase((String) row.fields().get(filter.getField()), filter.getValue().strip()));
            }
        }
        var sort = query.getHeaderSort();
        if (sort == null) return;
        boolean numeric = columns.stream().anyMatch(c -> c.key().equals(sort.getField()) && c.numeric());
        Comparator<String> compare = numeric ? Comparator.comparing(BigDecimal::new) : Comparator.naturalOrder();
        rows.sort(Comparator.comparing(row -> (String) row.fields().get(sort.getField()),
                Comparator.nullsLast(sort.getAsc() ? compare : compare.reversed())));
    }
}
