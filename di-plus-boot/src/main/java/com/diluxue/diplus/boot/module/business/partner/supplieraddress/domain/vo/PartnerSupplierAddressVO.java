package com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 供应商地址档案授权输出。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "partnerSupplierAddress", purpose = FieldResource.Purpose.OUTPUT, name = "供应商地址档案")
public class PartnerSupplierAddressVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 供应商。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 2)
    private Long supplierId;

    /** 地址名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址名称", editable = true, order = 3)
    private String name;

    /** 联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系地址", editable = true, order = 4)
    private String linkAddress;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 5)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 6)
    private String linkTel;

    /** 邮箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮箱", editable = true, order = 7)
    private String email;

    /** 传真。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "传真", editable = true, order = 8)
    private String faxNumber;

    /** 其他地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他地址", editable = true, order = 9)
    private String otherAddress;

    /** 国家地区。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 10)
    private Long countryId;

    /** 产地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "产地", editable = true, order = 11)
    private String placeOrigin;

    /** 采购周期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购周期（天）", editable = true, order = 12)
    private Integer purchasePeriod;

    /** 交付方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交付方式", editable = true, order = 13)
    private String deliveryType;

    /** 付款方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 14)
    private String payType;

    /** 开票类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票类型", editable = true, order = 15)
    private String invoiceType;

    /** 税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税率（%）", editable = true, order = 16)
    private java.math.BigDecimal taxRate;

    /** 币种。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 17)
    private Long currencyId;

    /** 汇率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 18)
    private java.math.BigDecimal exchangeRate;

    /** 本位币。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本位币", editable = true, order = 19)
    private String standardMoney;

    /** 收款人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款人", editable = true, order = 20)
    private String payee;

    /** 开户银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 21)
    private String bankName;

    /** 银行账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号", editable = true, order = 22)
    private String bankAccount;

    /** 银行账号二。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号二", editable = true, order = 23)
    private String bankAccountTwo;

    /** 支付宝账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "支付宝账号", editable = true, order = 24)
    private String alipayAccount;

    /** 信用代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信用代码", editable = true, order = 25)
    private String creditCode;

    /** 企业税号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企业税号", editable = true, order = 26)
    private String enterpriseTaxNumber;

    /** 凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 27)
    private String voucherSubjectName;

    /** 凭证科目关联 ID，未关联时保留原文字。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectName")
    private Long voucherSubjectId;

    /** 合同约定。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同约定", editable = true, order = 28)
    private String covenantName;

    /** 合同条款关联 ID，未关联时保留原文字。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantName")
    private Long covenantId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 29)
    private String remark;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 30)
    private Boolean disabledFlag;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String supplierName;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String countryName;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String currencyName;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 52)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 53)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 54)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 55)
    private LocalDateTime updateTime;

    /** 新增专用字段授权目录。查询与编辑使用主视图的字段，导入与复制走新增授权。 */
    @FieldResource(value = "partnerSupplierAddressCreate", purpose = FieldResource.Purpose.OUTPUT, name = "供应商地址档案·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 101)
        private Boolean supplierId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址名称", editable = true, order = 102)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系地址", editable = true, order = 103)
        private Boolean linkAddress;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 104)
        private Boolean linkName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 105)
        private Boolean linkTel;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮箱", editable = true, order = 106)
        private Boolean email;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "传真", editable = true, order = 107)
        private Boolean faxNumber;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他地址", editable = true, order = 108)
        private Boolean otherAddress;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 109)
        private Boolean countryId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "产地", editable = true, order = 110)
        private Boolean placeOrigin;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购周期（天）", editable = true, order = 111)
        private Boolean purchasePeriod;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交付方式", editable = true, order = 112)
        private Boolean deliveryType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 113)
        private Boolean payType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票类型", editable = true, order = 114)
        private Boolean invoiceType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税率（%）", editable = true, order = 115)
        private Boolean taxRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 116)
        private Boolean currencyId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 117)
        private Boolean exchangeRate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本位币", editable = true, order = 118)
        private Boolean standardMoney;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款人", editable = true, order = 119)
        private Boolean payee;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 120)
        private Boolean bankName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号", editable = true, order = 121)
        private Boolean bankAccount;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号二", editable = true, order = 122)
        private Boolean bankAccountTwo;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "支付宝账号", editable = true, order = 123)
        private Boolean alipayAccount;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信用代码", editable = true, order = 124)
        private Boolean creditCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企业税号", editable = true, order = 125)
        private Boolean enterpriseTaxNumber;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 126)
        private Boolean voucherSubjectName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同约定", editable = true, order = 127)
        private Boolean covenantName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 128)
        private Boolean remark;
    }
}
