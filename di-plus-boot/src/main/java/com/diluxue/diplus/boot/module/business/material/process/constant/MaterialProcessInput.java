package com.diluxue.diplus.boot.module.business.material.process.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 原料录入方式，沿用开发工序中的数值语义。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum MaterialProcessInput implements BaseEnum {
    /** 比例录入时，有原料的工序必须填满百分之一百。 */
    RATIO(1, "按比例"),
    /** 用量按各原料自己的计量单位填写。 */
    QUANTITY(2, "按用量");

    /** 持久化录入方式。 */
    private final Integer value;
    /** 界面、导出共同展示文字。 */
    private final String desc;
}
