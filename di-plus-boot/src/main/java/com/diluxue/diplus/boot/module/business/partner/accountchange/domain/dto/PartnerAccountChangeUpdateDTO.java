package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
 * 收款账户变更差异输入与专用动作。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "partnerAccountChange", purpose = FieldResource.Purpose.UPDATE)
public class PartnerAccountChangeUpdateDTO {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /** 拟变更户名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查拟变更户名", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "请检查拟变更户名", groups = FieldAccess.Update.class)
    private String payee;

    /** 拟变更账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查拟变更账号", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查拟变更账号", groups = FieldAccess.Update.class)
    private String bankAccount;

    /** 收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, groups = FieldAccess.Update.class, message = "请检查收款银行")
    private String receivingBank;

    /** 开户行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, groups = FieldAccess.Update.class, message = "请检查开户行")
    private String bankName;

    /** 银行代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, groups = FieldAccess.Update.class, message = "请检查银行代码")
    private String bankCode;

    /** 开户行行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, groups = FieldAccess.Update.class, message = "请检查开户行行号")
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
    @Size(max = 50, groups = FieldAccess.Update.class, message = "请检查国际交易代码")
    private String swiftCode;

    /** 纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, groups = FieldAccess.Update.class, message = "请检查纳税人识别号")
    private String taxpayerNumber;

    /** 开票地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, groups = FieldAccess.Update.class, message = "请检查开票地址")
    private String address;

    /** 开票电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, groups = FieldAccess.Update.class, message = "请检查开票电话")
    private String phone;

    /** 票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 16, groups = FieldAccess.Update.class, message = "请检查票种")
    private String invoiceType;

    /** 票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", groups = FieldAccess.Update.class)
    @DecimalMax(value = "100", groups = FieldAccess.Update.class)
    @Digits(integer = 3, fraction = 4, groups = FieldAccess.Update.class)
    private BigDecimal invoiceTaxRate;

    /** 实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", groups = FieldAccess.Update.class)
    @DecimalMax(value = "100", groups = FieldAccess.Update.class)
    @Digits(integer = 3, fraction = 4, groups = FieldAccess.Update.class)
    private BigDecimal actualTaxRate;

    /** 变更凭据。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查变更凭据", groups = FieldAccess.Update.class)
    @Positive(message = "请检查变更凭据", groups = FieldAccess.Update.class)
    private Long imageId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 动态字段增量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 仅接收原记录及其版本。 */
    @Data
    public static class Action {
        /** 主键。 */
        @SerializeAsString
        @NotNull(message = "请检查主键")
        @Positive(message = "请检查主键")
        private Long id;

        /** 版本号。 */
        @NotNull(message = "请检查版本号")
        @PositiveOrZero(message = "请检查版本号")
        private Integer version;
    }
}
