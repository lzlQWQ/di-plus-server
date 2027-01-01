package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 角色与员工成员关联领域服务实现。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class UserRoleServiceImpl extends ServiceImpl<UserRoleDao, UserRoleEntity> implements UserRoleService {

    /** 授权审计来源标识：员工编辑中调整角色关系。 */
    private static final String GRANT_SOURCE_USER_ROLE = "USER_ROLE";

    /** 授权审计来源标识：角色成员管理增减成员。 */
    private static final String GRANT_SOURCE_ROLE_MEMBER = "ROLE_MEMBER";

    /** 授权审计项目标识：员工持有的角色集合。 */
    private static final String GRANT_ITEM_ROLE_IDS = "roleIdList";

    /** 授权审计项目标识：角色下的成员集合。 */
    private static final String GRANT_ITEM_MEMBER_USER_IDS = "memberUserIds";

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    @Lazy
    private DataScopeOperations dataScopeOperations;

    @Resource
    private SessionRevocationService sessionRevocationService;

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    private UserDao userDao;

    @Resource
    private RoleDao roleDao;

    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 批量新增或按唯一键恢复用户角色关系，并校验写入后锁定的目标关系已实际生效；不在内部重复触发刷新权限。
     *
     * 执行流程：步骤一 -> 空集合直接返回 ->
     * 步骤二 -> 按角色主键分组收集去重升序员工集合并校验标识非空 ->
     * 步骤三 -> 按角色主键升序锁定并核实目标角色存在 ->
     * 步骤四 -> 补齐雪花主键后执行 insertOrRestoreBatch 写入或恢复 ->
     * 步骤五 -> 按角色逐组锁读验证全部目标关系已生效，未生效时抛异常回滚。
     *
     * @param userRoleList 待新增或恢复的用户角色关系列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchInsert(List<UserRoleEntity> userRoleList) {
        if (CollectionUtils.isEmpty(userRoleList)) {
            return;
        }
        // 记录批量写入关系规模用于链路追踪
        log.info("角色成员 - 批量建立角色关系开始, size: {}", userRoleList.size());
        // 执行角色锁定校验、雪花主键分配、批量新增恢复及写后生效核对
        persistAndVerifyRelations(userRoleList, true);
    }

    /**
     * 在已持有员工行锁的事务内按集合差异更新单个员工的角色关系，仅实际增减时落库并记录授权差异审计。
     *
     * 执行流程：步骤一 -> 规范化变更前与目标角色集合，汇总全部涉及角色并按主键升序排列；均为空时直接返回 false ->
     * 步骤二 -> 按角色主键升序锁定涉及角色，目标集合中任一角色不存在时抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 锁定并读取该员工当前最新有效角色集合，按集合差集计算实际新增与移除项；无增减时返回 false ->
     * 步骤四 -> 首次变更前调用 RequestUtil.verifyCurrentSession 复核会话 ->
     * 步骤五 -> 逐项移除并核对影响行数，按需新增恢复并锁读核对全部目标关系已生效 ->
     * 步骤六 -> 写入锁后授权前后差异审计并返回 true。
     *
     * @param userId    已锁定的目标员工主键标识
     * @param previous  员工锁内读取的变更前角色主键集合
     * @param requested 目标角色主键集合
     * @return 实际发生角色增减返回 {@code true}，否则返回 {@code false}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeRoles(Long userId, Set<Long> previous, Set<Long> requested) {
        // 规范化变更前与目标角色集合为升序有序集合，确保锁顺序与集合比较结果稳定
        Set<Long> previousSet = toSortedSet(previous);
        Set<Long> requestedSet = toSortedSet(requested);
        // 汇总需要加锁的全部角色主键（覆盖即将移除的旧角色与拟保留/新增的新角色）
        Set<Long> involvedRoleIds = new TreeSet<>(previousSet);
        involvedRoleIds.addAll(requestedSet);
        if (involvedRoleIds.isEmpty()) {
            return false;
        }
        // 按角色主键升序逐个加锁，严格遵循员工 -> 角色 -> 成员关系的加锁顺序
        for (Long roleId : involvedRoleIds) {
            RoleEntity lockedRole = roleDao.lockById(roleId);
            if (requestedSet.contains(roleId) && lockedRole == null) {
                BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
                log.error("角色成员 - 员工编辑引用不存在角色, roleId: {}", roleId, exception);
                throw exception;
            }
        }
        // 锁读该员工当前最新有效角色集合，避免使用等待锁前的陈旧快照
        Set<Long> currentSet = toSortedSet(super.baseMapper.lockRoleIds(userId));
        // 计算本次相对锁后现状真正需要移除的角色集合（升序）
        Set<Long> toRemove = new TreeSet<>(currentSet);
        toRemove.removeAll(requestedSet);
        // 计算本次相对锁后现状真正需要新增或恢复的角色集合（升序）
        Set<Long> toAdd = new TreeSet<>(requestedSet);
        toAdd.removeAll(currentSet);
        if (toRemove.isEmpty() && toAdd.isEmpty()) {
            return false;
        }
        // 在全部锁已取得且校验通过后、首次变更前复核当前请求会话与代次
        RequestUtil.verifyCurrentSession();
        // 同一次成员调整共用当前已校验的操作人，不能从成员列表取值。
        Long operatorId = relationOperatorId();
        // 逐个撤销需移除的有效成员关系并核对影响行数
        for (Long roleId : toRemove) {
            int removed = super.baseMapper.deleteByUserIdRoleId(userId, roleId, operatorId);
            if (removed != 1) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "员工角色关系已发生变化，请刷新后重试");
                log.error("角色成员 - 移除员工角色影响行数异常, roleId: {}", roleId, exception);
                throw exception;
            }
        }
        // 若存在新增角色则按唯一键新增或恢复，并锁读核对最新有效集合与目标一致
        if (!toAdd.isEmpty()) {
            List<UserRoleEntity> toInsert = new ArrayList<>(toAdd.size());
            for (Long roleId : toAdd) {
                UserRoleEntity entity = new UserRoleEntity(roleId, userId);
                // 为新增关系预分配节点一致的雪花主键
                entity.setId(snowflakeIdGenerator.nextLongId());
                toInsert.add(entity);
            }
            super.baseMapper.insertOrRestoreBatch(toInsert, operatorId);
            // 写后再次锁读员工有效角色集合，确认目标关系已实际生效且无遗漏
            Set<Long> verifiedRoles = toSortedSet(super.baseMapper.lockRoleIds(userId));
            if (!verifiedRoles.equals(requestedSet)) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "员工角色关系写入校验失败，请刷新后重试");
                log.error("角色成员 - 员工角色写后核对不一致, userId: {}", userId, exception);
                throw exception;
            }
        }
        // 记录锁后实际发生的角色增减前后差异，不采集员工个人资料值
        recordGrantChange(GRANT_SOURCE_USER_ROLE, userId, GRANT_ITEM_ROLE_IDS,
                List.copyOf(currentSet), List.copyOf(requestedSet));
        log.info("角色成员 - 员工角色差异更新完成, userId: {}", userId);
        return true;
    }

    /**
     * 按角色标识、关键字与员工数据范围分页查询角色下的管理端成员列表。
     *
     * 执行流程：步骤一 -> 解析当前操作者的员工数据范围 ->
     * 步骤二 -> 构造分页对象并调用持久层执行带员工范围的分页查询 ->
     * 步骤三 -> 过滤空项并封装统一分页结果返回。
     *
     * @param userRoleQueryDTO 角色成员查询筛选条件
     * @return 范围内的成员分页视图结果
     */
    @Override
    public PageResult<UserVO> queryPage(UserRoleQueryDTO userRoleQueryDTO) {
        // 解析用户管理数据权限范围并核实操作者有效管理端身份
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        log.info("角色成员 - 分页查询角色员工, roleId: {}", userRoleQueryDTO.getRoleId());
        // 转换分页参数为 MyBatis-Plus 分页对象，列表与总数共用数据范围条件
        Page<UserVO> page = PageUtil.convert2PageQuery(userRoleQueryDTO);
        List<UserVO> rawUserList = super.baseMapper.selectUserRoleByName(page, userRoleQueryDTO, dataScope);
        List<UserVO> userList = rawUserList == null
                ? List.of()
                : rawUserList.stream().filter(Objects::nonNull).collect(Collectors.toList());
        return PageUtil.convert2PageResult(page, userList, UserVO.class);
    }

    /**
     * 按员工数据范围查询指定角色下的全部可见成员列表（不用于计算权限刷新名单）。
     *
     * 执行流程：步骤一 -> 解析当前操作者的员工数据范围 ->
     * 步骤二 -> 调用持久层按角色主键与范围查询成员列表返回。
     *
     * @param roleId 目标角色主键标识
     * @return 当前范围可见的角色成员列表
     */
    @Override
    public List<UserVO> getAllUserByRoleId(Long roleId) {
        // 解析用户管理数据权限范围，仅返回操作者可见范围内的成员
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        log.info("角色成员 - 查询角色范围成员列表, roleId: {}", roleId);
        return super.baseMapper.selectUserByRoleId(roleId, dataScope);
    }

    /**
     * 从指定角色移除单个范围内成员，实际移除时记录授权差异审计并在提交后刷新该员工权限。
     *
     * 执行流程：步骤一 -> 委托统一成员移除逻辑（单条模式）执行员工锁、角色锁、关系锁、复核与删除。
     *
     * @param userId 目标员工主键标识
     * @param roleId 目标角色主键标识
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String removeUserRole(Long userId, Long roleId) {
        if (userId == null || roleId == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "角色与员工标识不能为空");
            log.error("角色成员 - 移除单个成员参数缺失, roleId: {}", roleId, exception);
            throw exception;
        }
        // 委托统一移除链路执行范围锁定、差异删除、审计记录与提交后刷新权限
        return removeMembers(roleId, List.of(userId), true);
    }

    /**
     * 从指定角色批量移除一批范围内成员，任一目标越界或无效时整批拒绝，重复移除不触发刷新权限。
     *
     * 执行流程：步骤一 -> 委托统一成员移除逻辑（批量模式）执行员工升序锁、角色锁、关系锁、复核与批量删除。
     *
     * @param userRoleUpdateDTO 角色主键与待移除员工集合
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchRemoveUserRole(UserRoleUpdateDTO userRoleUpdateDTO) {
        // 委托统一移除链路执行整批范围锁定、差异删除、审计与提交后刷新权限
        return removeMembers(userRoleUpdateDTO.getRoleId(), userRoleUpdateDTO.getUserIdList(), false);
    }

    /**
     * 向指定角色批量添加范围内成员；仅补齐缺失关系，任一目标越界整批拒绝，重复添加不触发刷新权限。
     *
     * 执行流程：步骤一 -> 整理升序去重目标员工列表，空集合直接返回 ->
     * 步骤二 -> 解析 USER 数据范围并按员工主键升序逐一加锁，任一缺失或越界整批拒绝 ->
     * 步骤三 -> 锁定并核实目标角色存在 ->
     * 步骤四 -> 锁读目标员工在该角色下的最新有效成员关系，过滤出真正缺失的待新增成员；为空时直接返回 ->
     * 步骤五 -> 首次变更前调用 RequestUtil.verifyCurrentSession 复核会话 ->
     * 步骤六 -> 复用 batchInsert 写入/恢复并写后核对生效 ->
     * 步骤七 -> 记录差异审计并登记实际新增员工提交后刷新权限。
     *
     * @param userRoleUpdateDTO 角色主键与待添加员工集合
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchAddUserRole(UserRoleUpdateDTO userRoleUpdateDTO) {
        Long roleId = userRoleUpdateDTO.getRoleId();
        List<Long> sortedUserIds = normalizePositiveUserIds(userRoleUpdateDTO.getUserIdList());
        if (sortedUserIds.isEmpty()) {
            return null;
        }
        // 解析用户管理数据权限范围，用于限定全部待分配员工
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        log.info("角色成员 - 批量添加角色成员开始, roleId: {}", roleId);
        // 严格按员工主键升序逐个加锁并校验均处于当前管理范围内
        Map<Long, UserEntity> lockedUsers = lockUsersInOrder(sortedUserIds, dataScope);
        // 再锁定目标角色并核实其未删除
        RoleEntity role = roleDao.lockById(roleId);
        if (role == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            log.error("角色成员 - 批量添加时目标角色不存在, roleId: {}", roleId, exception);
            throw exception;
        }
        // 锁读本批员工在该角色下的最新有效成员关系，避免重复写入或重复权限刷新
        Set<Long> targetUserSet = new LinkedHashSet<>(sortedUserIds);
        Set<Long> existingMemberIds = toSortedSet(super.baseMapper.lockMemberIds(roleId, targetUserSet));
        // 计算本次真正需要补齐的成员员工列表（保持主键升序）
        List<Long> toAddUserIds = sortedUserIds.stream()
                .filter(id -> !existingMemberIds.contains(id))
                .toList();
        if (toAddUserIds.isEmpty()) {
            return null;
        }
        // 全部锁与校验就绪后、首次变更前复核当前请求会话与代次
        RequestUtil.verifyCurrentSession();
        // 组装实际新增的成员关联列表并复用统一的写入恢复与写后核对逻辑（当前事务已锁该角色，避免重复加锁）
        List<UserRoleEntity> toInsert = toAddUserIds.stream()
                .map(userId -> new UserRoleEntity(roleId, userId))
                .collect(Collectors.toList());
        persistAndVerifyRelations(toInsert, false);
        // 计算本次目标员工集合变更后的有效成员集合用于差异审计
        Set<Long> afterMemberIds = new TreeSet<>(existingMemberIds);
        afterMemberIds.addAll(toAddUserIds);
        recordGrantChange(GRANT_SOURCE_ROLE_MEMBER, roleId, GRANT_ITEM_MEMBER_USER_IDS,
                List.copyOf(existingMemberIds), List.copyOf(afterMemberIds));
        // 仅对实际新加入角色的员工登记提交后换代清理
        List<UserEntity> affectedUsers = toAddUserIds.stream()
                .map(lockedUsers::get)
                .toList();
        sessionRevocationService.refreshPermissionsAfterCommit(affectedUsers);
        return null;
    }

    /**
     * 先核实目标员工处于当前管理范围内，再查询全部有效角色及该员工已选状态。
     *
     * 执行流程：步骤一 -> 使用四参 DataScopeOperations 校验目标员工存在、未删除且位于当前 USER 范围内；越界抛 DATA_NOT_EXIST ->
     * 步骤二 -> 读取该员工当前有效角色主键集合与全部有效角色定义 ->
     * 步骤三 -> 组装 RoleSelectedVO 列表并设置 selected（序列化阶段由 FieldAccess 按 roleIdList 查看权控制输出）。
     *
     * @param userId 目标员工主键标识
     * @return 全部候选角色及选中标记列表
     */
    @Override
    public List<RoleSelectedVO> getRoleInfoListByUserId(Long userId) {
        log.info("角色成员 - 查询员工已选角色列表, userId: {}", userId);
        // 构造带四参 USER 数据范围的员工存在性核实查询，防止越权探测范围外员工角色
        LambdaQueryWrapper<UserEntity> scopeWrapper = Wrappers.lambdaQuery(UserEntity.class)
                .select(UserEntity::getId)
                .eq(UserEntity::getId, userId);
        dataScopeOperations.query(scopeWrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        UserEntity visibleUser = userService.getOne(scopeWrapper);
        if (visibleUser == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
            log.error("角色成员 - 目标员工不存在或超出数据范围, userId: {}", userId, exception);
            throw exception;
        }
        // 读取该范围内员工当前已分配的有效角色主键列表
        List<Long> roleIds = super.baseMapper.selectRoleIdByUserId(userId);
        // 读取全部有效角色候选定义列表
        List<RoleEntity> roleList = roleDao.selectList(Wrappers.lambdaQuery(RoleEntity.class));
        // 组装候选视图并填充已选标记，由输出层字段权限决定是否序列化 selected
        List<RoleSelectedVO> result = BeanUtil.copyList(roleList, RoleSelectedVO.class);
        result.forEach(item -> item.setSelected(roleIds != null && roleIds.contains(item.getId())));
        return result;
    }

    @Override
    public List<RoleVO> getRoleIdList(Long userId) {
        return super.baseMapper.selectRoleByUserId(userId);
    }

    /**
     * 统一处理单个及批量角色成员移除：先按序锁员工、再锁角色、再锁关系，仅移除现存关系并登记提交后刷新权限。
     *
     * 执行流程：步骤一 -> 规范化升序目标员工列表，空集合直接返回 ->
     * 步骤二 -> 解析 USER 范围并按员工主键升序锁定全部目标员工，任一越界整批拒绝 ->
     * 步骤三 -> 锁定目标角色并校验有效 ->
     * 步骤四 -> 锁读现存成员关系并筛出实际待移除员工；为空时直接返回不刷新权限 ->
     * 步骤五 -> 首次变更前复核会话 ->
     * 步骤六 -> 按模式调用单删或批删并核对受影响行数 ->
     * 步骤七 -> 记录授权差异审计并登记实际移除员工提交后刷新权限。
     *
     * @param roleId     目标角色主键标识
     * @param userIds    待移除员工主键集合
     * @param singleMode {@code true} 表示单条移除接口，{@code false} 表示批量移除接口
     * @return 固定返回 {@code null}
     */
    private String removeMembers(Long roleId, Collection<Long> userIds, boolean singleMode) {
        List<Long> sortedUserIds = normalizePositiveUserIds(userIds);
        if (sortedUserIds.isEmpty()) {
            return null;
        }
        // 解析用户管理数据权限范围，核实操作者身份并约束待移除员工范围
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        log.info("角色成员 - 移除角色成员开始, roleId: {}", roleId);
        // 严格按员工主键升序逐个加锁，任一目标不存在或越界即拒绝整次请求
        Map<Long, UserEntity> lockedUsers = lockUsersInOrder(sortedUserIds, dataScope);
        // 再锁定目标角色并校验未删除
        RoleEntity role = roleDao.lockById(roleId);
        if (role == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            log.error("角色成员 - 移除成员时目标角色不存在, roleId: {}", roleId, exception);
            throw exception;
        }
        // 锁读本批目标员工中当前仍处于该角色的有效成员主键
        Set<Long> targetUserSet = new LinkedHashSet<>(sortedUserIds);
        Set<Long> existingMemberIds = toSortedSet(super.baseMapper.lockMemberIds(roleId, targetUserSet));
        List<Long> toRemoveUserIds = sortedUserIds.stream()
                .filter(existingMemberIds::contains)
                .toList();
        if (toRemoveUserIds.isEmpty()) {
            return null;
        }
        // 全部校验和锁就绪后、首次变更前复核当前请求会话与代次
        RequestUtil.verifyCurrentSession();
        // 同一次成员调整共用当前已校验的操作人，不能从成员列表取值。
        Long operatorId = relationOperatorId();
        // 执行带有效前置条件的删除并精确核对影响行数
        int removedCount;
        if (singleMode) {
            removedCount = super.baseMapper.deleteByUserIdRoleId(toRemoveUserIds.get(0), roleId, operatorId);
        } else {
            removedCount = super.baseMapper.batchDeleteUserRole(roleId, new LinkedHashSet<>(toRemoveUserIds), operatorId);
        }
        if (removedCount != toRemoveUserIds.size()) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "角色成员关系已发生变化，请刷新后重试");
            log.error("角色成员 - 移除成员影响行数不符, roleId: {}", roleId, exception);
            throw exception;
        }
        // 记录锁后实际发生的成员移除差异审计
        recordGrantChange(GRANT_SOURCE_ROLE_MEMBER, roleId, GRANT_ITEM_MEMBER_USER_IDS,
                List.copyOf(toRemoveUserIds), List.of());
        // 仅对实际退出角色的员工登记提交后换代清理
        List<UserEntity> affectedUsers = toRemoveUserIds.stream()
                .map(lockedUsers::get)
                .toList();
        sessionRevocationService.refreshPermissionsAfterCommit(affectedUsers);
        return null;
    }

    /**
     * 规范化用户角色关联集合，按需锁定校验角色后执行批量新增或恢复，并在写后锁读核对全部关系已生效。
     *
     * 执行流程：步骤一 -> 校验每条关系的角色与员工标识非空并按 (roleId, userId) 去重、按需分配雪花主键 ->
     * 步骤二 -> 当 lockRoles 为 true 时按角色主键升序锁定并核实全部角色有效 ->
     * 步骤三 -> 调用 insertOrRestoreBatch 复用 uk_user_role 写入或恢复历史关系 ->
     * 步骤四 -> 逐角色调用 lockMemberIds 复核全部目标成员关系已生效，未生效则抛出冲突异常回滚。
     *
     * @param userRoleList 待写入或恢复的用户角色关系列表
     * @param lockRoles    是否需要在写入前按升序锁定并校验角色存在
     */
    private void persistAndVerifyRelations(List<UserRoleEntity> userRoleList, boolean lockRoles) {
        // 按角色主键升序归集每个角色待生效的员工主键集合，确保锁顺序与写后核对顺序稳定
        Map<Long, Set<Long>> roleToUserIds = new TreeMap<>();
        // 去重后准备落库的规范化关联记录列表
        List<UserRoleEntity> normalizedList = new ArrayList<>(userRoleList.size());
        for (UserRoleEntity relation : userRoleList) {
            if (relation == null || relation.getRoleId() == null || relation.getUserId() == null) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "角色或员工标识不能为空");
                log.error("角色成员 - 批量建立关系参数缺失, size: {}", userRoleList.size(), exception);
                throw exception;
            }
            // 同批次重复的 (roleId, userId) 仅保留一条写入记录
            Set<Long> targetUsers = roleToUserIds.computeIfAbsent(relation.getRoleId(), key -> new TreeSet<>());
            if (targetUsers.add(relation.getUserId())) {
                if (relation.getId() == null) {
                    // 使用节点配置一致的雪花发号器为新关系分配主键
                    relation.setId(snowflakeIdGenerator.nextLongId());
                }
                normalizedList.add(relation);
            }
        }
        if (lockRoles) {
            // 按角色主键升序锁定全部涉及角色并核实其存在且未删除，防止关联到已删角色
            for (Long roleId : roleToUserIds.keySet()) {
                RoleEntity role = roleDao.lockById(roleId);
                if (role == null) {
                    BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
                    log.error("角色成员 - 目标角色不存在, roleId: {}", roleId, exception);
                    throw exception;
                }
            }
        }
        // 批量分配和新增员工随附的角色都由当前操作者授权，目标员工不能作为授权人。
        Long operatorId = relationOperatorId();
        // 复用 uk_user_role 执行批量新增或恢复历史已撤销关系。
        super.baseMapper.insertOrRestoreBatch(normalizedList, operatorId);
        // 写后逐角色锁定并核对全部目标成员关系均已处于有效状态
        for (Map.Entry<Long, Set<Long>> entry : roleToUserIds.entrySet()) {
            Long roleId = entry.getKey();
            Set<Long> expectedUsers = entry.getValue();
            // 锁读该角色下本次目标员工的有效成员集合以确认写入生效
            Set<Long> activeUsers = super.baseMapper.lockMemberIds(roleId, expectedUsers);
            if (activeUsers == null || !activeUsers.containsAll(expectedUsers)) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "角色成员关系写入校验失败，请刷新后重试");
                log.error("角色成员 - 写后核对关系未生效, roleId: {}", roleId, exception);
                throw exception;
            }
        }
    }

    /**
     * 按员工主键升序逐个调用范围锁定读取，任一员工不存在、已删除或越界即整批抛出异常。
     *
     * 执行流程：步骤一 -> 遍历已排序的员工主键列表 ->
     * 步骤二 -> 逐一调用 userDao.lockTarget 锁定范围内未删除员工 ->
     * 步骤三 -> 任一返回 null 时记录错误日志并抛 DATA_NOT_EXIST，全部命中则返回主键映射。
     *
     * @param sortedUserIds 已去重且按主键升序排列的员工标识列表
     * @param dataScope     服务端解析的用户管理数据权限范围
     * @return 按升序保序的已锁定员工实体映射
     */
    private Map<Long, UserEntity> lockUsersInOrder(List<Long> sortedUserIds, ResolvedDataScope dataScope) {
        Map<Long, UserEntity> lockedUsers = new LinkedHashMap<>(sortedUserIds.size());
        for (Long userId : sortedUserIds) {
            // 按升序逐行锁定范围内未删除员工，与员工编辑及批量操作保持一致锁顺序
            UserEntity locked = userDao.lockTarget(userId, dataScope);
            if (locked == null) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.DATA_NOT_EXIST, "存在无效或无权操作的员工");
                log.error("角色成员 - 锁定目标员工失败或越界, userId: {}", userId, exception);
                throw exception;
            }
            lockedUsers.put(userId, locked);
        }
        return lockedUsers;
    }

    /**
     * 规范化员工主键集合：拦截空元素与非正数标识，去重后按主键升序返回。
     *
     * 执行流程：步骤一 -> 空集合返回空列表 ->
     * 步骤二 -> 遍历检查非空且为正数并加入升序去重集合 ->
     * 步骤三 -> 返回不可变升序列表。
     *
     * @param rawIds 原始员工主键集合
     * @return 去重并按升序排列的有效员工主键列表
     */
    private List<Long> normalizePositiveUserIds(Collection<Long> rawIds) {
        if (CollectionUtils.isEmpty(rawIds)) {
            return List.of();
        }
        Set<Long> sorted = new TreeSet<>();
        for (Long id : rawIds) {
            if (id == null || id <= 0L) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "员工标识无效");
                log.error("角色成员 - 员工标识集合包含非法元素, userId: {}", id, exception);
                throw exception;
            }
            sorted.add(id);
        }
        return List.copyOf(sorted);
    }

    /**
     * 将可空主键集合转换为不含空元素的升序有序集合。
     *
     * 执行流程：步骤一 -> 构造 TreeSet 并在源集合非空时过滤 null 后加入返回。
     *
     * @param source 原始主键集合，可为空
     * @return 升序有序主键集合
     */
    private Set<Long> toSortedSet(Collection<Long> source) {
        Set<Long> sorted = new TreeSet<>();
        if (source != null) {
            for (Long id : source) {
                if (id != null) {
                    sorted.add(id);
                }
            }
        }
        return sorted;
    }

    /**
     * 将锁后核实出的实际成员关系差异写入当前 HTTP 请求审计状态。
     *
     * 执行流程：步骤一 -> 从 RequestContextHolder 获取当前请求属性 ->
     * 步骤二 -> 存在 AuditRequestState 时调用 recordGrantChange 登记前后差异。
     *
     * @param source   授权来源标识
     * @param targetId 授权对象主键标识
     * @param item     变更项目标识
     * @param before   变更前值
     * @param after    变更后值
     */
    private void recordGrantChange(String source, Long targetId, String item, Object before, Object after) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            Object state = attrs.getRequest().getAttribute(AuditRequestState.ATTRIBUTE);
            if (state instanceof AuditRequestState auditState) {
                // 仅记录锁后实际前后差异，由 SessionRevocationService 在提交或回滚后落定最终状态
                auditState.recordGrantChange(source, targetId, item, before, after);
            }
        }
    }

    /**
     * 提取当前已校验的会话操作人，供角色关系审计使用。
     *
     * <p>执行流程：步骤一 -> 从请求上下文读取当前员工主键 -> 步骤二 -> 缺失或非正数则拒绝写入。</p>
     *
     * @return 经服务端确认的当前操作人主键
     * @throws BusinessException 会话中缺少有效操作人
     */
    private Long relationOperatorId() {
        // 不信任调用者传入的关联实体上的审计字段。
        Long operatorId = RequestUtil.getRequestUserId();
        // 系统默认值零不能代表已登录的授权员工。
        if (operatorId == null || operatorId <= 0) {
            throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID);
        }
        // 绑定到本次新增、恢复或撤销关联的操作人参数。
        return operatorId;
    }
}
