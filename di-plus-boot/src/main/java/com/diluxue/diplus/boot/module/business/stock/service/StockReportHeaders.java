package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO.SourceColumn;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.apache.commons.lang3.StringUtils;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.require;

/**
 * 库存报表只查询分组后已获准显示的单元格。汇总列条件不能改变分组成员、期初和预警测算。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@PageParam.Headers({"warehouseName", "category", "itemCode", "itemName", "brandName", "subItemCode", "subItemName",
        "unit", "mpsNo", "po", "color", "size", "spec", "materialBarcode", "binName", "batch", "balance", "reserved", "available",
        "lastInboundTime", "lastOutboundTime", "ageDays", "opening", "inbound", "outbound", "closing",
        "lowerQuantity", "upperQuantity", "warningStatus"})
final class StockReportHeaders extends PageParam {
    /** 批次和台账的库位与最近变动时间默认仅在分页后回填。 */
    private static final Set<String> DETAILS = Set.of("binName", "lastInboundTime", "lastOutboundTime", "ageDays");
    /** 数量、阈值和天数使用完整精度，不按字符串排序。 */
    private static final Set<String> NUMBERS = Set.of("balance", "reserved", "available", "ageDays",
            "opening", "inbound", "outbound", "closing", "lowerQuantity", "upperQuantity");
    /** 只持有当前入口已核准的主档展示列，避免与原报表列混用。 */
    private final Set<String> archiveKeys = new HashSet<>();
    /** 数值列按实际精度排序，其他来源列沿用展示文字顺序。 */
    private final Set<String> numericArchives = new HashSet<>();

    /** 空结果同样复核当前报表、明细层级及查看权限，技术键和流水不接受为报表条件。 */
    StockReportHeaders(List<HeaderFilter> filters, HeaderSort sort, List<String> allowed, List<SourceColumn> archives) {
        // 只有主台账可按已授权的主档动态列查排，款色和批次窗口只接受各自的固定列。
        for (var column : archives) {
            archiveKeys.add(column.key());
            if (column.numeric()) numericArchives.add(column.key());
        }
        // 每层独立复用 PageParam 的静态字段校验，兼容未携带表头的历史请求。
        setHeaderFilters(filters == null ? List.of() : filters);
        setHeaderSort(sort);
        validate(this, Set.copyOf(allowed), archives);
    }

    /** 动态键严格匹配来源白名单。固定键仍走 PageUtil 的注解目录，校验后恢复完整查询用于筛选及导出。 */
    static void validate(PageParam query, Set<String> allowed, List<SourceColumn> archives) {
        // 只允许公司设计中启用筛选的列，禁止从未启用的列间接推测结果。
        var searchable = new HashSet<String>();
        archives.stream().filter(SourceColumn::searchable).forEach(column -> searchable.add(column.key()));
        // 保留原集合及顺序，避免改写导出、分页或下游的查询条件。
        var filters = query.getHeaderFilters();
        var sort = query.getHeaderSort();
        try {
            if (filters != null) {
                // 动态、固定列均不允许重复或空筛选。
                var visited = new HashSet<String>();
                for (var filter : filters) {
                    require(filter != null && StringUtils.isNotBlank(filter.getField())
                            && StringUtils.isNotBlank(filter.getValue()) && filter.getValue().length() <= 120
                            && visited.add(filter.getField()) && (allowed.contains(filter.getField()) || searchable.contains(filter.getField())));
                }
                query.setHeaderFilters(filters.stream().filter(f -> !searchable.contains(f.getField())).toList());
            }
            if (sort != null && archives.stream().anyMatch(c -> c.key().equals(sort.getField()))) {
                require(sort.getAsc() != null);
                query.setHeaderSort(null);
            } else if (sort != null) require(StringUtils.isNotBlank(sort.getField()) && allowed.contains(sort.getField()));
            PageUtil.validateHeaders(query);
        } finally {
            query.setHeaderFilters(filters);
            query.setHeaderSort(sort);
        }
    }

    /** 同一字段可同时参与匹配和排序，复核一次来源权限即可。 */
    Set<String> requested() {
        var keys = new HashSet<String>();
        getHeaderFilters().forEach(filter -> keys.add(filter.getField()));
        if (getHeaderSort() != null) keys.add(getHeaderSort().getField());
        keys.removeAll(archiveKeys);
        return keys;
    }

    /** 仅在条件或顺序使用延迟列时，才提前补齐全部授权批次。 */
    boolean needsDetails() {
        return getHeaderSort() != null && DETAILS.contains(getHeaderSort().getField())
                || getHeaderFilters().stream().anyMatch(f -> DETAILS.contains(f.getField()));
    }

    /** 每行只读取一次已裁剪的导出投影，数值空白与真实零值分开。同值沿用原始业务次序。 */
    <T> void apply(List<T> rows, Function<T, StockReportVO> projection) {
        var sort = getHeaderSort();
        if (getHeaderFilters().isEmpty() && sort == null) return;
        var values = new IdentityHashMap<T, String>();
        rows.removeIf(entry -> {
            var source = projection.apply(entry);
            var row = StockReportExcelVO.of(source);
            for (var filter : getHeaderFilters()) {
                if (!StringUtils.containsIgnoreCase(display(source, row, filter.getField()), filter.getValue().trim())) return true;
            }
            if (sort != null) {
                var value = display(source, row, sort.getField());
                if (StringUtils.isNotBlank(value)) values.put(entry, value);
            }
            return false;
        });
        if (sort == null) return;
        Comparator<String> order = NUMBERS.contains(sort.getField()) || numericArchives.contains(sort.getField())
                ? Comparator.comparing(BigDecimal::new) : Comparator.naturalOrder();
        rows.sort(Comparator.comparing(values::get, Comparator.nullsLast(sort.getAsc() ? order : order.reversed())));
    }

    /** 其他类别没有该档案值，按空白处理，不能借同名列替代。 */
    private String display(StockReportVO source, StockReportExcelVO row, String key) {
        return archiveKeys.contains(key) ? source.extensions.get(key) : row.display(key);
    }
}
