package com.diluxue.diplus.boot.module.business.workpay.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 工资动作，使用枚举原名持久化。 */
@Getter
@RequiredArgsConstructor
public enum WorkpayAction {
    /** 新建。 */
    ADD("新建"),
    /** 修改。 */
    UPDATE("修改"),
    /** 调价。 */
    ADJUST("调价"),
    /** 审核。 */
    APPROVE("审核"),
    /** 撤审。 */
    REVOKE("撤审"),
    /** 月结。 */
    POST("月结"),
    /** 冲销月结。 */
    REVERSE("冲销月结"),
    /** 作废。 */
    VOID("作废");
    /** 工作簿和变更记录使用的中文名。 */
    private final String title;
}
