package com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 档案导入按文本接收，保留历史编码及银行账号前导零。 */
@Data
public class PartnerSupplierAddressImportDTO {

    /** 供应商。 */
    @NotBlank
    @Size(max = 300)
    private String supplierId;

    /** 地址名称。 */
    @Size(max = 160)
    private String name;

    /** 联系地址。 */
    @Size(max = 500)
    private String linkAddress;

    /** 联系人。 */
    @Size(max = 80)
    private String linkName;

    /** 联系电话。 */
    @Size(max = 64)
    private String linkTel;

    /** 邮箱。 */
    @Size(max = 160)
    private String email;

    /** 传真。 */
    @Size(max = 64)
    private String faxNumber;

    /** 其他地址。 */
    @Size(max = 500)
    private String otherAddress;

    /** 国家地区。 */
    @Size(max = 300)
    private String countryId;

    /** 产地。 */
    @Size(max = 128)
    private String placeOrigin;

    /** 采购周期（天）。 */
    @Size(max = 300)
    private String purchasePeriod;

    /** 交付方式。 */
    @Size(max = 80)
    private String deliveryType;

    /** 付款方式。 */
    @Size(max = 80)
    private String payType;

    /** 开票类型。 */
    @Size(max = 80)
    private String invoiceType;

    /** 税率（%）。 */
    @Size(max = 300)
    private String taxRate;

    /** 币种。 */
    @Size(max = 300)
    private String currencyId;

    /** 汇率。 */
    @Size(max = 300)
    private String exchangeRate;

    /** 本位币。 */
    @Size(max = 80)
    private String standardMoney;

    /** 收款人。 */
    @Size(max = 100)
    private String payee;

    /** 开户银行。 */
    @Size(max = 160)
    private String bankName;

    /** 银行账号。 */
    @Size(max = 100)
    private String bankAccount;

    /** 银行账号二。 */
    @Size(max = 100)
    private String bankAccountTwo;

    /** 支付宝账号。 */
    @Size(max = 100)
    private String alipayAccount;

    /** 信用代码。 */
    @Size(max = 80)
    private String creditCode;

    /** 企业税号。 */
    @Size(max = 80)
    private String enterpriseTaxNumber;

    /** 凭证科目。 */
    @Size(max = 128)
    private String voucherSubjectName;

    /** 合同约定。 */
    @Size(max = 160)
    private String covenantName;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

}
