package com.diluxue.diplus.boot.module.business.srm.rules.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 不可变规则版本的流转状态。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmRuleStatusEnum implements BaseEnum {
    DRAFT("草稿"), ACTIVE("生效中"), ARCHIVED("已替代");

    /** 用于解释状态。 */
    private final String desc;

    /** 读取状态 -> 返回与数据库一致的字符串。 */
    @Override
    public String getValue() {
        // 状态按枚举原名传输。
        return name();
    }
}
