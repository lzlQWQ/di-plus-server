package com.diluxue.diplus.boot.module.business.srm.score.constant;


import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 分类评分的申请类型。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmScoreKind implements BaseEnum {
    /** 首评。 */
    FIRST("首评"),
    /** 复评。 */
    REVIEW("复评");

    /** 界面说明。 */
    private final String desc;

    /** 取枚举标识 -> 返回存储编码。 */
    @Override
    public String getValue() {
        // 数据库存储与接口共用编码。
        return name();
    }
}
