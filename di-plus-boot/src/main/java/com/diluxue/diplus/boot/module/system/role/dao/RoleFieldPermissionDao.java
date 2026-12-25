package com.diluxue.diplus.boot.module.system.role.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 角色字段授权数据访问接口，负责批量查询、新增、恢复与撤销字段动作授权。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Mapper
public interface RoleFieldPermissionDao extends BaseMapper<RoleFieldPermissionEntity> {

    /**
     * 按角色主键集合批量查询角色字段授权明细。
     * 普通读取仅返回有效行且不加行锁；保存授权前传入 {@code includeRevoked = true} 并以 {@code FOR UPDATE} 读取含已撤销行的最新关系。
     * 当角色集合为空或 {@code null} 时返回空列表，绝不执行全表扫描。
     *
     * @param roleIds 目标角色主键集合
     * @param includeRevoked 是否包含已撤销行；为 {@code false} 时仅查有效行，为 {@code true} 时加行锁读取全部历史行
     * @return 匹配角色的字段授权明细列表，按主键升序排列；入参为空或无记录时返回空列表
     */
    List<RoleFieldPermissionEntity> listByRoles(@Param("roleIds") Collection<Long> roleIds,
                                                @Param("includeRevoked") boolean includeRevoked);

    /**
     * 一条 SQL 写入本批首次授予的字段动作。
     *
     * @param entityList 待新增的字段授权行
     * @return 实际新增行数
     */
    int batchInsertFields(@Param("entityList") List<RoleFieldPermissionEntity> entityList);

    /**
     * 按主键、角色和原状态批量恢复或撤销，保留原主键及创建信息。
     *
     * @param roleId   目标角色主键
     * @param ids      锁定的字段授权行主键
     * @param deleted  目标状态，0 恢复、1 撤销
     * @param updateBy 操作人主键
     * @param updateTime 操作时间
     * @return 实际发生状态变更的行数
     */
    int batchUpdateFieldStatus(@Param("roleId") Long roleId, @Param("ids") List<Long> ids,
                               @Param("deleted") Integer deleted, @Param("updateBy") Long updateBy,
                               @Param("updateTime") LocalDateTime updateTime);
}
