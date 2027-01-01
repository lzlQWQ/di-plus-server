package com.diluxue.diplus.boot.module.business.material.process.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 工序档案所属原单。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum MaterialProcessOwner implements BaseEnum {
    /** 面料开发单。 */
    DEVELOPMENT("面料开发单"),
    /** 正式面料。 */
    FABRIC("正式面料");

    /** 中文展示名称。 */
    private final String desc;

    /** 输出稳定编码，展示文字变更不改变接口值。 */
    @Override
    public String getValue() {
        // 持久化和开放接口使用完全相同的代码。
        return name();
    }
}
