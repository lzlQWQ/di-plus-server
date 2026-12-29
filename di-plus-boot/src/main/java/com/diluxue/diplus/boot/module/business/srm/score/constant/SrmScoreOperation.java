package com.diluxue.diplus.boot.module.business.srm.score.constant;


import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 分类评分的生效动作。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmScoreOperation implements BaseEnum {
    /** 初始化。 */
    INIT("初始化"),
    /** 评分批准。 */
    APPROVED("评分批准"),
    /** 淘汰。 */
    ELIMINATED("淘汰"),
    /** 重算。 */
    RECALCULATED("重算"),
    /** 受控导入。 */
    IMPORTED("受控导入");

    /** 界面说明。 */
    private final String desc;

    /** 取枚举标识 -> 返回存储编码。 */
    @Override
    public String getValue() {
        // 数据库存储与接口共用编码。
        return name();
    }
}
