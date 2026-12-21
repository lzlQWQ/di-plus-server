package com.diluxue.diplus.boot.module.system.usergroup.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupMemberAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupUpdateDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupMemberQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.entity.UserGroupEntity;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupVO;
import java.util.List;

/**
 * 系统管理用户分组业务服务接口。
 *
 * <p>负责平台运营维护 {@code USER} 域顾客静态分组及其成员关系，并向卡券等业务模块提供只读有效顾客解析能力。</p>
 *
 * @author lzl
 * @since 2026/12/09
 */
public interface UserGroupService extends IService<UserGroupEntity> {

    /**
     * 分页查询系统用户分组列表及各组成员人数。
     *
     * @param queryDTO 用户分组分页查询条件
     * @return 按展示顺序升序、创建时间降序排列的用户分组分页结果
     * @throws BusinessException 当前操作人不是平台工作人员时抛出权限拒绝异常
     */
    PageResult<UserGroupVO> queryPage(UserGroupQueryDTO queryDTO);

    /**
     * 查询所有启用状态的系统用户分组轻量下拉选项。
     *
     * @return 按展示顺序升序、创建时间降序、主键降序排列的启用分组选项列表
     * @throws BusinessException 当前操作人不是平台工作人员时抛出权限拒绝异常
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 新增系统用户分组。
     *
     * @param dto 新增分组请求参数
     * @return 新建用户分组主键
     * @throws BusinessException 非平台工作人员或分组名称重复时抛出业务异常
     */
    Long create(UserGroupAddDTO dto);

    /**
     * 修改系统用户分组基础信息与启停状态。
     *
     * @param dto 修改分组请求参数
     * @throws BusinessException 非平台工作人员、分组不存在或分组名称与其他分组重复时抛出业务异常
     */
    void update(UserGroupUpdateDTO dto);

    /**
     * 单独设置用户分组启用状态，成功时无需返回数据。
     *
     * @param dto 记录标识和目标启用状态
     * @throws BusinessException 非平台人员操作或分组不存在时抛出
     */
    void updateStatus(EnableStatusUpdateDTO dto);

    /**
     * 删除空的用户分组。
     *
     * @param id 待删除的用户分组主键
     * @throws BusinessException 非平台工作人员、分组不存在或分组下仍有成员时抛出业务异常
     */
    void delete(Long id);

    /**
     * 分页查询指定用户分组内的成员列表（姓名与手机号按规范脱敏）。
     *
     * @param groupId  目标用户分组主键
     * @param queryDTO 成员分页筛选条件
     * @return 分组成员分页结果
     * @throws BusinessException 非平台工作人员或目标分组不存在时抛出业务异常
     */
    PageResult<UserGroupMemberVO> queryMemberPage(Long groupId, UserGroupMemberQueryDTO queryDTO);

    /**
     * 批量向指定用户分组添加有效 {@code USER} 域顾客成员，已入组用户幂等跳过。
     *
     * @param groupId 目标用户分组主键
     * @param dto     批量添加成员请求参数
     * @return 本次实际新增入组的成员数量
     * @throws BusinessException 非平台工作人员、目标分组不存在或包含不存在/已删除/已停用/非 USER 域账号时抛出业务异常
     */
    int addMembers(Long groupId, UserGroupMemberAddDTO dto);

    /**
     * 从指定用户分组移出单个成员。
     *
     * @param groupId 目标用户分组主键
     * @param userId  待移出的顾客账号主键
     * @throws BusinessException 非平台工作人员或目标分组不存在时抛出业务异常
     */
    void removeMember(Long groupId, Long userId);

    /**
     * 跨模块只读解析启用分组下的有效顾客账号主键集合。
     *
     * <p>强校验传入的分组主键全部存在且处于启用状态（{@code status = 1}），并过滤组内已删除、
     * 已停用或非 {@code USER} 域的账号，返回按加入顺序保序去重后的顾客主键列表。</p>
     *
     * @param groupIds 目标用户分组主键列表，为空或空集合时返回空列表
     * @return 有效 {@code USER} 域顾客账号主键去重列表
     * @throws BusinessException 存在空分组 ID、分组不存在或分组已停用时抛出业务异常
     */
    List<Long> resolveEnabledUserIds(List<Long> groupIds);
}
