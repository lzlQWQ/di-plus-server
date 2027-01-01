package com.diluxue.diplus.boot.module.business.material.gallery.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 材质图册审核状态。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum MaterialGalleryStatus implements BaseEnum {
    /** 草稿可编辑，包含撤销审核的材质。 */
    DRAFT("草稿"),
    /** 已审核后保持原档和图片不变。 */
    APPROVED("已审核");

    /** 业务界面和导出的中文名称。 */
    private final String desc;

    /** 持久化类型标识 -> 取枚举常量名，避免显示文字改动影响既有目录。 */
    @Override
    public String getValue() {
        // 接口与持久化使用相同的稳定字符串标识。
        return name();
    }
}
