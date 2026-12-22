package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;

import java.util.List;
import java.util.Set;

/**
 * 角色与员工成员关联领域服务接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface UserRoleService extends IService<UserRoleEntity> {

    /**
     * 批量写入用户角色关系，并在同唯一键历史记录已逻辑删除时恢复为有效状态；权限刷新由调用方统一登记。
     *
     * @param userRoleList 待新增或恢复的用户角色关联列表
     * @throws BusinessException 目标角色不存在、员工主键缺失或写入后核对未生效时抛出
     */
    void batchInsert(List<UserRoleEntity> userRoleList);

    /**
     * 在已持有员工行锁的事务内，按集合差异变更单个员工的角色归属关系并返回是否确有增减。
     * 先按角色主键升序锁定涉及角色并校验目标角色有效，再锁定并核对最新有效成员关系，
     * 仅对实际增减项执行写入、锁后生效校验与授权差异审计，不更改员工个人授权。
     *
     * @param userId    已加行锁的目标员工主键标识
     * @param previous  员工锁内读取的变更前有效角色主键集合
     * @param requested 目标角色主键集合；空集合表示清空全部角色
     * @return 实际发生角色增减返回 {@code true}；仅重排或无差异返回 {@code false}
     * @throws BusinessException 目标角色不存在、会话失效跨代或关系更新冲突时抛出
     */
    boolean changeRoles(Long userId, Set<Long> previous, Set<Long> requested);

    /**
     * 按角色及关键字分页查询角色下的管理端成员员工列表（含工作人员身份与商户归属）。
     *
     * @param userRoleQueryDTO 角色标识、关键字及分页条件
     * @return 成员员工分页视图结果
     * @throws BusinessException 操作人非平台人员时抛出
     */
    PageResult<UserVO> queryPage(UserRoleQueryDTO userRoleQueryDTO);

    /**
     * 查询指定角色关联的全部管理端成员员工列表。
     *
     * @param roleId 目标角色主键标识
     * @return 该角色下的成员员工视图集合
     * @throws BusinessException 操作人非平台人员时抛出
     */
    List<UserVO> getAllUserByRoleId(Long roleId);

    /**
     * 移除单个员工与指定角色的关联关系，并失效该员工登录会话与权限缓存。
     *
     * @param userId 目标员工主键标识
     * @param roleId 目标角色主键标识
     * @return 固定返回 {@code null}，保持既有响应契约
     * @throws BusinessException 操作人非平台人员或参数缺失时抛出
     */
    String removeUserRole(Long userId, Long roleId);

    /**
     * 批量移除指定角色下的一批成员员工关系，并失效受影响员工会话与权限缓存。
     *
     * @param userRoleUpdateDTO 角色标识与待移除员工集合
     * @return 固定返回 {@code null}，保持既有响应契约
     * @throws BusinessException 操作人非平台人员时抛出
     */
    String batchRemoveUserRole(UserRoleUpdateDTO userRoleUpdateDTO);

    /**
     * 批量为指定角色添加管理端成员员工，自动跳过已有关联并恢复历史已移除关系。
     *
     * @param userRoleUpdateDTO 角色标识与待添加员工集合
     * @return 固定返回 {@code null}，保持既有响应契约
     * @throws BusinessException 操作人非平台人员、角色不存在或员工身份与角色范围冲突时抛出
     */
    String batchAddUserRole(UserRoleUpdateDTO userRoleUpdateDTO);

    /**
     * 查询全部有效角色及指定员工对各角色的已勾选状态。
     *
     * @param userId 目标员工主键标识
     * @return 携带选中标记的角色列表
     * @throws BusinessException 操作人非平台人员时抛出
     */
    List<RoleSelectedVO> getRoleInfoListByUserId(Long userId);

    /**
     * 查询指定员工当前持有的全部有效角色列表，供登录鉴权与权限加载内部使用。
     *
     * @param userId 目标员工主键标识
     * @return 员工持有的有效角色视图集合
     */
    List<RoleVO> getRoleIdList(Long userId);
}
