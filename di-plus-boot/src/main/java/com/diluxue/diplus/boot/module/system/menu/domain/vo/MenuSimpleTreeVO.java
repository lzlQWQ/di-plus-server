package com.diluxue.diplus.boot.module.system.menu.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 简易的菜单VO
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class MenuSimpleTreeVO {

    @Schema(description = "菜单ID")
    @SerializeAsString
    private Long id;

    @Schema(description = "菜单名称")
    private String menuName;

    @Schema(description = "功能点关联菜单ID")
    @SerializeAsString
    private Long contextMenuId;

    @Schema(description = "父级菜单ID")
    @SerializeAsString
    private Long parentId;

    @Schema(description = "菜单类型")
    private Integer menuType;

    @Schema(description = "子菜单")
    private List<MenuSimpleTreeVO> children;
}
