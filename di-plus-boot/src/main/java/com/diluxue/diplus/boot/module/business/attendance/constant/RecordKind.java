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
public enum RecordKind implements BaseEnum {
    /** 周排班。 */
    SCHEDULE("周排班"),
    /** 调班。 */
    ADJUST("调班"),
    /** 打卡。 */
    CLOCK("打卡"),
    /** 补卡。 */
    CORRECTION("补卡"),
    /** 请假。 */
    LEAVE("请假"),
    /** 加班。 */
    OVERTIME("加班"),
    /** 点名。 */
    ROLL_CALL("点名"),
    /** 用工申请。 */
    APPLY("用工申请"),
    /** 参保记录。 */
    INSURANCE("参保记录"),
    /** 外出登记。 */
    OUTSIDE("外出登记");

    /** 用户界面显示名称。 */
    private final String desc;

    /** 取枚举名称 -> 用作持久化标识。 */
    @Override
    public String getValue() {
        return name();
    }
}
