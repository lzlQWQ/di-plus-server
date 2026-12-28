package com.diluxue.diplus.boot.module.business.stock.service;

import java.util.List;

/**
 * 只读库存报表目录。每张报表分别限定可申请的查询、导出与字段权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public enum StockReportKind {
    /** 成品库存台账。 */
    finished("成品库存台账", "balance reserved available lastInboundTime lastOutboundTime ageDays"),
    /** 库存汇总。 */
    summary("库存汇总", "balance reserved available lastInboundTime lastOutboundTime ageDays"),
    /** 收发存报表。 */
    report("收发存报表", "opening inbound outbound closing"),
    /** 库存预警。 */
    warning("库存预警", "balance reserved available lowerQuantity upperQuantity warningStatus");

    /** 菜单标题与工作簿名称。 */
    public final String title;
    /** 每张报表独立的字段权限资源。 */
    public final String resource;
    /** 查询和导出权限码前缀，含末尾分隔符。 */
    public final String permission;
    /** 该入口全部可展示列，含下钻列，业务层进一步按视图及权限裁剪。 */
    public final List<String> columns;
    /** 下钻到批次流水时独立复核的字段。 */
    public final List<String> eventFields = List.of("eventTime", "actionName", "delta", "runningBalance");

    /** 执行流程：生成专属权限标识 -> 合并商品维度与报表专属指标 -> 固化列顺序。 */
    StockReportKind(String title, String metrics) {
        this.title = title;
        resource = "stock" + Character.toUpperCase(name().charAt(0)) + name().substring(1);
        permission = "stock:" + name() + ":";
        String dimensions = "warehouseName category itemCode itemName skuId brandName subItemCode subItemName unit po color size spec binName batch";
        // 制单属批次来源，汇总视图不使用任意一笔制单代替多批。
        if ("finished".equals(name())) dimensions += " mpsNo";
        columns = List.of((dimensions + " " + metrics).split(" "));
    }
}
