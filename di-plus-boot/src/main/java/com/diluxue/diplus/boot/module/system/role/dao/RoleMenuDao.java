package com.diluxue.diplus.boot.module.system.role.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleMenuEntity;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 角色 菜单 dao
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface RoleMenuDao extends BaseMapper<RoleMenuEntity> {

    /**
     * 根据角色ID删除菜单权限
     *
     */
    void deleteByRoleId(@Param("roleId") Long roleId);

    /**
     * 根据角色ID查询选择的菜单权限
     *
     */
    List<Long> queryMenuIdByRoleId(@Param("roleId") Long roleId);

    /**
     * 根据角色ID集合查询选择的菜单权限
     *
     */
    List<MenuEntity> selectMenuListByRoleIdList(@Param("roleIdList") List<Long> roleIdList, @Param("deleted") Integer deleted);

    /**
     * 查询所有的菜单角色
     *
     */
    List<RoleMenuEntity> queryAllRoleMenu();

    /**
     * 按角色主键加行锁查询该角色当前全部未删除的菜单关系，供整栏原值核对与差异保存使用。
     *
     * @param roleId 目标角色主键标识
     * @return 按主键升序排列的有效角色菜单关系列表
     */
    List<RoleMenuEntity> lockMenus(@Param("roleId") Long roleId);

    /**
     * 按菜单主键集合收集关联的未删除角色主键，供菜单变更或删除时确定受影响角色成员使用。
     * 当菜单集合为空或 {@code null} 时返回空集合，绝不执行全表扫描。
     *
     * @param menuIds 受影响的菜单主键集合
     * @return 关联上述有效菜单的去重未删除角色主键集合
     */
    Set<Long> listRoleIdsByMenus(@Param("menuIds") Collection<Long> menuIds);
}
