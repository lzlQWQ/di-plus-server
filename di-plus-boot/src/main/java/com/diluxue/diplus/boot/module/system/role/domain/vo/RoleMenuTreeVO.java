package com.diluxue.diplus.boot.module.system.role.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuSimpleTreeVO;

import java.util.List;

/**
 * 角色菜单树
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class RoleMenuTreeVO {

    @Schema(description = "角色ID")
    @SerializeAsString
    private Long roleId;

    @Schema(description = "菜单列表")
    private List<MenuSimpleTreeVO> menuTreeList;

    @Schema(description = "选中的菜单ID")
    @SerializeElementsAsString
    private List<Long> selectedMenuId;
}
