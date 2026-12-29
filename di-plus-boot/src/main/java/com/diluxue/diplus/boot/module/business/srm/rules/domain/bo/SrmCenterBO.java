package com.diluxue.diplus.boot.module.business.srm.rules.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.List;

/**
 * 组织与周期版本内容。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmCenterBO {
    /** 开发部门。 */
    @Schema(description = "开发部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long devDepartmentId;

    /** 供应链部门。 */
    @Schema(description = "供应链部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long supplyDepartmentId;

    /** 开发含下级。 */
    @Schema(description = "开发含下级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean devIncludeChildren = false;

    /** 供应链含下级。 */
    @Schema(description = "供应链含下级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean supplyIncludeChildren = false;

    /** 开发评分员。 */
    @Schema(description = "开发评分员")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Long> devScorerIds = List.of();

    /** 供应链评分员。 */
    @Schema(description = "供应链评分员")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Long> supplyScorerIds = List.of();

    /** 开发中心评分审批人。 */
    @Schema(description = "开发中心评分审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long devApproverId;

    /** 供应链中心评分审批人。 */
    @Schema(description = "供应链中心评分审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long supplyApproverId;

    /** 供应链总监。 */
    @Schema(description = "供应链总监")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long firstDirectorId;

    /** 设计总监。 */
    @Schema(description = "设计总监")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long secondDirectorId;

    /** 财务审批人。 */
    @Schema(description = "财务审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long financeId;

    /** 接手人。 */
    @Schema(description = "接手人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long successorId;

    /** 评估周期。 */
    @Schema(description = "评估周期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reviewMode;

    /** 截止天数。 */
    @Schema(description = "截止天数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer reviewDueDays;
}
