package com.diluxue.diplus.boot.module.business.stock.packing.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 唛头和每箱备注可独立修改，专用动作不能修改来源或明细。
 * @author DiPlus
 * @since 2026/12/29
 */
public record PackingUpdateDTO(@Positive @NotNull Long id, @PositiveOrZero @NotNull Integer version,
        @Size(max = 200) @AuditField(policy = AuditFieldPolicy.IGNORE) String mark,
        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions,
        @Size(max = 5000) @AuditField(policy = AuditFieldPolicy.IGNORE) List<@NotNull @Valid Box> boxes) {
    /** 按持久化箱贴主键更新动态值，禁止串箱。 */
    public record Box(@Positive @NotNull Long id, Map<String, List<String>> rowExtensions) {}

    /** 参与合箱或解除合箱的原计划和当前版本。 */
    public record Member(@SerializeAsString @Positive @NotNull Long id, @PositiveOrZero @NotNull Integer version) {}

    /** 外箱过账扫描所有内箱，解除合箱只扫描一个外箱码。 */
    public record Bundle(
            @NotNull @Size(min = 2, max = 20) List<@NotNull @Valid Member> plans,
            @NotNull @Size(min = 1, max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
            List<@NotBlank @Size(max = 40) String> codes) {}

    /** 过账传整单箱码，稽查传单箱所有件码，重组传拆出的件码。 */
    public record Action(@Positive @NotNull Long id, @PositiveOrZero @NotNull Integer version,
            @Size(max = 40) @AuditField(policy = AuditFieldPolicy.IGNORE) String boxCode,
            @Size(max = 40) @AuditField(policy = AuditFieldPolicy.IGNORE) String pieceCode,
            @Size(max = 40) @AuditField(policy = AuditFieldPolicy.IGNORE) String targetBox,
            @Positive @Digits(integer = 9, fraction = 3) BigDecimal weight,
            @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> boxDefaults,
            @Size(max = 5000) @AuditField(policy = AuditFieldPolicy.IGNORE) List<@NotBlank @Size(max = 40) String> codes) {}
}
