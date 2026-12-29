package com.diluxue.diplus.boot.module.business.pieces.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class PieceAddDTO {
    /** 工票。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @SerializeAsString
    private Long ticketId;
    /** 仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @SerializeAsString
    private Long warehouseId;
    /** 调入仓。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long targetWarehouseId;
    /** 原入库单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long sourceId;
    /** 委外加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long factoryId;
    /** 业务件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Digits(integer = 8, fraction = 0)
    private BigDecimal quantity;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 300)
    private String remark;
    /** 工票版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @PositiveOrZero
    private Integer ticketVersion;
    /** 生产单入口指定行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long productionLineId;
    /** 自定义列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private Map<String, List<String>> extensions;

    /** 状态推进只接收主键和原版本，禁止夹带业务字段。 */
    @Data
    public static class Action {
        /** 专账主键。 */
        @NotNull @Positive @SerializeAsString
        private Long id;
        /** 待核验的单据版本。 */
        @NotNull @PositiveOrZero
        private Integer version;
    }
}
