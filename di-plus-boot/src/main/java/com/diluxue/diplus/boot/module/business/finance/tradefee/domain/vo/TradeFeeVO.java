package com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 进出口财务单据。来源在服务中按原单和本单双重投影。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@FieldResource(value = "financeTradeFee", name = "进出口发票与费用申请",
        purpose = FieldResource.Purpose.OUTPUT, plain = {"id","version","extensions"})
public class TradeFeeVO implements PageDesignService.Row {
    /** 单据定位。 */
    @SerializeAsString
    public Long id;
    /** 当前并发版本。 */
    public Integer version;
    /** 已校验查看权的公司扩展。 */
    public Map<String,List<String>> extensions;
    /** 单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
    public String number;
    /** 业务类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = false, order = 2)
    public String kind;
    /** 状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 3)
    public String status;
    /** 出入库或车间检验来源。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出入库或车间检验来源", editable = false, order = 4)
    @SerializeAsString
    public Long sourceId;
    /** 来源单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单号", editable = false, order = 5)
    public String sourceNumber;
    /** 出库货品行。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库货品行", editable = false, order = 6)
    @SerializeAsString
    public Long sourceLineId;
    /** 合票行主键沿用单行权限。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceLineId")
    public List<String> sourceLineIds;
    /** 逐行重新核对仓库、来源及字段后提供明细。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceLineId")
    public List<Source> invoiceLines;
    /** 计价方式随业务类型展示，来源无权时也不能将分行票误作统一单价票。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    public Boolean itemized;
    /** 分行计价先整票复核所有来源、币种及金额权限，再按行控制事由。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceLineId")
    public List<Source> invoiceItems;
    /** 货品或批次。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品或批次", editable = false, order = 7)
    public String goods;
    /** 来源数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源数量", editable = false, order = 8)
    public BigDecimal quantity;
    /** 出库价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库价", editable = false, order = 9)
    public BigDecimal price;
    /** 申报价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报价", editable = true, order = 10)
    public BigDecimal declarePrice;
    /** 开票金额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票金额", editable = false, order = 11)
    public BigDecimal amount;
    /** 已核价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已核价", editable = false, order = 12)
    public Boolean verified;
    /** 费用项目。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用项目", editable = true, order = 13)
    @SerializeAsString
    public Long feeId;
    /** 费用名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用名称", editable = false, order = 14)
    public String feeName;
    /** 费用金额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用金额", editable = true, order = 15)
    public BigDecimal feeAmount;
    /** 凭证编号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证编号", editable = true, order = 16)
    public String voucher;
    /** 事由。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "事由", editable = true, order = 17)
    public String remark;
    /** 退回原因。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "退回原因", editable = true, order = 18)
    public String reason;
    /** 关联异常费用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联异常费用", editable = false, order = 19)
    @SerializeAsString
    public Long expenseId;
    /** 异常费用单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常费用单号", editable = false, order = 20)
    public String expenseNumber;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 21)
    public LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 22)
    public LocalDateTime updateTime;

    /** 凭据附件。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据附件", editable = true, order = 23)
    public List<FileVO> attachments;
    /** 船名航次或航班。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "船名航次或航班", editable = false, order = 24)
    public String voyage;
    /** 起运港。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起运港", editable = false, order = 25)
    @SerializeAsString
    public Long departurePortId;
    /** 起运港名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departurePortId")
    public String departurePortName;
    /** 到达港。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到达港", editable = false, order = 26)
    @SerializeAsString
    public Long arrivalPortId;
    /** 到达港名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "arrivalPortId")
    public String arrivalPortName;
    /** 本批体积。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本批体积", editable = false, order = 27)
    public BigDecimal volume;
    /** 总体积。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "总体积", editable = false, order = 28)
    public BigDecimal totalVolume;
    /** 分摊批号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊批号", editable = false, order = 29)
    public String allocationNumber;
    /** 分摊总额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊总额", editable = false, order = 30)
    public BigDecimal allocationTotal;

    /** 新增单据可填写字段，来源创建后冻结。 */
    @FieldResource(value = "financeTradeFeeCreate", name = "进出口发票与费用申请·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 业务类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = true, order = 2)
        public String kind;
        /** 出入库或车间检验来源。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出入库或车间检验来源", editable = true, order = 4)
        @SerializeAsString
        public Long sourceId;
        /** 出库货品行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库货品行", editable = true, order = 6)
        @SerializeAsString
        public Long sourceLineId;
        /** 申报价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申报价", editable = true, order = 10)
        public BigDecimal declarePrice;
        /** 费用项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用项目", editable = true, order = 13)
        @SerializeAsString
        public Long feeId;
        /** 费用金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用金额", editable = true, order = 15)
        public BigDecimal feeAmount;
        /** 凭证编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证编号", editable = true, order = 16)
        public String voucher;
        /** 事由。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "事由", editable = true, order = 17)
        public String remark;
        /** 凭据附件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据附件", editable = true, order = 23)
        public List<FileVO> attachments;
        /** 船名航次或航班。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "船名航次或航班", editable = true, order = 24)
        public String voyage;
        /** 起运港。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起运港", editable = true, order = 25)
        @SerializeAsString
        public Long departurePortId;
        /** 到达港。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到达港", editable = true, order = 26)
        @SerializeAsString
        public Long arrivalPortId;
        /** 本批体积。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本批体积", editable = true, order = 27)
        public BigDecimal volume;
    }

    /** 只读来源，版本用于转入时复核。 */
    public record Source(String sourceId, String sourceLineId, Integer sourceVersion, String sourceNumber,
                         String goods, BigDecimal quantity, BigDecimal price, String unit,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String customerId,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String customerName,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String currencyCode,
                         @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal declarePrice,
                         @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal amount,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String remark,
                         @JsonIgnore Long currencyId, @JsonIgnore String sourceDate) {
        /** 保持单行、统一价及进货批次的旧投影。 */
        public Source(String sourceId, String sourceLineId, Integer sourceVersion, String sourceNumber,
                      String goods, BigDecimal quantity, BigDecimal price, String unit) {
            this(sourceId, sourceLineId, sourceVersion, sourceNumber, goods, quantity, price, unit,
                    null, null, null, null, null, null, null, null);
        }
    }

    /** 操作时间与脱敏摘要。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
