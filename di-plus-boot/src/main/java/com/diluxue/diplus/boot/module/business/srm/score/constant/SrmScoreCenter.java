package com.diluxue.diplus.boot.module.business.srm.score.constant;


import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 分类评分的评分中心。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmScoreCenter implements BaseEnum {
    /** 开发。 */
    DEV("开发"),
    /** 供应链。 */
    SUPPLY("供应链");

    /** 界面说明。 */
    private final String desc;

    /** 取枚举标识 -> 返回存储编码。 */
    @Override
    public String getValue() {
        // 数据库存储与接口共用编码。
        return name();
    }
}
