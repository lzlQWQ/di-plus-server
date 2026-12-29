package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 库存单据主列表表头。明细来源不全时合计会被裁剪，必须按实际展示值处理。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@PageParam.Headers({"number", "status", "date", "warehouseName", "targetWarehouseName", "customerName",
        "factoryName", "totalQuantity", "totalAmount", "frameCode", "reason", "remark", "createByName", "createTime",
        "updateByName", "updateTime", "priceApproved", "financeApproved", "received"})
final class StockHeaders extends PageParam {
    /** 单头普通列由统一工具绑定参数，查询和排序均不拼接客户端列名。 */
    private static final Map<String, SFunction<StockDocument, ?>> DIRECT = Map.of(
            "number", StockDocument::getNumber, "date", StockDocument::getDate, "frameCode", StockDocument::getFrameCode,
            "reason", StockDocument::getReason, "remark", StockDocument::getRemark,
            "createTime", StockDocument::getCreateTime, "updateTime", StockDocument::getUpdateTime);
    /** 关联名称使用业务外键的查看权，但不允许按外键搜索或排序。 */
    private static final Map<String, String> REFERENCES = Map.of(
            "warehouseName", "warehouseId", "targetWarehouseName", "targetWarehouseId",
            "customerName", "customerId", "factoryName", "factoryId");
    /** 两种合计均可能因权限或混用单位而没有可见值。 */
    private static final Set<String> NUMBERS = Set.of("totalQuantity", "totalAmount");

    /** 核验单据类别及真实字段权限，授权失效时不能悄悄退回无条件查询。 */
    private static boolean allowed(StockKind kind, String field, Predicate<String> visible) {
        // 审核、收货列只允许在出库列表按实际可见文本查询。
        if ("financeApproved".equals(field) && kind == StockKind.selfin) return visible.test(field);
        if (Set.of("priceApproved", "financeApproved", "received").contains(field) && kind != StockKind.sale) return false;
        if ("frameCode".equals(field) && kind != StockKind.frame) return false;
        String key = REFERENCES.getOrDefault(field, field);
        if ((REFERENCES.containsKey(field) || "reason".equals(field) || "remark".equals(field))
                && !kind.headers.contains(key)) return false;
        if ("totalAmount".equals(key) && !kind.priced()) return false;
        if ("totalQuantity".equals(key) && !visible.test("unit")) return false;
        return visible.test(key);
    }

    /** 平台白名单与重复校验 -> 逐项检查来源授权 -> 数据库直接处理普通列，保留显示列条件。 */
    static StockHeaders apply(StockKind kind, Query input, LambdaQueryWrapper<StockDocument> query,
                              Predicate<String> visible) {
        var headers = new StockHeaders();
        headers.setHeaderFilters(input.headerFilters() == null ? List.of() : input.headerFilters());
        headers.setHeaderSort(input.headerSort());
        PageUtil.validateHeaders(headers);
        // 先验证完整输入，再拆分直接列与显示列，不改写导出下一页的原始查询。
        for (var filter : headers.getHeaderFilters()) StockService.require(allowed(kind, filter.getField(), visible));
        var sort = headers.getHeaderSort();
        if (sort != null) StockService.require(allowed(kind, sort.getField(), visible));
        var direct = new StockHeaders();
        Predicate<HeaderFilter> stored = filter -> DIRECT.containsKey(filter.getField());
        direct.setHeaderFilters(headers.getHeaderFilters().stream().filter(stored).toList());
        if (sort != null && DIRECT.containsKey(sort.getField())) direct.setHeaderSort(sort);
        PageUtil.applyHeaders(direct, query, DIRECT);
        headers.setHeaderFilters(headers.getHeaderFilters().stream().filter(stored.negate()).toList());
        if (direct.getHeaderSort() != null) headers.setHeaderSort(null);
        return headers.getHeaderFilters().isEmpty() && headers.getHeaderSort() == null ? null : headers;
    }

    /** 仅留通过筛选的单据键与授权排序值，不在内存中保留所有单头、动态字段和明细。 */
    private record Match(Long id, String value) {}
    private final List<Match> matches = new ArrayList<>();

    /** 状态、数量和金额使用与工作簿一致的显示值，缺失的关联名称不回退到主键。 */
    private static String cell(Map<String, Object> row, String field) {
        return row.get(field) == null ? null : StockExcelService.display(field, row.get(field));
    }

    /** 合并同一查询中已完成来源裁剪的各批单据，多个表头条件全部匹配才计入总数。 */
    void collect(List<StockVO> batch) {
        for (var entry : batch) {
            var row = entry.fields();
            boolean accepted = getHeaderFilters().stream().allMatch(filter -> {
                var value = cell(row, filter.getField());
                return value != null && value.contains(filter.getValue());
            });
            if (accepted) matches.add(new Match(Long.valueOf(row.get("id").toString()),
                    getHeaderSort() == null ? null : cell(row, getHeaderSort().getField())));
        }
    }

    /** 按完整命中集排序，数值精确比较，空值始终在末尾；同值保留创建时间和主键次序。 */
    List<Long> orderedIds() {
        var sort = getHeaderSort();
        if (sort != null) {
            Comparator<String> order = NUMBERS.contains(sort.getField())
                    ? Comparator.comparing(BigDecimal::new) : Comparator.naturalOrder();
            matches.sort(Comparator.comparing(Match::value, Comparator.nullsLast(sort.getAsc() ? order : order.reversed())));
        }
        return matches.stream().map(Match::id).toList();
    }
}
