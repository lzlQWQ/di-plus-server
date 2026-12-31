package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import lombok.Data;

/** 采购单明细，按字段授权输出。 */
@Data
@FieldResource(value = "fabricPurchaseLine", purpose = FieldResource.Purpose.OUTPUT, name = "采购单明细")
public class OrderLineVO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 补料申购来源仅在引入明细时指定，保存后锁定。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超裁来源", editable = true, order = 212)
    @SerializeAsString
    private Long cuttingPlanId;

    /** 选中的裁剪计划版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cuttingPlanId")
    private Integer cuttingPlanVersion;

    /** 经来源权限核准的裁剪计划号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cuttingPlanId")
    private String cuttingPlanNo;

    /** 仅申购单使用，关联档案不可见时同时隐藏主键和名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建议供应商", editable = true, order = 211)
    @SerializeAsString
    private Long suggestedSupplierId;

    /** 供应商有效可见名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "suggestedSupplierId")
    private String suggestedSupplierName;

    /** 各生产明细分摊量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求分摊", editable = false, order = 208)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private com.diluxue.diplus.boot.module.business.order.domain.entity.DemandShares demandShares;

    /** 来源申购行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申购来源", editable = true, order = 205)
    @SerializeAsString
    private Long requisitionLineId;

    /** 来源原料行，与加工单号共用查看权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料加工来源", editable = false, order = 209)
    @SerializeAsString
    private Long processingLineId;

    /** 已复核加工单范围和单号权限的展示值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processingLineId")
    private String processingNo;

    /** 申购单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申购单号", editable = false, order = 206)
    private String requisitionNo;

    /** 含已保存采购草稿。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已转采购量", editable = false, order = 207)
    private BigDecimal purchasedQuantity;

    /** 仅显示是否结案，隐藏关联采购主键。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申购余料已结案", editable = false, order = 208)
    private Boolean requisitionClosed;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已收货", editable = false, order = 215)
    private BigDecimal receivedQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未收在途", editable = false, order = 216)
    private BigDecimal transitQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格数量", editable = false, order = 217)
    private BigDecimal qualifiedQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已入库", editable = false, order = 218)
    private BigDecimal stockInQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不良退货", editable = false, order = 219)
    private BigDecimal rejectedReturnQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库后退货", editable = false, order = 220)
    private BigDecimal returnedQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已排产", editable = false, order = 221)
    private BigDecimal scheduledQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格报工", editable = false, order = 222)
    private BigDecimal finishedQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已外发", editable = false, order = 223)
    private BigDecimal outsourcedQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验收合格", editable = false, order = 224)
    private BigDecimal acceptedQty;


    /** 成衣色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣色号", editable = true, order = 180)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String orderColorCode;

    /** 成衣颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣颜色", editable = true, order = 181)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String orderColor;

    /** 成衣尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣尺码", editable = true, order = 182)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String orderSize;

    /** 订单数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单数", editable = true, order = 183)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal orderQty;

    /** 单耗。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = true, order = 184)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal singleQty;

    /** 计划采购量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划采购量", editable = false, order = 185)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal plannedQty;

    /** 用量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用量单位", editable = true, order = 186)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String usageUnit;

    /** 季节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季节", editable = true, order = 187)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String lineSeason;

    /** 波段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "波段", editable = true, order = 188)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String lineWave;

    /** 供应商颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商颜色", editable = true, order = 189)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String supplierColor;

    /** 用途。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = true, order = 190)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String purpose;

    /** 起订量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起订量", editable = true, order = 191)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal minQty;

    /** 价格类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格类型", editable = true, order = 192)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String priceType;

    /** 物料来源。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料来源", editable = true, order = 193)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String mateSource;

    /** 仅用于单据关联，随生产单号权限过滤。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long sourceOrderId;

    /** 取用时的生产订单版本，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer sourceOrderVersion;

    /** 来源生产订单用料行，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long sourceBomId;

    /** 本行引用的生产明细主键，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> sourceLineIds;
    /** 申请 PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请 PO", editable = false, order = 141)
    private String requestedPo;

    /** 申请件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请件数", editable = false, order = 142)
    private BigDecimal requestedQuantity;



    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 物料或款号。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料或款号", editable = true, order = 1)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long itemId;

    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 2)
    private String spec;

    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 3)
    private String color;

    /** 尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 4)
    private String sizeName;

    /** 生产单原行选择的规格，不以当前款色码推断。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单规格", editable = true, order = 213)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long skuId;

    /** 当时选用版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skuId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer skuVersion;

    /** 当时条码，须另有条码来源列与范围权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skuId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String skuBarcode;

    /** 来源销售规格的当前已审条码，须同时核验销售行与产品范围。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skuId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String salesSkuBarcode;

    /** 仅授权核对时返回，有权但未选用为 false，不可见则不返回。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skuId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean skuRecorded;

    /** 单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = true, order = 5)
    private String unitName;

    /** 数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 6)
    private BigDecimal quantity;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 7)
    private BigDecimal price;

    /** 匹数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "匹数", editable = true, order = 8)
    private Integer rolls;

    /** 明细交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细交期", editable = true, order = 9)
    private LocalDate dueDate;

    /** 明细备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 10)
    private String note;

    /** 档案编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "档案编码", editable = false, order = 11)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String itemCode;

    /** 档案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "档案名称", editable = false, order = 12)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String itemName;

    /** 金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 13)
    private BigDecimal amount;

    /** 色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色号", editable = true, order = 60)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String colorCode;

    /** 供应商色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商色号", editable = true, order = 61)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String supplierColorCode;

    /** 供应商料号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商料号", editable = true, order = 62)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String supplierItemCode;

    /** 批号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批号", editable = true, order = 63)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String batchNo;

    /** 克重。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "克重", editable = true, order = 64)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal weight;

    /** 幅宽。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "幅宽", editable = true, order = 65)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal width;

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 66)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal lossRate;

    /** 超交比例（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超交比例（%）", editable = true, order = 67)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal overRate;

    /** 供应商单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商单位", editable = true, order = 68)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String supplierUnit;

    /** 换算率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "换算率", editable = true, order = 69)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal unitRate;

    /** 供应商数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商数量", editable = true, order = 70)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal supplierQty;

    /** 供应商单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商单价", editable = true, order = 71)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal supplierPrice;

    /** 计划交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划交期", editable = true, order = 72)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate plannedDueDate;

    /** 使用部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "使用部位", editable = true, order = 73)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String part;

    /** 纸筒。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸筒", editable = true, order = 74)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal paperWeight;

    /** 空差。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "空差", editable = true, order = 75)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal tareWeight;

    /** 整布重量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "整布重量", editable = true, order = 76)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal rollWeight;

    /** 每公斤米数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每公斤米数", editable = true, order = 77)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal metersPerKg;

    /** 净价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净价", editable = true, order = 78)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal netPrice;

    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单号", editable = true, order = 79)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String productionNo;

    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 80)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String styleCode;

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 81)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String po;

    /** 客户色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户色号", editable = true, order = 82)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String customerColorCode;

    /** 客户颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户颜色", editable = true, order = 83)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String customerColor;

    /** 生产订单英文颜色，只在本单内使用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文颜色", editable = true, order = 143)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String colorNameEn;

    /** 国家地区。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 84)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String countryName;

    /** 装运港。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "装运港", editable = true, order = 85)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String loadPort;

    /** 目的港。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目的港", editable = true, order = 86)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String arrivalPort;

    /** 运输方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 87)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String transportName;

    /** 原交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原交期", editable = true, order = 88)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate originalDueDate;

    /** 工厂交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工厂交期", editable = true, order = 89)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDate factoryDueDate;

    /** 渠道。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "渠道", editable = true, order = 90)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String channel;

    /** 正唛。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正唛", editable = true, order = 91)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String mainMark;

    /** 侧唛。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "侧唛", editable = true, order = 92)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String sideMark;

    /** 成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成本价", editable = true, order = 93)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal costPrice;

    /** 加工单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工单价", editable = true, order = 94)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal processingPrice;

    /** 报关单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关单价", editable = true, order = 95)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal customsPrice;

    /** 配比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比", editable = true, order = 96)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal ratio;

    /** 配比数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比数量", editable = true, order = 97)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer ratioQty;

    /** 新建、复制及导入的独立写权限。 */
    @FieldResource(value = "fabricPurchaseLineCreate", name = "采购单明细·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超裁来源", editable = true, order = 212)
        private Boolean cuttingPlanId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建议供应商", editable = true, order = 211)
        private Boolean suggestedSupplierId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申购来源", editable = true, order = 205)
        private Boolean requisitionLineId;

        /** 物料加工转采购仅允许新增时指定。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料加工来源", editable = true, order = 209)
        private Boolean processingLineId;


        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣色号", editable = true, order = 180)
        private Boolean orderColorCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣颜色", editable = true, order = 181)
        private Boolean orderColor;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣尺码", editable = true, order = 182)
        private Boolean orderSize;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单数", editable = true, order = 183)
        private Boolean orderQty;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = true, order = 184)
        private Boolean singleQty;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用量单位", editable = true, order = 186)
        private Boolean usageUnit;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季节", editable = true, order = 187)
        private Boolean lineSeason;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "波段", editable = true, order = 188)
        private Boolean lineWave;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商颜色", editable = true, order = 189)
        private Boolean supplierColor;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = true, order = 190)
        private Boolean purpose;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起订量", editable = true, order = 191)
        private Boolean minQty;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格类型", editable = true, order = 192)
        private Boolean priceType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料来源", editable = true, order = 193)
        private Boolean mateSource;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料或款号", editable = true, order = 1)
        private Boolean itemId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 2)
        private Boolean spec;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 3)
        private Boolean color;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 4)
        private Boolean sizeName;

        /** 仅生产明细新增权限可填写订单规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单规格", editable = true, order = 213)
        private Boolean skuId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = true, order = 5)
        private Boolean unitName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 6)
        private Boolean quantity;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 7)
        private Boolean price;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "匹数", editable = true, order = 8)
        private Boolean rolls;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细交期", editable = true, order = 9)
        private Boolean dueDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 10)
        private Boolean note;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色号", editable = true, order = 60)
        private Boolean colorCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商色号", editable = true, order = 61)
        private Boolean supplierColorCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商料号", editable = true, order = 62)
        private Boolean supplierItemCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批号", editable = true, order = 63)
        private Boolean batchNo;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "克重", editable = true, order = 64)
        private Boolean weight;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "幅宽", editable = true, order = 65)
        private Boolean width;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 66)
        private Boolean lossRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超交比例（%）", editable = true, order = 67)
        private Boolean overRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商单位", editable = true, order = 68)
        private Boolean supplierUnit;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "换算率", editable = true, order = 69)
        private Boolean unitRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商数量", editable = true, order = 70)
        private Boolean supplierQty;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商单价", editable = true, order = 71)
        private Boolean supplierPrice;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划交期", editable = true, order = 72)
        private Boolean plannedDueDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "使用部位", editable = true, order = 73)
        private Boolean part;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸筒", editable = true, order = 74)
        private Boolean paperWeight;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "空差", editable = true, order = 75)
        private Boolean tareWeight;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "整布重量", editable = true, order = 76)
        private Boolean rollWeight;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每公斤米数", editable = true, order = 77)
        private Boolean metersPerKg;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净价", editable = true, order = 78)
        private Boolean netPrice;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单号", editable = true, order = 79)
        private Boolean productionNo;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 80)
        private Boolean styleCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 81)
        private Boolean po;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户色号", editable = true, order = 82)
        private Boolean customerColorCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户颜色", editable = true, order = 83)
        private Boolean customerColor;

        /** 生产配码新增时独立校验英文颜色填写权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文颜色", editable = true, order = 143)
        private Boolean colorNameEn;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 84)
        private Boolean countryName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "装运港", editable = true, order = 85)
        private Boolean loadPort;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目的港", editable = true, order = 86)
        private Boolean arrivalPort;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 87)
        private Boolean transportName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原交期", editable = true, order = 88)
        private Boolean originalDueDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工厂交期", editable = true, order = 89)
        private Boolean factoryDueDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "渠道", editable = true, order = 90)
        private Boolean channel;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正唛", editable = true, order = 91)
        private Boolean mainMark;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "侧唛", editable = true, order = 92)
        private Boolean sideMark;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成本价", editable = true, order = 93)
        private Boolean costPrice;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工单价", editable = true, order = 94)
        private Boolean processingPrice;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关单价", editable = true, order = 95)
        private Boolean customsPrice;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比", editable = true, order = 96)
        private Boolean ratio;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配比数量", editable = true, order = 97)
        private Boolean ratioQty;
    }
}
