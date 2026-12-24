package com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 供应商地址档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "partnerSupplierAddress", purpose = FieldResource.Purpose.EXPORT)
public class PartnerSupplierAddressExcelVO {

    /** 供应商。 */
    @ExcelProperty("供应商")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    private String supplierName;

    /** 地址名称。 */
    @ExcelProperty("地址名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 联系地址。 */
    @ExcelProperty("联系地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkAddress")
    private String linkAddress;

    /** 联系人。 */
    @ExcelProperty("联系人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkName")
    private String linkName;

    /** 联系电话。 */
    @ExcelProperty("联系电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkTel")
    private String linkTel;

    /** 邮箱。 */
    @ExcelProperty("邮箱")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "email")
    private String email;

    /** 传真。 */
    @ExcelProperty("传真")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "faxNumber")
    private String faxNumber;

    /** 其他地址。 */
    @ExcelProperty("其他地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "otherAddress")
    private String otherAddress;

    /** 国家地区。 */
    @ExcelProperty("国家地区")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryId")
    private String countryName;

    /** 产地。 */
    @ExcelProperty("产地")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "placeOrigin")
    private String placeOrigin;

    /** 采购周期（天）。 */
    @ExcelProperty("采购周期（天）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "purchasePeriod")
    private String purchasePeriod;

    /** 交付方式。 */
    @ExcelProperty("交付方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveryType")
    private String deliveryType;

    /** 付款方式。 */
    @ExcelProperty("付款方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payType")
    private String payType;

    /** 开票类型。 */
    @ExcelProperty("开票类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "invoiceType")
    private String invoiceType;

    /** 税率（%）。 */
    @ExcelProperty("税率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "taxRate")
    private String taxRate;

    /** 币种。 */
    @ExcelProperty("币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    /** 汇率。 */
    @ExcelProperty("汇率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "exchangeRate")
    private String exchangeRate;

    /** 本位币。 */
    @ExcelProperty("本位币")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "standardMoney")
    private String standardMoney;

    /** 收款人。 */
    @ExcelProperty("收款人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payee")
    private String payee;

    /** 开户银行。 */
    @ExcelProperty("开户银行")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankName")
    private String bankName;

    /** 银行账号。 */
    @ExcelProperty("银行账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankAccount")
    private String bankAccount;

    /** 银行账号二。 */
    @ExcelProperty("银行账号二")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankAccountTwo")
    private String bankAccountTwo;

    /** 支付宝账号。 */
    @ExcelProperty("支付宝账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "alipayAccount")
    private String alipayAccount;

    /** 信用代码。 */
    @ExcelProperty("信用代码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "creditCode")
    private String creditCode;

    /** 企业税号。 */
    @ExcelProperty("企业税号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "enterpriseTaxNumber")
    private String enterpriseTaxNumber;

    /** 凭证科目。 */
    @ExcelProperty("凭证科目")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectName")
    private String voucherSubjectName;

    /** 合同约定。 */
    @ExcelProperty("合同约定")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantName")
    private String covenantName;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
