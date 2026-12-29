package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import org.apache.commons.lang3.StringUtils;

/**
 * 外协单据和在外台账复用标准表头协议。关联列只能按已授权的显示文字匹配，禁止用隐藏主键兜底。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@PageParam.Headers({"number", "status", "date", "dueDate", "totalQuantity", "extraFee", "totalAmount",
        "sourceName", "supplierName", "factoryName", "warehouseName", "employeeName", "productionName",
        "financeApproved",
        "mpsName", "processName", "contractName", "remark", "createByName", "createTime", "updateByName", "updateTime",
        "materialName", "batch", "unit", "balance", "reserved", "available", "quantity", "returned",
        "consumed", "lossQuantity", "spec", "kind", "sourceNumber"})
final class CooperationHeaders extends PageParam {
    /** 业务实体原值与页面一致的列直接交给 MP，禁止将前端传入的字段拼接进 SQL。 */
    private static final Map<String, SFunction<CooperationDocument, ?>> COLUMNS = Map.of(
            "number", CooperationDocument::getNumber, "date", CooperationDocument::getDate,
            "dueDate", CooperationDocument::getDueDate, "remark", CooperationDocument::getRemark,
            "createTime", CooperationDocument::getCreateTime, "updateTime", CooperationDocument::getUpdateTime,
            "extraFee", CooperationDocument::getExtraFee, "totalQuantity", CooperationDocument::getTotalQuantity,
            "totalAmount", CooperationDocument::getTotalAmount);
    /** 姓名由 PageUtil 按审计用户查询，其他引用仍由业务来源鉴权。 */
    private static final Set<String> AUDIT_NAMES = Set.of("createByName", "updateByName");
    /** 页面使用去尾零的十进制文本，筛选按显示值，排序按精确数值。 */
    private static final Set<String> NUMBERS = Set.of("totalQuantity", "extraFee", "totalAmount",
            "balance", "reserved", "available", "quantity", "returned", "consumed", "lossQuantity");

    /** 先检查平台协议和字段白名单，再检查当前单据类别、来源及实时字段授权。 */
    CooperationHeaders(List<HeaderFilter> filters, HeaderSort sort, Predicate<String> visible) {
        setHeaderFilters(filters == null ? List.of() : filters);
        setHeaderSort(sort);
        PageUtil.validateHeaders(this);
        for (var filter : getHeaderFilters()) CooperationService.require(visible.test(filter.getField()));
        if (sort != null) CooperationService.require(visible.test(sort.getField()));
    }

    /** 直接列按数据库全量筛选和排序，返回非空对象时还需在授权投影后处理其余条件。 */
    CooperationHeaders apply(LambdaQueryWrapper<CooperationDocument> query) {
        Predicate<String> direct = key -> COLUMNS.containsKey(key) || AUDIT_NAMES.contains(key);
        Predicate<HeaderFilter> stored = filter -> direct.test(filter.getField()) && !NUMBERS.contains(filter.getField());
        var sort = getHeaderSort();
        var sql = new CooperationHeaders(getHeaderFilters().stream().filter(stored).toList(),
                sort != null && direct.test(sort.getField()) ? sort : null, direct);
        PageUtil.applyHeaders(sql, query, COLUMNS);
        setHeaderFilters(getHeaderFilters().stream().filter(stored.negate()).toList());
        if (sql.getHeaderSort() != null) setHeaderSort(null);
        return getHeaderFilters().isEmpty() && getHeaderSort() == null ? null : this;
    }

    /** 按所有授权列取交集，空值和失权的来源不参与命中。 */
    boolean matches(Function<String, String> value) {
        for (var filter : getHeaderFilters()) {
            if (!StringUtils.contains(value.apply(filter.getField()), filter.getValue())) return false;
        }
        return true;
    }

    /** 只按一个字段稳定排序，两种方向均把不可见关联排到末尾。 */
    Comparator<String> order() {
        var sort = getHeaderSort();
        Comparator<String> comparator = NUMBERS.contains(sort.getField())
                ? Comparator.comparing(BigDecimal::new) : Comparator.naturalOrder();
        return Comparator.nullsLast(sort.getAsc() ? comparator : comparator.reversed());
    }
}
