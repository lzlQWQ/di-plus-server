package com.diluxue.diplus.boot.module.system.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserBatchUpdateDepartmentDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateAvatarDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateCenterDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdatePasswordDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.query.UserQueryDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;

import java.util.List;

/**
 * 员工与用户账号领域服务接口。
 *
 * @author lzl
 * @since 2026-08-19
 */
public interface UserService extends IService<UserEntity> {

    /** 重试撤销已保存状态账号的全部会话。 */
    String revokeSessions(Long id);

    /** 查询账号详情。 */
    UserVO queryDetail(Long userId);

    /** 按主键查询未逻辑删除账号实体。 */
    UserEntity getById(Long userId);

    /** 分页查询用户列表（支持按本部门及子部门筛选）。 */
    PageResult<UserVO> queryPage(UserQueryDTO userQueryDTO);

    /** 查询可供客户端选择的员工选项列表。 */
    List<SelectOptionVO> queryOptions();

    /** 新增管理端员工并返回初始密码。 */
    String addUser(UserAddDTO userAddDTO);

    /** 更新管理端员工资料、所属部门与角色归属。 */
    String updateUser(UserUpdateDTO userUpdateDTO);

    /** 更新员工个人中心资料。 */
    String updateCenter(UserUpdateCenterDTO updateCenterForm);

    /** 更新当前员工头像。 */
    String updateAvatar(UserUpdateAvatarDTO userUpdateAvatarDTO);

    /** 切换员工禁用状态。 */
    String updateDisableFlag(Long userId);

    /** 批量逻辑删除账号并释放唯一占用。 */
    String batchUpdateDeleteFlag(List<Long> userIdList);

    /** 批量调整管理端员工的所属部门。 */
    String batchUpdateDepartment(UserBatchUpdateDepartmentDTO batchUpdateDepartmentDTO);

    /** 修改管理端员工登录密码。 */
    String updatePassword(RequestUser requestUser, UserUpdatePasswordDTO updatePasswordForm);

    /** 重置管理端员工登录密码。 */
    String resetPassword(Long userId);

    /** 查询全部未删除管理端员工列表。 */
    List<UserVO> queryAllUser(Boolean disabledFlag);

    /** 按登录名查询管理端员工实体。 */
    UserEntity getByUsername(String username);

    /** 按手机号查询管理端员工实体。 */
    UserEntity getByPhone(String phone);

    /** 生成带员工唯一标识的加盐明文串。 */
    String generateSaltPassword(String password, String userUid);
}
