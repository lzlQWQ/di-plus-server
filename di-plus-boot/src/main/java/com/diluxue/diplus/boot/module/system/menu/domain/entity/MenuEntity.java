package com.diluxue.diplus.boot.module.system.menu.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;

import java.time.LocalDateTime;

/**
 * 菜单 表
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName(value = "menu")
public class MenuEntity extends BaseEntity {

    /**
     * 菜单ID
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 目录或菜单的全局业务编号；功能点固定保存为空字符串。
     */
    private String menuNo;

    /**
     * 菜单名称
     */
    private String menuName;

    /**
     * 类型
     *
     * @see MenuTypeEnum
     */
    private Integer menuType;

    /**
     * 父菜单ID
     */
    @SerializeAsString
    private Long parentId;

    /**
     * 显示顺序
     */
    private Integer sort;

    /**
     * 路由地址
     */
    private String path;

    /**
     * 组件路径
     */
    private String component;

    /**
     * 是否为外链
     */
    private Boolean frameFlag;

    /**
     * 外链地址
     */
    private String frameUrl;

    /**
     * 是否缓存
     */
    private Boolean cacheFlag;

    /**
     * 显示状态
     */
    private Boolean visibleFlag;

    /**
     * 禁用状态
     */
    private Boolean disabledFlag;

    /**
     * 后端权限字符串
     */
    private String apiPerms;

    /**
     * 权限类型
     */
    private Integer permsType;

    /**
     * 前端权限字符串
     */
    private String webPerms;

    /**
     * 菜单图标
     */
    private String icon;

    /**
     * 功能点关联菜单ID
     */
    @SerializeAsString
    private Long contextMenuId;

    /**
     * 菜单备注，保存目录、菜单或功能点的补充说明。
     */
    private String remark;

    /**
     * 删除状态
     */
    private Integer deleted;

}
