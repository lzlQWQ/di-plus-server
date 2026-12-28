package com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 供应商地址档案编辑输入。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "partnerSupplierAddress", purpose = FieldResource.Purpose.UPDATE)
public class PartnerSupplierAddressUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 供应商。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.NotNull(message = "请检查供应商", groups = FieldAccess.Update.class)
    @Positive(message = "请检查供应商", groups = FieldAccess.Update.class)
    private Long supplierId;

    /** 地址名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查地址名称", groups = FieldAccess.Update.class)
    private String name;

    /** 联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查联系地址", groups = FieldAccess.Update.class)
    private String linkAddress;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查联系人", groups = FieldAccess.Update.class)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "请检查联系电话", groups = FieldAccess.Update.class)
    private String linkTel;

    /** 邮箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查邮箱", groups = FieldAccess.Update.class)
    private String email;

    /** 传真。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "请检查传真", groups = FieldAccess.Update.class)
    private String faxNumber;

    /** 其他地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查其他地址", groups = FieldAccess.Update.class)
    private String otherAddress;

    /** 国家地区。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查国家地区", groups = FieldAccess.Update.class)
    private Long countryId;

    /** 产地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 128, message = "请检查产地", groups = FieldAccess.Update.class)
    private String placeOrigin;

    /** 采购周期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.PositiveOrZero(message = "请检查采购周期（天）", groups = FieldAccess.Update.class)
    private Integer purchasePeriod;

    /** 交付方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查交付方式", groups = FieldAccess.Update.class)
    private String deliveryType;

    /** 付款方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查付款方式", groups = FieldAccess.Update.class)
    private String payType;

    /** 开票类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查开票类型", groups = FieldAccess.Update.class)
    private String invoiceType;

    /** 税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.PositiveOrZero(message = "请检查税率（%）", groups = FieldAccess.Update.class)
    @jakarta.validation.constraints.Max(value = 100, message = "请检查税率（%）", groups = FieldAccess.Update.class)
    @jakarta.validation.constraints.Digits(integer = 3, fraction = 6, message = "请检查税率（%）", groups = FieldAccess.Update.class)
    private java.math.BigDecimal taxRate;

    /** 币种。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查币种", groups = FieldAccess.Update.class)
    private Long currencyId;

    /** 汇率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查汇率", groups = FieldAccess.Update.class)
    @jakarta.validation.constraints.Digits(integer = 14, fraction = 10, message = "请检查汇率", groups = FieldAccess.Update.class)
    private java.math.BigDecimal exchangeRate;

    /** 本位币。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查本位币", groups = FieldAccess.Update.class)
    private String standardMoney;

    /** 收款人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查收款人", groups = FieldAccess.Update.class)
    private String payee;

    /** 开户银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查开户银行", groups = FieldAccess.Update.class)
    private String bankName;

    /** 银行账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查银行账号", groups = FieldAccess.Update.class)
    private String bankAccount;

    /** 银行账号二。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查银行账号二", groups = FieldAccess.Update.class)
    private String bankAccountTwo;

    /** 支付宝账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查支付宝账号", groups = FieldAccess.Update.class)
    private String alipayAccount;

    /** 信用代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查信用代码", groups = FieldAccess.Update.class)
    private String creditCode;

    /** 企业税号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查企业税号", groups = FieldAccess.Update.class)
    private String enterpriseTaxNumber;

    /** 凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 128, message = "请检查凭证科目", groups = FieldAccess.Update.class)
    private String voucherSubjectName;

    /** 凭证科目关联 ID，未关联时保留原文字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectName")
    @Positive(message = "请检查凭证科目")
    @SerializeAsString
    private Long voucherSubjectId;

    /** 合同约定。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查合同约定", groups = FieldAccess.Update.class)
    private String covenantName;

    /** 合同条款关联 ID，未关联时保留原文字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantName")
    @Positive(message = "请检查合同条款")
    @SerializeAsString
    private Long covenantId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /**
     * 供应商地址档案停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/24
     */
    @Data
    @Schema(name = "PartnerSupplierAddressStatus")
    public static class Status {

        /** 主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "主键 ID不能为空")
        @Positive(message = "主键 ID必须为正数")
        private Long id;

        /** 乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "乐观锁版本号不能为空")
        @PositiveOrZero(message = "乐观锁版本号不能小于零")
        private Integer version;

        /** 停用状态。 */
        @Schema(description = "停用状态")
        @NotNull(message = "目标状态不能为空")
        private Boolean disabledFlag;
    }
}
