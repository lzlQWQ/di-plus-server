package com.diluxue.diplus.boot.module.business.task.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;

/**
 * 独立业务动作的窄输入，动作权限及受控值写权均在服务中复核。
 * @author DiPlus
 * @since 2026/12/28
 */
public final class OrderTaskActionDTO {
    private OrderTaskActionDTO() {}

    /** 接收或催办。 */
    public record Command(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}
    /** 改派。 */
    public record Assign(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                         @AuditField(policy = AuditFieldPolicy.IGNORE) @NotNull @Positive @SerializeAsString Long assigneeId) {}
    /** 完成说明。 */
    public record Complete(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                           @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 500) String result) {}
    /** 撤销必须说明原因。 */
    public record Cancel(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                         @AuditField(policy = AuditFieldPolicy.IGNORE) @NotBlank @Size(max = 500) String cancelReason) {}
}
