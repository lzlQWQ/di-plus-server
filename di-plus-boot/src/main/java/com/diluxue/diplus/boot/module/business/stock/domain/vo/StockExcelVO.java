package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import java.util.List;
import java.util.Map;

/**
 * 由当前单据权限生成的最终工作表。行只保留已经转换为单元格文字的授权值。
 * @author Codex
 * @since 2026/12/28
 */
public record StockExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 导入纠错列来自生成模板时的同一份有序声明。 */
    public record Column(String field, String title) {}

    /** 导入和导出的中文列名，键与库存单据字段目录一致。 */
    public static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("groupKey", "分组号"),
            Map.entry("date", "开单日期"),
            Map.entry("warehouseId", "仓库"),
            Map.entry("targetWarehouseId", "目标仓库"),
            Map.entry("customerId", "客户"),
            Map.entry("factoryId", "加工厂"),
            Map.entry("sourceLineId", "来源单据行"),
            Map.entry("frameCode", "辅料框码"),
            Map.entry("reason", "原因"),
            Map.entry("remark", "备注"),
            Map.entry("progressId", "生产报工单号"),
            Map.entry("lotId", "来源批次"),
            Map.entry("materialId", "物料编码"),
            Map.entry("styleId", "款号"),
            Map.entry("salesLineId", "销售订单明细"),
            Map.entry("skuId", "货品规格"),
            Map.entry("binId", "库位"),
            Map.entry("targetBinId", "目标库位"),
            Map.entry("mpsLineId", "制单号"),
            Map.entry("po", "PO"),
            Map.entry("color", "颜色"),
            Map.entry("size", "尺码"),
            Map.entry("spec", "规格"),
            Map.entry("materialBarcode", "物料规格条码"),
            Map.entry("batch", "新批号"),
            Map.entry("targetColor", "调入颜色"),
            Map.entry("targetSpec", "调入规格"),
            Map.entry("colorSeries", "调入色系"),
            Map.entry("releaseTrack", "释放跟单"),
            Map.entry("scanCode", "调拨来源码"),
            Map.entry("barcodeState", "条码启用状态"),
            Map.entry("barcode", "卷匹条码"),
            Map.entry("quantity", "数量"),
            Map.entry("rollCount", "实收匹数"),
            Map.entry("receiptImage", "是否附图"),
            Map.entry("dispatchId", "签收交接单"),
            Map.entry("upperQuantity", "安全上限"),
            Map.entry("price", "单价"),
            Map.entry("lineRemark", "明细备注"),
            Map.entry("extensions", "单头动态字段"),
            Map.entry("rowExtensions", "明细动态字段"),
            Map.entry("number", "单据编号"),
            Map.entry("status", "状态"),
            Map.entry("priceApproved", "已审价"),
            Map.entry("financeApproved", "已财审"),
            Map.entry("received", "已收货"),
            Map.entry("unit", "单位"),
            Map.entry("bookQuantity", "账面数量"),
            Map.entry("difference", "盘盈亏数量"),
            Map.entry("amount", "明细金额"),
            Map.entry("totalQuantity", "总数量"),
            Map.entry("totalAmount", "总金额"),
            Map.entry("createByName", "创建人"),
            Map.entry("createTime", "创建时间"),
            Map.entry("updateByName", "更新人"),
            Map.entry("updateTime", "更新时间"));

    /** 执行流程：按单据解释数量的业务含义 -> 生成模板、纠错和导出共同使用的标题。 */
    public static String title(StockKind kind, String key) {
        // 来源行与出库及退货单据绑定，避免误把配货单填在退货模板中。
        if ("sourceLineId".equals(key)) return kind == StockKind.sale ? "配货单行" : "销售出库单行";
        if (kind == StockKind.frame && "barcode".equals(key)) return "辅料唯一码";
        // 数量含义随盘点、调整和安全库存单据变化。
        if (!"quantity".equals(key)) return TITLES.get(key);
        return switch (kind) {
            case count, toolcount, consumecount -> "实盘数量";
            case adjust -> "调整数量";
            case safety -> "安全下限";
            default -> "数量";
        };
    }
}
