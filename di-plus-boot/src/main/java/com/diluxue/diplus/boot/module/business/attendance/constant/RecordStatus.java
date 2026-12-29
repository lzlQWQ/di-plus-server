package com.diluxue.diplus.boot.module.business.attendance.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 考勤可选值。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum RecordStatus implements BaseEnum {
    /** 待审。 */
    PENDING("待审"),
    /** 已审核。 */
    APPROVED("已审核"),
    /** 已驳回。 */
    REJECTED("已驳回"),
    /** 已作废。 */
    CANCELLED("已作废"),
    /** 已归岗。 */
    RESTORED("已归岗");

    /** 用户界面显示名称。 */
    private final String desc;

    /** 取枚举名称 -> 用作持久化标识。 */
    @Override
    public String getValue() {
        return name();
    }
}
