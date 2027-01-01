package com.diluxue.diplus.boot.module.business.workpay.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 工资计件来源，使用枚举原名持久化。 */
@Getter
@RequiredArgsConstructor
public enum WorkpayKind {
    /** 裁床工票。 */
    CUT("裁床工票"),
    /** 派工计件。 */
    DISPATCH("派工计件"),
    /** 质检计件。 */
    QUALITY("质检计件"),
    /** 临时工序。 */
    TEMP("临时工序"),
    /** 计时工单，数量及价格由已财核来源提供。 */
    TIMED("计时工单"),
    /** 手工计时工资，保留原有口径。 */
    HOURS("计时工资");
    /** 工作簿和变更记录使用的中文名。 */
    private final String title;
}
