package com.diluxue.diplus.boot.module.business.srm.rules.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 从高至低固定比较顺序，供判级与试算共用。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmGradeEnum implements BaseEnum {
    S("战略"), A("优秀"), B("良好"), C("合格"), D("待改善"), E("不合格");

    /** 等级业务含义。 */
    private final String desc;

    /** 按枚举顺序判级 -> 返回对外等级。 */
    @Override
    public String getValue() {
        // 数据库和评分中心使用同一字符等级。
        return name();
    }
}
