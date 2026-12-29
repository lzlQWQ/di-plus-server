package com.diluxue.diplus.boot.module.business.stock.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/**
 * 只允许提交用户确认过的批号、原流水版本和改批版本，禁止传入金额、仓库及调整数量。
 * @author DiPlus
 * @since 2026/12/29
 */
public record FinishedLotUpdateDTO(
        @AuditField(policy = AuditFieldPolicy.IGNORE) @NotEmpty @Size(max = 100) List<@NotNull @Valid Snapshot> lots,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String newBatch, @Positive Long targetId) {
    /** 读取与提交使用相同十进制文本，避免高位主键失真。 */
    public record Snapshot(@NotNull @Pattern(regexp = "[1-9][0-9]{0,18}") String id,
            @NotBlank @Size(max = 200) String batch,
            @NotNull @Pattern(regexp = "[0-9]{1,19}") String eventMark,
            @NotNull @Pattern(regexp = "[0-9]{1,19}") String revision) {}
}
