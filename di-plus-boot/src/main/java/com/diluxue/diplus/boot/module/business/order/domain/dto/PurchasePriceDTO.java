package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 已审采购单只允许修改明细原币单价，原因随版本归档。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class PurchasePriceDTO {
    /** 待财审采购单主键。 */
    @NotNull @Positive @SerializeAsString
    private Long id;
    /** 所见单头版本，防止同一单价重复调整。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 采购调价原因，仅保留于授权的调整轨迹。 */
    @NotBlank @Size(max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
    /** 本次调整明细，不接受增删行。 */
    @NotEmpty @Size(max = 500) @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Change> changes;

    /** 原单明细和新价，不允许指定其他来源、数量或金额。 */
    @Data
    public static class Change {
        /** 已保存在当前采购单上的明细。 */
        @NotNull @Positive @SerializeAsString
        private Long id;
        /** 原币单价，保留已确认的零价。 */
        @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 8)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal price;
    }
}
