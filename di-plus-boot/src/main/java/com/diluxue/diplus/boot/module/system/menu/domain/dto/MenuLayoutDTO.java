package com.diluxue.diplus.boot.module.system.menu.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 菜单位置的局部更新。与全量编辑分开，避免排序时覆盖权限、状态、标题等字段。
 * @param items 原位置及目标目录，数组中的先后次序即为目标同级顺序
 * @author DiPlus
 * @since 2026/12/24
 */
public record MenuLayoutDTO(@NotNull @Size(min = 1, max = 5000) List<@NotNull @Valid Item> items) {

    /**
     * @param id 目录或页面标识
     * @param parentId 打开排序时的父目录
     * @param sort 原排序，兼容历史空值
     * @param targetParentId 目标目录，0 表示顶级
     */
    public record Item(@NotNull @Positive Long id, @NotNull @PositiveOrZero Long parentId,
                       Integer sort, @NotNull @PositiveOrZero Long targetParentId) {}
}
