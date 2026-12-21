package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleDataScopeUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;

import java.util.List;

/**
 * 角色与数据范围关联领域服务接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface RoleDataScopeService extends IService<RoleDataScopeEntity> {

    /**
     * 查询指定角色已配置的数据范围列表。
     */
    List<RoleDataScopeVO> getRoleDataScopeList(Long roleId);

    /**
     * 整批替换指定角色的数据范围配置；传入空列表表示清空。
     */
    String updateRoleDataScopeList(RoleDataScopeUpdateDTO roleDataScopeUpdateDTO);

    /**
     * 逻辑删除指定角色关联的数据范围配置。
     */
    void deleteByRoleId(Long roleId);
}
