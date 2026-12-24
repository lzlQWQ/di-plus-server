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
