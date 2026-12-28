package com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 银行账号档案新增输入。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicBankAccountCreate", purpose = FieldResource.Purpose.CREATE)
public class BasicBankAccountAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 账户简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查账户简称")
    @Size(max = 100, message = "请检查账户简称")
    private String name;

    /** 开户银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查开户银行")
    @Size(max = 160, message = "请检查开户银行")
    private String bankName;

    /** 银行账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查银行账号")
    @Size(max = 100, message = "请检查银行账号")
    private String bankAccount;

    /** 账户户名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查账户户名")
    private String accountOwner;

    /** 授信额度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.PositiveOrZero(message = "请检查授信额度")
    @jakarta.validation.constraints.Digits(integer = 14, fraction = 10, message = "请检查授信额度")
    private java.math.BigDecimal creditLimit;

    /** 凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查凭证科目")
    private String voucherSubjectName;

    /** 凭证科目关联 ID，未关联时保留原文字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectName")
    @Positive(message = "请检查凭证科目")
    @SerializeAsString
    private Long voucherSubjectId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注")
    private String remark;

}
