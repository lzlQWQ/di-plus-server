package com.diluxue.diplus.boot.module.business.material.development.domain.entity;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 开发明细单个维度的处理结果。
 * @author Codex
 * @since 2026/12/30
 */
@Getter
@RequiredArgsConstructor
public enum DevelopmentDecision implements BaseEnum {
    /** 待审。 */
    PENDING("待审"),
    /** 通过。 */
    APPROVED("通过"),
    /** 驳回。 */
    REJECTED("驳回");

    /** 业务展示名称。 */
    private final String desc;

    /** 读取枚举名称 -> 提供统一的稳定接口值。 */
    @Override
    public String getValue() {
        // 数据库和开放接口均沿用同一枚举取值。
        return name();
    }
}
