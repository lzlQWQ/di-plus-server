package com.diluxue.diplus.boot.module.system.menu.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;

import java.util.Collection;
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
     * 按未删除前置条件一次性批量逻辑删除指定菜单主键集合，返回实际删除行数供事务一致性校验。
     *
     * @param idList   待逻辑删除的菜单主键集合
     * @param updateBy 执行删除的操作人主键标识
     * @param deleted  逻辑删除目标状态值
     * @return 实际由未删除转为已删除的菜单行数
     */
    int deleteByMenuIdList(@Param("idList") List<Long> idList, @Param("updateBy") Long updateBy, @Param("deleted") Integer deleted);

    /**
     * 按主键升序加行锁查询未删除菜单实体列表，用于授予菜单、编辑、启停及子树删除之间的互斥串行控制。
     * 当入参集合为空或 {@code null} 时返回空列表，绝不执行全表扫描。
     *
     * @param ids 待锁定的菜单主键集合
     * @return 按主键升序排列的未删除菜单实体列表
     */
    List<MenuEntity> lockByIds(@Param("ids") Collection<Long> ids);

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
