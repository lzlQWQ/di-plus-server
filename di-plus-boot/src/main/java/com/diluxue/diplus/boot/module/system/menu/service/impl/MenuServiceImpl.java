package com.diluxue.diplus.boot.module.system.menu.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.domain.RequestUrlVO;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuAddDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuTreeVO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.menu.service.MenuService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleMenuDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.CollectionUtils;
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
 * 菜单领域服务实现，负责菜单树维护、并发锁控、删除级联撤销个人菜单授权及权限变动后的缓存刷新。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class MenuServiceImpl extends ServiceImpl<MenuDao, MenuEntity> implements MenuService {

    /**
     * 菜单编码的最大字符数，与数据库 varchar(50) 和接口参数校验保持一致。
     */
    private static final int MENU_NO_MAX_LENGTH = 50;

    /**
     * 有效业务主键的最小正整数边界。
     */
    private static final long MIN_VALID_ID = 1L;

    /**
     * 后端接口权限码的逗号分隔符。
     */
    private static final String API_PERM_DELIMITER = ",";

    /**
     * 审计差异明细中标识菜单启停变更来源的固定编码。
     */
    private static final String AUDIT_SOURCE_MENU_STATUS = "MENU_STATUS";

    /**
     * 审计差异明细中标识菜单权限属性编辑来源的固定编码。
     */
    private static final String AUDIT_SOURCE_MENU_UPDATE = "MENU_UPDATE";

    /**
     * 审计差异明细中标识菜单子树删除来源的固定编码。
     */
    private static final String AUDIT_SOURCE_MENU_DELETE = "MENU_DELETE";

    @Resource
    private List<RequestUrlVO> authUrl;

    @Resource
    private RoleMenuDao roleMenuDao;

    @Resource
    private UserRoleDao userRoleDao;

    @Resource
    private UserDirectPermissionDao userDirectPermissionDao;

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    private SessionRevocationService sessionRevocationService;

    /**
     * 仅更新菜单启用状态，按原状态条件更新并在造成实际页面或操作权限变化时通知受影响账号重新登录。
     *
     * <p>执行流程：步骤一 -> 锁定未删除的目标菜单，不存在时抛出 30002 ->
     * 步骤二 -> 计算目标禁用标识；与当前状态相同时跳过写入直接返回 ->
     * 步骤三 -> 锁后复核当前会话并带未删除与原禁用状态执行条件更新，检查影响行数等于 1 ->
     * 步骤四 -> 若启停影响实际页面或操作权限，收集关联角色成员与直接获授者并集，记录审计差异并登记提交后权限刷新。</p>
     *
     * @param dto 记录标识和目标启用状态
     * @throws BusinessException 菜单不存在、已删除或状态并发冲突时抛出
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(EnableStatusUpdateDTO dto) {
        // 按主键加行锁读取未删除菜单，与并发授权及菜单删除互斥串行
        List<MenuEntity> lockedMenus = super.baseMapper.lockByIds(List.of(dto.getId()));
        if (lockedMenus == null || lockedMenus.isEmpty() || lockedMenus.get(0) == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "菜单不存在");
            log.error("菜单管理 - 修改启用状态目标不存在, id: {}", dto.getId(), exception);
            throw exception;
        }
        MenuEntity existing = lockedMenus.get(0);
        // 菜单表使用反向的禁用标识，计算当前状态与目标状态
        boolean currentDisabled = Boolean.TRUE.equals(existing.getDisabledFlag());
        boolean targetDisabled = EnableStatusEnum.DISABLED.equalsValue(dto.getStatus());
        if (currentDisabled == targetDisabled) {
            // 启用状态未发生变化时不写库、不刷新账号权限
            log.info("菜单管理 - 启用状态无变化跳过写入, id: {}", dto.getId());
            return;
        }
        // 锁后首次写入前复核当前会话令牌与代次
        RequestUtil.verifyCurrentSession();
        // 仅写入禁用标识，逻辑删除条件由 MyBatis-Plus 全局配置自动附加，业务侧显式携带原禁用状态前置条件防止并发覆盖
        MenuEntity entity = MenuEntity.builder().disabledFlag(targetDisabled).build();
        LambdaUpdateWrapper<MenuEntity> updateWrapper = Wrappers.lambdaUpdate(MenuEntity.class)
                .eq(MenuEntity::getId, dto.getId());
        if (existing.getDisabledFlag() == null) {
            updateWrapper.isNull(MenuEntity::getDisabledFlag);
        } else {
            updateWrapper.eq(MenuEntity::getDisabledFlag, existing.getDisabledFlag());
        }
        int updated = super.baseMapper.update(entity, updateWrapper);
        if (updated != 1) {
            BusinessException exception = new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "菜单状态已变化，请刷新后重试");
            log.error("菜单管理 - 修改启用状态受影响行数异常, id: {}", dto.getId(), exception);
            throw exception;
        }
        // 停用不删除任何角色或个人授权，仅在造成页面或操作实际权限变化时安排受影响账号重新登录
        Set<Long> impactedMenuIds = collectImpactedMenuIdsForStatusOrType(existing.getId(), existing.getMenuType());
        if (!impactedMenuIds.isEmpty()) {
            AuditRequestState auditState = currentAuditState();
            if (auditState != null) {
                auditState.recordGrantChange(AUDIT_SOURCE_MENU_STATUS, dto.getId(), "disabledFlag",
                        currentDisabled, targetDisabled);
            }
            scheduleMenuMembersRevocation(impactedMenuIds, auditState);
        }
        log.info("菜单管理 - 修改启用状态成功, id: {}", dto.getId());
    }

    /**
     * 新增菜单，并根据菜单类型规范化菜单编码。
     *
     * <p>执行流程：步骤一 -> 记录新增菜单日志并校验名称、前端权限字符串 ->
     * 步骤二 -> 目录或菜单校验并规范化菜单编码，功能点强制清空编码 ->
     * 步骤三 -> 复制请求字段为实体并插入数据库 -> 步骤四 -> 返回新菜单标识。</p>
     *
     * @param menuAddDTO 菜单新增参数
     * @return 新增菜单标识
     * @throws BusinessException 菜单名称、前端权限字符串或菜单编码不满足约束时抛出
     */
    @Override
    public String addMenu(MenuAddDTO menuAddDTO) {
        log.info("菜单管理 - 新增菜单, menuName: {}", menuAddDTO.getMenuName());
        if (this.isMenuNameDuplicated(menuAddDTO.getMenuName(), menuAddDTO.getParentId(), null)) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "菜单名称已存在");
            log.error("菜单管理 - 校验菜单名称失败, menuName: {}", menuAddDTO.getMenuName(), exception);
            throw exception;
        }
        if (this.isWebPermsDuplicated(menuAddDTO.getWebPerms(), null)) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "前端权限字符串已存在");
            log.error("菜单管理 - 校验前端权限字符串失败, webPerms: {}", menuAddDTO.getWebPerms(), exception);
            throw exception;
        }
        String menuNo = this.normalizeAndValidateMenuNo(menuAddDTO.getMenuType(), menuAddDTO.getMenuNo(), null);
        menuAddDTO.setMenuNo(menuNo);
        MenuEntity menuEntity = BeanUtil.copy(menuAddDTO, MenuEntity.class);
        super.baseMapper.insert(menuEntity);
        return String.valueOf(menuEntity.getId());
    }

    /**
     * 更新菜单并维护菜单编码；仅当实际页面或操作权限发生增减时，才在提交后通知受影响账号重新登录。
     *
     * <p>执行流程：步骤一 -> 锁定未删除的目标菜单，不存在时抛出 30002 ->
     * 步骤二 -> 校验名称、前端权限字符串、上级非自身及菜单编码约束 ->
     * 步骤三 -> 锁后复核当前会话并以未删除条件更新菜单并核对影响行数等于 1 ->
     * 步骤四 -> 比对更新前后权限相关属性（改名、改图标、排序或备注不触发权限刷新），确有实际权限变化时记录审计并登记提交后权限刷新。</p>
     *
     * @param menuUpdateDTO 菜单更新参数
     * @return 更新完成后返回空结果
     * @throws BusinessException 菜单不存在、已删除或更新参数不满足约束时抛出
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateMenu(MenuUpdateDTO menuUpdateDTO) {
        log.info("菜单管理 - 更新菜单, menuId: {}", menuUpdateDTO.getId());
        // 按主键加行锁读取未删除菜单，与并发授权和删除保持严格互斥
        List<MenuEntity> lockedMenus = super.baseMapper.lockByIds(List.of(menuUpdateDTO.getId()));
        if (lockedMenus == null || lockedMenus.isEmpty() || lockedMenus.get(0) == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "菜单不存在");
            log.error("菜单管理 - 查询菜单失败, menuId: {}", menuUpdateDTO.getId(), exception);
            throw exception;
        }
        MenuEntity selectMenu = lockedMenus.get(0);
        if (DeletedEnum.DELETED.getValue().equals(selectMenu.getDeleted())) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "菜单已被删除");
            log.error("菜单管理 - 更新已删除菜单失败, menuId: {}", menuUpdateDTO.getId(), exception);
            throw exception;
        }
        if (this.isMenuNameDuplicated(menuUpdateDTO.getMenuName(), menuUpdateDTO.getParentId(), menuUpdateDTO.getId())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "菜单名称已存在");
            log.error("菜单管理 - 校验菜单名称失败, menuName: {}", menuUpdateDTO.getMenuName(), exception);
            throw exception;
        }
        if (this.isWebPermsDuplicated(menuUpdateDTO.getWebPerms(), menuUpdateDTO.getId())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "前端权限字符串已存在");
            log.error("菜单管理 - 校验前端权限字符串失败, webPerms: {}", menuUpdateDTO.getWebPerms(), exception);
            throw exception;
        }
        if (menuUpdateDTO.getId().equals(menuUpdateDTO.getParentId())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "上级菜单不能为自己");
            log.error("菜单管理 - 校验父菜单失败, menuId: {}", menuUpdateDTO.getId(), exception);
            throw exception;
        }
        String menuNo = this.normalizeAndValidateMenuNo(menuUpdateDTO.getMenuType(), menuUpdateDTO.getMenuNo(), menuUpdateDTO.getId());
        menuUpdateDTO.setMenuNo(menuNo);
        // 锁后首次写入前复核当前会话令牌与代次
        RequestUtil.verifyCurrentSession();
        MenuEntity menuEntity = BeanUtil.copy(menuUpdateDTO, MenuEntity.class);
        // 带实体条件更新前显式清空主键，避免误写主键列；逻辑删除条件由 MyBatis-Plus 全局配置自动附加
        menuEntity.setId(null);
        int updated = super.baseMapper.update(menuEntity, Wrappers.lambdaUpdate(MenuEntity.class)
                .eq(MenuEntity::getId, menuUpdateDTO.getId()));
        if (updated != 1) {
            BusinessException exception = new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "菜单状态已变化，请刷新后重试");
            log.error("菜单管理 - 更新菜单受影响行数异常, menuId: {}", menuUpdateDTO.getId(), exception);
            throw exception;
        }
        // 仅当本次编辑导致实际页面或操作权限增减时才触发受影响账号权限刷新，单纯改名不触发
        if (hasEffectivePermissionChange(selectMenu, menuEntity)) {
            Set<Long> impactedMenuIds = new LinkedHashSet<>();
            impactedMenuIds.addAll(collectImpactedMenuIdsForStatusOrType(selectMenu.getId(), selectMenu.getMenuType()));
            impactedMenuIds.addAll(collectImpactedMenuIdsForStatusOrType(menuUpdateDTO.getId(), menuEntity.getMenuType()));
            if (!impactedMenuIds.isEmpty()) {
                AuditRequestState auditState = currentAuditState();
                if (auditState != null) {
                    auditState.recordGrantChange(
                            AUDIT_SOURCE_MENU_UPDATE,
                            menuUpdateDTO.getId(),
                            "permissionDefinition",
                            buildMenuPermissionSnapshot(selectMenu),
                            buildMenuPermissionSnapshot(menuEntity)
                    );
                }
                scheduleMenuMembersRevocation(impactedMenuIds, auditState);
            }
        }
        return null;
    }

    /**
     * 批量删除菜单及全部子项，同事务撤销个人直接菜单授权并按受影响有效页面与操作通知相关账号重新登录。
     *
     * <p>执行流程：步骤一 -> 校验输入菜单主键非空且全为有效正整数 ->
     * 步骤二 -> 调用 recursiveDeleteChildren 迭代收齐、按主键升序锁定并复核完整子树 ->
     * 步骤三 -> 锁后复核当前会话，并在删除前收集受影响的有效页面与操作关联的角色成员及直接获授者并集 ->
     * 步骤四 -> 按未删除条件一次性逻辑删除全部子树节点并核对删除行数，随后同事务调用 revokeByMenus 撤销个人菜单授权 ->
     * 步骤五 -> 若删除了有效页面或操作，记录审计差异并登记受影响账号提交后权限刷新。</p>
     *
     * @param menuIdList 待删除的根菜单主键列表
     * @param userId     执行本次删除的操作人主键标识
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchDeleteMenu(List<Long> menuIdList, Long userId) {
        if (CollectionUtils.isEmpty(menuIdList)) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "所选菜单不能为空");
            log.error("菜单管理 - 批量删除菜单列表为空, userId: {}", userId, exception);
            throw exception;
        }
        // 校验入参不含空元素或非正整数，并去重排序
        Set<Long> requestedRootIds = new TreeSet<>();
        for (Long menuId : menuIdList) {
            if (menuId == null || menuId < MIN_VALID_ID) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "包含无效的菜单ID");
                log.error("菜单管理 - 批量删除包含非法主键, userId: {}", userId, exception);
                throw exception;
            }
            requestedRootIds.add(menuId);
        }
        log.info("菜单管理 - 批量删除菜单开始, count: {}", requestedRootIds.size());
        // 迭代收齐、按升序加锁并复核完整待删子树，防止删除期间新增子节点或并发授予竞态
        List<MenuEntity> lockedSubtree = this.recursiveDeleteChildren(new ArrayList<>(requestedRootIds), userId);
        List<Long> allLockedIds = lockedSubtree.stream().map(MenuEntity::getId).toList();
        // 锁后首次写入前复核当前会话令牌与代次
        RequestUtil.verifyCurrentSession();
        // 筛选子树中原本生效（未停用）的页面与操作，删除这些节点将直接导致已获授者失去权限
        Set<Long> effectiveDeletedMenuIds = new LinkedHashSet<>();
        for (MenuEntity menu : lockedSubtree) {
            if (!Boolean.TRUE.equals(menu.getDisabledFlag()) && isPageOrPoint(menu.getMenuType())) {
                effectiveDeletedMenuIds.add(menu.getId());
            }
        }
        // 在撤销关系前收集所有受影响角色成员与直接获授者并集，避免撤销后丢失个人直接获授名单
        Set<Long> affectedUserIds = collectAffectedUserIdsByMenus(effectiveDeletedMenuIds);

        // 按未删除条件一次性批量逻辑删除全部锁定子树，并严格校验受影响行数等于锁定节点数
        int deletedCount = super.baseMapper.deleteByMenuIdList(allLockedIds, userId, DeletedEnum.DELETED.getValue());
        if (deletedCount != allLockedIds.size()) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "部分菜单状态已变化，请刷新后重试");
            log.error("菜单管理 - 批量删除受影响行数与锁定子树不符, expected: {}", allLockedIds.size(), exception);
            throw exception;
        }
        // 同事务撤销全部被删菜单对应的个人直接菜单授权，防止失效菜单残留于个人授权表
        userDirectPermissionDao.revokeByMenus(allLockedIds, userId);

        if (!effectiveDeletedMenuIds.isEmpty()) {
            AuditRequestState auditState = currentAuditState();
            if (auditState != null) {
                auditState.recordGrantChange(AUDIT_SOURCE_MENU_DELETE, allLockedIds.get(0), "deletedMenuIds",
                        List.copyOf(effectiveDeletedMenuIds), List.of());
            }
            scheduleUsersRevocation(affectedUserIds, auditState);
        }
        log.info("菜单管理 - 批量删除菜单完成, deletedCount: {}", deletedCount);
        return null;
    }

    /**
     * 先无锁广度优先收齐完整待删子树，再严格按主键升序一次性加锁并复核子节点，杜绝逆序加锁引发 AB-BA 死锁。
     *
     * <p>执行流程：步骤一 -> 以去重根菜单集合无锁广度优先遍历收齐全部未删除子孙主键 ->
     * 步骤二 -> 按 TreeSet 升序一次性调用 lockByIds 加锁，核对初始根菜单全部存在 ->
     * 步骤三 -> 锁后复查直接子节点：无新增直接返回；仅当新增子节点最小主键严格大于当前已锁最大主键时按升序补锁继续复查；
     * 若出现小于或等于已锁最大主键的新增子节点，立即抛出 30038 终止，严禁逆序加锁。</p>
     *
     * @param menuIdList 初始去重升序根菜单主键列表
     * @param userId     执行删除的操作人主键标识
     * @return 按主键升序锁定并复核完毕的完整子树实体列表
     */
    private List<MenuEntity> recursiveDeleteChildren(List<Long> menuIdList, Long userId) {
        Set<Long> initialRoots = new TreeSet<>(menuIdList);
        // 步骤一：先无锁广度优先收集完整待删子树主键集合，确保子菜单 ID 小于父目录 ID 时也能一次性升序锁定
        TreeSet<Long> discoveredIds = new TreeSet<>(initialRoots);
        List<Long> frontier = new ArrayList<>(initialRoots);
        while (!frontier.isEmpty()) {
            List<Long> childIds = super.baseMapper.selectMenuIdByParentIdList(frontier);
            if (childIds == null || childIds.isEmpty()) {
                break;
            }
            List<Long> nextFrontier = new ArrayList<>();
            for (Long childId : childIds) {
                if (childId != null && childId >= MIN_VALID_ID && discoveredIds.add(childId)) {
                    nextFrontier.add(childId);
                }
            }
            frontier = nextFrontier;
        }

        // 步骤二：按升序一次性锁定已发现的完整子树并核对全部请求根节点存在
        List<MenuEntity> initialLocked = super.baseMapper.lockByIds(discoveredIds);
        Map<Long, MenuEntity> lockedMap = new TreeMap<>();
        if (initialLocked != null) {
            for (MenuEntity menu : initialLocked) {
                if (menu != null && menu.getId() != null) {
                    lockedMap.put(menu.getId(), menu);
                }
            }
        }
        if (!lockedMap.keySet().containsAll(initialRoots)) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "所选菜单不存在或已被删除");
            log.error("菜单管理 - 锁定待删根菜单存在缺失项, userId: {}", userId, exception);
            throw exception;
        }

        // 步骤三：记录本事务迄今加锁的最大主键，锁后复查是否并发新增或挂载了子节点
        long maxLockedId = discoveredIds.last();
        while (true) {
            List<Long> childIds = super.baseMapper.selectMenuIdByParentIdList(new ArrayList<>(lockedMap.keySet()));
            TreeSet<Long> newlyFoundIds = new TreeSet<>();
            if (childIds != null) {
                for (Long childId : childIds) {
                    if (childId != null && childId >= MIN_VALID_ID && !lockedMap.containsKey(childId)) {
                        newlyFoundIds.add(childId);
                    }
                }
            }
            if (newlyFoundIds.isEmpty()) {
                return new ArrayList<>(lockedMap.values());
            }
            // 若并发新增或改挂了不大于当前已锁最大主键的子节点，立即报 30038 终止，严禁逆序加锁破坏全局锁序
            if (newlyFoundIds.first() <= maxLockedId) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "菜单树结构已变化，请刷新后重试");
                log.error("菜单管理 - 并发新增更小主键子节点拒绝逆序加锁, minNewChildId: {}",
                        newlyFoundIds.first(), exception);
                throw exception;
            }
            // 仅当全部新增子节点均严格大于当前已锁最大主键时，按升序补锁并推进最大锁主键后继续复查
            List<MenuEntity> additionalLocked = super.baseMapper.lockByIds(newlyFoundIds);
            maxLockedId = newlyFoundIds.last();
            if (additionalLocked != null) {
                for (MenuEntity menu : additionalLocked) {
                    if (menu != null && menu.getId() != null) {
                        lockedMap.put(menu.getId(), menu);
                    }
                }
            }
        }
    }

    /**
     * 判断菜单编辑是否导致实际页面或操作权限增减；仅改名称、图标、排序、备注或编号不触发权限刷新。
     *
     * <p>执行流程：步骤一 -> 编辑前后均处于停用状态时不产生生效权限变化 ->
     * 步骤二 -> 停用状态变化、菜单类型变化、接口权限码集合变化或前端权限码变化均视为实际权限变化 ->
     * 步骤三 -> 页面类型时进一步比对路由、组件、外链、显隐与上级挂载变化。</p>
     *
     * @param before 编辑前锁读的菜单实体
     * @param after  编辑后的目标菜单实体
     * @return 造成实际权限变化返回 {@code true}
     */
    private boolean hasEffectivePermissionChange(MenuEntity before, MenuEntity after) {
        boolean beforeDisabled = Boolean.TRUE.equals(before.getDisabledFlag());
        boolean afterDisabled = Boolean.TRUE.equals(after.getDisabledFlag());
        // 前后均停用时该节点未进入有效权限体系，任何资料调整均不影响线上权限
        if (beforeDisabled && afterDisabled) {
            return false;
        }
        // 启停状态翻转直接改变菜单生效状态
        if (beforeDisabled != afterDisabled) {
            return true;
        }
        // 菜单类型在目录、页面与操作间切换直接改变授权语义
        if (!Objects.equals(before.getMenuType(), after.getMenuType())) {
            return true;
        }
        // 接口权限码集合或前端权限标识发生变化直接影响鉴权与操作入口
        if (!parseApiPermSet(before.getApiPerms()).equals(parseApiPermSet(after.getApiPerms()))) {
            return true;
        }
        if (!StringUtils.trimToEmpty(before.getWebPerms()).equals(StringUtils.trimToEmpty(after.getWebPerms()))) {
            return true;
        }
        // 页面节点的路由、组件、外链、显隐或上级目录变化影响页面访问路径与导航挂载
        if (MenuTypeEnum.MENU.equalsValue(before.getMenuType())) {
            return !StringUtils.trimToEmpty(before.getPath()).equals(StringUtils.trimToEmpty(after.getPath()))
                    || !StringUtils.trimToEmpty(before.getComponent()).equals(StringUtils.trimToEmpty(after.getComponent()))
                    || !Objects.equals(Boolean.TRUE.equals(before.getFrameFlag()), Boolean.TRUE.equals(after.getFrameFlag()))
                    || !StringUtils.trimToEmpty(before.getFrameUrl()).equals(StringUtils.trimToEmpty(after.getFrameUrl()))
                    || !Objects.equals(Boolean.TRUE.equals(before.getVisibleFlag()), Boolean.TRUE.equals(after.getVisibleFlag()))
                    || !Objects.equals(before.getParentId(), after.getParentId());
        }
        return false;
    }

    /**
     * 按菜单主键与类型确定启停或编辑时实际受影响的页面或操作主键集合；仅执行只读查询，绝不追加行锁。
     *
     * <p>执行流程：步骤一 -> 若为页面或操作则直接返回自身主键 ->
     * 步骤二 -> 若为目录则无锁广度优先收集全部子孙主键，再通过 selectBatchIds 只读筛选未停用子页面返回。</p>
     *
     * @param menuId   目标菜单主键
     * @param menuType 目标菜单类型编码
     * @return 实际受影响的页面或操作主键集合
     */
    private Set<Long> collectImpactedMenuIdsForStatusOrType(Long menuId, Integer menuType) {
        Set<Long> impacted = new LinkedHashSet<>();
        if (menuId == null) {
            return impacted;
        }
        if (isPageOrPoint(menuType)) {
            impacted.add(menuId);
            return impacted;
        }
        // 目录节点自身不直接授予接口权限，但停用或切换目录会影响其下已授子页面的导航展示
        if (MenuTypeEnum.CATALOG.equalsValue(menuType)) {
            List<Long> frontier = List.of(menuId);
            Set<Long> visited = new LinkedHashSet<>(frontier);
            Set<Long> descendantIds = new LinkedHashSet<>();
            while (!frontier.isEmpty()) {
                List<Long> children = super.baseMapper.selectMenuIdByParentIdList(frontier);
                if (children == null || children.isEmpty()) {
                    break;
                }
                List<Long> nextFrontier = new ArrayList<>();
                for (Long childId : children) {
                    if (childId != null && visited.add(childId)) {
                        descendantIds.add(childId);
                        nextFrontier.add(childId);
                    }
                }
                frontier = nextFrontier;
            }
            if (!descendantIds.isEmpty()) {
                // 此处仅用于只读判定未停用子页面，必须使用不加锁的 selectBatchIds，避免在持有父目录锁后再对更小子菜单加锁引发死锁
                List<MenuEntity> descendants = super.baseMapper.selectBatchIds(descendantIds);
                if (descendants != null) {
                    for (MenuEntity descendant : descendants) {
                        if (descendant != null
                                && !DeletedEnum.DELETED.getValue().equals(descendant.getDeleted())
                                && !Boolean.TRUE.equals(descendant.getDisabledFlag())
                                && MenuTypeEnum.MENU.equalsValue(descendant.getMenuType())) {
                            impacted.add(descendant.getId());
                        }
                    }
                }
            }
        }
        return impacted;
    }

    /**
     * 汇总受影响菜单关联的全部角色有效成员与个人直接获授者并集（不受操作者展示范围限制）。
     *
     * <p>执行流程：步骤一 -> 受影响菜单集合为空时直接返回空集 ->
     * 步骤二 -> 查询关联有效角色并逐角色调用 UserRoleDao.selectAdminUserIdsByRoleId 收集全部有效成员 ->
     * 步骤三 -> 调用 UserDirectPermissionDao.listUserIdsByMenus 合并全部直接获授者主键返回。</p>
     *
     * @param menuIds 发生实际权限变化的菜单主键集合
     * @return 去重后的受影响管理端账号主键集合
     */
    private Set<Long> collectAffectedUserIdsByMenus(Collection<Long> menuIds) {
        Set<Long> affectedUserIds = new LinkedHashSet<>();
        if (menuIds == null || menuIds.isEmpty()) {
            return affectedUserIds;
        }
        // 收集绑定上述菜单的未删除角色，再按角色读取全体有效成员
        if (roleMenuDao != null && userRoleDao != null) {
            Set<Long> roleIds = roleMenuDao.listRoleIdsByMenus(menuIds);
            if (roleIds != null) {
                for (Long roleId : roleIds) {
                    if (roleId == null) {
                        continue;
                    }
                    Set<Long> memberIds = userRoleDao.selectAdminUserIdsByRoleId(roleId);
                    if (memberIds != null) {
                        affectedUserIds.addAll(memberIds);
                    }
                }
            }
        }
        // 合并通过个人授权直接持有上述菜单的有效用户主键
        if (userDirectPermissionDao != null) {
            Set<Long> directUserIds = userDirectPermissionDao.listUserIdsByMenus(menuIds);
            if (directUserIds != null) {
                affectedUserIds.addAll(directUserIds);
            }
        }
        return affectedUserIds;
    }

    /**
     * 根据受影响菜单集合计算受影响账号并登记事务提交后权限刷新，无受影响账号时落定审计结果。
     *
     * <p>执行流程：步骤一 -> 收集关联角色成员与直接获授者并集 -> 步骤二 -> 委托 scheduleUsersRevocation 登记权限刷新或落定审计。</p>
     *
     * @param menuIds    受影响菜单主键集合
     * @param auditState 当前请求审计状态
     */
    private void scheduleMenuMembersRevocation(Collection<Long> menuIds, AuditRequestState auditState) {
        Set<Long> affectedUserIds = collectAffectedUserIdsByMenus(menuIds);
        scheduleUsersRevocation(affectedUserIds, auditState);
    }

    /**
     * 对汇总去重后的受影响账号集合登记提交后刷新权限，无账号时同步确保授权审计按事务结果正确落定。
     *
     * <p>执行流程：步骤一 -> 存在受影响账号时批量读取实体并调用 SessionRevocationService.refreshPermissionsAfterCommit ->
     * 步骤二 -> 无受影响账号时注册事务提交或回滚回调落定审计状态。</p>
     *
     * @param affectedUserIds 去重受影响账号主键集合
     * @param auditState      当前请求审计状态
     */
    private void scheduleUsersRevocation(Set<Long> affectedUserIds, AuditRequestState auditState) {
        if (affectedUserIds != null && !affectedUserIds.isEmpty()
                && userService != null && sessionRevocationService != null) {
            List<UserEntity> affectedUsers = userService.listByIds(affectedUserIds);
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
     * 判断菜单类型是否属于页面（MENU）或操作（POINTS）。
     *
     * <p>执行流程：步骤一 -> 匹配页面或功能点枚举值并返回。</p>
     *
     * @param menuType 菜单类型编码
     * @return 页面或操作返回 {@code true}
     */
    private boolean isPageOrPoint(Integer menuType) {
        return MenuTypeEnum.MENU.equalsValue(menuType) || MenuTypeEnum.POINTS.equalsValue(menuType);
    }

    /**
     * 按逗号拆分并去空白、去重规范化接口权限码集合。
     *
     * <p>执行流程：步骤一 -> 空串返回空集 -> 步骤二 -> 按逗号切分并收集非空白权限码。</p>
     *
     * @param apiPerms 原始逗号分隔接口权限字符串
     * @return 规范化去重后的权限码有序集合
     */
    private Set<String> parseApiPermSet(String apiPerms) {
        Set<String> perms = new TreeSet<>();
        if (StringUtils.isBlank(apiPerms)) {
            return perms;
        }
        for (String token : apiPerms.split(API_PERM_DELIMITER)) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                perms.add(trimmed);
            }
        }
        return perms;
    }

    /**
     * 构造菜单权限相关属性的精简审计快照（不含无关展示文案细节）。
     *
     * <p>执行流程：步骤一 -> 提取菜单类型、停用状态、前后端权限码与路由挂载属性返回映射。</p>
     *
     * @param menu 菜单实体
     * @return 审计摘要映射
     */
    private Map<String, Object> buildMenuPermissionSnapshot(MenuEntity menu) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("menuType", menu.getMenuType());
        snapshot.put("disabledFlag", Boolean.TRUE.equals(menu.getDisabledFlag()));
        snapshot.put("webPerms", StringUtils.trimToEmpty(menu.getWebPerms()));
        snapshot.put("apiPerms", List.copyOf(parseApiPermSet(menu.getApiPerms())));
        snapshot.put("path", StringUtils.trimToEmpty(menu.getPath()));
        snapshot.put("visibleFlag", Boolean.TRUE.equals(menu.getVisibleFlag()));
        return snapshot;
    }

    /**
     * 获取当前 HTTP 请求绑定的审计状态对象，非 HTTP 场景返回 {@code null}。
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

    /**
     * 根据菜单类型规范化并校验菜单编码。
     *
     * <p>执行流程：步骤一 -> 功能点直接返回空字符串，避免保存任何客户端传入编号 ->
     * 步骤二 -> 目录或菜单去除编号首尾空白并校验非空、长度 ->
     * 步骤三 -> 查询未删除目录和菜单中的同编号记录，更新时排除自身 -> 步骤四 -> 无冲突时返回规范化编号。</p>
     *
     * @param menuType      菜单类型
     * @param rawMenuNo     客户端提交的原始菜单编码
     * @param excludeMenuId 更新场景需要排除的当前菜单标识，新增场景传空
     * @return 功能点对应空字符串，目录或菜单对应去除首尾空白的编号
     * @throws BusinessException 菜单编码为空、超长或重复时抛出
     */
    private String normalizeAndValidateMenuNo(Integer menuType, String rawMenuNo, Long excludeMenuId) {
        boolean pointMenu = MenuTypeEnum.POINTS.getValue().equals(menuType);
        if (pointMenu) {
            return StringUtils.EMPTY;
        }
        String menuNo = StringUtils.trim(rawMenuNo);
        if (StringUtils.isBlank(menuNo)) {
            this.throwMenuNoValidationException("菜单编码不能为空", menuNo);
        }
        if (menuNo.length() > MENU_NO_MAX_LENGTH) {
            this.throwMenuNoValidationException("菜单编码最多50个字符", menuNo);
        }
        if (this.isMenuNoDuplicated(menuNo, excludeMenuId)) {
            this.throwMenuNoValidationException("菜单编码已存在", menuNo);
        }
        return menuNo;
    }

    /**
     * 判断目录或菜单的菜单编码是否已被未删除记录使用。
     *
     * <p>执行流程：步骤一 -> 按数据库默认排序规则匹配菜单编码、未删除状态和目录/菜单类型 ->
     * 步骤二 -> 更新场景排除当前菜单标识 -> 步骤三 -> 根据匹配数量返回是否重复。</p>
     *
     * @param menuNo        已去除首尾空白的菜单编码
     * @param excludeMenuId 更新场景需要排除的当前菜单标识，新增场景传空
     * @return 存在相同编号的未删除目录或菜单时返回 true，否则返回 false
     */
    private boolean isMenuNoDuplicated(String menuNo, Long excludeMenuId) {
        LambdaQueryWrapper<MenuEntity> queryWrapper = new LambdaQueryWrapper<MenuEntity>()
                .eq(MenuEntity::getMenuNo, menuNo)
                .in(MenuEntity::getMenuType, MenuTypeEnum.CATALOG.getValue(), MenuTypeEnum.MENU.getValue())
                .ne(excludeMenuId != null, MenuEntity::getId, excludeMenuId);
        Long duplicatedCount = super.getBaseMapper().selectCount(queryWrapper);
        return duplicatedCount != null && duplicatedCount > 0;
    }

    /**
     * 记录菜单编码参数错误并抛出业务异常。
     *
     * <p>执行流程：步骤一 -> 根据校验失败原因构造参数异常 ->
     * 步骤二 -> 记录包含菜单编码的错误日志 -> 步骤三 -> 抛出异常以终止当前新增或更新操作。</p>
     *
     * @param message 菜单编码校验失败原因
     * @param menuNo  导致校验失败的菜单编码
     * @throws BusinessException 始终抛出菜单编码参数异常
     */
    private void throwMenuNoValidationException(String message, String menuNo) {
        BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, message);
        log.error("菜单管理 - 校验菜单编码失败, menuNo: {}", menuNo, exception);
        throw exception;
    }

    /**
     * 判断菜单名称是否重复。
     *
     * <p>执行流程：步骤一 -> 根据菜单名称与父菜单ID查询未删除菜单 ->
     * 步骤二 -> 新增场景存在即重复，更新场景排除当前主键后比较。</p>
     *
     * @param menuName      菜单名称
     * @param parentId      父菜单ID
     * @param excludeMenuId 需要排除的菜单ID
     * @return true 重复 false 未重复
     */
    private boolean isMenuNameDuplicated(String menuName, Long parentId, Long excludeMenuId) {
        MenuEntity menu = super.baseMapper.getByMenuName(menuName, parentId, DeletedEnum.NOT_DELETED.getValue());
        if (excludeMenuId == null) {
            return menu != null;
        }
        return menu != null && menu.getId().longValue() != excludeMenuId.longValue();
    }

    /**
     * 判断前端权限字符串是否重复。
     *
     * <p>执行流程：步骤一 -> 前端权限字符串为空返回 false ->
     * 步骤二 -> 查询未删除菜单记录并在更新场景排除自身主键。</p>
     *
     * @param webPerms      前端权限字符串
     * @param excludeMenuId 需要排除的菜单ID
     * @return true 重复 false 未重复
     */
    private boolean isWebPermsDuplicated(String webPerms, Long excludeMenuId) {
        if (StringUtil.isEmpty(webPerms)) {
            return false;
        }
        MenuEntity menu = super.baseMapper.getByWebPerms(webPerms, DeletedEnum.NOT_DELETED.getValue());
        if (excludeMenuId == null) {
            return menu != null;
        }
        return menu != null && menu.getId().longValue() != excludeMenuId.longValue();
    }

    /**
     * 查询菜单列表。
     *
     * <p>执行流程：步骤一 -> 查询未删除菜单 -> 步骤二 -> 按父节点分组并自顶向下展开无孤立节点列表。</p>
     *
     * @param disabledFlag 禁用筛选标记
     * @return 展开后的菜单列表
     */
    @Override
    public List<MenuVO> queryMenuList(Boolean disabledFlag) {
        List<MenuVO> menuVOList = super.baseMapper.queryMenuList(0, disabledFlag, null);
        Map<Long, List<MenuVO>> parentMap = menuVOList.stream()
                .collect(Collectors.groupingBy(MenuVO::getParentId, Collectors.toList()));
        return this.filterNoParentMenu(parentMap, NumberUtils.LONG_ZERO);
    }

    /**
     * 过滤没有上级菜单的菜单列表。
     *
     * <p>执行流程：步骤一 -> 提取当前层级节点 -> 步骤二 -> 递归追加所有子层级节点返回。</p>
     *
     * @param parentMap 父节点分组映射
     * @param parentId  当前父节点主键
     * @return 展开后的子菜单列表
     */
    private List<MenuVO> filterNoParentMenu(Map<Long, List<MenuVO>> parentMap, Long parentId) {
        List<MenuVO> res = parentMap.getOrDefault(parentId, Lists.newArrayList());
        List<MenuVO> childMenu = Lists.newArrayList();
        res.forEach(e -> {
            List<MenuVO> menuList = this.filterNoParentMenu(parentMap, e.getId());
            childMenu.addAll(menuList);
        });
        res.addAll(childMenu);
        return res;
    }

    /**
     * 查询菜单树。
     *
     * <p>执行流程：步骤一 -> 根据 onlyMenu 筛选类型 -> 步骤二 -> 按父节点分组递归构建树形视图。</p>
     *
     * @param onlyMenu 不查询功能点
     * @return 菜单树视图列表
     */
    @Override
    public List<MenuTreeVO> queryMenuTree(Boolean onlyMenu) {
        List<Integer> menuTypeList = Lists.newArrayList();
        if (onlyMenu) {
            menuTypeList = Lists.newArrayList(MenuTypeEnum.CATALOG.getValue(), MenuTypeEnum.MENU.getValue());
        }
        List<MenuVO> menuVOList = super.baseMapper.queryMenuList(0, null, menuTypeList);
        Map<Long, List<MenuVO>> parentMap = menuVOList.stream()
                .collect(Collectors.groupingBy(MenuVO::getParentId, Collectors.toList()));
        return this.buildMenuTree(parentMap, NumberUtils.LONG_ZERO);
    }

    /**
     * 递归构建完整菜单树节点。
     *
     * <p>执行流程：步骤一 -> 复制当前层级菜单视图并递归挂载子节点。</p>
     *
     * @param parentMap 父节点分组映射
     * @param parentId  当前父节点主键
     * @return 当前层级菜单树节点列表
     */
    List<MenuTreeVO> buildMenuTree(Map<Long, List<MenuVO>> parentMap, Long parentId) {
        List<MenuTreeVO> res = parentMap.getOrDefault(parentId, Lists.newArrayList()).stream()
                .map(e -> BeanUtil.copy(e, MenuTreeVO.class)).collect(Collectors.toList());
        res.forEach(e -> e.setChildren(this.buildMenuTree(parentMap, e.getId())));
        return res;
    }

    /**
     * 查询菜单详情。
     *
     * <p>执行流程：步骤一 -> 查询菜单并校验存在且未逻辑删除 -> 步骤二 -> 复制为视图对象返回。</p>
     *
     * @param menuId 菜单主键标识
     * @return 菜单详情视图
     */
    @Override
    public MenuVO getMenuDetail(Long menuId) {
        MenuEntity selectMenu = super.baseMapper.selectById(menuId);
        if (selectMenu == null) {
            throw new BusinessException(SystemErrorCode.SYSTEM_ERROR, "菜单不存在");
        }
        if (DeletedEnum.DELETED.getValue().equals(selectMenu.getDeleted())) {
            throw new BusinessException(SystemErrorCode.SYSTEM_ERROR, "菜单已被删除");
        }
        return BeanUtil.copy(selectMenu, MenuVO.class);
    }

    /**
     * 获取系统所有请求路径。
     *
     * <p>执行流程：步骤一 -> 返回启动期扫描注册的请求路径列表。</p>
     *
     * @return 请求路径列表
     */
    @Override
    public List<RequestUrlVO> getAuthUrl() {
        return authUrl;
    }
}
