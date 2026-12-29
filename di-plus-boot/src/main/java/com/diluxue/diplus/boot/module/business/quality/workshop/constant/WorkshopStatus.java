package com.diluxue.diplus.boot.module.business.quality.workshop.constant;

import lombok.RequiredArgsConstructor;

/**
 * 车间检验阶段。字符串同时用作单据持久化值及查询条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@RequiredArgsConstructor
public enum WorkshopStatus {
    /** 已扫码。 */
    DRAFT("草稿"),
    /** 已锁定委派人。 */
    ASSIGNED("已委派"),
    /** 已确认件数。 */
    CONFIRMED("已确认"),
    /** 已可供工资选取。 */
    RESULT("已出结果"),
    /** 已释放派工。 */
    VOID("已作废");

    /** 仅供导出展示。 */
    public final String label;
}
