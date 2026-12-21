package com.diluxue.diplus.base.common.util;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 严格日期解析边界，确保提取工具后保持导入契约。
 * @author Codex
 * @since 2026/09/17
 */
class DateUtilTest {
    /** 合法日期。执行流程：解析闰日及正年份下界 -> 比对精确日期。 */
    @Test
    void strictDateAcceptsLeapDayAndPositiveYear() {
        // 闰年的二月二十九日不能被错误拒绝。
        assertEquals(LocalDate.of(2024, 2, 29), DateUtil.parseStrictDate("2024-02-29"));
        // 正年份一仍属于合法四位年份。
        assertEquals(LocalDate.of(1, 1, 1), DateUtil.parseStrictDate("0001-01-01"));
    }

    /** 非法日期。执行流程：逐项解析日历、年份和格式偏差 -> 全部返回空供调用方定位字段。 */
    @Test
    void strictDateRejectsInvalidCalendarAndFormat() {
        // 覆盖空值、非闰日、越界月份、非正年份与原文格式偏差。
        String[] invalid = {null, "", "2023-02-29", "2026-02-30", "2026-13-01", "0000-01-01",
                "-0001-01-01", "2026-9-01", " 2026-09-01", "2026-09-01 ", "2026/09/01"};
        // 每种错误独立验证，避免被前一个异常提前中止。
        for (String text : invalid) {
            // 失败只返回空，不泄露或重新包装原始敏感输入。
            assertNull(DateUtil.parseStrictDate(text));
        }
    }
}
