package com.diluxue.diplus.boot.module.business.finance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/**
 * 批量财审、驳回及开票均逐单校验版本，最多一百张。
 * @author DiPlus
 * @since 2026/12/29
 */
public record ReceivableUpdateDTO(
        @NotEmpty @Size(max = 100) List<FinanceUpdateDTO.@Valid @NotNull Transition> documents,
        @Size(max = 64) @AuditField(policy = AuditFieldPolicy.IGNORE) String invoiceNo,
        @Size(min = 2, max = 20) @AuditField(policy = AuditFieldPolicy.IGNORE)
        List<FinanceUpdateDTO.@Valid @NotNull InvoicePart> invoiceParts) {
    /** 兼容原批量单票及审批请求。 */
    public ReceivableUpdateDTO(List<FinanceUpdateDTO.Transition> documents, String invoiceNo) {
        this(documents, invoiceNo, null);
    }
    /** 关闭及恢复同时提交销售单和待收状态版本，首次关闭版本为零。 */
    public record Pool(@NotNull @Positive @SerializeAsString Long id,
                       @NotNull @PositiveOrZero Integer version,
                       @NotNull @PositiveOrZero Integer poolVersion) {}
}
