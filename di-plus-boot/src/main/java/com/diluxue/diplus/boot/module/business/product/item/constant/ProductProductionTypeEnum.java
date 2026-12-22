package com.diluxue.diplus.boot.module.business.product.item.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 生产类型。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Getter
@RequiredArgsConstructor
public enum ProductProductionTypeEnum implements BaseEnum {

    /** 自制。 */
    SELF(1, "自制"),
    /** 外发加工。 */
    OUTSOURCED(2, "外发加工"),
    /** 外购。 */
    PURCHASE(3, "外购");

    /** 持久化的类型编码。 */
    private final Integer value;

    /** 页面使用的中文说明。 */
    private final String desc;
}
