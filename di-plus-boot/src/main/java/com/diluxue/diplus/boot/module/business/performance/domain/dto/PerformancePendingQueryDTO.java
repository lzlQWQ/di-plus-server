package com.diluxue.diplus.boot.module.business.performance.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 只将有权查看的已完成任务纳入待结查询。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "orderTask", value = {"number", "productionNo:productionId", "title", "completedAt"})
public class PerformancePendingQueryDTO extends PageParam {
    /** 任务单号筛选。 */
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
}
