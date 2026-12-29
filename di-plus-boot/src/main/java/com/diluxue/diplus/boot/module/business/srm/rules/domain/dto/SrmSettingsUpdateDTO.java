package com.diluxue.diplus.boot.module.business.srm.rules.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.List;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 单独修改部门、审批人和评估模式。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRules", purpose = FieldResource.Purpose.UPDATE)
public class SrmSettingsUpdateDTO {
    /** 规则标识。 */
    @Schema(description = "规则标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 并发版本。 */
    @Schema(description = "并发版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    private Integer version;

    /** 审批依据或停用原因。 */
    @Schema(description = "审批依据或停用原因")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank @Size(max = 500)
    private String reason;

    /** 开发部门。 */
    @Schema(description = "开发部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long devDepartmentId;

    /** 供应链部门。 */
    @Schema(description = "供应链部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long supplyDepartmentId;

    /** 开发含下级。 */
    @Schema(description = "开发含下级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean devIncludeChildren;

    /** 供应链含下级。 */
    @Schema(description = "供应链含下级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean supplyIncludeChildren;

    /** 开发评分员。 */
    @Schema(description = "开发评分员")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeElementsAsString
    private List<Long> devScorerIds;

    /** 供应链评分员。 */
    @Schema(description = "供应链评分员")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeElementsAsString
    private List<Long> supplyScorerIds;

    /** 开发中心评分审批人。 */
    @Schema(description = "开发中心评分审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long devApproverId;

    /** 供应链中心评分审批人。 */
    @Schema(description = "供应链中心评分审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long supplyApproverId;

    /** 供应链总监。 */
    @Schema(description = "供应链总监")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long firstDirectorId;

    /** 设计总监。 */
    @Schema(description = "设计总监")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long secondDirectorId;

    /** 财务审批人。 */
    @Schema(description = "财务审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long financeId;

    /** 接手人。 */
    @Schema(description = "接手人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long successorId;

    /** 评估周期。 */
    @Schema(description = "评估周期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String reviewMode;

    /** 截止天数。 */
    @Schema(description = "截止天数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer reviewDueDays;
}
