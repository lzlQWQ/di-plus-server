package com.diluxue.diplus.boot.module.business.material.process.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 面料工序独立审核状态。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum MaterialProcessStatus implements BaseEnum {
    /** 草稿。 */
    DRAFT("草稿"),
    /** 已审核。 */
    APPROVED("已审核");

    /** 中文展示名称。 */
    private final String desc;

    /** 输出稳定编码，展示文字变更不改变接口值。 */
    @Override
    public String getValue() {
        // 持久化和开放接口使用完全相同的代码。
        return name();
    }
}
