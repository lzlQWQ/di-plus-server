package com.diluxue.diplus.boot.module.business.performance.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 绩效规则和核算单的状态，跨资源写入时独立限定取值。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum PerformanceStatus implements BaseEnum {
    /** 草稿。 */
    DRAFT("草稿"),
    /** 已审核。 */
    APPROVED("已审核"),
    /** 已关单。 */
    CLOSED("已关单"),
    /** 已恢复。 */
    RELEASED("已恢复"),
    /** 已删除。 */
    VOID("已删除");

    /** 列表和导出共用中文描述。 */
    private final String desc;

    /** 使用稳定枚举名 -> 持久化或参与条件比较。 */
    @Override
    public String getValue() {
        // 仅返回数据库编码。
        return name();
    }
}
