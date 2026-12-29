package com.diluxue.diplus.boot.module.business.sales.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 销售列表和导出共用字段授权、关联展示值及分页前的表头条件。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@PageParam.Headers(resource = "salesOrder", value = {"number", "status", "financeApproved", "customerName:customerId", "shop",
        "date", "dueDate", "totalQuantity", "totalAmount", "remark", "createTime", "updateTime"})
public class SalesQueryDTO extends ExtensionQuery {
    /** 按销售单号查询。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 订单填写的店铺名称。 */
    @Size(max = 120)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String shop;
    /** 查询区的客户选择，与表头名称条件取交集。 */
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long customerId;
    /** 查询区使用状态码，表头按中文状态查询。 */
    @Size(max = 16)
    private String status;
    /** 开单日期起点，含当日。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;
    /** 开单日期终点，含当日。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /** 继承字段默认留空 -> 保留老查询及不传分页参数导出的默认值。 */
    public SalesQueryDTO() {
        // 默认首页，列表传入的实际页码和条数由框架覆盖。
        super.setPageNum(1L);
        super.setPageSize(20L);
    }

    /** 读取统一页码 -> 保持原有分页上限。 */
    @Override
    @Min(1)
    @Max(1000000)
    public Long getPageNum() {
        return super.getPageNum();
    }

    /** 读取统一每页条数 -> 保留正数限制，最大值继承分页协议。 */
    @Override
    @Min(1)
    public Long getPageSize() {
        return super.getPageSize();
    }

    /** 先验证白名单、重复条件和字段权限 -> 将查询与排序列一起交给业务层复核来源。 */
    public Set<String> requestedHeaders() {
        // 当前页面列名不能用数据库列名、明细属性或隐藏客户主键替代。
        PageUtil.validateHeaders(this);
        // 同一列既筛选又排序时复核一次来源权限。
        Set<String> keys = new LinkedHashSet<>();
        if (getHeaderFilters() != null) getHeaderFilters().forEach(f -> keys.add(f.getField()));
        if (getHeaderSort() != null) keys.add(getHeaderSort().getField());
        return keys;
    }

    /**
     * 构造受控列映射 -> 按展示文案与十进制文本筛选 -> 用原始数值排序。
     *
     * @param query 已附加销售范围及查询区条件的构造器
     */
    public void applyHeaders(LambdaQueryWrapper<SalesOrder> query) {
        // 只有固定业务列映射到实体字段，筛选值由公共组件转义并绑定。
        Map<String, SFunction<SalesOrder, ?>> columns = Map.of(
                "number", SalesOrder::getNumber, "shop", SalesOrder::getShop, "remark", SalesOrder::getRemark,
                "date", SalesOrder::getDate, "dueDate", SalesOrder::getDueDate,
                "createTime", SalesOrder::getCreateTime, "updateTime", SalesOrder::getUpdateTime);
        // 共享客户档案按已授权名称匹配。合计依赖全部明细可见，无法确认时视为空值。
        Map<String, String> labels = Map.of(
                "customerName", "(SELECT a.name FROM customer_archive a WHERE a.id=sales_order.customer_id AND a.deleted=0)",
                "financeApproved", "IF(finance_approved=1, '已财审', '未财审')",
                "status", "(CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'SUBMITTED' THEN '已提交' WHEN 'APPROVED' THEN '已审核'"
                        + " WHEN 'CLOSED' THEN '已结案' WHEN 'VOID' THEN '已作废' END)",
                "totalQuantity", "IF(all_lines_visible, total_quantity, NULL)",
                "totalAmount", "IF(all_lines_visible, total_amount, NULL)");
        if (getHeaderFilters() != null) {
            // 数量、金额以页面去尾零的十进制文本匹配，不能让小数补位的零命中所有行。
            var filters = new SalesQueryDTO();
            filters.setHeaderFilters(getHeaderFilters());
            var displayed = new HashMap<>(labels);
            for (String key : Set.of("totalQuantity", "totalAmount")) {
                displayed.put(key, "TRIM(TRAILING '.' FROM TRIM(TRAILING '0' FROM " + labels.get(key) + "))");
            }
            // 保留原始查询，避免导出和请求审计看到被改写的条件。
            PageUtil.applyHeaders(filters, query, columns, displayed);
        }
        if (getHeaderSort() != null) {
            // 对金额和数量按数据库十进制排序，不能将 10 排在 2 前面。
            var sort = new SalesQueryDTO();
            sort.setHeaderSort(getHeaderSort());
            PageUtil.applyHeaders(sort, query, columns, labels);
        }
    }
}
