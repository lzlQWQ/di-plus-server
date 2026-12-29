package com.diluxue.diplus.boot.module.business.srm.relation.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 单次申请仅允许一个操作。权限与审批路由均根据操作确定。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum RelationAction {
    /** 追加未关联过的分类。 */
    ADD("add"),
    /** 改为主要分类。 */
    PRIMARY("primary"),
    /** 解除组合。 */
    REMOVE("remove"),
    /** 保留原关联标识和评分恢复。 */
    RESTORE("restore"),
    /** 调整合作状态。 */
    STATE("state"),
    /** 新任确认的交接。 */
    TRANSFER("transfer");

    /** 写入动作的权限后缀。 */
    private final String permission;
}
