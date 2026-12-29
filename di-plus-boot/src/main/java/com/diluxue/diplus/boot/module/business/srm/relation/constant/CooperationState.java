package com.diluxue.diplus.boot.module.business.srm.relation.constant;

/**
 * 合作状态。所有人工变更统一进入申请人审批矩阵。
 * @author Codex
 * @since 2026/12/29
 */
public enum CooperationState {
    /** 待考察。 */
    OBSERVING,
    /** 打样中。 */
    SAMPLING,
    /** 试单中。 */
    TRIAL,
    /** 正式合作。 */
    FORMAL,
    /** 限制合作。 */
    LIMITED,
    /** 暂停合作。 */
    PAUSED,
    /** 已淘汰。 */
    ELIMINATED
}
