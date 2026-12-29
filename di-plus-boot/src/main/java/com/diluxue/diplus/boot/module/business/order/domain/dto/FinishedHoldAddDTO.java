package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 只接受订单、配码行、批次及整件数量。仓库和商品由服务端重新确定。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class FinishedHoldAddDTO {
    /** 生产订单。 */
    @NotNull @Positive @SerializeAsString
    private Long id;
    /** 操作前版本。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 配码行。 */
    @NotNull @Positive @SerializeAsString
    private Long lineId;
    /** 库存批次。 */
    @NotNull @Positive @SerializeAsString
    private Long lotId;
    /** 实际占用件数。 */
    @NotNull @Positive @Digits(integer = 18, fraction = 0)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal quantity;

    /** 释放不接收可覆盖预留原值的字段。 */
    @Data
    public static class Release {
        /** 生产订单。 */
        @NotNull @Positive @SerializeAsString
        private Long id;
        /** 操作前版本。 */
        @NotNull @PositiveOrZero
        private Integer version;
        /** 原预留记录。 */
        @NotNull @Positive @SerializeAsString
        private Long holdId;
    }
}
