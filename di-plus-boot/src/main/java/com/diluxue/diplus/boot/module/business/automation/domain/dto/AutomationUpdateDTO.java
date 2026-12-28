package com.diluxue.diplus.boot.module.business.automation.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 公司自动化增量设置。省略的字段保持原值，提交空串仅表示清空可空配置。
 * @author Codex
 * @since 2026/12/28
 */
public record AutomationUpdateDTO(
        @NotNull @Positive Integer version,
        @NotEmpty @Size(max = 256) @AuditField(policy = AuditFieldPolicy.IGNORE)
        List<@NotNull @Valid Change> changes) {

    /** 逐项传递字符串，避免标识和定点数在浏览器中丢失精度。 */
    public record Change(@NotNull @Pattern(regexp = "[a-z][A-Za-z0-9]{1,59}") String code,
                         @NotNull @Size(max = 80) @AuditField(policy = AuditFieldPolicy.IGNORE) String value) {}
}
