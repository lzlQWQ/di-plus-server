package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/** 申购分批转采购，只接收来源键、并发条件和本次指派。 */
@Data
public class RequisitionPurchaseDTO {
    /** 申购单主键。 */
    @NotNull @Positive @SerializeAsString
    private Long id;

    /** 选择申购时的单据版本。 */
    @NotNull @PositiveOrZero
    private Integer version;

    /** 本次勾选的申购明细，同一行可在后续批次另选供应商。 */
    @Valid @NotEmpty @Size(max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Selection> lines;

    /** 供应商和数量受目标采购单新增权限约束，已转量只作校验。 */
    @Data
    public static class Selection {
        /** 本次用户确认低等级提示，不能由申购建议自动产生。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Boolean selectionConfirmed;

        /** 选用限制合作供方的理由，随选商事件保存。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 500)
        private String selectionReason;

        /** 候选版本仅用于复核当前选择，不向单据写入供方评级。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 128)
        private String selectionStamp;

        /** 原申购行主键。 */
        @NotNull @Positive @SerializeAsString
        private Long id;

        /** 本次采购供应商。 */
        @NotNull @Positive @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Long partyId;

        /** 本次采购量。 */
        @NotNull @Positive @Digits(integer = 12, fraction = 8)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quantity;

        /** 选单时的已转采购量，防止他人调整或释放占用后沿用旧数。 */
        @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 8)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal purchasedQuantity;
    }
}
