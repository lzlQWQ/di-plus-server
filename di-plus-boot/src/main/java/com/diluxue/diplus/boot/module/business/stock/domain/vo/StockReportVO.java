package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.util.StdConverter;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;

/**
 * 库存报表授权后的展示行。未授权与不适用的字段均不生成键，数量转为无指数、无多余尾零的精确字符串。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockReportVO {
    /** 汇总行的分组键或明细行的批次主键。 */
    public String id;
    /** 仓库。 */
    public String warehouseName;
    /** 商品类别。 */
    public String category;
    /** 商品编码。 */
    public String itemCode;
    /** 商品名称。 */
    public String itemName;
    /** 货品规格，复核成品批次及来源档案权限。 */
    public String skuId;
    /** 品牌，复核成品批次及来源档案权限。 */
    public String brandName;
    /** 子款号，复核成品批次及来源档案权限。 */
    public String subItemCode;
    /** 子款名，复核成品批次及来源档案权限。 */
    public String subItemName;
    /** 单位。 */
    public String unit;
    /** 原库存批次关联的制单编号。 */
    public String mpsNo;
    /** PO。 */
    public String po;
    /** 颜色。 */
    public String color;
    /** 尺码。 */
    public String size;
    /** 规格。 */
    public String spec;
    /** 库位。 */
    public String binName;
    /** 批号。 */
    public String batch;
    /** 实存数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal balance;
    /** 占用数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal reserved;
    /** 可用数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal available;
    /** 最后入库时间。 */
    public String lastInboundTime;
    /** 最后出库时间。 */
    public String lastOutboundTime;
    /** 库龄（天）。 */
    public String ageDays;
    /** 期初数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal opening;
    /** 入库数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal inbound;
    /** 出库数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal outbound;
    /** 期末数量。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal closing;
    /** 安全下限。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal lowerQuantity;
    /** 安全上限。 */
    @JsonSerialize(converter = PlainQuantity.class)
    public BigDecimal upperQuantity;
    /** 预警状态。 */
    public String warningStatus;

    /** 当前筛选范围内的报表分页。 */
    public record Page(List<StockReportVO> list, long total) {}

    /** 单个批次的流水分页。 */
    public record Events(List<Event> list, long total) {}

    /** 仅含账务动作及数量，不包含来源单号与人员标识。 */
    @Getter
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Event {
        /** 流水主键。 */
        public String id;
        /** 过账时间。 */
        public String eventTime;
        /** 流水动作。 */
        public String actionName;
        /** 变动数量。 */
        @JsonSerialize(converter = PlainQuantity.class)
        public BigDecimal delta;
        /** 变动后实存。 */
        @JsonSerialize(converter = PlainQuantity.class)
        public BigDecimal runningBalance;
    }

    /** 与 Excel 同口径，避免接口将零或极小数量转为科学计数法。 */
    public static final class PlainQuantity extends StdConverter<BigDecimal, String> {
        /** 始终输出精确十进制字符串，不补无效小数位。 */
        @Override
        public String convert(BigDecimal value) {
            return value.stripTrailingZeros().toPlainString();
        }
    }
}
