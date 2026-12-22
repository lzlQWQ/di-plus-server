package com.diluxue.diplus.boot.module.system.user.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 用户直接授权数据访问接口，负责个人菜单、数据范围与字段动作授权的读取、恢复及级联撤销。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Mapper
public interface UserDirectPermissionDao extends BaseMapper<UserDirectPermissionEntity> {

    /**
     * 按用户主键查询个人直接授权明细。
     * 普通读取仅返回有效行且不加行锁；保存授权前传入 {@code includeRevoked = true} 并在主体锁内以 {@code FOR UPDATE} 读取含已撤销行的最新关系。
     *
     * @param userId 目标用户主键标识
     * @param includeRevoked 是否包含已撤销行；为 {@code false} 时仅查有效行，为 {@code true} 时加行锁读取全部历史行
     * @return 该用户的个人直接授权明细列表，按主键升序排列；无记录时返回空列表
     */
    List<UserDirectPermissionEntity> listByUser(@Param("userId") Long userId,
                                                @Param("includeRevoked") boolean includeRevoked);

    /**
     * 复用原主键恢复已撤销的个人直接授权行，并在数据范围场景下写入新范围配置与审计信息。
     * 更新条件严格限定原主键、所属用户及已撤销状态，避免误覆盖有效记录或跨用户写入。
     *
     * @param row 携带原主键、所属用户主键、恢复后范围配置及审计信息的实体对象
     * @return 实际受影响行数；返回 {@code 1} 表示恢复成功，返回 {@code 0} 表示原记录不存在、归属不符或非已撤销状态
     */
    int restore(UserDirectPermissionEntity row);

    /**
     * 收集直接获授指定菜单集合的有效用户主键，用于菜单变更或删除时确定需重新登录的账号名单。
     * 当菜单集合为空或 {@code null} 时返回空集合，绝不执行全表扫描。
     *
     * @param menuIds 受影响的菜单或操作主键集合
     * @return 直接持有上述有效菜单授权的去重用户主键集合；入参为空或无匹配记录时返回空集合
     */
    Set<Long> listUserIdsByMenus(@Param("menuIds") Collection<Long> menuIds);

    /**
     * 批量撤销指定菜单集合对应的有效个人直接授权并更新审计列，供菜单删除级联清理使用。
     * 仅作用于当前仍有效的授权行，重复撤销不会命中已撤销记录或改写其更新时间；集合为空时影响零行。
     *
     * @param menuIds 待撤销授权的菜单或操作主键集合
     * @param operatorId 执行本次撤销的操作人用户主键，为空时回退为系统默认标识 0
     * @return 实际由有效转为已撤销的记录行数
     */
    int revokeByMenus(@Param("menuIds") Collection<Long> menuIds, @Param("operatorId") Long operatorId);

    /**
     * 批量撤销指定用户集合的全部有效个人直接授权并更新审计列，供员工逻辑删除级联清理使用。
     * 仅作用于当前仍有效的授权行，重复撤销不会命中已撤销记录或改写其更新时间；集合为空时影响零行。
     *
     * @param userIds 待撤销个人授权的用户主键集合
     * @param operatorId 执行本次撤销的操作人用户主键，为空时回退为系统默认标识 0
     * @return 实际由有效转为已撤销的记录行数
     */
    int revokeByUsers(@Param("userIds") Collection<Long> userIds, @Param("operatorId") Long operatorId);
}
