package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleFieldPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleFieldPermissionVO;

/**
 * 角色字段权限领域服务接口，负责角色字段配置读取、按项并发安全保存及角色删除联动撤销。
 *
 * @author lzl
 * @since 2026/12/21
 */
public interface RoleFieldPermissionService extends IService<RoleFieldPermissionEntity> {

    /**
     * 查询指定角色的字段权限配置目录及本角色当前有效勾选状态。
     *
     * @param roleId 目标角色主键标识
     * @return 包含全部业务字段目录与本角色勾选值的配置视图
     */
    RoleFieldPermissionVO query(Long roleId);

    /**
     * 在事务内锁定角色并按项核对原值后保存角色字段权限变更，提交后刷新该角色全部有效成员的权限。
     *
     * @param body 目标角色主键与本次字段权限按项变更列表
     * @return 保存后从数据库重读的完整角色字段权限配置视图
     */
    RoleFieldPermissionVO update(RoleFieldPermissionUpdateDTO body);

    /**
     * 撤销指定角色当前仍有效的全部字段权限关系，供角色删除在同一事务内级联清理使用。
     *
     * @param roleId 待清理字段权限的角色主键标识
     */
    void revokeByRole(Long roleId);
}
