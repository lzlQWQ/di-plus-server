package com.diluxue.diplus.boot.module.business.workpay.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 工资状态，使用枚举原名持久化。 */
@Getter
@RequiredArgsConstructor
public enum WorkpayStatus {
    /** 草稿。 */
    DRAFT("草稿"),
    /** 已审核。 */
    APPROVED("已审核"),
    /** 已月结。 */
    POSTED("已月结"),
    /** 已作废。 */
    VOID("已作废");
    /** 工作簿和变更记录使用的中文名。 */
    private final String title;
}
