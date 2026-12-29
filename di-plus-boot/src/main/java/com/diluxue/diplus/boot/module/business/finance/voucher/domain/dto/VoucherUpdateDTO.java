package com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

/** 省略的字段保留原值，文本清空传空串。生成、导入和手工制证各自约束来源。 */
public record VoucherUpdateDTO(@SerializeAsString @Positive Long id, @PositiveOrZero Integer version,
        @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=100) String name, @SerializeAsString @Positive Long bookId,
        @Size(max=32) String sourceType, @SerializeAsString @Positive Long debitId, @SerializeAsString @Positive Long creditId,
        @SerializeAsString @Positive Long templateId, @PositiveOrZero Integer templateVersion,
        @SerializeAsString @Positive Long sourceId, @PositiveOrZero Integer sourceVersion,
        @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=80) String externalNo, LocalDate date,
        @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=300) String remark,
        @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(min=2,max=200) List<@Valid @NotNull Line> lines,
        @AuditField(policy=AuditFieldPolicy.IGNORE) Map<String,List<String>> extensions,
        @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(min=1,max=100) List<@Valid @NotNull Source> sources,
        @SerializeAsString @PositiveOrZero Long adjustmentId) {
    /** 合并制证只接收来源主键和选单版本，不接受客户端金额。 */
    public record Source(@SerializeAsString @Positive @NotNull Long id, @PositiveOrZero @NotNull Integer version) {}
    /** 单侧分录，数字限制与数据库两位本币精度一致。 */
    public record Line(@SerializeAsString @Positive Long id, @SerializeAsString @Positive Long subjectId,
            @Digits(integer=21,fraction=2) @PositiveOrZero BigDecimal debit,
            @Digits(integer=21,fraction=2) @PositiveOrZero BigDecimal credit, @Size(max=200) String memo,
            @AuditField(policy=AuditFieldPolicy.IGNORE) Map<String,List<String>> rowExtensions) {}
    /** 动作使用期望版本；模拟失败仅供本地联调。 */
    public record Action(@SerializeAsString @Positive @NotNull Long id, @PositiveOrZero @NotNull Integer version,
                         Boolean simulateFailure) {}
    /** 同事务审核，失败不保留部分成功。 */
    public record Batch(@NotNull @Size(min=1,max=100) List<@Valid @NotNull Action> items) {}
    /** 上级为空时移回根节点。 */
    public record Parent(@SerializeAsString @Positive @NotNull Long id, @PositiveOrZero @NotNull Integer version,
                         @SerializeAsString @Positive Long parentId) {}
}
