package com.diluxue.diplus.boot.module.system.user.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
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

    /** 按登录主体、上传人及真实目录核对头像，禁止以头像名义访问其他模块的受控文件。 */
    boolean ownsAvatar(@Param("userId") Long userId, @Param("fileKey") String fileKey,
                       @Param("folder") Integer folder, @Param("creatorType") Integer creatorType);

    /** 按用户管理数据范围查询包含逻辑删除状态的账号快照（供会话撤销重试恢复）。 */
    UserEntity getAccountIncludingDeleted(@Param("id") Long id,
                                          @Param("dataScope") ResolvedDataScope dataScope);

    /** 按用户管理数据范围原子逻辑删除账号并释放唯一占用字段。 */
    int deleteAccounts(@Param("ids") Collection<Long> ids,
                       @Param("operatorId") Long operatorId,
                       @Param("updateTime") LocalDateTime updateTime,
                       @Param("dataScope") ResolvedDataScope dataScope);

    /** 按用户管理数据范围分页查询用户列表并关联所属部门名称。 */
    List<UserVO> queryPage(Page<?> page,
                           @Param("queryDTO") UserQueryDTO queryDTO,
                           @Param("dataScope") ResolvedDataScope dataScope);

    /** 按用户管理数据范围查询员工下拉选择项所需的最小字段集合。 */
    List<UserVO> queryOptions(@Param("deleted") Integer deleted,
                              @Param("dataScope") ResolvedDataScope dataScope);

    /** 按禁用状态、删除标记与用户管理数据范围查询员工列表。 */
    List<UserVO> selectUserByDisabledAndDeleted(@Param("disabledFlag") Boolean disabledFlag,
                                                @Param("deleted") Integer deleted,
                                                @Param("dataScope") ResolvedDataScope dataScope);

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

    /** 按主键与用户管理数据范围查询单个员工视图详情。 */
    UserVO getUserById(@Param("id") Long id, @Param("dataScope") ResolvedDataScope dataScope);

    /** 查询未删除员工主键列表。 */
    List<Long> getUserId(@Param("leaveFlag") Boolean leaveFlag, @Param("deleted") Integer deleted);

    /** 更新指定员工加密密码。 */
    Integer updatePassword(@Param("id") Long id, @Param("password") String password);

    /**
     * 按用户管理数据权限范围锁定单个未删除员工记录，读出个人授权、员工修改和成员管理所需的最新原值。
     * 当范围对象为空、无权限或无法识别时失败关闭并返回 {@code null}。
     *
     * @param userId 目标员工主键标识
     * @param dataScope 服务端解析后的用户管理数据权限范围
     * @return 锁定的未删除员工实体；目标不存在、已逻辑删除或超出数据范围时返回 {@code null}
     */
    UserEntity lockTarget(@Param("userId") Long userId, @Param("dataScope") ResolvedDataScope dataScope);

    /** 人员已加锁，按当前责任人检查在办任务。已完成、已撤销的历史记录不限制停用或删除。 */
    boolean hasOpenOrderTasks(@Param("ids") Collection<Long> ids);

    /** 已通过范围校验并锁定的人员是否被业务单据直接选用。 */
    boolean usedByOrder(@Param("ids") Collection<Long> ids);
}
