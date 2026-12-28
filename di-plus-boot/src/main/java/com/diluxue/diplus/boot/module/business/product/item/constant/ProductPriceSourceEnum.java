package com.diluxue.diplus.boot.module.business.product.item.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 销售选价来源，按客户授权、价格类型和常规出货价的顺序取用。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@AllArgsConstructor
public enum ProductPriceSourceEnum implements BaseEnum {

    /** 客户专属的指定规格价。 */
    CUSTOMER("customer", "客户授权价"),

    /** 按客户档案价格类型确定的等级价。 */
    TIER("tier", "等级价"),

    /** 规格常规出货价。 */
    REGULAR("regular", "常规价");

    /** 选价接口的稳定编码。 */
    private final String value;

    /** 来源名称。 */
    private final String desc;
}
