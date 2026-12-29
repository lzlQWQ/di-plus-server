package com.diluxue.diplus.boot.module.business.finance.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 财务台账导出仅使用已授权投影，不携带原单主键或往来对象主键。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "financeLedger", purpose = FieldResource.Purpose.EXPORT)
public class FinanceLedgerExcelVO {
    /** 往来方向。 */
    @ExcelProperty("往来方向")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String payable;

    /** 往来类型。 */
    @ExcelProperty("往来类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String partnerType;

    /** 往来单位。 */
    @ExcelProperty("往来单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String partnerName;

    /** 币种。 */
    @ExcelProperty("币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String currencyCode;

    /** 季度。 */
    @ExcelProperty("季度")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String quarter;

    /** 来源类型。 */
    @ExcelProperty("来源类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String kind;

    /** 财务单号。 */
    @ExcelProperty("财务单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String number;

    /** 业务日期。 */
    @ExcelProperty("业务日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String date;

    /** 记账动作。 */
    @ExcelProperty("记账动作")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String eventType;

    /** 记账时间。 */
    @ExcelProperty("记账时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String entryTime;

    /** 期初余额。 */
    @ExcelProperty("期初余额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String opening;

    /** 增加额。 */
    @ExcelProperty("增加额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String increase;

    /** 减少额。 */
    @ExcelProperty("减少额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String decrease;

    /** 发生净额。 */
    @ExcelProperty("发生净额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String net;

    /** 期末余额。 */
    @ExcelProperty("期末余额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String closing;

    /** 本币期初余额。 */
    @ExcelProperty("本币期初余额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String baseOpening;

    /** 本币增加额。 */
    @ExcelProperty("本币增加额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String baseIncrease;

    /** 本币减少额。 */
    @ExcelProperty("本币减少额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String baseDecrease;

    /** 本币发生净额。 */
    @ExcelProperty("本币发生净额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String baseNet;

    /** 本币期末余额。 */
    @ExcelProperty("本币期末余额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String baseClosing;

    /** 流水笔数。 */
    @ExcelProperty("流水笔数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String entries;

    /** 过账季节。 */
    @ExcelProperty("过账季节")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String season;

    /** 已结抵扣额。 */
    @ExcelProperty("已结抵扣额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String settledAmount;

    /** 指定时点或当前的未结额。 */
    @ExcelProperty("未结额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String unsettledAmount;


    /** 读取授权列 -> 按统一中文口径写入报表，原始精度不经过浮点转换。 */
    public static FinanceLedgerExcelVO from(FinanceLedgerVO row) {
        // 同一张报表只转换一次已裁剪的投影，动态列另交工作簿处理。
        var sheet = new FinanceLedgerExcelVO();
        // 输出往来方向。
        sheet.payable = text("payable", row.getPayable());
        // 输出往来类型。
        sheet.partnerType = text("partnerType", row.getPartnerType());
        // 输出往来单位。
        sheet.partnerName = text("partnerName", row.getPartnerName());
        // 输出币种。
        sheet.currencyCode = text("currencyCode", row.getCurrencyCode());
        // 输出季度。
        sheet.quarter = text("quarter", row.getQuarter());
        // 输出来源类型。
        sheet.kind = text("kind", row.getKind());
        // 输出财务单号。
        sheet.number = text("number", row.getNumber());
        // 输出业务日期。
        sheet.date = text("date", row.getDate());
        // 输出记账动作。
        sheet.eventType = text("eventType", row.getEventType());
        // 输出记账时间。
        sheet.entryTime = text("entryTime", row.getEntryTime());
        // 输出期初余额。
        sheet.opening = text("opening", row.getOpening());
        // 输出增加额。
        sheet.increase = text("increase", row.getIncrease());
        // 输出减少额。
        sheet.decrease = text("decrease", row.getDecrease());
        // 输出发生净额。
        sheet.net = text("net", row.getNet());
        // 输出期末余额。
        sheet.closing = text("closing", row.getClosing());
        // 输出本币期初余额。
        sheet.baseOpening = text("baseOpening", row.getBaseOpening());
        // 输出本币增加额。
        sheet.baseIncrease = text("baseIncrease", row.getBaseIncrease());
        // 输出本币减少额。
        sheet.baseDecrease = text("baseDecrease", row.getBaseDecrease());
        // 输出本币发生净额。
        sheet.baseNet = text("baseNet", row.getBaseNet());
        // 输出本币期末余额。
        sheet.baseClosing = text("baseClosing", row.getBaseClosing());
        // 输出流水笔数。
        sheet.entries = text("entries", row.getEntries());
        // 输出过账季节。
        sheet.season = text("season", row.getSeason());
        // 输出已结抵扣额。
        sheet.settledAmount = text("settledAmount", row.getSettledAmount());
        // 输出指定时点或当前的未结额。
        sheet.unsettledAmount = text("unsettledAmount", row.getUnsettledAmount());
        return sheet;
    }

    /** 过滤空值 -> 翻译原单枚举和方向 -> 对日期、金额与表头查询共用同一显示值。 */
    public static String text(String key, Object value) {
        if (value == null) return null;
        // 去除金额尾零，同时保留所有非零有效位。
        if (value instanceof BigDecimal amount) return amount.stripTrailingZeros().toPlainString();
        // 枚举均为服务端原单或流水取值，不解析客户端传入的显示文案。
        return switch (key) {
            case "payable" -> Boolean.TRUE.equals(value) ? "应付" : "应收";
            case "partnerType" -> FinanceKind.Partner.valueOf(value.toString()).title;
            case "kind" -> FinanceKind.valueOf(value.toString()).title;
            case "eventType" -> FinanceKind.Status.REVERSED.name().equals(value) ? "冲销" : "过账";
            case "entryTime" -> DateUtil.format((LocalDateTime) value, DateFormatterEnum.YMD_HMS);
            default -> value.toString();
        };
    }
}
