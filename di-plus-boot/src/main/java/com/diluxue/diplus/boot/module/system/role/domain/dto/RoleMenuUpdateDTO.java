package com.diluxue.diplus.boot.module.system.role.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 角色的菜单更新
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class RoleMenuUpdateDTO {

    /**
     * 角色id
     */
    @Schema(description = "角色id")
    @NotNull(message = "角色id不能为空")
    @SerializeAsString
    private Long roleId;

    /**
     * 菜单ID 集合
     */
    @Schema(description = "菜单ID集合")
    @NotNull(message = "菜单ID不能为空")
    @SerializeElementsAsString
    private List<Long> menuIdList;

}
