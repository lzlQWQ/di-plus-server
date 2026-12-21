package com.diluxue.diplus.boot.module.system.menu.domain.vo;

import com.diluxue.diplus.boot.module.system.menu.constant.MenuPermsTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 菜单
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class MenuVO {

    @Schema(description = "菜单ID")
    @SerializeAsString
    private Long id;

    /**
     * 目录或菜单的业务编号；功能点固定返回空字符串。
     */
    @Schema(description = "菜单编码")
    private String menuNo;

    @Schema(description = "菜单名称")
    private String menuName;

    @SchemaEnum(value = MenuTypeEnum.class, desc = "类型")
    private Integer menuType;

    @Schema(description = "父菜单ID 无上级可传0")
    @SerializeAsString
    private Long parentId;

    @Schema(description = "显示顺序")
    private Integer sort;

    @Schema(description = "路由地址")
    private String path;

    @Schema(description = "组件路径")
    private String component;

    @Schema(description = "是否为外链")
    private Boolean frameFlag;

    @Schema(description = "外链地址")
    private String frameUrl;

    @Schema(description = "是否缓存")
    private Boolean cacheFlag;

    @Schema(description = "显示状态")
    private Boolean visibleFlag;

    @Schema(description = "禁用状态")
    private Boolean disabledFlag;

    @SchemaEnum(value = MenuPermsTypeEnum.class, desc = "权限类型 ")
    private Integer permsType;

    @Schema(description = "前端权限字符串")
    private String webPerms;

    @Schema(description = "后端端权限字符串")
    private String apiPerms;

    @Schema(description = "菜单图标")
    private String icon;

    @Schema(description = "功能点关联菜单ID")
    @SerializeAsString
    private Long contextMenuId;

    /**
     * 菜单备注，用于列表展示和编辑回显。
     */
    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
