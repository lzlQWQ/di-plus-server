package com.diluxue.diplus.boot.module.system.role.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 角色数据权限配置数据访问接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface RoleDataScopeDao extends BaseMapper<RoleDataScopeEntity> {

    /**
     * 按角色主键查询全部未逻辑删除的经营业务数据范围配置（涵盖商户、店铺与产品业务）。
     *
     * @param roleId 角色主键标识
     * @return 该角色有效的数据范围配置列表，未配置时返回空集合
     */
    List<RoleDataScopeEntity> listByRoleId(@Param("roleId") Long roleId);

    /**
     * 按角色主键逻辑删除全部未删除的经营业务数据范围配置，供角色删除级联清理或整批重设配置使用。
     *
     * @param roleId 待清理数据范围配置的角色主键标识
     */
    void deleteByRoleId(@Param("roleId") Long roleId);

    /**
     * 按角色主键加行锁查询该角色当前全部未删除的数据范围配置，供整栏原值核对与差异保存使用。
     *
     * @param roleId 目标角色主键标识
     * @return 按主键升序排列的有效角色数据范围实体列表
     */
    List<RoleDataScopeEntity> lockScopes(@Param("roleId") Long roleId);

    /**
     * 当前读检查未删除仓库，失败交由调用方回滚整个授权。
     * @param ids 非空候选主键
     * @return 仍存在的仓库主键，含停用仓库
     */
    List<Long> listExistingWarehouseIds(@Param("ids") List<Long> ids);
}
