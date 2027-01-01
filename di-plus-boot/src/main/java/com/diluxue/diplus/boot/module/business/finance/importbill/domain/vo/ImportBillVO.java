package com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 单头、独占报关行与装箱行分别登记查看、修改和新增填写权限。
 * @author DiPlus
 * @since 2026/12/31
 */
@Getter
@Setter
@FieldResource(value = "financeImportBill", name = "进口单", purpose = FieldResource.Purpose.OUTPUT,
        plain = {"id", "version", "extensions"})
public class ImportBillVO implements PageDesignService.Row {
    /** 单据定位。 */
    @SerializeAsString
    public Long id;
    /** 当前版本。 */
    public Integer version;
    /** 已授权的页面扩展。 */
    public Map<String,List<String>> extensions;
    /** 仅在有权查看原港口时返回名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departurePortId")
    public String departurePortName;
    /** 到达港名称随港口权限显示。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "arrivalPortId")
    public String arrivalPortName;
    /** 进口单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "进口单号", editable = false, order = 1)
    public String number;
    /** 状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
    public String status;
    /** 填单日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "填单日期", editable = true, order = 3)
    public LocalDate billDate;
    /** 船名航次或航班。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "船名航次或航班", editable = true, order = 4)
    public String voyage;
    /** 起运港。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起运港", editable = true, order = 5)
    @SerializeAsString
    public Long departurePortId;
    /** 到达港。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到达港", editable = true, order = 6)
    @SerializeAsString
    public Long arrivalPortId;
    /** 预计离港。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计离港", editable = true, order = 7)
    public LocalDate etd;
    /** 预计抵港。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计抵港", editable = true, order = 8)
    public LocalDate eta;
    /** 报关单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关单号", editable = true, order = 9)
    public String customsNumber;
    /** 报关日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关日期", editable = true, order = 10)
    public LocalDate declarationDate;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
    public String remark;
    /** 进口明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "进口明细", editable = true, order = 12)
    public List<Line> lines;
    /** 关联进口费用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联进口费用", editable = false, order = 13)
    public List<Fee> fees;
    /** 审核时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 14)
    public LocalDateTime approvedTime;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    public LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 16)
    public LocalDateTime updateTime;

    /** 进口单的新增授权目录。 */
    @FieldResource(value = "financeImportBillCreate", name = "进口单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 填单日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "填单日期", editable = true, order = 3)
        public LocalDate billDate;
        /** 船名航次或航班。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "船名航次或航班", editable = true, order = 4)
        public String voyage;
        /** 起运港。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起运港", editable = true, order = 5)
        @SerializeAsString
        public Long departurePortId;
        /** 到达港。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到达港", editable = true, order = 6)
        @SerializeAsString
        public Long arrivalPortId;
        /** 预计离港。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计离港", editable = true, order = 7)
        public LocalDate etd;
        /** 预计抵港。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计抵港", editable = true, order = 8)
        public LocalDate eta;
        /** 报关单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关单号", editable = true, order = 9)
        public String customsNumber;
        /** 报关日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关日期", editable = true, order = 10)
        public LocalDate declarationDate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
        public String remark;
        /** 进口明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "进口明细", editable = true, order = 12)
        public List<Line> lines;
    }

    /** 进口报关行。 */
    @FieldResource(value = "financeImportBillLine", name = "进口报关行", purpose = FieldResource.Purpose.OUTPUT)
    public static class Line {
        /** 仅随可查的原单返回，用于锁后复核。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceId")
        public Integer sourceVersion;
        /** 采购入库来源。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购入库来源", editable = true, order = 1)
        @SerializeAsString
        public Long sourceId;
        /** 入库单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库单号", editable = false, order = 2)
        public String sourceNumber;
        /** 入库批次。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库批次", editable = false, order = 3)
        public String sourceBatch;
        /** 入库数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库数量", editable = false, order = 4)
        public BigDecimal sourceQty;
        /** 海关编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "海关编码", editable = true, order = 5)
        public String customsCode;
        /** 报关品名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关品名", editable = true, order = 6)
        public String customsName;
        /** 申报单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报单位", editable = true, order = 7)
        public String reportUnit;
        /** 申报数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报数量", editable = true, order = 8)
        public BigDecimal declareQty;
        /** 申报币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报币种", editable = true, order = 9)
        public String declareCurrency;
        /** 申报价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报价", editable = true, order = 10)
        public BigDecimal declarePrice;
        /** 申报金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报金额", editable = false, order = 11)
        public BigDecimal declareAmount;
        /** 装箱明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "装箱明细", editable = true, order = 12)
        public List<Packing> packing;
    }

    /** 进口报关行的新增授权目录。 */
    @FieldResource(value = "financeImportBillLineCreate", name = "进口报关行·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class LineCreate {
        /** 采购入库来源。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购入库来源", editable = true, order = 1)
        @SerializeAsString
        public Long sourceId;
        /** 海关编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "海关编码", editable = true, order = 5)
        public String customsCode;
        /** 报关品名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关品名", editable = true, order = 6)
        public String customsName;
        /** 申报单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报单位", editable = true, order = 7)
        public String reportUnit;
        /** 申报数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报数量", editable = true, order = 8)
        public BigDecimal declareQty;
        /** 申报币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报币种", editable = true, order = 9)
        public String declareCurrency;
        /** 申报价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报价", editable = true, order = 10)
        public BigDecimal declarePrice;
        /** 装箱明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "装箱明细", editable = true, order = 12)
        public List<Packing> packing;
    }

    /** 进口装箱行。 */
    @FieldResource(value = "financeImportBillPacking", name = "进口装箱行", purpose = FieldResource.Purpose.OUTPUT)
    public static class Packing {
        /** 集装箱号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "集装箱号", editable = true, order = 1)
        public String containerNo;
        /** 提单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提单号", editable = true, order = 2)
        public String blNo;
        /** 箱数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱数", editable = true, order = 3)
        public Integer boxQty;
        /** 体积（立方米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "体积（立方米）", editable = true, order = 4)
        public BigDecimal volume;
        /** 毛重（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "毛重（千克）", editable = true, order = 5)
        public BigDecimal grossWeight;
        /** 净重（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净重（千克）", editable = true, order = 6)
        public BigDecimal netWeight;
    }

    /** 进口装箱行的新增授权目录。 */
    @FieldResource(value = "financeImportBillPackingCreate", name = "进口装箱行·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PackingCreate {
        /** 集装箱号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "集装箱号", editable = true, order = 1)
        public String containerNo;
        /** 提单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提单号", editable = true, order = 2)
        public String blNo;
        /** 箱数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱数", editable = true, order = 3)
        public Integer boxQty;
        /** 体积（立方米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "体积（立方米）", editable = true, order = 4)
        public BigDecimal volume;
        /** 毛重（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "毛重（千克）", editable = true, order = 5)
        public BigDecimal grossWeight;
        /** 净重（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净重（千克）", editable = true, order = 6)
        public BigDecimal netWeight;
    }

    /** 原单可见的采购入库批次。 */
    public record Source(String sourceId, Integer sourceVersion, String sourceNumber, String sourceBatch, BigDecimal sourceQty) {}

    /** 实际已授权费用记录，不输出金额、费用类别或外部收付资料。 */
    public record Fee(String id, String number, String status) {}

    /** 已授权费用反查进口单，仅返回定位与单号。 */
    public record Origin(String id, String number) {}

    /** 操作历史只展示时间与动作。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
