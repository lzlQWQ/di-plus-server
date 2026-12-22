package com.diluxue.diplus.boot.module.system.role.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;

/**
 * 角色 dao
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface RoleDao extends BaseMapper<RoleEntity> {

    /**
     * 根据角色名称查询
     */
    RoleEntity getByRoleName(@Param("roleName") String roleName);

    /**
     * 根据角色编码
     */
    RoleEntity getByRoleCode(@Param("roleCode") String roleCode);
    /**
     * 按角色编码写入角色；已逻辑删除的同编码角色恢复为有效状态并覆盖可编辑字段。
     *
     * 执行流程：尝试插入角色 -> 编码唯一键冲突时更新既有角色内容与删除标记 -> 返回数据库影响结果。
     *
     * @param roleEntity 待新增或恢复的角色实体
     */
    void insertOrRestore(RoleEntity roleEntity);

    /**
     * 按主键锁定未删除角色记录，用于角色授权保存与角色删除时的串行控制。
     *
     * @param roleId 目标角色主键标识
     * @return 锁定的未删除角色实体；角色不存在或已逻辑删除时返回 {@code null}
     */
    RoleEntity lockById(@Param("roleId") Long roleId);
}
