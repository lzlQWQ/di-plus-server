package com.diluxue.diplus.boot.module.system.user.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.system.user.domain.dto.query.UserQueryDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 用户与员工数据访问接口。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Mapper
public interface UserDao extends BaseMapper<UserEntity> {

    /** 查询包含逻辑删除状态的账号快照（供会话撤销恢复）。 */
    UserEntity getAccountIncludingDeleted(@Param("id") Long id);

    /** 原子逻辑删除账号并释放唯一占用字段。 */
    int deleteAccounts(@Param("ids") Collection<Long> ids,
                       @Param("operatorId") Long operatorId,
                       @Param("updateTime") LocalDateTime updateTime);

    /** 分页查询用户列表并关联所属部门名称。 */
    List<UserVO> queryPage(Page<?> page, @Param("queryDTO") UserQueryDTO queryDTO);

    /** 查询员工下拉选择项所需的最小字段集合。 */
    List<UserVO> queryOptions(@Param("deleted") Integer deleted);

    /** 按禁用状态与删除标记查询员工列表。 */
    List<UserVO> selectUserByDisabledAndDeleted(@Param("disabledFlag") Boolean disabledFlag,
                                                @Param("deleted") Integer deleted);

    /** 更新单个员工禁用标记。 */
    void updateDisableFlag(@Param("id") Long id, @Param("disabledFlag") Boolean disabledFlag);

    /** 按登录名精确查询账号。 */
    UserEntity getByUsername(@Param("username") String username, @Param("deleted") Integer deleted);

    /** 按活跃手机号查询账号。 */
    UserEntity getByPhone(@Param("phone") String phone, @Param("deleted") Integer deleted);

    /** 按邮箱账号查询账号。 */
    UserEntity getByEmail(@Param("email") String email, @Param("deleted") Integer deleted);

    /** 查询全部未删除员工视图列表。 */
    List<UserVO> listAll();

    /** 按主键集合批量查询员工视图列表。 */
    List<UserVO> getUserByIds(@Param("userIds") Collection<Long> userIds);

    /** 按主键查询单个员工视图详情。 */
    UserVO getUserById(@Param("id") Long id);

    /** 查询未删除员工主键列表。 */
    List<Long> getUserId(@Param("leaveFlag") Boolean leaveFlag, @Param("deleted") Integer deleted);

    /** 更新指定员工加密密码。 */
    Integer updatePassword(@Param("id") Long id, @Param("password") String password);
}
