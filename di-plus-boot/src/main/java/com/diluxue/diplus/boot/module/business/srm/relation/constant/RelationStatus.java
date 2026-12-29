package com.diluxue.diplus.boot.module.business.srm.relation.constant;

/**
 * 组合变更工作流状态，退回、驳回、撤回均保留凭证，重新发起新单。
 * @author Codex
 * @since 2026/12/29
 */
public enum RelationStatus {
    /** 尚未完成全部节点。 */
    PENDING,
    /** 已生效。 */
    APPROVED,
    /** 驳回终止。 */
    REJECTED,
    /** 退回修正。 */
    RETURNED,
    /** 申请人撤回。 */
    WITHDRAWN
}
