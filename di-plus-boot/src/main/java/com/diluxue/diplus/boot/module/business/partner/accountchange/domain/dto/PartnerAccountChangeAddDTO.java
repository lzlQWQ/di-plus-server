package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 收款账户变更新建输入。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "partnerAccountChangeCreate", purpose = FieldResource.Purpose.CREATE)
public class PartnerAccountChangeAddDTO {

    /** 供应商身份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查供应商身份")
    private Boolean supplier;

    /** 往来单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查往来单位")
    @Positive(message = "请检查往来单位")
    private Long archiveId;

    /** 原收款账户。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查原收款账户")
    @Positive(message = "请检查原收款账户")
    private Long accountId;

    /** 拟变更户名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查拟变更户名")
    private String payee;

    /** 拟变更账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查拟变更账号")
    private String bankAccount;

    /** 收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查收款银行")
    private String receivingBank;

    /** 开户行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查开户行")
    private String bankName;

    /** 银行代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "请检查银行代码")
    private String bankCode;

    /** 开户行行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "请检查开户行行号")
    private String bankNumber;

    /** 账户状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer status;

    /** 账户性质。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer accountType;

    /** 国际交易代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "请检查国际交易代码")
    private String swiftCode;

    /** 纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查纳税人识别号")
    private String taxpayerNumber;

    /** 开票地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "请检查开票地址")
    private String address;

    /** 开票电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "请检查开票电话")
    private String phone;

    /** 票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 16, message = "请检查票种")
    private String invoiceType;

    /** 票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0")
    @DecimalMax(value = "100")
    @Digits(integer = 3, fraction = 4)
    private BigDecimal invoiceTaxRate;

    /** 实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0")
    @DecimalMax(value = "100")
    @Digits(integer = 3, fraction = 4)
    private BigDecimal actualTaxRate;

    /** 变更凭据。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查变更凭据")
    @Positive(message = "请检查变更凭据")
    private Long imageId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请填写变更原因")
    @Size(max = 500, message = "请检查备注")
    private String remark;

    /** 来源版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查来源版本")
    @PositiveOrZero(message = "请检查来源版本")
    private Integer accountVersion;

    /** 动态字段增量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
}
