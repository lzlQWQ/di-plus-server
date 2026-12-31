package com.diluxue.diplus.boot.module.system.user.service;

import java.util.Collection;
import java.util.Map;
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

    /** 产品、物料共用的只读审计投影。标识仅限超级管理员详情。 */
    interface AuditRow {
        /** @return 创建人内部主键 */
        Long getCreateBy();
        /** @return 更新人内部主键 */
        Long getUpdateBy();
        /** @param id 详情可见的创建人标识，其余清空 */
        void setCreateBy(Long id);
        /** @param id 详情可见的更新人标识，其余清空 */
        void setUpdateBy(Long id);
        /** @param name 已授权的创建人姓名 */
        void setCreateByName(String name);
        /** @param name 已授权的更新人姓名 */
        void setUpdateByName(String name);
    }

    /** 支持审核的档案额外提供审核人。 */
    interface ApprovedRow extends AuditRow {
        /** @return 审核人员内部主键 */
        Long getApprovedBy();
        /** @param id 仅在管理员详情中保留的审核人标识 */
        void setApprovedBy(Long id);
        /** @param name 审核人姓名 */
        void setApprovedByName(String name);
    }

    /**
     * 批量填充业务审计姓名并清除不可返回的标识。查询异常向上传播。
     * @param rows 业务范围内的独立输出对象
     * @param resource 对应业务字段资源
     * @param detail 是否单条详情
     */
    void fillAuditNames(List<? extends AuditRow> rows, String resource, boolean detail);

    /**
     * 按员工姓名查看权和员工范围解析普通关联，查询异常向上传播。
     * @param ids 主记录关联的员工主键
     * @return 可见员工姓名
     */
    Map<Long, String> visibleNames(Collection<Long> ids);

    /**
     * 批量解析导入人员姓名，查不到或重名时不可自动选人。
     * @param names 当前导入文件中的姓名
     * @return 仅包含当前员工范围内唯一匹配的有效员工，查询异常向上传播
     */
    Map<String, Long> uniqueEmployeeIds(Collection<String> names);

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

    /** 核对本人上传的头像文件。登录签名与个人资料修改使用相同的目录和归属要求。 */
    boolean ownsAvatar(Long userId, String fileKey);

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
