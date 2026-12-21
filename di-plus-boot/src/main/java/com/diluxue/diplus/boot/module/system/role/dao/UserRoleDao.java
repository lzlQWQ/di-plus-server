package com.diluxue.diplus.boot.module.system.role.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.UserRoleVO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
     * 按角色标识与关键字分页查询关联的管理端员工信息及商户归属。
     *
     * @param page MyBatis-Plus 分页参数对象
     * @param userRoleQueryDTO 角色成员查询筛选参数
     * @return 当前页管理端成员视图列表
     */
    List<UserVO> selectUserRoleByName(Page<?> page, @Param("queryDTO") UserRoleQueryDTO userRoleQueryDTO);

    /**
     * 查询指定角色下全部未删除的管理端成员员工及商户归属。
     *
     * @param roleId 目标角色主键标识
     * @return 该角色下的管理端成员视图列表
     */
    List<UserVO> selectUserByRoleId(@Param("roleId") Long roleId);

    /**
     * 按员工主键逻辑删除其全部角色关联记录。
     *
     * @param userId 目标员工主键标识
     */
    void deleteByUserId(@Param("userId") Long userId);

    /**
     * 按角色主键逻辑删除该角色下的全部员工关联记录。
     *
     * @param roleId 目标角色主键标识
     */
    void deleteByRoleId(@Param("roleId") Long roleId);

    /**
     * 逻辑删除单个员工与指定角色的关联记录。
     *
     * @param userId 目标员工主键标识
     * @param roleId 目标角色主键标识
     */
    void deleteByUserIdRoleId(@Param("userId") Long userId, @Param("roleId") Long roleId);

    /**
     * 批量逻辑删除指定角色下目标员工集合的关联记录。
     *
     * @param roleId 目标角色主键标识
     * @param userIds 待移除的员工主键集合
     */
    void batchDeleteUserRole(@Param("roleId") Long roleId, @Param("userIds") Set<Long> userIds);

    /**
     * 批量写入用户角色关系；已逻辑删除的相同用户角色关系恢复为有效状态。
     *
     * @param entityList 待新增或恢复的用户角色关系集合
     */
    void insertOrRestoreBatch(@Param("entityList") List<UserRoleEntity> entityList);

    /**
     * 判断指定角色下是否存在未逻辑删除的管理端员工关联。
     *
     * @param roleId 目标角色主键标识
     * @return 存在有效关联员工时返回 {@code 1}，否则返回 {@code null}
     */
    Integer existsByRoleId(@Param("roleId") Long roleId);
}
