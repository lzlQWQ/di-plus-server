package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleAddDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;

import java.util.List;

/**
 * 系统角色领域服务接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface RoleService extends IService<RoleEntity> {

    /**
     * 新增角色，并在同编码历史记录已逻辑删除时恢复该角色。
     *
     * @param roleAddDTO 待新增的角色请求参数
     * @return 新增或恢复后的角色主键字符串
     * @throws BusinessException 操作人非平台人员或角色名称、角色编码重复时抛出
     */
    String addRole(RoleAddDTO roleAddDTO);

    /**
     * 根据角色主键逻辑删除角色，并级联清理角色菜单、角色成员及角色数据范围配置。
     *
     * @param roleId 待删除的角色主键标识
     * @return 固定返回 {@code null}，保持既有响应契约
     * @throws BusinessException 操作人非平台人员、角色不存在或该角色下仍关联有效员工时抛出
     */
    String deleteRole(Long roleId);

    /**
     * 更新指定角色的基础资料。
     *
     * @param roleUpdateDTO 待更新的角色请求参数
     * @return 固定返回 {@code null}，保持既有响应契约
     * @throws BusinessException 操作人非平台人员、角色不存在或角色名称、编码与其他角色冲突时抛出
     */
    String updateRole(RoleUpdateDTO roleUpdateDTO);

    /**
     * 根据角色主键查询角色详情。
     *
     * @param roleId 目标角色主键标识
     * @return 角色详情视图对象
     * @throws BusinessException 操作人非平台人员或目标角色不存在时抛出
     */
    RoleVO getRoleById(Long roleId);

    /**
     * 查询系统中全部未逻辑删除的角色列表。
     *
     * @return 全部有效角色视图列表
     * @throws BusinessException 操作人非平台人员时抛出
     */
    List<RoleVO> getAllRole();
}
