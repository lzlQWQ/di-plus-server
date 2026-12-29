package com.diluxue.diplus.boot.module.business.srm.directory.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 固定主分类，为工厂角色和物料类型提供独立的规范边界。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmMainEnum implements BaseEnum {
    /** 原料厂可供面料及纱线。 */
    FABRIC("面料", "面料"),
    /** 原料厂可供辅料。 */
    ACCESSORY("辅料", "辅料"),
    /** 加工厂只按工艺关联。 */
    FACTORY("加工厂", "加工厂");

    /** 用于树形筛选，不作为规范分类存储。 */
    public static final String MATERIAL_GROUP = "原料厂";
    /** 当前规范主类名称。 */
    private final String value;
    /** 目录显示名。 */
    private final String desc;

    /** 从物料字典值判断主分类，面料和纱线合并 -> 其他有效类型归入辅料。 */
    public static SrmMainEnum forKind(String kind) {
        // 复用物料模块的字典值口径，显示标签可改名。
        return FABRIC.value.equals(kind) || "纱线".equals(kind) ? FABRIC : ACCESSORY;
    }
}
