package com.diluxue.diplus.boot.module.business.material.development.domain.entity;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 面料开发单审核、关闭及逆向流转。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum DevelopmentStatus implements BaseEnum {
    /** 允许维护。 */
    DRAFT("待审核"),
    /** 冻结面料要求。 */
    APPROVED("已审核"),
    /** 审核后关闭。 */
    CLOSED("已结案");
    /** 列表导出名称。 */
    private final String desc;
    /** 返回数据库存储的固定代码。 */
    public String getValue() {
        // 以枚举名称作为稳定状态码。
        return name();
    }
}
