package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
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
        "unit", "mpsNo", "po", "color", "size", "spec", "binName", "batch", "balance", "reserved", "available",
        "lastInboundTime", "lastOutboundTime", "ageDays", "opening", "inbound", "outbound", "closing",
        "lowerQuantity", "upperQuantity", "warningStatus"})
final class StockReportHeaders extends PageParam {
    /** 批次和台账的库位与最近变动时间默认仅在分页后回填。 */
    private static final Set<String> DETAILS = Set.of("binName", "lastInboundTime", "lastOutboundTime", "ageDays");
    /** 数量、阈值和天数使用完整精度，不按字符串排序。 */
    private static final Set<String> NUMBERS = Set.of("balance", "reserved", "available", "ageDays",
            "opening", "inbound", "outbound", "closing", "lowerQuantity", "upperQuantity");

    /** 空结果同样复核当前报表、明细层级及查看权限，技术键和流水不接受为报表条件。 */
    StockReportHeaders(Query q, List<String> allowed) {
        setHeaderFilters(q.headerFilters() == null ? List.of() : q.headerFilters());
        setHeaderSort(q.headerSort());
        PageUtil.validateHeaders(this);
        for (var filter : getHeaderFilters()) {
            require(allowed.contains(filter.getField()) && StringUtils.isNotBlank(filter.getValue()));
        }
        if (getHeaderSort() != null) require(allowed.contains(getHeaderSort().getField()));
    }

    /** 同一字段可同时参与匹配和排序，复核一次来源权限即可。 */
    Set<String> requested() {
        var keys = new HashSet<String>();
        getHeaderFilters().forEach(filter -> keys.add(filter.getField()));
        if (getHeaderSort() != null) keys.add(getHeaderSort().getField());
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
            var row = StockReportExcelVO.of(projection.apply(entry));
            for (var filter : getHeaderFilters()) {
                if (!StringUtils.containsIgnoreCase(row.display(filter.getField()), filter.getValue().trim())) return true;
            }
            if (sort != null) {
                var value = row.display(sort.getField());
                if (StringUtils.isNotBlank(value)) values.put(entry, value);
            }
            return false;
        });
        if (sort == null) return;
        Comparator<String> order = NUMBERS.contains(sort.getField())
                ? Comparator.comparing(BigDecimal::new) : Comparator.naturalOrder();
        rows.sort(Comparator.comparing(values::get, Comparator.nullsLast(sort.getAsc() ? order : order.reversed())));
    }
}
