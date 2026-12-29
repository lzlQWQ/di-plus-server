package com.diluxue.diplus.boot.module.business.sales.packaging.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 旧衣智箱规单位对照。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum BoxUnitEnum implements BaseEnum {
    /** 公分。 */
    CM("cm", "公分"),
    /** 英寸。 */
    INCH("in", "英寸"),
    /** 毫米。 */
    MM("mm", "毫米");

    /** 来源系统编码。 */
    private final String value;
    /** 业务显示名称。 */
    private final String desc;
}
