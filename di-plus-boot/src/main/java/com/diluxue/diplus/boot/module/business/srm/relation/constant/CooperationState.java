package com.diluxue.diplus.boot.module.business.srm.relation.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 合作状态与选用限制。进入正式合作及限制状态，或从限制状态恢复时必须复核。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum CooperationState {
    /** 待考察。 */
    OBSERVING(false),
    /** 打样中。 */
    SAMPLING(false),
    /** 试单中。 */
    TRIAL(false),
    /** 正式合作。 */
    FORMAL(false),
    /** 限制合作。 */
    LIMITED(true),
    /** 暂停合作。 */
    PAUSED(true),
    /** 已淘汰。 */
    ELIMINATED(true);

    /** 退出本状态时是否仍需负责人批准。 */
    private final boolean restricted;

    /** 判断审批条件，检查目标 -> 核对原限制，异常原值须复核。 */
    public boolean needsApproval(CooperationState previous) {
        return this == FORMAL || restricted || previous == null || previous.restricted;
    }
}
