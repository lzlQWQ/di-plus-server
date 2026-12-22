package com.diluxue.diplus.boot.module.system.role.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * 角色字段授权数据访问接口，负责按角色集合查询与按原主键恢复字段动作授权关系。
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
     * 复用原主键恢复已撤销的角色字段授权行并更新审计信息。
     * 更新条件严格限定原主键、所属角色及已撤销状态，避免误覆盖有效记录或跨角色写入。
     *
     * @param row 携带原主键、所属角色主键及审计信息的实体对象
     * @return 实际受影响行数；返回 {@code 1} 表示恢复成功，返回 {@code 0} 表示原记录不存在、归属不符或非已撤销状态
     */
    int restore(RoleFieldPermissionEntity row);
}
