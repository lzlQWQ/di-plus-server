package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 已审核订单调整申请，仅接受已有明细的 PO 和件数变更。 */
@Data
public class ProductionAdjustmentDTO extends OrderActionDTO {
    /** 已审订单用料调整只接收原单版本和变更行，不允许申请替换款号、物料或者价格。 */
    @Data
    @lombok.EqualsAndHashCode(callSuper = true)
    public static class Bom extends OrderActionDTO {
        /** 同一物料可能用于不同部位，以原单稳定行键区分。 */
        @NotEmpty @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private List<@NotNull @Valid Consumption> rows;
    }

    /** 单耗和损耗率仅提交变更值，省略时保留原值。 */
    public record Consumption(@NotNull @Positive Long id,
                              @Positive @Digits(integer = 12, fraction = 8) BigDecimal quantity,
                              @PositiveOrZero @Digits(integer = 12, fraction = 8) BigDecimal lossRate) {}

    @NotEmpty @Size(max = 500)
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Change> changes;

    /** 未提供的列保留原值。 */
    @Data
    public static class Change {
        @NotNull @Positive @SerializeAsString
        private Long id;
        @Size(max = 120)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String po;
        @Positive @Digits(integer = 12, fraction = 0)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quantity;
    }
}
