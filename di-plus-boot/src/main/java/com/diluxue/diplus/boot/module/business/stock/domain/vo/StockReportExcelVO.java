package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 库存报表导出行。只消费业务层完成仓库、来源及字段权限裁剪后的投影，排除技术键与流水。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record StockReportExcelVO(
        String warehouseName, String category, String itemCode, String itemName,
        String brandName, String subItemCode, String subItemName,
        String unit, String mpsNo, String po, String color, String size, String spec, String materialBarcode, String binName, String batch,
        String balance, String reserved, String available, String lastInboundTime, String lastOutboundTime, String ageDays,
        String opening, String inbound, String outbound, String closing,
        String lowerQuantity, String upperQuantity, String warningStatus) {
    /** 明确指定可导出列及其取值，避免新增内部字段被自动导出。 */
    private record Column(String title, Function<StockReportExcelVO, String> reader) {}

    /** 列白名单，实际的选择和顺序取自当前报表的授权列清单。 */
    private static final Map<String, Column> COLUMNS = Map.ofEntries(
            Map.entry("warehouseName", new Column("仓库", StockReportExcelVO::warehouseName)),
            Map.entry("category", new Column("商品类别", StockReportExcelVO::category)),
            Map.entry("itemCode", new Column("商品编码", StockReportExcelVO::itemCode)),
            Map.entry("itemName", new Column("商品名称", StockReportExcelVO::itemName)),
            Map.entry("brandName", new Column("品牌", StockReportExcelVO::brandName)),
            Map.entry("subItemCode", new Column("子款号", StockReportExcelVO::subItemCode)),
            Map.entry("subItemName", new Column("子款名", StockReportExcelVO::subItemName)),
            Map.entry("unit", new Column("单位", StockReportExcelVO::unit)),
            Map.entry("mpsNo", new Column("制单号", StockReportExcelVO::mpsNo)),
            Map.entry("po", new Column("PO", StockReportExcelVO::po)),
            Map.entry("color", new Column("颜色", StockReportExcelVO::color)),
            Map.entry("size", new Column("尺码", StockReportExcelVO::size)),
            Map.entry("spec", new Column("规格", StockReportExcelVO::spec)),
            Map.entry("materialBarcode", new Column("物料规格条码", StockReportExcelVO::materialBarcode)),
            Map.entry("binName", new Column("库位", StockReportExcelVO::binName)),
            Map.entry("batch", new Column("批号", StockReportExcelVO::batch)),
            Map.entry("balance", new Column("实存数量", StockReportExcelVO::balance)),
            Map.entry("reserved", new Column("占用数量", StockReportExcelVO::reserved)),
            Map.entry("available", new Column("可用数量", StockReportExcelVO::available)),
            Map.entry("lastInboundTime", new Column("最后入库时间", StockReportExcelVO::lastInboundTime)),
            Map.entry("lastOutboundTime", new Column("最后出库时间", StockReportExcelVO::lastOutboundTime)),
            Map.entry("ageDays", new Column("库龄（天）", StockReportExcelVO::ageDays)),
            Map.entry("opening", new Column("期初数量", StockReportExcelVO::opening)),
            Map.entry("inbound", new Column("入库数量", StockReportExcelVO::inbound)),
            Map.entry("outbound", new Column("出库数量", StockReportExcelVO::outbound)),
            Map.entry("closing", new Column("期末数量", StockReportExcelVO::closing)),
            Map.entry("lowerQuantity", new Column("安全下限", StockReportExcelVO::lowerQuantity)),
            Map.entry("upperQuantity", new Column("安全上限", StockReportExcelVO::upperQuantity)),
            Map.entry("warningStatus", new Column("预警状态", StockReportExcelVO::warningStatus)));

    /** 执行流程：读取已授权的展示值 -> 将数量转为精确文本 -> 组成可导出行。 */
    public static StockReportExcelVO of(StockReportVO row) {
        return new StockReportExcelVO(
                row.warehouseName, row.category, row.itemCode, row.itemName,
                row.brandName, row.subItemCode, row.subItemName,
                row.unit, row.mpsNo, row.po, row.color, row.size, row.spec, row.materialBarcode, row.binName, row.batch,
                number(row.balance), number(row.reserved), number(row.available),
                row.lastInboundTime, row.lastOutboundTime, row.ageDays,
                number(row.opening), number(row.inbound), number(row.outbound), number(row.closing),
                number(row.lowerQuantity), number(row.upperQuantity), row.warningStatus);
    }

    /** 表头筛选和排序复用工作簿列白名单，不读取主键或未展示的来源字段。 */
    public String display(String key) {
        return COLUMNS.get(key).reader().apply(this);
    }

    /** 六张报表共用授权后的展示值，工作簿保持筛选后顺序，未匹配来源为空白。 */
    public static <T> List<DynamicColumn> withArchives(List<DynamicColumn> fixed, List<StockReportVO.SourceColumn> columns,
                                                      List<T> rows, Function<T, Map<String, String>> values) {
        // 固定表头可能是不可变列表，仅在有档案列时追加。
        if (columns.isEmpty()) return fixed;
        var result = new ArrayList<>(fixed);
        for (var column : columns) {
            result.add(new DynamicColumn(column.title(), rows.stream()
                    .<Object>map(row -> values.apply(row).getOrDefault(column.key(), "")).toList()));
        }
        return result;
    }

    /** 执行流程：区分空白与零值 -> 去掉无效尾零并保留全部有效小数。 */
    private static String number(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    /** 流水只允许导出窗口时间、动作及授权数量，不传批次、流水主键和单据身份。 */
    public static List<DynamicColumn> eventColumns(List<String> keys, List<StockReportVO.Event> rows) {
        return keys.stream().map(key -> switch (key) {
            case "eventTime" -> new DynamicColumn("过账时间", rows.stream().<Object>map(r -> r.eventTime).toList());
            case "actionName" -> new DynamicColumn("动作", rows.stream().<Object>map(r -> r.actionName).toList());
            case "delta" -> new DynamicColumn("变动数量", rows.stream().<Object>map(r -> number(r.delta)).toList());
            case "runningBalance" -> new DynamicColumn("变动后实存", rows.stream().<Object>map(r -> number(r.runningBalance)).toList());
            default -> throw new IllegalArgumentException("不支持的库存流水导出列");
        }).toList();
    }

    /** 执行流程：按授权顺序校验列键 -> 保持筛选结果顺序逐行取值 -> 交给通用导出工具。 */
    public static List<DynamicColumn> columns(List<String> allowedKeys, List<StockReportExcelVO> rows) {
        return allowedKeys.stream().map(key -> {
            Column column = COLUMNS.get(key);
            if (column == null) {
                throw new IllegalArgumentException("不支持的库存报表导出列");
            }
            return new DynamicColumn(column.title(), rows.stream().<Object>map(column.reader()).toList());
        }).toList();
    }
}
