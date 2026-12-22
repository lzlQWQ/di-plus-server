package com.diluxue.diplus.boot.module.business.product.item.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 图片用途。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Getter
@RequiredArgsConstructor
public enum ProductImageTypeEnum implements BaseEnum {

    /** 正面。 */
    FRONT(1, "正面"),
    /** 背面。 */
    BACK(2, "背面"),
    /** 其他。 */
    OTHER(3, "其他");

    /** 持久化的类型编码。 */
    private final Integer value;

    /** 页面使用的中文说明。 */
    private final String desc;
}
