package com.diluxue.diplus.boot.module.business.srm.rules.domain.bo;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.math.BigDecimal;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;

/**
 * 同档三项均满足才能晋级。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRuleGrade", name = "等级门槛", purpose = FieldResource.Purpose.OUTPUT)
public class SrmRuleGradeBO {
    /** 等级。 */
    @Schema(description = "等级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级", editable = false, order = 1)
    @NotBlank @Pattern(regexp = "[SABCDE]")
    private String grade;

    /** 综合下限。 */
    @Schema(description = "综合下限")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "综合下限", editable = false, order = 2)
    @NotNull @DecimalMin("0") @DecimalMax("10") @Digits(integer = 2, fraction = 2)
    private BigDecimal total;

    /** 开发下限。 */
    @Schema(description = "开发下限")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发下限", editable = false, order = 3)
    @NotNull @DecimalMin("0") @DecimalMax("10") @Digits(integer = 2, fraction = 2)
    private BigDecimal dev;

    /** 供应链下限。 */
    @Schema(description = "供应链下限")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链下限", editable = false, order = 4)
    @NotNull @DecimalMin("0") @DecimalMax("10") @Digits(integer = 2, fraction = 2)
    private BigDecimal supply;

    /** 等级门槛独立新增授权目录，仅供字段权限服务登记。 */
    @FieldResource(value = "srmRuleGradeCreate", name = "等级门槛·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 等级。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级", editable = true, order = 1)
        private String grade;

        /** 综合下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "综合下限", editable = true, order = 2)
        private BigDecimal total;

        /** 开发下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发下限", editable = true, order = 3)
        private BigDecimal dev;

        /** 供应链下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链下限", editable = true, order = 4)
        private BigDecimal supply;
    }
}
