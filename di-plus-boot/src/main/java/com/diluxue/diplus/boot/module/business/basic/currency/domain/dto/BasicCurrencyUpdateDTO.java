package com.diluxue.diplus.boot.module.business.basic.currency.domain.dto;

import java.time.LocalDate;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 币种档案编辑输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "basicCurrency", purpose = FieldResource.Purpose.UPDATE)
public class BasicCurrencyUpdateDTO {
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

    /** 币种编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查币种编码", groups = FieldAccess.Update.class)
    @Size(max = 48, message = "请检查币种编码", groups = FieldAccess.Update.class)
    private String code;

    /** 币种名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查币种名称", groups = FieldAccess.Update.class)
    @Size(max = 80, message = "请检查币种名称", groups = FieldAccess.Update.class)
    private String name;

    /** 符号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 16, message = "请检查符号", groups = FieldAccess.Update.class)
    private String symbol;

    /** 本位币。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean baseFlag;

    /** 汇率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查汇率", groups = FieldAccess.Update.class)
    @Positive(message = "请检查汇率", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 10, message = "请检查汇率", groups = FieldAccess.Update.class)
    private BigDecimal exchangeRate;

    /** 汇率类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 60, message = "请检查汇率类型", groups = FieldAccess.Update.class)
    private String exchangeRateType;

    /** 买入汇率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查买入汇率", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 10, message = "请检查买入汇率", groups = FieldAccess.Update.class)
    private BigDecimal inExchangeRate;

    /** 卖出汇率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查卖出汇率", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 10, message = "请检查卖出汇率", groups = FieldAccess.Update.class)
    private BigDecimal outExchangeRate;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate beginDate;

    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate endDate;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean defaultFlag;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long standardId;
}
