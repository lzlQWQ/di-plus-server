package com.diluxue.diplus.boot.module.business.srm.migration.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 逐行结果，持久化使用稳定英文编码。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum MigrationResult implements BaseEnum {
    /** 可导入。 */
    READY("可导入"),
    /** 已导入。 */
    SUCCESS("已导入"),
    /** 已跳过。 */
    SKIPPED("已跳过"),
    /** 预检异常。 */
    FAILED("预检异常");

    /** 后台显示用中文名称。 */
    private final String desc;

    /** 读取枚举名 -> 返回对账编码。 */
    @Override
    public String getValue() {
        // 编码与持久化列保持一致。
        return name();
    }
}
