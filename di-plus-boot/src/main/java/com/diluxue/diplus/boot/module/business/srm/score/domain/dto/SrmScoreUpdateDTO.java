package com.diluxue.diplus.boot.module.business.srm.score.domain.dto;

import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreStatus;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审批或撤回，仅允许提交意见及版本。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmScore", purpose = FieldResource.Purpose.UPDATE)
public class SrmScoreUpdateDTO {
    /** 主键。 */
    @NotNull @Positive
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;

    /** 版本。 */
    @NotNull @PositiveOrZero
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;

    /** 审批结果，见 {@link SrmScoreStatus}。 */
    @Pattern(regexp = "APPROVED|REJECTED|RETURNED")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String decision;

    /** 办理意见。 */
    @NotBlank @Size(max = 500)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String opinion;

    /** 确认结果版本。 */
    @PositiveOrZero
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer confirmVersion;
}
