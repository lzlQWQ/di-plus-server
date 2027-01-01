package com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;

/**
 * 按做板归属授权的来料单据。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "stockIncoming", name = "客供来料加工", purpose = FieldResource.Purpose.OUTPUT)
public class IncomingVO implements PageDesignService.Row {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 20)
    private String number;
    /** 单据类别，见 {@link IncomingKind}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据类别", editable = false, order = 30)
    private IncomingKind kind;
    /** 状态，见 {@link IncomingStatus}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 40)
    private IncomingStatus status;
    /** 做板单主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "做板单主键", editable = false, order = 50)
    private Long boardId;
    /** 板号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "板号", editable = false, order = 60)
    private String boardNumber;
    /** 来源单据。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = false, order = 70)
    private Long sourceId;
    /** 来源单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单号", editable = false, order = 80)
    private String sourceNumber;
    /** 客户。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 90)
    private Long customerId;
    /** 客户名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户名称", editable = false, order = 100)
    private String customerName;
    /** 保管仓库。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "保管仓库", editable = true, order = 110)
    private Long warehouseId;
    /** 仓库名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库名称", editable = false, order = 120)
    private String warehouseName;
    /** 本厂外发工序。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本厂外发工序", editable = true, order = 130)
    private Long processId;
    /** 本厂工序名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本厂工序名称", editable = false, order = 140)
    private String processName;
    /** 本单有序工序主键。原档缺权时整组隐藏，避免泄露选用数量。 */
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来料加工工序", editable = true, order = 141)
    private List<Long> incomingProcessIds;
    /** 来料档案授权投影，只按已核验的本单工序键返回原标签。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "incomingProcessIds")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, String> incomingProcessLabels;
    /** 业务日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 150)
    private LocalDate date;
    /** 客户款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户款号", editable = true, order = 160)
    private String customerItem;
    /** 单位。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = true, order = 170)
    private String unit;
    /** 合同号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同号", editable = true, order = 180)
    private String contractNo;
    /** 工艺说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明", editable = true, order = 190)
    private String processRemark;
    /** 部位。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 200)
    private String part;
    /** 色号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色号", editable = true, order = 210)
    private String colorCode;
    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 220)
    private String sizeCode;
    /** 收货条码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货条码", editable = true, order = 230)
    private String barcode;
    /** 单据数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据数量", editable = true, order = 240)
    private BigDecimal quantity;
    /** 加工单价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工单价", editable = true, order = 250)
    private BigDecimal price;
    /** 加工金额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工金额", editable = false, order = 260)
    private BigDecimal amount;
    /** 已占用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已占用", editable = false, order = 270)
    private BigDecimal reserved;
    /** 已执行。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已执行", editable = false, order = 280)
    private BigDecimal used;
    /** 剩余可转。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "剩余可转", editable = false, order = 290)
    private BigDecimal available;
    /** 退货占用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "退货占用", editable = false, order = 300)
    private BigDecimal returnReserved;
    /** 已退货。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已退货", editable = false, order = 310)
    private BigDecimal returned;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 320)
    private String remark;
    /** 乐观锁版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
    private LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 350)
    private LocalDateTime updateTime;
    /** 自定义字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
    /** 已过账的收货，冲销反向扣回。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本板实收", order = 360)
    private BigDecimal totalReceipt;
    /** 已过账发货总量，保留退货前的实际发货记录。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本板累计发货", order = 370)
    private BigDecimal totalShipment;
    /** 退货累积，冲销反向扣回。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本板累计退货", order = 380)
    private BigDecimal totalReturn;
    /** 客供保管量，不计草稿。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本板在库", order = 390)
    private BigDecimal stockBalance;
    /** 正向结算加负向抵扣后的余额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本板净结算额", order = 400)
    private BigDecimal settledFee;

    /** 新建和转单共用独立填写权。 */
    @FieldResource(value = "stockIncomingCreate", name = "客供来料加工·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 客户。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 10)
        private Long customerId;
        /** 保管仓库。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "保管仓库", editable = true, order = 20)
        private Long warehouseId;
        /** 本厂外发工序。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本厂外发工序", editable = true, order = 30)
        private Long processId;
        /** 做板与直接收货的来料专用工序新增填写权。 */
        @SerializeElementsAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来料加工工序", editable = true, order = 31)
        private List<Long> incomingProcessIds;
        /** 客户款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户款号", editable = true, order = 40)
        private String customerItem;
        /** 单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = true, order = 50)
        private String unit;
        /** 合同号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同号", editable = true, order = 60)
        private String contractNo;
        /** 工艺说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明", editable = true, order = 70)
        private String processRemark;
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 80)
        private String part;
        /** 加工单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工单价", editable = true, order = 90)
        private BigDecimal price;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 100)
        private LocalDate date;
        /** 单据数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据数量", editable = true, order = 110)
        private BigDecimal quantity;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 120)
        private String remark;
        /** 收货条码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货条码", editable = true, order = 130)
        private String barcode;
        /** 色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色号", editable = true, order = 140)
        private String colorCode;
        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 150)
        private String sizeCode;
        /** 来源单据。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 160)
        private Long sourceId;
    }
}
