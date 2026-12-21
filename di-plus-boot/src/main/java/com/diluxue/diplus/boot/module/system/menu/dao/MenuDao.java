package com.diluxue.diplus.boot.module.system.menu.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;

import java.util.List;

/**
 * 菜单 dao
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface MenuDao extends BaseMapper<MenuEntity> {

    /**
     * 根据名称查询同一级下的菜单
     *
     * @param menuName    菜单名
     * @param parentId    父级id
     * @param deleted 是否删除
     */
    MenuEntity getByMenuName(@Param("menuName") String menuName, @Param("parentId") Long parentId, @Param("deleted") Integer deleted);

    /**
     * 根据前端权限字符串查询菜单
     *
     * @param webPerms    前端权限字符串
     * @param deleted 是否删除
     */
    MenuEntity getByWebPerms(@Param("webPerms") String webPerms, @Param("deleted") Integer deleted);

    /**
     * 根据菜单ID删除菜单（逻辑删除）
     *
     * @param menuIdList   菜单id集合
     * @param updateBy 操作人id
     * @param deleted  是否删除
     */
    void deleteByMenuIdList(@Param("idList") List<Long> idList, @Param("updateBy") Long updateBy, @Param("deleted") Integer deleted);

    /**
     * 查询菜单列表
     *
     * @param deleted  是否删除
     * @param disabledFlag 是否禁用
     * @param menuTypeList 菜单类型集合
     */
    List<MenuVO> queryMenuList(@Param("deleted") Integer deleted, @Param("disabledFlag") Boolean disabledFlag, @Param("menuTypeList") List<Integer> menuTypeList);


    /**
     * 根据菜单ID 查询功能点列表
     *
     * @param menuId      菜单id
     * @param menuType    菜单类型
     * @param deleted 删除标记
     */
    List<MenuEntity> getPointListByMenuId(@Param("menuId") Long menuId, @Param("menuType") Integer menuType, @Param("deleted") Integer deleted);

    /**
     * 根据员工ID查询菜单列表
     *
     * @param deleted  是否删除
     * @param disabledFlag 禁用标识
     * @param userId   员工id
     */
    List<MenuVO> queryMenuByUserId(@Param("deleted") Integer deleted,
                                       @Param("disabledFlag") Boolean disabledFlag,
                                       @Param("userId") Long userId);

    /**
     * 根据菜单类型查询
     *
     * @param menuType     菜单类型
     * @param deleted  删除
     * @param disabledFlag 禁用
     */
    List<MenuEntity> queryMenuByType(@Param("menuType") Integer menuType,
                                     @Param("deleted") Integer deleted,
                                     @Param("disabledFlag") Boolean disabledFlag);

    /**
     * 查询孩子id
     *
     */
    List<Long> selectMenuIdByParentIdList(@Param("menuIdList") List<Long> menuIdList);
}
