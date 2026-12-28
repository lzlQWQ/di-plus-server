package com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供应商地址档案持久化记录。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_supplier_address", autoResultMap = true)
public class PartnerSupplierAddressEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 供应商。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("供应商")
    private Long supplierId;

    /** 地址名称。 */
    @DataChangeLogFieldLabel("地址名称")
    private String name;

    /** 联系地址。 */
    @DataChangeLogFieldLabel("联系地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkAddress;

    /** 联系人。 */
    @DataChangeLogFieldLabel("联系人")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkName;

    /** 联系电话。 */
    @DataChangeLogFieldLabel("联系电话")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkTel;

    /** 邮箱。 */
    @DataChangeLogFieldLabel("邮箱")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String email;

    /** 传真。 */
    @DataChangeLogFieldLabel("传真")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String faxNumber;

    /** 其他地址。 */
    @DataChangeLogFieldLabel("其他地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String otherAddress;

    /** 国家地区。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("国家地区")
    private Long countryId;

    /** 产地。 */
    @DataChangeLogFieldLabel("产地")
    private String placeOrigin;

    /** 采购周期（天）。 */
    @DataChangeLogFieldLabel("采购周期（天）")
    private Integer purchasePeriod;

    /** 交付方式。 */
    @DataChangeLogFieldLabel("交付方式")
    private String deliveryType;

    /** 付款方式。 */
    @DataChangeLogFieldLabel("付款方式")
    private String payType;

    /** 开票类型。 */
    @DataChangeLogFieldLabel("开票类型")
    private String invoiceType;

    /** 税率（%）。 */
    @DataChangeLogFieldLabel("税率（%）")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private java.math.BigDecimal taxRate;

    /** 币种。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("币种")
    private Long currencyId;

    /** 汇率。 */
    @DataChangeLogFieldLabel("汇率")
    private java.math.BigDecimal exchangeRate;

    /** 本位币。 */
    @DataChangeLogFieldLabel("本位币")
    private String standardMoney;

    /** 收款人。 */
    @DataChangeLogFieldLabel("收款人")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String payee;

    /** 开户银行。 */
    @DataChangeLogFieldLabel("开户银行")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankName;

    /** 银行账号。 */
    @DataChangeLogFieldLabel("银行账号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankAccount;

    /** 银行账号二。 */
    @DataChangeLogFieldLabel("银行账号二")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankAccountTwo;

    /** 支付宝账号。 */
    @DataChangeLogFieldLabel("支付宝账号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String alipayAccount;

    /** 信用代码。 */
    @DataChangeLogFieldLabel("信用代码")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String creditCode;

    /** 企业税号。 */
    @DataChangeLogFieldLabel("企业税号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String enterpriseTaxNumber;

    /** 凭证科目。 */
    @DataChangeLogFieldLabel("凭证科目")
    private String voucherSubjectName;

    /** 凭证科目关联 ID，未关联时保留原文字。 */
    @DataChangeLogFieldLabel("凭证科目关联")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long voucherSubjectId;

    /** 合同约定。 */
    @DataChangeLogFieldLabel("合同约定")
    private String covenantName;

    /** 合同条款关联 ID，未关联时保留原文字。 */
    @DataChangeLogFieldLabel("合同条款关联")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long covenantId;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
