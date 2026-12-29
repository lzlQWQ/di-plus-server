package com.diluxue.diplus.boot.module.business.quality.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 检验项目默认带入的物测来源类别，与抽检方案中的 AQL 档位独立。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum PhysicalType implements BaseEnum {
    FABRIC("面料"),
    ACCESSORY("辅料"),
    FINISHED("成品");

    /** 界面和工作簿的中文类别。 */
    private final String desc;

    /** 使用常量名称作为稳定的检验项目配置值。 */
    @Override
    public String getValue() {
        return name();
    }
}
