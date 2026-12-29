package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** 款号转报价和报价回写各自锁定来源版本。回写不接收客户端传入的价格或款号。 */
public final class SampleQuoteDTO {
    private SampleQuoteDTO() {}

    /** 仅复制已审样单工序，双方版本均须与用户所选一致。 */
    public record CraftCopy(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                            @NotNull @Positive @SerializeAsString Long sourceId, @NotNull @PositiveOrZero Integer sourceVersion) {}

    /** 本批次只要一款失败就回滚，不把客户或任一报价明细写入操作日志。 */
    public record Batch(@AuditField(policy=AuditFieldPolicy.IGNORE)
                        @NotEmpty @Size(max=20) List<@NotNull @Valid Draft> entries) {}

    /** 独立报价沿用单张新增的字段白名单和动态值。 */
    public record Draft(@NotNull @PositiveOrZero Integer styleVersion, @NotNull @Valid SampleUpdateDTO quote) {}

    /** 每笔回写都明确选择目标规格，无整款或模糊名称匹配。 */
    public record Transfers(@AuditField(policy=AuditFieldPolicy.IGNORE)
                            @NotEmpty @Size(max=100) List<@NotNull @Valid Transfer> entries) {}

    /** 旧金额非空且发生变化时，必须针对当前版本明确确认覆盖。 */
    public record Transfer(@NotNull @Positive @SerializeAsString Long quoteId,
                           @NotNull @PositiveOrZero Integer quoteVersion,
                           @NotNull @Positive @SerializeAsString Long skuId,
                           @NotNull @PositiveOrZero Integer skuVersion,
                           boolean replace) {}
}
