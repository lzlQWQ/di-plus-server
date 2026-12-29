package com.diluxue.diplus.boot.module.business.performance.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 绩效规则和核算单的种类，跨资源写入时独立限定取值。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum PerformanceKind implements BaseEnum {
    /** 岗位绩效。 */
    POSITION("岗位绩效"),
    /** 工龄奖。 */
    TENURE("工龄奖"),
    /** 节点绩效。 */
    TASK("节点绩效"),
    /** 额外奖励。 */
    BONUS("额外奖励");

    /** 列表和导出共用中文描述。 */
    private final String desc;

    /** 使用稳定枚举名 -> 持久化或参与条件比较。 */
    @Override
    public String getValue() {
        // 仅返回数据库编码。
        return name();
    }
}
