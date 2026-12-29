package com.diluxue.diplus.boot.module.business.sales.packaging.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 旧衣智包材类型对照。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum BoxTypeEnum implements BaseEnum {
    /** 纸箱。 */
    CARTON(1, "纸箱"),
    /** 天地板。 */
    BOARD(2, "天地板");

    /** 来源系统编码。 */
    private final Integer value;
    /** 业务显示名称。 */
    private final String desc;
}
