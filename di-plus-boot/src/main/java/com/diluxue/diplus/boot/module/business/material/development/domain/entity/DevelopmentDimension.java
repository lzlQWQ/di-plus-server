package com.diluxue.diplus.boot.module.business.material.development.domain.entity;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 允许选中的独立审批维度。
 * @author Codex
 * @since 2026/12/30
 */
@Getter
@RequiredArgsConstructor
public enum DevelopmentDimension implements BaseEnum {
    /** 质量。 */
    QUALITY("质量", "qualityState"),
    /** 颜色。 */
    COLOR("颜色", "colorState"),
    /** 价格。 */
    PRICE("价格", "priceState");

    /** 业务展示名称。 */
    private final String desc;
    /** 对应的独立状态授权项。 */
    private final String field;

    /** 读取枚举名称 -> 提供统一的稳定接口值。 */
    @Override
    public String getValue() {
        // 数据库和开放接口均沿用同一枚举取值。
        return name();
    }
}
