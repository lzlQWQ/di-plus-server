package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;

/**
 * 单件扫码过账。数量、方向、借单及制单人均由服务器确定。
 * @author DiPlus
 * @since 2026/12/29
 */
public record SampleStockAddDTO(
        @NotNull @Positive @SerializeAsString Long sourceId,
        @NotNull @PositiveOrZero Integer version,
        @NotNull @Positive @SerializeAsString Long warehouseId,
        @NotBlank @Size(max=64) @AuditField(policy=AuditFieldPolicy.IGNORE) String pieceCode,
        @Positive @SerializeAsString Long eventId) {
}
