package com.diluxue.diplus.base.common.util;

import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.enums.SqlKeyword;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.core.toolkit.sql.SqlInjectionUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.google.common.collect.Lists;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import org.apache.commons.collections4.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.permission.FieldAccess;

/**
 * 分页工具类
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class PageUtil {

    /**
     * 在生成分页 SQL 前校验查询白名单与实时字段查看权。无表头条件时保持原查询。
     * @param query 当前查询对象
     */
    public static void validateHeaders(PageParam query) {
        if (CollectionUtils.isEmpty(query.getHeaderFilters()) && query.getHeaderSort() == null) {
            return;
        }
        PageParam.Headers allowed = query.getClass().getAnnotation(PageParam.Headers.class);
        if (allowed == null) {
            throw new BusinessException("当前列表不支持该表头条件");
        }
        // 旧排序协议不能覆盖已校验的表头顺序。
        query.setSortItemList(null);
        Map<String, String> fields = new HashMap<>();
        for (String spec : allowed.value()) {
            String[] parts = spec.split(":", -1);
            fields.put(parts[0], parts[parts.length - 1]);
        }
        List<String> requested = new ArrayList<>();
        if (query.getHeaderFilters() != null) {
            for (PageParam.HeaderFilter filter : query.getHeaderFilters()) {
                if (filter == null || StringUtil.isEmpty(filter.getValue()) || filter.getValue().length() > 120
                        || requested.contains(filter.getField())) {
                    throw new BusinessException("表头条件无效或重复");
                }
                requested.add(filter.getField());
            }
        }
        if (query.getHeaderSort() != null) {
            if (query.getHeaderSort().getAsc() == null) {
                throw new BusinessException("请指定排序方向");
            }
            requested.add(query.getHeaderSort().getField());
        }
        for (String field : requested) {
            String permission = fields.get(field);
            if (permission == null || (!allowed.resource().isEmpty() && !permission.isEmpty()
                    && !FieldAccess.current().canView(allowed.resource(), permission))) {
                throw new BusinessException("表头字段不可用，请重置筛选条件");
            }
        }
    }

    /**
     * 单表查询只接受明确登记的实体属性引用，值经 MP 绑定，百分号和下划线按字面匹配。
     * @param query 用户提交的查询条件
     * @param wrapper 应用默认排序前的查询
     * @param columns 页面列与实体 getter 的映射
     * @param <T> 实体类型
     * @return 带有表头条件和首选顺序的查询
     */
    public static <T> LambdaQueryWrapper<T> applyHeaders(PageParam query, LambdaQueryWrapper<T> wrapper,
                                                         Map<String, SFunction<T, ?>> columns) {
        return applyHeaders(query, wrapper, columns, Map.of());
    }

    /**
     * 表头先验证资源权限，再将关联列替换成服务端授权后的固定表达式。
     * @param query 表头请求，不能提供 SQL
     * @param wrapper 已设定范围的查询构造器
     * @param columns 普通字段映射
     * @param expressions 仅允许服务端固定构造，禁止放入任何请求文本
     * @param <T> 查询实体
     * @return 附加授权筛选和排序的查询构造器
     */
    public static <T> LambdaQueryWrapper<T> applyHeaders(PageParam query, LambdaQueryWrapper<T> wrapper,
                                                         Map<String, SFunction<T, ?>> columns,
                                                         Map<String, String> expressions) {
        validateHeaders(query);
        if (query.getHeaderFilters() != null) {
            for (PageParam.HeaderFilter filter : query.getHeaderFilters()) {
                String term = filter.getTerm().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                // 姓名与内部主键分离，过滤先于数据范围和分页，参数仍由 MP 绑定。
                String expression = expressions.getOrDefault(filter.getField(), auditNameColumn(wrapper, filter.getField()));
                if (expression == null) wrapper.like(columns.get(filter.getField()), term);
                else wrapper.apply(expression + " LIKE {0}", "%" + term + "%");
            }
        }
        PageParam.HeaderSort sort = query.getHeaderSort();
        if (sort != null) {
            // 姓名同值时仍保留调用方追加的稳定次序。
            String expression = expressions.getOrDefault(sort.getField(), auditNameColumn(wrapper, sort.getField()));
            if (expression == null) wrapper.orderBy(true, sort.getAsc(), columns.get(sort.getField()));
            else wrapper.getExpression().add(SqlKeyword.ORDER_BY, () -> expression, sort.getAsc() ? SqlKeyword.ASC : SqlKeyword.DESC);
        }
        return wrapper;
    }

    /**
     * 步骤一 -> 从已校验的表头选择固定列 -> 步骤二 -> 用实体元数据限定外层表，避免同名列误关联。
     * @param wrapper 已绑定实体类型的业务查询
     * @param field 已授权的页面列
     * @return 审计姓名的只读表达式，普通列返回空
     */
    private static String auditNameColumn(LambdaQueryWrapper<?> wrapper, String field) {
        // 仅适用于单表业务档案，不处理受员工数据范围约束的普通关联。
        String column = switch (field) {
            case "createByName" -> "create_by";
            case "updateByName" -> "update_by";
            case "approvedByName" -> "approved_by";
            default -> null;
        };
        if (column == null) return null;
        // 表名由 MP 实体提供，客户端输入不进入 SQL。
        String table = TableInfoHelper.getTableInfo(wrapper.getEntityClass()).getTableName();
        return "(SELECT actor.real_name FROM `user` actor WHERE actor.deleted = 0 AND actor.id = " + table + "." + column + ")";
    }

    /**
     * 将统一分页参数转换为指定实体类型的 MyBatis-Plus 分页对象。
     *
     * 执行流程：按页码和页大小创建分页对象 -> 应用总数查询开关 ->
     * 校验并转换排序字段 -> 返回可直接用于实体分页查询的分页对象。
     *
     * @param pageParam 分页、总数查询和排序参数
     * @param <T> 分页记录对应的实体类型
     * @return 保留分页及排序配置的 MyBatis-Plus 分页对象
     * @throws BusinessException 排序字段存在 SQL 注入风险时抛出
     */
    public static <T> Page<T> convert2PageQuery(PageParam pageParam) {
        validateHeaders(pageParam);
        // 按请求页码和页大小创建带实体泛型的分页对象，供 Service 父类分页方法直接复用。
        Page<T> page = new Page<>(pageParam.getPageNum(), pageParam.getPageSize());

        if (pageParam.getSearchCount() != null) {
            // 沿用调用方的总数查询开关，避免分页工具改变原有统计行为。
            page.setSearchCount(pageParam.getSearchCount());
        }

        // 读取请求排序项，空集合时直接返回基础分页配置。
        List<PageParam.SortItem> sortItemList = pageParam.getSortItemList();
        if (CollectionUtils.isEmpty(sortItemList)) {
            return page;
        }

        // 收集通过 SQL 注入检查的排序字段，统一写入分页对象。
        List<OrderItem> orderItemList = new ArrayList<>();
        for (PageParam.SortItem sortItem : sortItemList) {

            if (StringUtil.isEmpty(sortItem.getColumn())) {
                continue;
            }

            if (SqlInjectionUtils.check(sortItem.getColumn())) {
                log.error("《存在SQL注入：》 : {}", sortItem.getColumn());
                throw new BusinessException("存在SQL注入风险，请联系技术工作人员！");
            }
            // 按请求方向创建排序项，供 MyBatis-Plus 在分页 SQL 中生成 ORDER BY。
            orderItemList.add(sortItem.getIsAsc() ? OrderItem.asc(sortItem.getColumn()) : OrderItem.desc(sortItem.getColumn()));
        }
        // 将全部安全排序项一次性写入分页对象，保持配置顺序。
        page.setOrders(orderItemList);
        return page;
    }

    /**
     * 转换为 PageResult 对象
     */
    public static <T, E> PageResult<T> convert2PageResult(Page<?> page, List<E> sourceList, Class<T> targetClazz) {
        return convert2PageResult(page, BeanUtil.copyList(sourceList, targetClazz));
    }

    /**
     * 转换为 PageResult 对象
     */
    public static <E> PageResult<E> convert2PageResult(Page<?> page, List<E> sourceList) {
        PageResult<E> pageResult = new PageResult<>();
        pageResult.setPageNum(page.getCurrent());
        pageResult.setPageSize(page.getSize());
        pageResult.setTotal(page.getTotal());
        pageResult.setPages(page.getPages());
        pageResult.setList(sourceList);
        pageResult.setEmptyFlag(CollectionUtils.isEmpty(sourceList));
        return pageResult;
    }

    /**
     * 转换分页结果对象
     */
    public static <E, T> PageResult<T> convert2PageResult(PageResult<E> pageResult, Class<T> targetClazz) {
        PageResult<T> newPageResult = new PageResult<>();
        newPageResult.setPageNum(pageResult.getPageNum());
        newPageResult.setPageSize(pageResult.getPageSize());
        newPageResult.setTotal(pageResult.getTotal());
        newPageResult.setPages(pageResult.getPages());
        newPageResult.setEmptyFlag(pageResult.getEmptyFlag());
        newPageResult.setList(BeanUtil.copyList(pageResult.getList(), targetClazz));
        return newPageResult;
    }

    public static <T> PageResult<T> subListPage(Integer pageNum, Integer pageSize, List<T> list) {
        PageResult<T> pageRet = new PageResult<T>();
        //总条数
        int count = list.size();
        int pages = count % pageSize == 0 ? count / pageSize : (count / pageSize + 1);
        int fromIndex = (pageNum - 1) * pageSize;
        int toIndex = Math.min(pageNum * pageSize, count);

        if (pageNum > pages) {
            pageRet.setList(Lists.newLinkedList());
            pageRet.setPageNum(pageNum.longValue());
            pageRet.setPages((long) pages);
            pageRet.setTotal((long) count);
            return pageRet;
        }
        List<T> pageList = list.subList(fromIndex, toIndex);
        pageRet.setList(pageList);
        pageRet.setPageNum(pageNum.longValue());
        pageRet.setPages((long) pages);
        pageRet.setTotal((long) count);
        return pageRet;
    }
}
