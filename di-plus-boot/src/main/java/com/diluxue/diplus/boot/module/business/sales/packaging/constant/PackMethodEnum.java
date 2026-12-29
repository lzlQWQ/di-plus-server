package com.diluxue.diplus.boot.module.business.sales.packaging.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 旧衣智包装方式对照。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum PackMethodEnum implements BaseEnum {
    /** 混款混色。 */
    MIX_STYLE_COLOR(1, "混款混色"),
    /** 混款混码。 */
    MIX_STYLE_SIZE(2, "混款混码"),
    /** 混款混色混码。 */
    MIX_ALL(3, "混款混色混码"),
    /** 单色单码。 */
    SINGLE(4, "单色单码"),
    /** 混色混码。 */
    MIX_COLOR_SIZE(5, "混色混码");

    /** 来源系统编码。 */
    private final Integer value;
    /** 业务显示名称。 */
    private final String desc;
}
