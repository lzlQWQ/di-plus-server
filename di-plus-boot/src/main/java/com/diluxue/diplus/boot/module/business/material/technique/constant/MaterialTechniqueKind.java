package com.diluxue.diplus.boot.module.business.material.technique.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 面料工艺目录五类业务含义，同一类型内按上级划分编码空间。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum MaterialTechniqueKind implements BaseEnum {
    /** 面料类型及结构。 */
    TYPE("面料类型"),
    /** 颜色效果及色彩。 */
    EFFECT("颜色效果"),
    /** 面料成分分类。 */
    INGREDIENT("面料成分"),
    /** 弹性属性。 */
    ELASTIC("弹性属性"),
    /** 公司自定义属性。 */
    CUSTOM("自定义属性");

    /** 业务界面和导出的中文名称。 */
    private final String desc;

    /** 持久化类型标识 -> 取枚举常量名，避免显示文字改动影响既有目录。 */
    @Override
    public String getValue() {
        // 接口与持久化使用相同的稳定字符串标识。
        return name();
    }
}
