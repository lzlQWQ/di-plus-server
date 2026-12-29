package com.diluxue.diplus.boot.module.business.quality.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 固定两个三级结构，移动只允许选择指定上级，结构上排除循环。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum CriterionKind implements BaseEnum {
    CATEGORY("项目类别", null),
    ITEM("检验项目", CATEGORY),
    LEVEL("级别值域", ITEM),
    CRAFT("工艺节点", null),
    CONTENT("检验内容", CRAFT),
    BAD("不良定义", CONTENT);

    private final String desc;
    private final CriterionKind parent;

    /** 持久化与接口均以常量名作为稳定标识。 */
    @Override
    public String getValue() {
        return name();
    }
}
