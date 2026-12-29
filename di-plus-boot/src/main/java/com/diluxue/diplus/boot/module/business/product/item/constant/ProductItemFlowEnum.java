package com.diluxue.diplus.boot.module.business.product.item.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 款号流转动作。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum ProductItemFlowEnum implements BaseEnum {

    /** 设计转正。 */
    FORMALIZE(1, "设计转正"),
    /** 转设计款。 */
    DESIGN(2, "转设计款"),
    /** 批量审核款号。 */
    APPROVE(3, "批量审核款号"),
    /** 批量撤审款号。 */
    REVOKE(4, "批量撤审款号"),
    /** 送审报价。 */
    QUOTE(5, "送审报价"),
    /** 撤回送审报价。 */
    UNQUOTE(6, "撤回送审报价"),
    /** 同步同类款。 */
    SYNC(7, "同步同类款"),
    /** 生成款色。 */
    COLORS(8, "生成款色");

    /** 持久化的类型编码。 */
    private final Integer value;

    /** 页面使用的中文说明。 */
    private final String desc;
}
