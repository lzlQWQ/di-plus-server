package com.diluxue.diplus.boot.module.business.sales.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import java.util.Map;

/**
 * 销售订单授权后的文本工作表。导入和导出均不展示档案主键。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record SalesExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 模板与在线纠错的列定义。 */
    public record Column(String field, String title) {}

    /** 模板使用客户名称与款色码条码反查，导出仅使用授权的关联展示字段。 */
    public static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("groupKey", "分组号"), Map.entry("number", "单号"), Map.entry("status", "状态"),
            Map.entry("date", "开单日期"), Map.entry("customerId", "客户名称"), Map.entry("customerName", "客户名称"),
            Map.entry("shop", "店铺"), Map.entry("dueDate", "交货日期"), Map.entry("remark", "备注"),
            Map.entry("extensions", "单头动态字段"), Map.entry("totalQuantity", "合计数量"), Map.entry("totalAmount", "合计金额"),
            Map.entry("createTime", "创建时间"), Map.entry("updateTime", "更新时间"),
            Map.entry("skuId", "规格条码"), Map.entry("barcode", "规格条码"), Map.entry("styleCode", "款号"),
            Map.entry("styleName", "款名"), Map.entry("brandName", "品牌"), Map.entry("subItemCode", "子款号"),
            Map.entry("color", "颜色"), Map.entry("size", "尺码"), Map.entry("po", "PO"),
            Map.entry("quantity", "订单数量"), Map.entry("price", "销售单价"), Map.entry("amount", "明细金额"),
            Map.entry("used", "已配及直销占用"), Map.entry("available", "剩余可配"),
            Map.entry("lineRemark", "明细备注"), Map.entry("rowExtensions", "明细动态字段"));
}
