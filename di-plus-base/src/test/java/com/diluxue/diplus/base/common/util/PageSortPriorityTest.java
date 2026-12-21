package com.diluxue.diplus.base.common.util;

import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证请求排序与业务查询默认排序经过真实分页插件后的优先级。
 *
 * @author Codex
 * @since 2026/09/16
 */
class PageSortPriorityTest {

    /** 联查双方具有审计列，默认排序必须使用主表限定列。 */
    private static final String SQL = "SELECT co.id FROM care_order co JOIN merchant m ON m.id = co.merchant_id "
            + "WHERE co.deleted = 0 ORDER BY co.create_time DESC, co.id DESC";

    /**
     * 未指定排序时公共工具不注入字段，由业务查询提供默认顺序。
     * 执行流程：构造分页参数 -> 分别转换缺省和空集合请求 -> 验证分页对象不携带覆盖排序。
     */
    @Test
    void absentAndEmptySortKeepBusinessDefault() {
        // 缺省排序应沿用业务 SQL，避免公共工具影响系统及报表模块。
        PageParam query = query();
        // 通过真实公共入口检查未设置排序的行为。
        assertTrue(PageUtil.convert2PageQuery(query).orders().isEmpty());
        // 空集合与未提供排序具有相同语义。
        query.setSortItemList(List.of());
        // 不允许公共工具偷偷补充无表别名的 create_time。
        assertTrue(PageUtil.convert2PageQuery(query).orders().isEmpty());
    }

    /**
     * 显式排序应在默认创建时间和主键之前，并保持多个请求字段的顺序。
     * 执行流程：构造两个请求排序字段 -> 转换分页对象 -> 拼接真实 SQL -> 核对字段顺序及总数 SQL。
     */
    @Test
    void requestedSortPrecedesQualifiedDefaultAndCountDropsOrdering() {
        // 请求升序覆盖默认创建时间倒序，第二个请求字段用于验证顺序稳定。
        PageParam query = query();
        // 只使用合法静态测试列，模拟已有前端排序协议。
        query.setSortItemList(List.of(sort("co.create_time", true), sort("co.id", false)));
        // 公共转换仍负责请求方向和多字段顺序。
        Page<Object> page = PageUtil.convert2PageQuery(query);
        // 使用实际 MyBatis-Plus 插件验证合并结果，而非复写排序算法。
        PaginationInnerInterceptor interceptor = new PaginationInnerInterceptor();
        // 标准化空白后精确验证请求字段先于业务默认字段。
        String ordered = interceptor.concatOrderBy(SQL, page.orders()).replaceAll("\\s+", " ");
        // 升序由插件显式输出，后面的默认倒序不会覆盖请求优先级。
        assertTrue(ordered.endsWith("ORDER BY co.create_time ASC, co.id DESC, co.create_time DESC, co.id DESC"), ordered);
        // 总数查询应移除排序，且保留主表逻辑删除筛选。
        String count = interceptor.autoCountSql(page, ordered);
        // 排序不应改变总数查询的过滤条件。
        assertTrue(count.contains("co.deleted = 0"), count);
        // 插件优化不应把 ORDER BY 留在总数 SQL 中。
        assertTrue(!count.toUpperCase().contains("ORDER BY"), count);
        // 单个自定义字段同样优先于原有默认字段。
        assertEquals("co.create_time", page.orders().get(0).getColumn());
    }

    /**
     * 创建测试分页请求。
     * 执行流程：创建对象 -> 设置页码与容量 -> 返回测试入参。
     * @return 第一页的分页请求
     */
    private PageParam query() {
        // 使用两条容量便于与分页稳定性的边界保持一致。
        PageParam query = new PageParam();
        // 页码遵循现有一基协议。
        query.setPageNum(1L);
        // 小分页不影响排序参数的转换。
        query.setPageSize(2L);
        return query;
    }

    /**
     * 构造一个合法请求排序项。
     * 执行流程：创建排序项 -> 绑定列与方向 -> 返回请求字段。
     * @param column 带业务表别名的列
     * @param ascending 是否升序
     * @return 请求排序项
     */
    private PageParam.SortItem sort(String column, boolean ascending) {
        // 每项独立实例，防止多字段排序共享可变状态。
        PageParam.SortItem item = new PageParam.SortItem();
        // 模拟前端选择的排序字段。
        item.setColumn(column);
        // 模拟前端选择的升降序。
        item.setIsAsc(ascending);
        return item;
    }
}
