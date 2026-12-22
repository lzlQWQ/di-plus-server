package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuSimpleTreeVO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleMenuDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleMenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleMenuEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleMenuTreeVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 角色菜单授权领域服务实现，负责角色菜单树构建、整栏原值并发校验及差异化保存与提交后权限刷新登记。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class RoleMenuServiceImpl extends ServiceImpl<RoleMenuDao, RoleMenuEntity> implements RoleMenuService {

    /**
     * 有效业务主键的最小正整数边界。
     */
    private static final long MIN_VALID_ID = 1L;

    /**
     * 审计差异明细中标识角色功能菜单授权来源的固定编码。
     */
    private static final String AUDIT_SOURCE_ROLE_MENU = "ROLE_MENU";

    /**
     * 审计差异明细中标识角色菜单集合项目的键名。
     */
    private static final String AUDIT_ITEM_MENU_ID_LIST = "menuIdList";

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    private SessionRevocationService sessionRevocationService;

    @Resource
    private RoleDao roleDao;

    @Resource
    private MenuDao menuDao;

    @Resource
    private UserRoleDao userRoleDao;

    /**
     * 按整栏原值核对并发保存角色功能菜单授权，仅增删差异有效行并保留未动历史关系，提交后刷新全体成员权限。
     *
     * <p>执行流程：步骤一 -> 核实平台管理员身份并校验角色主键、原值与目标菜单集合非空且全为有效正整数 ->
     * 步骤二 -> 按 ID 升序先锁拟新增授予的菜单，再锁定未删除角色并锁读当前有效角色菜单行 ->
     * 步骤三 -> 按集合语义核对整栏原值 beforeMenuIdList；不符立即抛 30038（即使目标恰等于现值） ->
     * 步骤四 -> 集合完全一致时跳过写入直接返回；存在差异时核实全部新增菜单有效未停用、复核会话并按差异逻辑撤销移除项与新增添加项 ->
     * 步骤五 -> 登记审计差异与该角色全部有效成员的提交后权限刷新。</p>
     *
     * @param roleMenuUpdateDTO 目标角色主键、打开时的原菜单集合与保存目标菜单集合
     * @return 固定返回 {@code null}，沿用原接口响应结构
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateRoleMenu(RoleMenuUpdateDTO roleMenuUpdateDTO) {
        // 核实当前操作者真实账号存在且启用
        UserEntity operator = dataScopeResolver.requireAdmin();
        if (roleMenuUpdateDTO == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "请求参数不能为空");
            log.error("角色菜单 - 请求体为空, roleId: {}", (Object) null, exception);
            throw exception;
        }
        Long roleId = roleMenuUpdateDTO.getRoleId();
        if (roleId == null || roleId < MIN_VALID_ID) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "角色ID无效");
            log.error("角色菜单 - 角色主键无效, roleId: {}", roleId, exception);
            throw exception;
        }
        // 旧客户端或缺失原值时拒绝保存，提示刷新页面重新加载最新配置
        if (roleMenuUpdateDTO.getBeforeMenuIdList() == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "缺少原菜单配置，请刷新页面后重试");
            log.error("角色菜单 - 缺少整栏原值, roleId: {}", roleId, exception);
            throw exception;
        }
        if (roleMenuUpdateDTO.getMenuIdList() == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "菜单ID集合不能为空");
            log.error("角色菜单 - 目标菜单集合为空, roleId: {}", roleId, exception);
            throw exception;
        }
        log.info("角色菜单 - 更新授权开始, roleId: {}", roleId);
        // 分别校验并去重排序原值与目标菜单主键集合，拦截空元素与非正数
        Set<Long> beforeSet = normalizeMenuIdSet(roleMenuUpdateDTO.getBeforeMenuIdList(), roleId, "原菜单集合包含无效菜单ID");
        Set<Long> targetSet = normalizeMenuIdSet(roleMenuUpdateDTO.getMenuIdList(), roleId, "目标菜单集合包含无效菜单ID");

        // 计算拟新增授予的菜单主键集合，按全局锁序在锁角色前先按升序锁定相关菜单防死锁
        Set<Long> plannedAddMenuIds = new TreeSet<>(targetSet);
        plannedAddMenuIds.removeAll(beforeSet);
        Map<Long, MenuEntity> lockedNewMenus = lockMenusByAscendingIds(plannedAddMenuIds);

        // 按主键加行锁锁定未删除角色，保证首次授权也能与其他并发保存串行执行
        RoleEntity roleEntity = roleDao.lockById(roleId);
        if (roleEntity == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            log.error("角色菜单 - 锁定目标角色不存在, roleId: {}", roleId, exception);
            throw exception;
        }
        // 在角色锁内以 FOR UPDATE 锁读该角色全部当前有效菜单行
        List<RoleMenuEntity> currentRows = super.baseMapper.lockMenus(roleId);
        Set<Long> currentSet = new TreeSet<>();
        if (currentRows != null) {
            for (RoleMenuEntity row : currentRows) {
                if (row != null && row.getMenuId() != null) {
                    currentSet.add(row.getMenuId());
                }
            }
        }
        // 按整栏集合比对原值；原值过期时即使目标恰好等于现值也必须返回 30038
        if (!currentSet.equals(beforeSet)) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "角色功能权限已变化，请刷新后重新核对");
            log.error("角色菜单 - 整栏原值冲突拒绝保存, roleId: {}", roleId, exception);
            throw exception;
        }
        // 原值匹配且目标与当前集合完全一致时，不写库、不改更新时间、不刷新成员权限
        if (currentSet.equals(targetSet)) {
            log.info("角色菜单 - 授权无变化跳过写入, roleId: {}", roleId);
            return null;
        }

        // 计算本次实际新增与实际移除的菜单主键集合；未改动的历史项与目录关系原样保留
        Set<Long> toAdd = new TreeSet<>(targetSet);
        toAdd.removeAll(currentSet);
        Set<Long> toRemove = new TreeSet<>(currentSet);
        toRemove.removeAll(targetSet);

        // 锁后复核全部拟新授菜单均存在、未删除且未停用
        for (Long addMenuId : toAdd) {
            MenuEntity menu = lockedNewMenus.get(addMenuId);
            if (menu == null || DeletedEnum.DELETED.getValue().equals(menu.getDeleted())
                    || Boolean.TRUE.equals(menu.getDisabledFlag())) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "所选菜单不存在或已停用，无法授予");
                log.error("角色菜单 - 锁后核实菜单不可授予, menuId: {}", addMenuId, exception);
                throw exception;
            }
        }

        // 锁后首次写入前复核当前会话令牌与代次
        RequestUtil.verifyCurrentSession();
        Long operatorId = operator == null || operator.getId() == null ? 0L : operator.getId();
        LocalDateTime now = DateUtil.now();

        // 仅逻辑撤销被移除菜单对应的当前有效行并核对受影响行数，不动未变化的历史行
        if (!toRemove.isEmpty() && currentRows != null) {
            List<Long> removeRowIds = new ArrayList<>();
            for (RoleMenuEntity row : currentRows) {
                if (row != null && row.getId() != null && toRemove.contains(row.getMenuId())) {
                    removeRowIds.add(row.getId());
                }
            }
            if (!removeRowIds.isEmpty()) {
                int revoked = super.baseMapper.update(null, Wrappers.lambdaUpdate(RoleMenuEntity.class)
                        .set(RoleMenuEntity::getDeleted, DeletedEnum.DELETED.getValue())
                        .set(RoleMenuEntity::getUpdateBy, operatorId)
                        .set(RoleMenuEntity::getUpdateTime, now)
                        .in(RoleMenuEntity::getId, removeRowIds)
                        .eq(RoleMenuEntity::getRoleId, roleId));
                if (revoked != removeRowIds.size()) {
                    BusinessException exception = new BusinessException(
                            UserErrorCode.AUTHORIZATION_CONFLICT, "角色功能权限撤销冲突，请刷新后重试");
                    log.error("角色菜单 - 撤销旧菜单行受影响行数异常, roleId: {}", roleId, exception);
                    throw exception;
                }
            }
        }

        // 仅插入本次新增授予的菜单关系行，逐条校验插入影响行数
        for (Long addMenuId : toAdd) {
            RoleMenuEntity relation = RoleMenuEntity.builder()
                    .roleId(roleId)
                    .menuId(addMenuId)
                    .deleted(DeletedEnum.NOT_DELETED.getValue())
                    .createBy(operatorId)
                    .createTime(now)
                    .updateBy(operatorId)
                    .updateTime(now)
                    .build();
            int inserted = super.baseMapper.insert(relation);
            if (inserted != 1) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "角色功能权限写入失败，请重试");
                log.error("角色菜单 - 新增菜单行受影响行数异常, roleId: {}", roleId, exception);
                throw exception;
            }
        }

        // 记录锁后真实菜单集合差异到请求审计状态
        AuditRequestState auditState = currentAuditState();
        if (auditState != null) {
            auditState.recordGrantChange(AUDIT_SOURCE_ROLE_MENU, roleId, AUDIT_ITEM_MENU_ID_LIST,
                    List.copyOf(currentSet), List.copyOf(targetSet));
        }

        // 在事务内收集该角色全部有效成员并登记统一提交后权限刷新，角色暂无成员时同步落定审计状态
        scheduleRoleMembersRevocation(roleId, auditState);
        log.info("角色菜单 - 更新授权完成, roleId: {}", roleId);
        return null;
    }

    /**
     * 根据角色主键集合或超级管理员标识查询其关联的全部菜单列表。
     *
     * <p>执行流程：步骤一 -> 超级管理员分支直接查询全量未删除菜单 ->
     * 步骤二 -> 普通角色集合为空时直接返回空列表 -> 步骤三 -> 按角色主键集合查询并转换为视图列表。</p>
     *
     * @param roleIdList        角色主键列表
     * @param administratorFlag 是否为超级管理员
     * @return 菜单视图列表
     */
    @Override
    public List<MenuVO> getMenuList(List<Long> roleIdList, Boolean administratorFlag) {
        // 超级管理员直接读取全部未删除菜单
        if (Boolean.TRUE.equals(administratorFlag)) {
            List<MenuEntity> menuEntityList = super.baseMapper.selectMenuListByRoleIdList(
                    Lists.newArrayList(), DeletedEnum.NOT_DELETED.getValue());
            return BeanUtil.copyList(menuEntityList, MenuVO.class);
        }
        // 非超级管理员且无有效角色时跳过数据库查询返回空集合
        if (CollectionUtils.isEmpty(roleIdList)) {
            return new ArrayList<>();
        }
        List<MenuEntity> menuEntityList = super.baseMapper.selectMenuListByRoleIdList(
                roleIdList, DeletedEnum.NOT_DELETED.getValue());
        return BeanUtil.copyList(menuEntityList, MenuVO.class);
    }

    /**
     * 获取指定角色的已选菜单主键列表及完整可选菜单目录树。
     *
     * <p>执行流程：步骤一 -> 查询该角色有效已选菜单主键 ->
     * 步骤二 -> 复用公共方法构建完整菜单树 -> 步骤三 -> 组装并返回 RoleMenuTreeVO。</p>
     *
     * @param roleId 目标角色主键
     * @return 角色菜单树及已选菜单集合视图
     */
    @Override
    public RoleMenuTreeVO getRoleSelectedMenu(Long roleId) {
        RoleMenuTreeVO res = new RoleMenuTreeVO();
        res.setRoleId(roleId);
        // 查询角色当前有效的已选菜单主键列表
        List<Long> selectedMenuId = super.baseMapper.queryMenuIdByRoleId(roleId);
        res.setSelectedMenuId(selectedMenuId);
        // 复用共享菜单树构建逻辑，供角色功能授权与个人授权目录保持一致结构
        res.setMenuTreeList(getMenuTree());
        return res;
    }

    /**
     * 查询全部未删除且启用中的菜单并按父子层级构建精简菜单树，供角色与个人授权目录共用。
     *
     * <p>执行流程：步骤一 -> 查询未删除且未停用的菜单列表 ->
     * 步骤二 -> 按父节点主键分组并从根节点 0 递归构建菜单树返回。</p>
     *
     * @return 完整精简菜单树列表
     */
    @Override
    public List<MenuSimpleTreeVO> getMenuTree() {
        // 读取全部未删除且启用中的目录、页面与操作节点
        List<MenuVO> menuVOList = menuDao.queryMenuList(DeletedEnum.NOT_DELETED.getValue(), Boolean.FALSE, null);
        if (menuVOList == null || menuVOList.isEmpty()) {
            return new ArrayList<>();
        }
        // 按父级主键归组以支持线性组装树形结构
        Map<Long, List<MenuVO>> parentMap = menuVOList.stream()
                .collect(Collectors.groupingBy(MenuVO::getParentId, Collectors.toList()));
        return this.buildMenuTree(parentMap, NumberUtils.LONG_ZERO);
    }

    /**
     * 校验并规范化菜单主键列表为升序去重集合，拒绝空元素或非正整数。
     *
     * <p>执行流程：步骤一 -> 遍历列表核验每个元素为正整数并加入 TreeSet -> 步骤二 -> 返回有序集合。</p>
     *
     * @param menuIdList   原始菜单主键列表
     * @param roleId       目标角色主键
     * @param errorMessage 非法元素的错误提示
     * @return 去重升序菜单主键集合
     */
    private Set<Long> normalizeMenuIdSet(List<Long> menuIdList, Long roleId, String errorMessage) {
        Set<Long> normalized = new TreeSet<>();
        for (Long menuId : menuIdList) {
            if (menuId == null || menuId < MIN_VALID_ID) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, errorMessage);
                log.error("角色菜单 - 菜单主键非法, roleId: {}", roleId, exception);
                throw exception;
            }
            normalized.add(menuId);
        }
        return normalized;
    }

    /**
     * 按主键升序锁定指定菜单集合并按主键索引返回。
     *
     * <p>执行流程：步骤一 -> 集合为空直接返回空映射 -> 步骤二 -> 调用 menuDao.lockByIds 锁定并建立主键映射。</p>
     *
     * @param sortedMenuIds 升序去重的菜单主键集合
     * @return 锁定的菜单实体映射
     */
    private Map<Long, MenuEntity> lockMenusByAscendingIds(Set<Long> sortedMenuIds) {
        Map<Long, MenuEntity> result = new HashMap<>();
        if (sortedMenuIds.isEmpty()) {
            return result;
        }
        List<MenuEntity> menus = menuDao.lockByIds(sortedMenuIds);
        if (menus != null) {
            for (MenuEntity menu : menus) {
                if (menu != null && menu.getId() != null) {
                    result.put(menu.getId(), menu);
                }
            }
        }
        return result;
    }

    /**
     * 在事务内读取角色全部有效成员并登记提交后统一刷新权限；无成员时同步落定审计状态。
     *
     * <p>执行流程：步骤一 -> 查询该角色全部有效管理端成员主键 ->
     * 步骤二 -> 有成员时调用 sessionRevocationService.refreshPermissionsAfterCommit ->
     * 步骤三 -> 无成员时按事务生命周期落定授权变更审计状态。</p>
     *
     * @param roleId     目标角色主键
     * @param auditState 当前请求审计状态
     */
    private void scheduleRoleMembersRevocation(Long roleId, AuditRequestState auditState) {
        Set<Long> memberIds = userRoleDao.selectAdminUserIdsByRoleId(roleId);
        if (memberIds != null && !memberIds.isEmpty()) {
            List<UserEntity> affectedUsers = userService.listByIds(memberIds);
            if (affectedUsers != null && !affectedUsers.isEmpty()) {
                sessionRevocationService.refreshPermissionsAfterCommit(affectedUsers);
                return;
            }
        }
        if (auditState == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            auditState.finishGrantChanges(true, List.of());
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                auditState.finishGrantChanges(true, List.of());
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    auditState.finishGrantChanges(false, List.of());
                }
            }
        });
    }

    /**
     * 递归组装精简菜单树节点及其子节点集合。
     *
     * <p>执行流程：步骤一 -> 提取当前父节点下的直接子节点并复制为 MenuSimpleTreeVO ->
     * 步骤二 -> 递归填充每个节点的 children 列表并返回。</p>
     *
     * @param parentMap 按父节点主键分组的菜单视图映射
     * @param parentId  当前层级父节点主键
     * @return 当前层级树节点列表
     */
    private List<MenuSimpleTreeVO> buildMenuTree(Map<Long, List<MenuVO>> parentMap, Long parentId) {
        List<MenuSimpleTreeVO> res = parentMap.getOrDefault(parentId, Lists.newArrayList()).stream()
                .map(e -> BeanUtil.copy(e, MenuSimpleTreeVO.class)).collect(Collectors.toList());
        res.forEach(e -> e.setChildren(this.buildMenuTree(parentMap, e.getId())));
        return res;
    }

    /**
     * 读取当前 HTTP 请求关联的审计状态对象，非 HTTP 场景返回 {@code null}。
     *
     * <p>执行流程：步骤一 -> 读取 RequestContextHolder -> 步骤二 -> 提取并返回 AuditRequestState。</p>
     *
     * @return 当前请求审计状态或 {@code null}
     */
    private AuditRequestState currentAuditState() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            Object state = attrs.getRequest().getAttribute(AuditRequestState.ATTRIBUTE);
            if (state instanceof AuditRequestState auditState) {
                return auditState;
            }
        }
        return null;
    }
}
