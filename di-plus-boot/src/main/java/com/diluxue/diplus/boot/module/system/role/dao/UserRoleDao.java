package com.diluxue.diplus.boot.module.system.role.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.UserRoleVO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.dao.DataAccessException;

import java.util.List;
import java.util.Set;

/**
 * 角色与员工成员关联数据访问接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface UserRoleDao extends BaseMapper<UserRoleEntity> {

    /**
     * 查询指定角色关联的全部未逻辑删除管理端账号标识，供权限变更提交后失效缓存。
     *
     * @param roleId 角色主键标识
     * @return 未逻辑删除管理端用户主键集合
     */
    Set<Long> selectAdminUserIdsByRoleId(@Param("roleId") Long roleId);

    /**
     * 根据员工主键查询其关联的全部未逻辑删除有效角色详情。
     *
     * @param userId 员工用户主键标识
     * @return 有效角色视图列表
     */
    List<RoleVO> selectRoleByUserId(@Param("userId") Long userId);

    /**
     * 根据员工主键查询其关联的全部未逻辑删除有效角色主键列表。
     *
     * @param userId 员工用户主键标识
     * @return 有效角色主键列表
     */
    List<Long> selectRoleIdByUserId(@Param("userId") Long userId);

    /**
     * 根据员工主键集合批量查询有效的用户角色关联记录。
     *
     * @param userIdList 员工用户主键集合
     * @return 用户角色关联实体列表
     */
    List<UserRoleEntity> selectRoleIdByUserIdList(@Param("userIdList") List<Long> userIdList);

    /**
     * 根据员工主键集合批量查询关联的有效角色名称及员工身份与商户归属信息。
     *
     * @param userIdList 员工用户主键集合
     * @return 用户角色与商户归属摘要视图列表
     */
    List<UserRoleVO> selectRoleByUserIdList(@Param("userIdList") List<Long> userIdList);

    /**
     * 根据角色主键集合查询关联的员工主键集合。
     *
     * @param roleIdList 角色主键集合
     * @return 关联员工主键集合
     */
    Set<Long> selectUserIdByRoleIdList(@Param("roleIdList") List<Long> roleIdList);

    /**
     * 按角色标识、关键字与员工数据范围分页查询关联的管理端员工信息。
     *
     * @param page             MyBatis-Plus 分页参数对象
     * @param userRoleQueryDTO 角色成员查询筛选参数
     * @param dataScope        服务端解析后的用户管理数据权限范围
     * @return 当前页管理端成员视图列表
     */
    List<UserVO> selectUserRoleByName(Page<?> page,
                                      @Param("queryDTO") UserRoleQueryDTO userRoleQueryDTO,
                                      @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 按员工数据范围查询指定角色下未删除的管理端成员员工列表。
     *
     * @param roleId    目标角色主键标识
     * @param dataScope 服务端解析后的用户管理数据权限范围
     * @return 该角色下且在当前范围可见的管理端成员视图列表
     */
    List<UserVO> selectUserByRoleId(@Param("roleId") Long roleId,
                                    @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 锁定并读取指定员工当前全部有效的角色主键集合，供员工编辑变更角色关系时串行核对。
     *
     * @param userId 已加员工行锁的目标员工主键标识
     * @return 该员工当前有效的角色主键集合
     */
    Set<Long> lockRoleIds(@Param("userId") Long userId);

    /**
     * 锁定并读取指定角色下目标员工集合中当前有效的成员主键集合，供成员管理与写入后生效核对使用。
     * 当目标员工集合为空时失败关闭返回空集合，绝不执行全表扫描。
     *
     * @param roleId  已加角色行锁的目标角色主键标识
     * @param userIds 已加员工行锁的目标员工主键集合
     * @return 当前在该角色下处于有效状态的成员员工主键集合
     */
    Set<Long> lockMemberIds(@Param("roleId") Long roleId, @Param("userIds") Set<Long> userIds);

    /**
     * 按员工主键逻辑删除其全部角色关联记录。
     *
     * @param userId 目标员工主键标识
     * @param operatorId 经服务端核实的本次操作人，写入关系审计列，历史创建人不变
     * @throws DataAccessException SQL 执行失败时由调用方事务回滚
     */
    void deleteByUserId(@Param("userId") Long userId,
                        @Param("operatorId") Long operatorId);

    /**
     * 按角色主键逻辑删除该角色下的全部员工关联记录。
     *
     * @param roleId 目标角色主键标识
     * @param operatorId 经服务端核实的本次操作人，写入关系审计列，历史创建人不变
     * @throws DataAccessException SQL 执行失败时由调用方事务回滚
     */
    void deleteByRoleId(@Param("roleId") Long roleId,
                        @Param("operatorId") Long operatorId);

    /**
     * 逻辑删除单个员工与指定角色的有效关联记录并返回实际受影响行数。
     *
     * @param userId 目标员工主键标识
     * @param roleId 目标角色主键标识
     * @param operatorId 经服务端核实的本次操作人，写入关系审计列，历史创建人不变
     * @return 实际由有效转为已删除的记录行数
     * @throws DataAccessException SQL 执行失败时由调用方事务回滚
     */
    int deleteByUserIdRoleId(@Param("userId") Long userId, @Param("roleId") Long roleId,
                             @Param("operatorId") Long operatorId);

    /**
     * 批量逻辑删除指定角色下目标员工集合的有效关联记录并返回实际受影响行数。
     *
     * @param roleId  目标角色主键标识
     * @param userIds 待移除的员工主键集合
     * @param operatorId 经服务端核实的本次操作人，写入关系审计列，历史创建人不变
     * @return 实际由有效转为已删除的记录行数
     * @throws DataAccessException SQL 执行失败时由调用方事务回滚
     */
    int batchDeleteUserRole(@Param("roleId") Long roleId, @Param("userIds") Set<Long> userIds,
                            @Param("operatorId") Long operatorId);

    /**
     * 批量写入用户角色关系；已逻辑删除的相同用户角色关系恢复为有效状态。
     *
     * @param entityList 待新增或恢复的用户角色关系集合
     * @param operatorId 经服务端核实的本次操作人，写入关系审计列，历史创建人不变
     * @throws DataAccessException SQL 执行失败时由调用方事务回滚
     */
    void insertOrRestoreBatch(@Param("entityList") List<UserRoleEntity> entityList,
                              @Param("operatorId") Long operatorId);

    /**
     * 判断指定角色下是否存在未逻辑删除的管理端员工关联。
     *
     * @param roleId 目标角色主键标识
     * @return 存在有效关联员工时返回 {@code 1}，否则返回 {@code null}
     */
    Integer existsByRoleId(@Param("roleId") Long roleId);
}
