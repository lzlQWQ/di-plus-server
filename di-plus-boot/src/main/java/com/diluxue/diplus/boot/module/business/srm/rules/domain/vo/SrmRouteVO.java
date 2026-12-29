package com.diluxue.diplus.boot.module.business.srm.rules.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

/**
 * 只读审批路线，仅提供可见人员。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmRouteVO {
    /** 评分中心。 */
    private String center;
    /** 仅作行键，不能替代人员姓名。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long scorerId;
    /** 范围内的评分员姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String scorerName;
    /** 范围内的实际审批人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String approverName;
    /** 转岗、节点失效或越权时的通用提示。 */
    private String reason;
}
