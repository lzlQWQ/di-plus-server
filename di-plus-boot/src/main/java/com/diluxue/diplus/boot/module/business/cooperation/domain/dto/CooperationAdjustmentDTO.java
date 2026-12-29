package com.diluxue.diplus.boot.module.business.cooperation.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Craft;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Installment;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Fee;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * 原单差量申请。省略字段保留，工序和分期以整组提交，空数组移除该组。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record CooperationAdjustmentDTO(@NotNull @Positive @SerializeAsString Long id,
        @NotNull @PositiveOrZero Integer version,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @NotBlank @Size(max = 300) String reason,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 20000) String contractText,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @PositiveOrZero @Digits(integer = 18, fraction = 8) BigDecimal extraFee,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 60) List<@NotNull @Valid Installment> installments,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 500) List<@NotNull @Valid Item> lines,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 60) List<@NotNull @Valid Fee> fees,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 20) List<@NotNull @Positive Long> contractFiles) {

    /** 差量行只收目标数价，不允许用申请换厂、换料、重置占用或替换来源。 */
    public record Item(@NotNull @Positive @SerializeAsString Long lineId,
            @Positive @Digits(integer = 18, fraction = 8) BigDecimal quantity,
            @PositiveOrZero @Digits(integer = 18, fraction = 8) BigDecimal price,
            @Size(max = 60) List<@NotNull @Valid Craft> crafts) {}

    /** 审批以原单版本和申请主键共同确认，审批人不得代改申请内容。 */
    public record Decision(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
            @NotNull @Positive @SerializeAsString Long adjustmentId) {}
}
