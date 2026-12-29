package com.diluxue.diplus.boot.module.business.pieces.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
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
    /** 收货时的箱码快照，普通入库可省略，批量收货每张票均须提供。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    @Pattern(regexp = "[^\\p{Cc}]+", message = "箱码不能包含控制字符")
    private String boxCode;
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

    /** 同仓多箱收货只承载各张独立入库草稿，明细沿用原校验和动态字段。 */
    @Data
    public static class Receipts {
        /** 限制同一事务持有的工票锁数量，逐票执行新增校验。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        @Size(min = 1, max = 50)
        private List<@NotNull @Valid PieceAddDTO> rows;
    }

    /** 批量状态动作与新增隔离，避免接受数量、仓库等建单参数。 */
    @Data
    public static class Actions {
        /** 只收单据标识和预期版本，不接受客户端传入工票关系。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        @Size(min = 1, max = 50)
        private List<@NotNull @Valid Action> rows;
    }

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
