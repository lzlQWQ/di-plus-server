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
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/**
 * 按版本保留十项标准。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRuleItem", name = "评分项目", purpose = FieldResource.Purpose.OUTPUT)
public class SrmRuleItemBO {
    /** 项目编码。 */
    @Schema(description = "项目编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目编码", editable = false, order = 1)
    @NotBlank @Size(max = 20)
    private String code;

    /** 评分中心。 */
    @Schema(description = "评分中心")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分中心", editable = false, order = 2)
    @NotBlank @Pattern(regexp = "DEV|SUPPLY")
    private String center;

    /** 项目名称。 */
    @Schema(description = "项目名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目名称", editable = false, order = 3)
    @NotBlank @Size(max = 60)
    private String name;

    /** 评分标准。 */
    @Schema(description = "评分标准")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分标准", editable = false, order = 4)
    @NotBlank @Size(max = 500)
    private String description;

    /** 排列顺序。 */
    @Schema(description = "排列顺序")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排列顺序", editable = false, order = 5)
    @NotNull @Min(1) @Max(999)
    private Integer sort;

    /** 项目权重百分比。 */
    @Schema(description = "项目权重百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目权重百分比", editable = false, order = 6)
    @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
    private BigDecimal weight;

    /** 必填。 */
    @Schema(description = "必填")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "必填", editable = false, order = 7)
    @NotNull
    private Boolean required;

    /** 评分项目独立新增授权目录，仅供字段权限服务登记。 */
    @FieldResource(value = "srmRuleItemCreate", name = "评分项目·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 项目编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目编码", editable = true, order = 1)
        private String code;

        /** 评分中心。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分中心", editable = true, order = 2)
        private String center;

        /** 项目名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目名称", editable = true, order = 3)
        private String name;

        /** 评分标准。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分标准", editable = true, order = 4)
        private String description;

        /** 排列顺序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排列顺序", editable = true, order = 5)
        private Integer sort;

        /** 项目权重百分比。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目权重百分比", editable = true, order = 6)
        private BigDecimal weight;

        /** 必填。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "必填", editable = true, order = 7)
        private Boolean required;
    }
}
