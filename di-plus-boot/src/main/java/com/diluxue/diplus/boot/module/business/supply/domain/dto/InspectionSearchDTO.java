package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 检验来源查询，未传来源按历史的采购收货处理。
 * @author Codex
 * @since 2026/12/28
 */
@Data
public class InspectionSearchDTO {
    /** 来源类型见 {@link InspectionSource}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private InspectionSource sourceType = InspectionSource.RECEIPT;
    /** 单号、物料编码或名称关键字。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 从物料详情发起时锁定的物料。 */
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long materialId;
    /** 采购明细主键，不是采购单头。 */
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long purchaseId;
    /** 原单反查时锁定的来源。 */
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long sourceId;
}
