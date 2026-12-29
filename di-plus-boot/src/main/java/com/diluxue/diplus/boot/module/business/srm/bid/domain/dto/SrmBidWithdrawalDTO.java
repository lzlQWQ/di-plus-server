package com.diluxue.diplus.boot.module.business.srm.bid.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * 内部询价 · 撤回分配。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmBid", purpose = FieldResource.Purpose.UPDATE)
public class SrmBidWithdrawalDTO {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 分配记录。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long assignmentId;
    /** 原因或意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank
    @Size(max = 500)
    private String reason;
}
