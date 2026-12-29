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
public enum RuleKind implements BaseEnum {
    /** 班次。 */
    SHIFT("班次"),
    /** 假别。 */
    LEAVE("假别"),
    /** 点名计划。 */
    ROLL_CALL("点名计划");

    /** 用户界面显示名称。 */
    private final String desc;

    /** 取枚举名称 -> 用作持久化标识。 */
    @Override
    public String getValue() {
        return name();
    }
}
