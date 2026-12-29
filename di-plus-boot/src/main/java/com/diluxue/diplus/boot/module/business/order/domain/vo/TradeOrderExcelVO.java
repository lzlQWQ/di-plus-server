package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 业务单据导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "fabricPurchase", purpose = FieldResource.Purpose.EXPORT)
public class TradeOrderExcelVO {

    /** 单据编号。 */
    @ExcelProperty("单据编号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderNo")
    private String orderNo;

    /** 申购单类型按业务名称展示。 */
    @ExcelProperty("申购类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "requestType")
    private String requestType;

    @ExcelProperty("单据状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;

    /** 采购复审时间，随采购审批展示。 */
    @ExcelProperty("采购复审时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "recheckedAt")
    private String recheckedAt;

    /** 工厂财审时间，随采购审批展示。 */
    @ExcelProperty("工厂财审时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryFinancedAt")
    private String factoryFinancedAt;

    @ExcelProperty("开单日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderDate")
    private String orderDate;

    @ExcelProperty("交货日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryDate")
    private String deliveryDate;

    @ExcelProperty("供应商或客户")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "partyId")
    private String partyName;

    @ExcelProperty("公司")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "companyId")
    private String companyName;

    @ExcelProperty("经办人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ownerId")
    private String ownerName;

    @ExcelProperty("币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    @ExcelProperty("汇率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "exchangeRate")
    private String exchangeRate;

    @ExcelProperty("联系人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "contactName")
    private String contactName;

    @ExcelProperty("联系电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "phone")
    private String phone;

    @ExcelProperty("仓库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouse")
    private String warehouse;

    @ExcelProperty("外部单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "externalNo")
    private String externalNo;

    @ExcelProperty("业务类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderType")
    private String orderType;

    @ExcelProperty("送货地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryAddressId")
    private String deliveryAddressName;

    @ExcelProperty("收货地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryAddress")
    private String deliveryAddress;

    @ExcelProperty("运输方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transportId")
    private String transportName;

    @ExcelProperty("送货公司")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryCompanyId")
    private String deliveryCompanyName;

    @ExcelProperty("供应商地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierAddressId")
    private String supplierAddressName;

    @ExcelProperty("付款方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payType")
    private String payType;

    @ExcelProperty("本方银行账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankAccountId")
    private String bankAccountName;

    @ExcelProperty("采购合同抬头")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "contractTitleId")
    private String contractTitleName;

    @ExcelProperty("合同条款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantId")
    private String covenantName;

    @ExcelProperty("条款正文")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "terms")
    private String terms;

    @ExcelProperty("税率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "taxRate")
    private String taxRate;

    @ExcelProperty("指定加工厂")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryId")
    private String factoryName;

    @ExcelProperty("品牌")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandId")
    private String brandName;

    @ExcelProperty("执行标准")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "standardId")
    private String standardName;

    @ExcelProperty("客户款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerStyle")
    private String customerStyle;

    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    @ExcelProperty("拒绝原因")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reason")
    private String reason;

    @ExcelProperty("总数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "totalQty")
    private String totalQty;

    @ExcelProperty("总金额")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "totalAmount")
    private String totalAmount;

    @ExcelProperty("本币金额")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "localAmount")
    private String localAmount;

    @ExcelProperty("审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedAt")
    private String approvedAt;

    @ExcelProperty("财审时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "financeAt")
    private String financeAt;

    @ExcelProperty("规格")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "spec", resource = "fabricPurchaseLine")
    private String spec;

    @ExcelProperty("颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "color", resource = "fabricPurchaseLine")
    private String color;

    @ExcelProperty("尺码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizeName", resource = "fabricPurchaseLine")
    private String sizeName;

    @ExcelProperty("单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unitName", resource = "fabricPurchaseLine")
    private String unitName;

    @ExcelProperty("数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quantity", resource = "fabricPurchaseLine")
    private String quantity;

    @ExcelProperty("单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "price", resource = "fabricPurchaseLine")
    private String price;

    @ExcelProperty("匹数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "rolls", resource = "fabricPurchaseLine")
    private String rolls;

    @ExcelProperty("明细交期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "dueDate", resource = "fabricPurchaseLine")
    private String dueDate;

    @ExcelProperty("明细备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "note", resource = "fabricPurchaseLine")
    private String note;

    @ExcelProperty("档案编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemCode", resource = "fabricPurchaseLine")
    private String itemCode;

    @ExcelProperty("档案名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemName", resource = "fabricPurchaseLine")
    private String itemName;

    @ExcelProperty("金额")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "amount", resource = "fabricPurchaseLine")
    private String amount;

    @ExcelProperty("审核人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedBy")
    private String approvedByName;

    @ExcelProperty("财审人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "financeBy")
    private String financeByName;

    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private String updateTime;

    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private String createTime;

    @ExcelProperty("PO")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "po", resource = "fabricPurchaseLine")
    private String po;

    @ExcelProperty("客户色号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerColorCode", resource = "fabricPurchaseLine")
    private String customerColorCode;

    @ExcelProperty("客户颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerColor", resource = "fabricPurchaseLine")
    private String customerColor;

    /** 仅在生产单明细导出时按英文颜色查看权展示。 */
    @ExcelProperty("英文颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorNameEn", resource = "fabricPurchaseLine")
    private String colorNameEn;

    @ExcelProperty("色号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorCode", resource = "fabricPurchaseLine")
    private String colorCode;

    @ExcelProperty("国家地区")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryName", resource = "fabricPurchaseLine")
    private String countryName;

    @ExcelProperty("装运港")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "loadPort", resource = "fabricPurchaseLine")
    private String loadPort;

    @ExcelProperty("目的港")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "arrivalPort", resource = "fabricPurchaseLine")
    private String arrivalPort;

    @ExcelProperty("明细运输方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transportName", resource = "fabricPurchaseLine")
    private String lineTransportName;

    @ExcelProperty("原交期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "originalDueDate", resource = "fabricPurchaseLine")
    private String originalDueDate;

    @ExcelProperty("工厂交期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryDueDate", resource = "fabricPurchaseLine")
    private String factoryDueDate;

    @ExcelProperty("渠道")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "channel", resource = "fabricPurchaseLine")
    private String channel;

    @ExcelProperty("正唛")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mainMark", resource = "fabricPurchaseLine")
    private String mainMark;

    @ExcelProperty("侧唛")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sideMark", resource = "fabricPurchaseLine")
    private String sideMark;

    @ExcelProperty("成本价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "costPrice", resource = "fabricPurchaseLine")
    private String costPrice;

    @ExcelProperty("加工单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processingPrice", resource = "fabricPurchaseLine")
    private String processingPrice;

    @ExcelProperty("报关单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customsPrice", resource = "fabricPurchaseLine")
    private String customsPrice;

    @ExcelProperty("配比")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ratio", resource = "fabricPurchaseLine")
    private String ratio;

    @ExcelProperty("配比数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ratioQty", resource = "fabricPurchaseLine")
    private String ratioQty;

    @ExcelProperty("供应商色号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierColorCode", resource = "fabricPurchaseLine")
    private String supplierColorCode;

    @ExcelProperty("供应商料号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierItemCode", resource = "fabricPurchaseLine")
    private String supplierItemCode;

    @ExcelProperty("批号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "batchNo", resource = "fabricPurchaseLine")
    private String batchNo;

    @ExcelProperty("克重")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "weight", resource = "fabricPurchaseLine")
    private String weight;

    @ExcelProperty("幅宽")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "width", resource = "fabricPurchaseLine")
    private String width;

    @ExcelProperty("损耗率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lossRate", resource = "fabricPurchaseLine")
    private String lossRate;

    @ExcelProperty("超交比例（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "overRate", resource = "fabricPurchaseLine")
    private String overRate;

    @ExcelProperty("供应商单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierUnit", resource = "fabricPurchaseLine")
    private String supplierUnit;

    @ExcelProperty("换算率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unitRate", resource = "fabricPurchaseLine")
    private String unitRate;

    @ExcelProperty("供应商数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierQty", resource = "fabricPurchaseLine")
    private String supplierQty;

    @ExcelProperty("供应商单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierPrice", resource = "fabricPurchaseLine")
    private String supplierPrice;

    @ExcelProperty("计划交期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedDueDate", resource = "fabricPurchaseLine")
    private String plannedDueDate;

    @ExcelProperty("使用部位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "part", resource = "fabricPurchaseLine")
    private String part;

    @ExcelProperty("纸筒")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "paperWeight", resource = "fabricPurchaseLine")
    private String paperWeight;

    @ExcelProperty("空差")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tareWeight", resource = "fabricPurchaseLine")
    private String tareWeight;

    @ExcelProperty("整布重量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "rollWeight", resource = "fabricPurchaseLine")
    private String rollWeight;

    @ExcelProperty("每公斤米数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "metersPerKg", resource = "fabricPurchaseLine")
    private String metersPerKg;

    @ExcelProperty("净价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "netPrice", resource = "fabricPurchaseLine")
    private String netPrice;

    /** 采购行仅导出可见的申购单号，不导出主键。 */
    @ExcelProperty("申购单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "requisitionNo", resource = "fabricPurchaseLine")
    private String requisitionNo;

    /** 只输出已核验来源权限的物料加工单号，不输出加工行主键。 */
    @ExcelProperty("物料加工单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processingLineId", resource = "fabricPurchaseLine")
    private String processingNo;

    /** 授权投影后的档案名称。 */
    @ExcelProperty("建议供应商")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "suggestedSupplierId", resource = "fabricPurchaseLine")
    private String suggestedSupplierName;

    /** 只导出可见的裁剪计划号。 */
    @ExcelProperty("超裁来源")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cuttingPlanId", resource = "fabricPurchaseLine")
    private String cuttingPlanNo;

    /** 已转量包含占用额度的采购草稿。 */
    @ExcelProperty("已转采购量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "purchasedQuantity", resource = "fabricPurchaseLine")
    private String purchasedQuantity;

    @ExcelProperty("生产单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo", resource = "fabricPurchaseLine")
    private String productionNo;

    @ExcelProperty("款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "styleCode", resource = "fabricPurchaseLine")
    private String styleCode;

    @ExcelProperty("交货方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryType")
    private String deliveryType;

    @ExcelProperty("发票类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "invoiceType")
    private String invoiceType;

    @ExcelProperty("付款日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payDate")
    private String payDate;

    @ExcelProperty("账期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payPeriod")
    private String payPeriod;

    @ExcelProperty("收货人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "takeMan")
    private String takeMan;

    @ExcelProperty("收货电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "takePhone")
    private String takePhone;

    @ExcelProperty("收货地点")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "takeAddress")
    private String takeAddress;

    @ExcelProperty("发运地")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shipPlace")
    private String shipPlace;

    @ExcelProperty("目的地")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "destination")
    private String destination;

    @ExcelProperty("繁体条款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "termsTw")
    private String termsTw;

    @ExcelProperty("英文条款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "termsEn")
    private String termsEn;

    @ExcelProperty("季节")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "season")
    private String season;

    @ExcelProperty("年份")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "yearName")
    private String yearName;

    @ExcelProperty("生产要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionRemark")
    private String productionRemark;

    @ExcelProperty("包装要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "packingRemark")
    private String packingRemark;

    @ExcelProperty("注意事项")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "notice")
    private String notice;

    @ExcelProperty("实收税点（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "actualTaxRate")
    private String actualTaxRate;

    @ExcelProperty("开裁日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cutDate")
    private String cutDate;

    @ExcelProperty("调整状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "adjustmentStatus")
    private String adjustmentStatus;

    @ExcelProperty("调整原因")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "adjustmentReason")
    private String adjustmentReason;

    @ExcelProperty("驳回说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "adjustmentReply")
    private String adjustmentReply;

    @ExcelProperty("申请 PO")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "requestedPo", resource = "fabricPurchaseLine")
    private String requestedPo;

    @ExcelProperty("申请件数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "requestedQuantity", resource = "fabricPurchaseLine")
    private String requestedQuantity;

    @ExcelProperty("出厂日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "exFactoryDate")
    private String exFactoryDate;

    @ExcelProperty("发货日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shipDate")
    private String shipDate;

    @ExcelProperty("延期交货日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "extendedDate")
    private String extendedDate;

    @ExcelProperty("生产周期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cycleDays")
    private String cycleDays;

    @ExcelProperty("生产难度")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "difficulty")
    private String difficulty;

    @ExcelProperty("优先级")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "priority")
    private String priority;

    @ExcelProperty("波段")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "wave")
    private String wave;

    @ExcelProperty("业务员")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "salesmanId")
    private String salesmanName;

    @ExcelProperty("生产跟单")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "merchandiserId")
    private String merchandiserName;

    @ExcelProperty("网购订单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "onlineOrderNo")
    private String onlineOrderNo;

    @ExcelProperty("采购季节")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "purchaseSeason")
    private String purchaseSeason;

    @ExcelProperty("采购波段")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "purchaseWave")
    private String purchaseWave;

    @ExcelProperty("订单类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderClass")
    private String orderClass;

    @ExcelProperty("最晚下线日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedOfflineDate")
    private String plannedOfflineDate;

    @ExcelProperty("尺寸单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizeUnit")
    private String sizeUnit;

    /** 生产周期方案（已绑定周期按来源可见范围在查询与视图层裁剪，未绑定历史文本沿用订单权限）。 */
    @ExcelProperty("生产周期方案")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "periodName")
    private String periodName;

    @ExcelProperty("付款期数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "paymentStages")
    private String paymentStages;

    @ExcelProperty("成衣色号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderColorCode", resource = "fabricPurchaseLine")
    private String orderColorCode;

    @ExcelProperty("成衣颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderColor", resource = "fabricPurchaseLine")
    private String orderColor;

    @ExcelProperty("成衣尺码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderSize", resource = "fabricPurchaseLine")
    private String orderSize;

    @ExcelProperty("订单数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderQty", resource = "fabricPurchaseLine")
    private String orderQty;

    @ExcelProperty("单耗")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "singleQty", resource = "fabricPurchaseLine")
    private String singleQty;

    @ExcelProperty("计划采购量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedQty", resource = "fabricPurchaseLine")
    private String plannedQty;

    @ExcelProperty("用量单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "usageUnit", resource = "fabricPurchaseLine")
    private String usageUnit;

    @ExcelProperty("明细季节")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineSeason", resource = "fabricPurchaseLine")
    private String lineSeason;

    @ExcelProperty("明细波段")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineWave", resource = "fabricPurchaseLine")
    private String lineWave;

    @ExcelProperty("供应商颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierColor", resource = "fabricPurchaseLine")
    private String supplierColor;

    @ExcelProperty("用途")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "purpose", resource = "fabricPurchaseLine")
    private String purpose;

    @ExcelProperty("起订量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minQty", resource = "fabricPurchaseLine")
    private String minQty;

    @ExcelProperty("价格类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "priceType", resource = "fabricPurchaseLine")
    private String priceType;

    @ExcelProperty("物料来源")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mateSource", resource = "fabricPurchaseLine")
    private String mateSource;

    @ExcelProperty("附件名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentIds")
    private String attachmentNames;

    @ExcelProperty("图片名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderPictures")
    private String pictureNames;

    @ExcelProperty("图片备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderPictureNotes")
    private String pictureRemarks;

    /** 只请求本单据适用列，ExcelUtil 再按已登记的字段权和会话裁剪。 */
    public static List<String> columnKeys() {
        return columnKeys(OrderKind.current(), FieldAccess.current());
    }

    static List<String> columnKeys(OrderKind kind, FieldAccess fields) {
        var columns = new ArrayList<String>();
        boolean production = kind == OrderKind.PRODUCTION_ORDER;
        columns.addAll(List.of(
                "orderNo", "status", "orderDate", "deliveryDate", "partyName",
                "companyName", "ownerName", "currencyName", "exchangeRate", "contactName",
                "phone", "warehouse", "externalNo", "orderType", "deliveryAddressName",
                "deliveryAddress", "transportName", "deliveryCompanyName", "remark", "reason",
                "totalQty", "totalAmount", "localAmount", "approvedAt", "financeAt",
                "approvedByName", "financeByName", "createByName", "updateTime", "updateByName",
                "createTime", "attachmentNames"));
        if (fields.canView("fabricPurchase", "orderPictures")) columns.addAll(List.of("pictureNames", "pictureRemarks"));
        if (production) columns.addAll(List.of(
                "factoryName", "brandName", "standardName", "customerStyle", "season",
                "yearName", "productionRemark", "packingRemark", "adjustmentStatus", "adjustmentReason", "adjustmentReply",
                "exFactoryDate", "shipDate", "extendedDate", "cycleDays", "difficulty",
                "priority", "wave", "salesmanName", "merchandiserName",
                "orderClass", "plannedOfflineDate", "sizeUnit", "periodName"));
        // 申购不导出采购条款和结算列，保留其独立财审信息。
        if (kind.requisition()) {
            columns.remove("orderType");
            columns.addAll(List.of("requestType", "taxRate", "factoryName", "deliveryType", "takeMan", "takePhone",
                    "takeAddress", "shipPlace", "destination", "cutDate", "purchaseSeason", "purchaseWave"));
        } else if (!production) columns.addAll(List.of(
                "recheckedAt", "factoryFinancedAt", "supplierAddressName", "payType", "bankAccountName", "contractTitleName", "covenantName", "terms",
                "taxRate", "deliveryType", "invoiceType", "payDate", "payPeriod",
                "takeMan", "takePhone", "takeAddress", "shipPlace", "destination",
                "termsTw", "termsEn", "notice", "actualTaxRate", "cutDate",
                "onlineOrderNo", "purchaseSeason", "purchaseWave", "paymentStages"));
        if (fields.canView("fabricPurchase", "lines")) {
            columns.addAll(List.of(
                    "spec", "color", "sizeName", "unitName", "quantity",
                    "price", "dueDate", "note", "itemCode", "itemName",
                    "amount", "colorCode"));
            if (production) columns.addAll(List.of(
                    "po", "customerColorCode", "customerColor", "colorNameEn", "countryName", "loadPort",
                    "arrivalPort", "lineTransportName", "originalDueDate", "factoryDueDate", "channel",
                    "mainMark", "sideMark", "costPrice", "processingPrice", "customsPrice",
                    "ratio", "ratioQty", "requestedPo", "requestedQuantity"));
            if (!production) columns.add(kind.requisition() ? "purchasedQuantity" : "requisitionNo");
            if (kind.requisition()) columns.addAll(List.of("suggestedSupplierName", "cuttingPlanNo"));
            // 申购和生产订单不具备加工来源。
            if (!production && !kind.requisition()) columns.add("processingNo");
            if (!production) columns.addAll(List.of(
                    "rolls", "supplierColorCode", "supplierItemCode", "batchNo", "weight",
                    "width", "lossRate", "overRate", "supplierUnit", "unitRate",
                    "supplierQty", "supplierPrice", "plannedDueDate", "part", "paperWeight",
                    "tareWeight", "rollWeight", "metersPerKg", "netPrice", "productionNo",
                    "styleCode", "po",
                    "orderColorCode", "orderColor", "orderSize", "orderQty", "singleQty",
                    "plannedQty", "usageUnit", "lineSeason", "lineWave", "supplierColor",
                    "purpose", "minQty", "priceType", "mateSource"));
        }
        return columns;
    }

    /** 保留有效小数位，日期时间与详情显示一致。 */
    private static String text(Object value) {
        if (value instanceof LocalDateTime date) return date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        if (value instanceof BigDecimal number) return number.stripTrailingZeros().toPlainString();
        return value == null ? null : value.toString();
    }

    /** 固定行和授权动态列共同构成一张导出工作表，二者行序一致。 */
    public record Sheet(List<TradeOrderExcelVO> rows, List<DynamicColumn> columns) {}

    /** 只转换固定列，沿用相同的明细展开规则。 */
    public static List<TradeOrderExcelVO> flatten(List<TradeOrderVO> rows, FieldAccess fields) {
        // 不附加扩展时仅返回固定行。
        return flatten(rows, fields, List.of()).rows();
    }

    /**
     * 逐单逐行组装已授权的单头、明细及对应扩展。没有明细查看权时每单仅导出单头。
     * @param rows 已裁剪来源及记录范围的单据
     * @param fields 当前请求的字段权限
     * @param visible 已通过公司布局与字段权限筛选的列
     * @return 可交给受控导出工具的工作表
     */
    public static Sheet flatten(List<TradeOrderVO> rows, FieldAccess fields, List<Visible> visible) {
        // 动态标题优先沿用页面名称；与固定列或其他组重名时加字段代码区分。
        var titles = new HashSet<String>();
        if (!visible.isEmpty()) {
            // 固定列标题取自同一模型，避免维护第二套名称映射。
            for (var property : TradeOrderExcelVO.class.getDeclaredFields()) {
                // 仅登记 Excel 表头，不读取模型中的业务值。
                var label = property.getAnnotation(ExcelProperty.class);
                if (label != null) titles.add(label.value()[0]);
            }
        }
        // 逐列分配与固定行共用顺序的单元格集合。
        var dynamic = new ArrayList<DynamicColumn>(visible.size());
        for (var column : visible) {
            // 多个明细组允许定义相同名称，字段代码在同资源内唯一。
            var field = column.field();
            var title = titles.add(field.name()) ? field.name() : field.name() + " [" + field.code() + "]";
            dynamic.add(new DynamicColumn(title, new ArrayList<>()));
        }
        // 无明细的单据用空明细占一行，保证表头及其扩展不会被丢弃。
        List<TradeOrderExcelVO> result = new ArrayList<>();
        for (var row : rows) {
            var children = fields.canView("fabricPurchase","lines") && row.getLines() != null && !row.getLines().isEmpty()
                    ? row.getLines() : List.of(new OrderLineVO());
            for (var line : children) {
                var out = new TradeOrderExcelVO();
                out.setOrderNo(text(row.getOrderNo()));
                // 申购与采购的来源信息均已在业务查询时按关联范围裁剪。
                out.setRequisitionNo(line.getRequisitionNo());
                // 同时检查采购明细来源权限，避免脱离原详情单独调用时越权。
                if (fields.canView("fabricPurchaseLine", "processingLineId")) out.setProcessingNo(line.getProcessingNo());
                out.setPurchasedQuantity(text(line.getPurchasedQuantity()));
                if (fields.canView("fabricPurchaseLine", "suggestedSupplierId"))
                    out.setSuggestedSupplierName(line.getSuggestedSupplierName());
                if (fields.canView("fabricPurchaseLine", "cuttingPlanId")) out.setCuttingPlanNo(line.getCuttingPlanNo());
                if (row.getRequestType() != null) out.setRequestType(switch (row.getRequestType()) {
                    case "ORDER" -> "订单申购";
                    case "SUPPLEMENT" -> "补料申购";
                    case "INDEPENDENT" -> "独立申购";
                    default -> row.getRequestType();
                });
                if (row.getStatus() != null) out.setStatus(switch (row.getStatus()) {
                    case "DRAFT" -> "待审核";
                    case "SUBMITTED" -> "已提交";
                    case "APPROVED" -> row.getRequestType() == null ? "待财审" : "已审核";
                    case "FINANCED" -> "已财审";
                    case "CLOSED" -> "已结案";
                    case "CANCELLED" -> "已作废";
                    default -> row.getStatus();
                });
                out.setApprovedByName(row.getApprovedByName());
                out.setFinanceByName(row.getFinanceByName());
                out.setRecheckedAt(text(row.getRecheckedAt()));
                out.setFactoryFinancedAt(text(row.getFactoryFinancedAt()));
                out.setCreateByName(row.getCreateByName());
                out.setUpdateByName(row.getUpdateByName());
                out.setCreateTime(text(row.getCreateTime()));
                out.setUpdateTime(text(row.getUpdateTime()));
                out.setOrderDate(text(row.getOrderDate()));
                out.setDeliveryDate(text(row.getDeliveryDate()));
                out.setPartyName(text(row.getPartyName()));
                out.setCompanyName(text(row.getCompanyName()));
                out.setOwnerName(text(row.getOwnerName()));
                out.setCurrencyName(text(row.getCurrencyName()));
                out.setExchangeRate(text(row.getExchangeRate()));
                out.setContactName(text(row.getContactName()));
                out.setPhone(text(row.getPhone()));
                out.setWarehouse(text(row.getWarehouse()));
                out.setExternalNo(text(row.getExternalNo()));
                out.setOrderType(text(row.getOrderType()));
                out.setDeliveryAddressName(text(row.getDeliveryAddressName()));
                out.setDeliveryAddress(text(row.getDeliveryAddress()));
                out.setTransportName(text(row.getTransportName()));
                out.setDeliveryCompanyName(text(row.getDeliveryCompanyName()));
                out.setSupplierAddressName(text(row.getSupplierAddressName()));
                out.setPayType(text(row.getPayType()));
                out.setBankAccountName(text(row.getBankAccountName()));
                out.setContractTitleName(text(row.getContractTitleName()));
                out.setCovenantName(text(row.getCovenantName()));
                out.setTerms(text(row.getTerms()));
                out.setTaxRate(text(row.getTaxRate()));
                out.setFactoryName(text(row.getFactoryName()));
                out.setBrandName(text(row.getBrandName()));
                out.setStandardName(text(row.getStandardName()));
                out.setCustomerStyle(text(row.getCustomerStyle()));
                out.setRemark(text(row.getRemark()));
                out.setReason(text(row.getReason()));
                out.setTotalQty(text(row.getTotalQty()));
                out.setTotalAmount(text(row.getTotalAmount()));
                out.setLocalAmount(text(row.getLocalAmount()));
                out.setApprovedAt(text(row.getApprovedAt()));
                out.setFinanceAt(text(row.getFinanceAt()));
                out.setSpec(text(line.getSpec()));
                out.setColor(text(line.getColor()));
                out.setSizeName(text(line.getSizeName()));
                out.setUnitName(text(line.getUnitName()));
                out.setQuantity(text(line.getQuantity()));
                out.setPrice(text(line.getPrice()));
                out.setRolls(text(line.getRolls()));
                out.setDueDate(text(line.getDueDate()));
                out.setNote(text(line.getNote()));
                out.setItemCode(text(line.getItemCode()));
                out.setItemName(text(line.getItemName()));
                out.setAmount(text(line.getAmount()));
                out.setPo(text(line.getPo()));
                out.setCustomerColorCode(text(line.getCustomerColorCode()));
                out.setCustomerColor(text(line.getCustomerColor()));
                // 与原有颜色列使用同一导出文本处理，保留英文色原文。
                out.setColorNameEn(text(line.getColorNameEn()));
                out.setColorCode(text(line.getColorCode()));
                out.setCountryName(text(line.getCountryName()));
                out.setLoadPort(text(line.getLoadPort()));
                out.setArrivalPort(text(line.getArrivalPort()));
                out.setLineTransportName(text(line.getTransportName()));
                out.setOriginalDueDate(text(line.getOriginalDueDate()));
                out.setFactoryDueDate(text(line.getFactoryDueDate()));
                out.setChannel(text(line.getChannel()));
                out.setMainMark(text(line.getMainMark()));
                out.setSideMark(text(line.getSideMark()));
                out.setCostPrice(text(line.getCostPrice()));
                out.setProcessingPrice(text(line.getProcessingPrice()));
                out.setCustomsPrice(text(line.getCustomsPrice()));
                out.setRatio(text(line.getRatio()));
                out.setRatioQty(text(line.getRatioQty()));
                out.setSupplierColorCode(text(line.getSupplierColorCode()));
                out.setSupplierItemCode(text(line.getSupplierItemCode()));
                out.setBatchNo(text(line.getBatchNo()));
                out.setWeight(text(line.getWeight()));
                out.setWidth(text(line.getWidth()));
                out.setLossRate(text(line.getLossRate()));
                out.setOverRate(text(line.getOverRate()));
                out.setSupplierUnit(text(line.getSupplierUnit()));
                out.setUnitRate(text(line.getUnitRate()));
                out.setSupplierQty(text(line.getSupplierQty()));
                out.setSupplierPrice(text(line.getSupplierPrice()));
                out.setPlannedDueDate(text(line.getPlannedDueDate()));
                out.setPart(text(line.getPart()));
                out.setPaperWeight(text(line.getPaperWeight()));
                out.setTareWeight(text(line.getTareWeight()));
                out.setRollWeight(text(line.getRollWeight()));
                out.setMetersPerKg(text(line.getMetersPerKg()));
                out.setNetPrice(text(line.getNetPrice()));
                out.setProductionNo(text(line.getProductionNo()));
                out.setStyleCode(text(line.getStyleCode()));
                out.setOrderClass(text(row.getOrderClass()));
                out.setPlannedOfflineDate(text(row.getPlannedOfflineDate()));
                out.setSizeUnit(text(row.getSizeUnit()));
                out.setPeriodName(text(row.getPeriodName()));
                out.setPaymentStages(text(row.getPaymentStages()));
                out.setOrderColorCode(text(line.getOrderColorCode()));
                out.setOrderColor(text(line.getOrderColor()));
                out.setOrderSize(text(line.getOrderSize()));
                out.setOrderQty(text(line.getOrderQty()));
                out.setSingleQty(text(line.getSingleQty()));
                out.setPlannedQty(text(line.getPlannedQty()));
                out.setUsageUnit(text(line.getUsageUnit()));
                out.setLineSeason(text(line.getLineSeason()));
                out.setLineWave(text(line.getLineWave()));
                out.setSupplierColor(text(line.getSupplierColor()));
                out.setPurpose(text(line.getPurpose()));
                out.setMinQty(text(line.getMinQty()));
                out.setPriceType(text(line.getPriceType()));
                out.setMateSource(text(line.getMateSource()));
                out.setDeliveryType(text(row.getDeliveryType()));
                out.setInvoiceType(text(row.getInvoiceType()));
                out.setPayDate(text(row.getPayDate()));
                out.setPayPeriod(text(row.getPayPeriod()));
                out.setTakeMan(text(row.getTakeMan()));
                out.setTakePhone(text(row.getTakePhone()));
                out.setTakeAddress(text(row.getTakeAddress()));
                out.setShipPlace(text(row.getShipPlace()));
                out.setDestination(text(row.getDestination()));
                out.setTermsTw(text(row.getTermsTw()));
                out.setTermsEn(text(row.getTermsEn()));
                out.setSeason(text(row.getSeason()));
                out.setYearName(text(row.getYearName()));
                out.setProductionRemark(text(row.getProductionRemark()));
                out.setPackingRemark(text(row.getPackingRemark()));
                if (row.getOrderPictureFiles() != null && fields.canView("fabricPurchase", "orderPictures")) {
                    out.setPictureNames(row.getOrderPictureFiles().stream().map(f -> f.getFileName())
                            .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.joining("、")));
                    if (row.getOrderPictureNotes() != null && fields.canView("fabricPurchase", "orderPictureNotes")) {
                        out.setPictureRemarks(String.join("；", row.getOrderPictureNotes()));
                    }
                }
                if (row.getAttachmentFiles() != null) {
                    out.setAttachmentNames(row.getAttachmentFiles().stream().map(f -> f.getFileName())
                            .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.joining("、")));
                }
                out.setNotice(text(row.getNotice()));
                out.setActualTaxRate(text(row.getActualTaxRate()));
                out.setCutDate(text(row.getCutDate()));
                if (row.getAdjustmentStatus() != null) out.setAdjustmentStatus(switch (row.getAdjustmentStatus()) {
                    case "PENDING" -> "待审批";
                    case "ACCEPTED" -> "已通过";
                    case "REJECTED" -> "已驳回";
                    default -> row.getAdjustmentStatus();
                });
                out.setAdjustmentReason(text(row.getAdjustmentReason()));
                out.setAdjustmentReply(text(row.getAdjustmentReply()));
                out.setRequestedPo(text(line.getRequestedPo()));
                out.setRequestedQuantity(text(line.getRequestedQuantity()));
                out.setExFactoryDate(text(row.getExFactoryDate()));
                out.setShipDate(text(row.getShipDate()));
                out.setExtendedDate(text(row.getExtendedDate()));
                out.setCycleDays(text(row.getCycleDays()));
                out.setDifficulty(text(row.getDifficulty()));
                out.setPriority(text(row.getPriority()));
                out.setWave(text(row.getWave()));
                out.setSalesmanName(text(row.getSalesmanName()));
                out.setMerchandiserName(text(row.getMerchandiserName()));
                out.setOnlineOrderNo(text(row.getOnlineOrderNo()));
                out.setPurchaseSeason(text(row.getPurchaseSeason()));
                out.setPurchaseWave(text(row.getPurchaseWave()));
                // 在固定行入表前同步取本单与本行的值。空格不能挪用相邻行，人员和字典按授权标签展示。
                for (int i = 0; i < visible.size(); i++) {
                    // 只使用公司设计已授权的键，明细与单头不互相回退。
                    var column = visible.get(i);
                    var values = column.field().detail() ? line.getRowExtensions() : row.getExtensions();
                    // 只读导出保留原始井号文本、数值精度和多选顺序。
                    dynamic.get(i).values().add(PageWorkbook.reportText(column,
                            values == null ? null : values.get(column.field().code())));
                }
                // 固定行与每个动态列各增加一次。
                result.add(out);
            }
        }
        // 开流前由 ExcelUtil 检查行数及固定列授权。
        return new Sheet(result, dynamic);
    }
}
