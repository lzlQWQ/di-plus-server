package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import lombok.Getter;

/**
 * 月结导出的期间信息。批次列还需来源授权，按实际可见列追加。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@ExcelIgnoreUnannotated
@FieldResource(value = "stockMonth", purpose = FieldResource.Purpose.EXPORT)
public class StockMonthExcelVO {
    /** 月份沿用报表页授权。 */
    @ExcelProperty("月份")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String month;
    /** 月结状态沿用报表页授权。 */
    @ExcelProperty("月结状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String closed;
    /** 月结时间沿用报表页授权。 */
    @ExcelProperty("月结时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String closedTime;
    /** 月结人沿用报表页授权。 */
    @ExcelProperty("月结人")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String closedBy;

    /** 读取已授权的页头 -> 将布尔状态转换为报表业务文案。 */
    public StockMonthExcelVO(StockMonthVO.Page page) {
        // 试算状态与已月结明确区分，禁止借导出推断不可见状态。
        month = page.month;
        closed = page.closed == null ? null : page.closed ? "已月结" : "试算";
        closedTime = page.closedTime;
        closedBy = page.closedBy;
    }

    /** 接收业务层与来源交集 -> 按白名单逐列填入同序的可见批次，不允许导出定位主键。 */
    public static List<DynamicColumn> columns(List<String> keys, List<StockMonthVO> rows) {
        // 筛选后顺序与固定列完全相同。高精度数量直接以十进制文本输出。
        return keys.stream().filter(key -> !"skuId".equals(key)).map(key -> switch (key) {
            case "warehouseName" -> new DynamicColumn("仓库", rows.stream().<Object>map(r -> r.warehouseName).toList());
            case "itemCode" -> new DynamicColumn("款号", rows.stream().<Object>map(r -> r.itemCode).toList());
            case "itemName" -> new DynamicColumn("款名", rows.stream().<Object>map(r -> r.itemName).toList());
            case "brandName" -> new DynamicColumn("品牌", rows.stream().<Object>map(r -> r.brandName).toList());
            case "subItemCode" -> new DynamicColumn("子款号", rows.stream().<Object>map(r -> r.subItemCode).toList());
            case "subItemName" -> new DynamicColumn("子款名", rows.stream().<Object>map(r -> r.subItemName).toList());
            case "batch" -> new DynamicColumn("批号", rows.stream().<Object>map(r -> r.batch).toList());
            case "binName" -> new DynamicColumn("库位", rows.stream().<Object>map(r -> r.binName).toList());
            case "unit" -> new DynamicColumn("单位", rows.stream().<Object>map(r -> r.unit).toList());
            case "po" -> new DynamicColumn("PO", rows.stream().<Object>map(r -> r.po).toList());
            case "color" -> new DynamicColumn("颜色", rows.stream().<Object>map(r -> r.color).toList());
            case "size" -> new DynamicColumn("尺码", rows.stream().<Object>map(r -> r.size).toList());
            case "spec" -> new DynamicColumn("规格", rows.stream().<Object>map(r -> r.spec).toList());
            case "opening" -> new DynamicColumn("期初数量", rows.stream().<Object>map(r -> r.opening.stripTrailingZeros().toPlainString()).toList());
            case "inbound" -> new DynamicColumn("入库数量", rows.stream().<Object>map(r -> r.inbound.stripTrailingZeros().toPlainString()).toList());
            case "outbound" -> new DynamicColumn("出库数量", rows.stream().<Object>map(r -> r.outbound.stripTrailingZeros().toPlainString()).toList());
            case "closing" -> new DynamicColumn("期末数量", rows.stream().<Object>map(r -> r.closing.stripTrailingZeros().toPlainString()).toList());
            default -> throw new IllegalArgumentException("未知月结导出列");
        }).toList();
    }
}
