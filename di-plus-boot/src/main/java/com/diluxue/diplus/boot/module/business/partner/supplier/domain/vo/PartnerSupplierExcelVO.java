package com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/**
 * 供应商档案当前页动态列受控导出视图模型。
 *
 * <p>属性名严格与前端列表可见业务列 {@code dataIndex} 对齐，枚举、字典、布尔及日期时间
 * 均在服务端转换为可读文字后再交给 {@code ExcelUtil.exportExcel(..., columnKeys)} 输出。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "partnerSupplier", purpose = FieldResource.Purpose.EXPORT)
public class PartnerSupplierExcelVO {

    /** 供应商编码。 */
    @ExcelProperty("编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 外部编码。 */
    @ExcelProperty("外部编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String externalCode;

    /** 供应商名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 供应商简称。 */
    @ExcelProperty("简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String shortName;

    /** 供货类型可读文字（面料/辅料/全部）。 */
    @ExcelProperty("供货类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String supplierType;

    /** 供应商分类字典名称。 */
    @ExcelProperty("供应商分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String supplierCategory;

    /** 所属多选分类树拼接名称。 */
    @ExcelProperty("分类树")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    private String categoryNames;

    /** 档案排序号。 */
    @ExcelProperty("排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 繁体中文名。 */
    @ExcelProperty("繁体中文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameTw;

    /** 英文名。 */
    @ExcelProperty("英文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameEn;

    /** 越南语名。 */
    @ExcelProperty("越南语名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameVi;

    /** 日文名。 */
    @ExcelProperty("日文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameJa;

    /** 启停状态可读文字（启用/停用）。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 普通审核状态可读文字（已审核/未审核）。 */
    @ExcelProperty("审核状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkState;

    /** 审核人姓名（按所属业务审计字段授权）。 */
    @ExcelProperty("审核人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 审核时间文本。 */
    @ExcelProperty("审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkTime;

    /** 财务审核状态可读文字（已审核/未审核）。 */
    @ExcelProperty("财务审核状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String financeState;

    /** 财务审核人姓名。 */
    @ExcelProperty("财务审核人")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String financeName;

    /** 财务审核时间文本。 */
    @ExcelProperty("财务审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String financeTime;

    /** 附件审核状态可读文字（已审核/未审核）。 */
    @ExcelProperty("附件审核状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String filesState;

    /** 附件审核人姓名。 */
    @ExcelProperty("附件审核人")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String filesName;

    /** 附件审核时间文本。 */
    @ExcelProperty("附件审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String filesTime;

    /** 邮箱地址。 */
    @ExcelProperty("邮箱地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String email;

    /** 主联系人姓名。 */
    @ExcelProperty("联系人")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactName;

    /** 主联系人电话。 */
    @ExcelProperty("联系电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactPhone;

    /** 主联系人邮箱。 */
    @ExcelProperty("联系人邮箱")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactEmail;

    /** 主联系人职务。 */
    @ExcelProperty("联系人职务")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactPosition;

    /** 主联系人备注。 */
    @ExcelProperty("联系人备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactRemark;

    /** 联系地址。 */
    @ExcelProperty("联系地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String address;

    /** 其他地址。 */
    @ExcelProperty("其他地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String otherAddress;

    /** 微信。 */
    @ExcelProperty("微信")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String wechat;

    /** QQ。 */
    @ExcelProperty("QQ")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String qq;

    /** 信用代码。 */
    @ExcelProperty("信用代码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String creditCode;

    /** 传真。 */
    @ExcelProperty("传真")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String fax;

    /** 购置期。 */
    @ExcelProperty("购置期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String purchasePeriod;

    /** 交货方式名称。 */
    @ExcelProperty("交货方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String deliveryType;

    /** 交货周期。 */
    @ExcelProperty("交货周期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String deliveryCycle;

    /** 起订量。 */
    @ExcelProperty("起订量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String minimumOrderQuantity;

    /** 产地。 */
    @ExcelProperty("产地")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String placeOrigin;

    /** 指定供应商可读文字（是/否）。 */
    @ExcelProperty("指定供应商")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isSpecified;

    /** 是否条码绑定可读文字（是/否）。 */
    @ExcelProperty("条码绑定")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isProviderBarcode;

    /** 条码绑定方向可读文字（入库/出库）。 */
    @ExcelProperty("条码绑定方向")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bindType;

    /** 档案收款人。 */
    @ExcelProperty("收款人")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String payee;

    /** 开户银行。 */
    @ExcelProperty("开户银行")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankName1;

    /** 银行代码。 */
    @ExcelProperty("银行代码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankCode;

    /** 开户行行号。 */
    @ExcelProperty("开户行行号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankNumber;

    /** 银行账号一。 */
    @ExcelProperty("银行账号一")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankAccount1;

    /** 银行账号二。 */
    @ExcelProperty("银行账号二")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankAccount2;

    /** 支付宝账号。 */
    @ExcelProperty("支付宝账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String alipayAccount;

    /** 付款方。 */
    @ExcelProperty("付款方")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String payUnit;

    /** 付款方式名称。 */
    @ExcelProperty("付款方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payTypeId")
    private String payTypeName;

    /** 折扣率。 */
    @ExcelProperty("折扣率(%)")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String discountRate;

    /** 发票类型名称。 */
    @ExcelProperty("发票类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "invoiceTypeId")
    private String invoiceTypeName;

    /** 票点。 */
    @ExcelProperty("票点(%)")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String invoiceTax;

    /** 是否开票可读文字（是/否）。 */
    @ExcelProperty("是否开票")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isInvoice;

    /** 税率。 */
    @ExcelProperty("税率(%)")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String taxRate;

    /** 企业税号。 */
    @ExcelProperty("企业税号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String enterpriseTaxNumber;

    /** 纳税人识别号。 */
    @ExcelProperty("纳税人识别号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String taxpayerNumber;

    /** 增值税登记号。 */
    @ExcelProperty("增值税登记号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String vatRegNumber;

    /** 贸易条件。 */
    @ExcelProperty("贸易条件")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String trade;

    /** 纳税类型。 */
    @ExcelProperty("纳税类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String payTaxType;

    /** 纳税信用评估。 */
    @ExcelProperty("纳税信用评估")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String taxCreditEvaluation;

    /** 签约主体与生产场地一致可读文字（是/否）。 */
    @ExcelProperty("签约主体与场地一致")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String cspVsPsConsistency;

    /** 是否指定评估字典名称。 */
    @ExcelProperty("是否指定评估")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isSpecify;

    /** 开发能力。 */
    @ExcelProperty("开发能力")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String developmentCapability;

    /** 配合度。 */
    @ExcelProperty("配合度")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String cooperationDegree;

    /** 品质等级。 */
    @ExcelProperty("品质等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String qualityGrade;

    /** 价格档位。 */
    @ExcelProperty("价格档位")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String priceTier;

    /** 评分。 */
    @ExcelProperty("评分")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String score;

    /** 等级。 */
    @ExcelProperty("等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String grade;

    /** 电脑端角色拼接名称。 */
    @ExcelProperty("电脑端角色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "pcRoleIds")
    private String pcRoleNames;

    /** 备用字段 1。 */
    @ExcelProperty("备用字段1")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String extendStr1;

    /** 备用字段 2。 */
    @ExcelProperty("备用字段2")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String extendStr2;

    /** 备用字段 3。 */
    @ExcelProperty("备用字段3")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String extendStr3;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 来源企业标识。 */
    @ExcelProperty("来源企业")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sourceTenantId;

    /** 创建人姓名（按所属业务审计字段授权）。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名（按所属业务审计字段授权）。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;

    @ExcelProperty("国家地区")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryId")
    private String countryName;

    @ExcelProperty("币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    @ExcelProperty("接单公司")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderCompanyIds")
    private String orderCompanyNames;

    @ExcelProperty("汇率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "exchangeRate")
    private String exchangeRate;

    @ExcelProperty("合同条款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantId")
    private String covenantName;

    /** 供应商凭证科目。 */
    @ExcelProperty("凭证科目")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectId")
    private String voucherSubjectName;
}
