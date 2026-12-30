package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/** 批次追溯只投影已授权的占用来源、合并方向和批号，不包含来源单原始对象。
 * @param referenceModule 原单所属的动态字段资源，仅在管理端原单号可见且有真实单头时提供
 * @param documentId 与资源配对的原单主键字符串，与占用明细 id 分开
 * @author DiPlus
 * @since 2026/12/29
 */
public record FinishedLotVO(String id, String sourceKind, String sourceNumber, String sourceStatus,
        String sourceQuantity, String oldBatch, String newBatch, String eventTime,
        @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) @AuditField(policy = AuditFieldPolicy.IGNORE)
        String referenceModule,
        @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) @AuditField(policy = AuditFieldPolicy.IGNORE)
        String documentId) {
    /** 执行流程：保留预留、改批等既有调用的八项追溯值 -> 不提供未经原单核验的引用键。 */
    public FinishedLotVO(String id, String sourceKind, String sourceNumber, String sourceStatus,
            String sourceQuantity, String oldBatch, String newBatch, String eventTime) {
        // 原有来源只有记录主键，不允许推断单据身份。
        this(id, sourceKind, sourceNumber, sourceStatus, sourceQuantity, oldBatch, newBatch, eventTime, null, null);
    }

    /** 确认窗口还需显示最新实存，但提交体不能接受调整数量。 */
    public record Preview(String id, String batch, String eventMark, String revision, String balance) {}
}
