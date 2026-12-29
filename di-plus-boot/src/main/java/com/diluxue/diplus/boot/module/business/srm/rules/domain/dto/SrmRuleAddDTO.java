package com.diluxue.diplus.boot.module.business.srm.rules.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleItemBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleGradeBO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import java.math.BigDecimal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;

/**
 * 创建新的不可变规则版本。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRulesCreate", purpose = FieldResource.Purpose.CREATE)
public class SrmRuleAddDTO {
    /** 规则名称。 */
    @Schema(description = "规则名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank @Size(max = 100)
    private String name;

    /** 适用范围。 */
    @Schema(description = "适用范围")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank @Pattern(regexp = "COMPANY|FACTORY|SUPPLIER|面料|辅料|加工厂")
    private String scope;

    /** 生效日期。 */
    @Schema(description = "生效日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    private LocalDate effectiveDate;

    /** 开发权重百分比。 */
    @Schema(description = "开发权重百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
    private BigDecimal devWeight;

    /** 供应链权重百分比。 */
    @Schema(description = "供应链权重百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
    private BigDecimal supplyWeight;

    /** 供应链最低覆盖百分比。 */
    @Schema(description = "供应链最低覆盖百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
    private BigDecimal minCoverage;

    /** 评分项目。 */
    @Schema(description = "评分项目")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @Valid @NotNull @Size(min = 10, max = 10)
    private List<SrmRuleItemBO> items;

    /** 等级门槛。 */
    @Schema(description = "等级门槛")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @Valid @NotNull @Size(min = 6, max = 6)
    private List<SrmRuleGradeBO> grades;

    /** 动态字段。 */
    @Schema(description = "动态字段")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
}
