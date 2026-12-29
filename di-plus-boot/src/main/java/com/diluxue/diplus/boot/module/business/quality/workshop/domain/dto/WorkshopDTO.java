package com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 扫码任务建档或调整。来源仅新建可传。
 * @author DiPlus
 * @since 2026/12/29
 */
public record WorkshopDTO(@Positive @SerializeAsString Long id,
                          @PositiveOrZero Integer version,
                          @Positive @SerializeAsString Long dispatchId,
                          @Positive @SerializeAsString Long projectId,
                          @Positive @SerializeAsString Long projectLineId,
                          @PositiveOrZero Integer projectVersion,
                          @Positive @SerializeAsString Long inspectorId,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 500) String remark,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String taskImages,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,List<String>> extensions) {
    /** 仅在确认时允许填写缺陷与件数。 */
    public record Transition(@NotNull @Positive @SerializeAsString Long id,
                             @NotNull @PositiveOrZero Integer version,
                             @PositiveOrZero @Digits(integer = 16, fraction = 0) BigDecimal badQty,
                             @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 500) String defect,
                             @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String confirmImages,
                             @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String resultImages) {}
}
