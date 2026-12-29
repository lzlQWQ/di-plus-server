package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService.Command;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Pattern;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.Map;
import java.util.List;

/**
 * 批次或卷逐行新增，原单号用于对照供应商送货单。
 * @param rows 一行一张供货记录，顺序与返回的主键一致
 * @author Codex
 * @since 2026/12/28
 */
public record DeliveryBatchDTO(@NotNull @Size(min = 1, max = 100) List<@Valid @NotNull Command> rows,
                               @AuditField(policy = AuditFieldPolicy.IGNORE)
                               @Pattern(regexp = "[0-9]{1,14}([.][0-9]{1,10})?") String allocation) {
    /** Excel 普通送货 -> 保留逐行录入的实际数量，不做比例换算。 */
    public DeliveryBatchDTO(List<Command> rows) {
        // 仅由交互式分配传入分摊总量。
        this(rows, null);
    }

    /** 已保存单据的独立动作，仅接受主键和读到的版本。 */
    public record Target(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 按扫码顺序提交多个辅料整框，单框业务字段与动态值沿用采购入库新增契约。 */
    public record Frames(@NotNull @Size(min = 1, max = 30) List<@Valid @NotNull Command> rows) {}

    /** 多批必须指定被撤的入库主键，旧单仅有一批时仍可按送货主键与版本撤签。 */
    public record Cancellation(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                               @Positive @SerializeAsString Long inboundId) {}

    /** 拆分数量与新批次由用户确认，原采购归属和赠量由服务端确定。 */
    public record Split(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
                        @AuditField(policy = AuditFieldPolicy.IGNORE)
                        @NotBlank @Pattern(regexp = "[0-9]{1,14}([.][0-9]{1,10})?") String quantity,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @NotBlank @Size(max = 200) String batch,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 64) String rollNumber,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {}

    /** 仅接受已入库批次和目的地，严禁客户端指定来源仓、数量或单价。 */
    public record Signature(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                            @NotNull @Positive @SerializeAsString Long inboundId,
                            @Positive @SerializeAsString Long targetWarehouseId,
                            @Positive @SerializeAsString Long targetBinId,
                            @Positive @SerializeAsString Long processId, @Positive @SerializeAsString Long processLineId) {}
}
