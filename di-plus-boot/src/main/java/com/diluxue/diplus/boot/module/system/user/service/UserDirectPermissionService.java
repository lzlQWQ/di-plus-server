package com.diluxue.diplus.boot.module.system.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserDirectPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserDirectPermissionVO;

/**
 * 用户个人直接授权领域服务接口，负责按员工管理范围查询个人授权配置与有效权限预览，并执行按项并发安全保存。
 *
 * @author lzl
 * @since 2026/12/21
 */
public interface UserDirectPermissionService extends IService<UserDirectPermissionEntity> {

    /**
     * 查询管理范围内目标员工的个人授权配置、三类业务目录及实时重算的只读有效权限集合。
     *
     * @param userId 目标员工主键标识
     * @return 含三类配置目录、个人直接授权集合及有效权限集合的完整视图
     */
    UserDirectPermissionVO query(Long userId);

    /**
     * 在事务内按锁序锁定相关菜单与范围内的目标员工，逐项核对个人原值后保存变更，提交后注销该员工本人会话。
     *
     * @param body 目标员工主键与本次按项变更列表
     * @return 保存后从数据库重算的个人直接授权与有效权限集合视图（不含目录）
     */
    UserDirectPermissionVO update(UserDirectPermissionUpdateDTO body);
}
