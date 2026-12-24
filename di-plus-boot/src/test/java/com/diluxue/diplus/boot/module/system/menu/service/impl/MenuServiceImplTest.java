package com.diluxue.diplus.boot.module.system.menu.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuAddDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuLayoutDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.role.dao.RoleMenuDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 菜单维护、编码规则、子树锁定删除、启停原状态条件更新及受影响账号权限刷新联动单元测试。
 *
 * @author lzl
 * @since 2026/09/02
 */
class MenuServiceImplTest {

    /**
     * 用于模拟已有菜单和更新请求的固定菜单标识。
     */
    private static final Long MENU_ID = 100L;

    /**
     * 用于模拟顶级菜单的父菜单标识。
     */
    private static final Long ROOT_MENU_ID = 0L;

    /**
     * 目录或菜单可通过校验的标准菜单编号。
     */
    private static final String MENU_NO = "SYSTEM_MENU";

    /**
     * 用于覆盖去除首尾空白规则的带空白菜单编号。
     */
    private static final String PADDED_MENU_NO = " SYSTEM_MENU ";

    /**
     * 用于模拟功能点客户端非法提交编号的文本。
     */
    private static final String POINT_SUBMITTED_MENU_NO = "POINT_SHOULD_BE_CLEARED";

    /**
     * 菜单编号数据库字段允许的最大字符数。
     */
    private static final int MENU_NO_MAX_LENGTH = 50;

    /**
     * 用于验证长度越界的菜单编号字符数。
     */
    private static final int MENU_NO_OVER_LIMIT_LENGTH = MENU_NO_MAX_LENGTH + 1;

    private MenuServiceImpl menuService;
    private MenuDao menuDao;
    private RoleMenuDao roleMenuDao;
    private UserRoleDao userRoleDao;
    private UserDirectPermissionDao userDirectPermissionDao;
    private UserService userService;
    private SessionRevocationService sessionRevocationService;

    /**
     * 初始化菜单服务及全部协作者 Mock。
     *
     * <p>执行流程：步骤一 -> 注册 MenuEntity 表结构元数据 ->
     * 步骤二 -> 创建菜单及授权关联 Mock -> 步骤三 -> 注入服务实例并设置默认查询桩。</p>
     */
    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MenuEntity.class);
        menuDao = mock(MenuDao.class);
        roleMenuDao = mock(RoleMenuDao.class);
        userRoleDao = mock(UserRoleDao.class);
        userDirectPermissionDao = mock(UserDirectPermissionDao.class);
        userService = mock(UserService.class);
        sessionRevocationService = mock(SessionRevocationService.class);

        menuService = new MenuServiceImpl();
        ReflectionTestUtils.setField(menuService, "baseMapper", menuDao);
        ReflectionTestUtils.setField(menuService, "roleMenuDao", roleMenuDao);
        ReflectionTestUtils.setField(menuService, "userRoleDao", userRoleDao);
        ReflectionTestUtils.setField(menuService, "userDirectPermissionDao", userDirectPermissionDao);
        ReflectionTestUtils.setField(menuService, "userService", userService);
        ReflectionTestUtils.setField(menuService, "sessionRevocationService", sessionRevocationService);
        when(menuDao.selectCount(any())).thenReturn(0L);
        when(roleMenuDao.listRoleIdsByMenus(anyCollection())).thenReturn(Set.of());
        when(userDirectPermissionDao.listUserIdsByMenus(anyCollection())).thenReturn(Set.of());
    }

    /**
     * 清理当前线程请求上下文，防止会话复核回调串扰其他用例。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证启停先加锁并携带未删除与原禁用状态条件更新，且停用不删授权只对受影响角色成员与直接获授者并集进行权限刷新。
     *
     * <p>执行流程：步骤一 -> 模拟锁定启用中的操作节点并关联角色成员 201 与直接获授者 202 ->
     * 步骤二 -> 调用 updateStatus 停用并核对条件片段、未调用 revokeByMenus、合并去重调用 refreshPermissionsAfterCommit ->
     * 步骤三 -> 验证目标缺失抛 30002、受影响行数为 0 抛 30038。</p>
     */
    @Test
    void updatesOnlyMenuStatusWithLockPreviousStateAndRevokesImpactedMembers() {
        EnableStatusUpdateDTO dto = new EnableStatusUpdateDTO();
        dto.setId(MENU_ID);
        dto.setStatus(EnableStatusEnum.DISABLED.getValue());

        MenuEntity existing = buildExistingMenu(MenuTypeEnum.POINTS, "", DeletedEnum.NOT_DELETED.getValue());
        existing.setDisabledFlag(Boolean.FALSE);
        when(menuDao.lockByIds(List.of(MENU_ID))).thenReturn(List.of(existing), List.of(), List.of(existing));
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1, 0);
        when(roleMenuDao.listRoleIdsByMenus(Set.of(MENU_ID))).thenReturn(Set.of(10L));
        when(userRoleDao.selectAdminUserIdsByRoleId(10L)).thenReturn(Set.of(201L));
        when(userDirectPermissionDao.listUserIdsByMenus(Set.of(MENU_ID))).thenReturn(Set.of(202L, 201L));
        UserEntity user201 = UserEntity.builder().id(201L).build();
        UserEntity user202 = UserEntity.builder().id(202L).build();
        when(userService.listByIds(Set.of(201L, 202L))).thenReturn(List.of(user201, user202));

        menuService.updateStatus(dto);

        ArgumentCaptor<MenuEntity> entity = ArgumentCaptor.forClass(MenuEntity.class);
        ArgumentCaptor<Wrapper> filter = ArgumentCaptor.forClass(Wrapper.class);
        verify(menuDao).update(entity.capture(), filter.capture());
        assertTrue(entity.getValue().getDisabledFlag());
        assertNull(entity.getValue().getMenuName());
        assertNull(entity.getValue().getWebPerms());
        assertTrue(filter.getValue().getSqlSegment().contains("id ="));
        assertFalse(filter.getValue().getSqlSegment().contains("deleted"));
        assertTrue(filter.getValue().getSqlSegment().contains("disabled_flag ="));
        // 停用菜单不得撤销既有个人授权
        verify(userDirectPermissionDao, never()).revokeByMenus(anyCollection(), any());
        // 角色成员与直接获授者合并后统一登记提交后刷新权限
        verify(sessionRevocationService).refreshPermissionsAfterCommit(List.of(user201, user202));

        // 锁定目标不存在时抛出 DATA_NOT_EXIST
        BusinessException missing = assertThrows(BusinessException.class, () -> menuService.updateStatus(dto));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, missing.getErrorCode());

        // 原状态并发变化导致影响行数为 0 时抛出 AUTHORIZATION_CONFLICT
        BusinessException conflict = assertThrows(BusinessException.class, () -> menuService.updateStatus(dto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());
    }

    /**
     * 验证仅修改展示名称不触发权限刷新，而修改接口权限码时对受影响角色成员与直接获授者的并集刷新权限。
     *
     * <p>执行流程：步骤一 -> 构造启用中的操作菜单仅修改 menuName ->
     * 步骤二 -> 验证更新成功且从未调用 refreshPermissionsAfterCommit ->
     * 步骤三 -> 再修改 apiPerms，验证按完整并集触发 refreshPermissionsAfterCommit。</p>
     */
    @Test
    void renameDoesNotRevokeSessionsWhileApiPermsChangeRevokesAffectedUnion() {
        MenuEntity existing = buildExistingMenu(MenuTypeEnum.POINTS, "", DeletedEnum.NOT_DELETED.getValue());
        existing.setMenuName("旧名称");
        existing.setParentId(ROOT_MENU_ID);
        existing.setFrameFlag(Boolean.FALSE);
        existing.setCacheFlag(Boolean.FALSE);
        existing.setVisibleFlag(Boolean.TRUE);
        existing.setDisabledFlag(Boolean.FALSE);
        existing.setWebPerms("system:user:query");
        existing.setApiPerms("system:user:query");
        when(menuDao.lockByIds(List.of(MENU_ID))).thenReturn(List.of(existing));
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1);

        // 1. 仅修改展示名称
        MenuUpdateDTO renameDto = buildUpdateDTO(MenuTypeEnum.POINTS, "");
        renameDto.setMenuName("新展示名称");
        renameDto.setWebPerms("system:user:query");
        renameDto.setApiPerms("system:user:query");
        menuService.updateMenu(renameDto);
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());

        // 2. 增减后端权限码，对角色成员和直接获授者统一刷新权限
        when(roleMenuDao.listRoleIdsByMenus(Set.of(MENU_ID))).thenReturn(Set.of(11L));
        when(userRoleDao.selectAdminUserIdsByRoleId(11L)).thenReturn(Set.of(301L));
        when(userDirectPermissionDao.listUserIdsByMenus(Set.of(MENU_ID))).thenReturn(Set.of(302L));
        UserEntity user301 = UserEntity.builder().id(301L).build();
        UserEntity user302 = UserEntity.builder().id(302L).build();
        when(userService.listByIds(Set.of(301L, 302L))).thenReturn(List.of(user301, user302));

        MenuUpdateDTO permDto = buildUpdateDTO(MenuTypeEnum.POINTS, "");
        permDto.setMenuName("新展示名称");
        permDto.setWebPerms("system:user:query");
        permDto.setApiPerms("system:user:query,system:user:export");
        menuService.updateMenu(permDto);
        verify(sessionRevocationService).refreshPermissionsAfterCommit(List.of(user301, user302));
    }

    /**
     * 验证多层菜单删除先迭代收齐并按升序锁定子树、一次删除核对行数、同事务撤销个人菜单授权并合并通知全部受影响账号。
     *
     * <p>执行流程：步骤一 -> 构造目录 10 -> 页面 20 -> 操作 30 三层子树，绑定角色成员 501 与直接获授者 502 ->
     * 步骤二 -> 调用 batchDeleteMenu 并验证先锁全树、再按未删除条件一次删 3 行、再调用 revokeByMenus([10,20,30]) 并登记对并集的权限刷新 ->
     * 步骤三 -> 模拟 deleteByMenuIdList 返回不足行数时抛异常且不撤销个人授权、不触发权限刷新。</p>
     */
    @Test
    void batchDeleteLocksFullSubtreeChecksAffectedRowsRevokesDirectMenusAndNotifiesUnion() {
        MenuEntity catalog = MenuEntity.builder().id(10L).menuType(MenuTypeEnum.CATALOG.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();
        MenuEntity page = MenuEntity.builder().id(20L).menuType(MenuTypeEnum.MENU.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();
        MenuEntity point = MenuEntity.builder().id(30L).menuType(MenuTypeEnum.POINTS.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();

        when(menuDao.selectMenuIdByParentIdList(List.of(10L))).thenReturn(List.of(20L));
        when(menuDao.selectMenuIdByParentIdList(List.of(20L))).thenReturn(List.of(30L));
        when(menuDao.selectMenuIdByParentIdList(List.of(30L))).thenReturn(List.of());
        when(menuDao.lockByIds(Set.of(10L, 20L, 30L))).thenReturn(List.of(catalog, page, point));
        when(menuDao.selectMenuIdByParentIdList(List.of(10L, 20L, 30L))).thenReturn(List.of(20L, 30L));

        when(roleMenuDao.listRoleIdsByMenus(Set.of(20L, 30L))).thenReturn(Set.of(9L));
        when(userRoleDao.selectAdminUserIdsByRoleId(9L)).thenReturn(Set.of(501L));
        when(userDirectPermissionDao.listUserIdsByMenus(Set.of(20L, 30L))).thenReturn(Set.of(502L));
        UserEntity u501 = UserEntity.builder().id(501L).build();
        UserEntity u502 = UserEntity.builder().id(502L).build();
        when(userService.listByIds(Set.of(501L, 502L))).thenReturn(List.of(u501, u502));
        when(menuDao.deleteByMenuIdList(List.of(10L, 20L, 30L), 99L, DeletedEnum.DELETED.getValue())).thenReturn(3);

        menuService.batchDeleteMenu(List.of(10L), 99L);

        InOrder order = inOrder(menuDao, userDirectPermissionDao, sessionRevocationService);
        order.verify(menuDao).lockByIds(Set.of(10L, 20L, 30L));
        order.verify(menuDao).deleteByMenuIdList(List.of(10L, 20L, 30L), 99L, DeletedEnum.DELETED.getValue());
        order.verify(userDirectPermissionDao).revokeByMenus(List.of(10L, 20L, 30L), 99L);
        order.verify(sessionRevocationService).refreshPermissionsAfterCommit(List.of(u501, u502));
        verify(menuDao, times(1)).lockByIds(anyCollection());

        // 模拟受影响行数不足（如并发被删）必须抛出冲突异常，阻断后续撤销与权限刷新
        MenuServiceImpl failService = new MenuServiceImpl();
        MenuDao failMenuDao = mock(MenuDao.class);
        UserDirectPermissionDao failDirectDao = mock(UserDirectPermissionDao.class);
        SessionRevocationService failRevocation = mock(SessionRevocationService.class);
        ReflectionTestUtils.setField(failService, "baseMapper", failMenuDao);
        ReflectionTestUtils.setField(failService, "userDirectPermissionDao", failDirectDao);
        ReflectionTestUtils.setField(failService, "sessionRevocationService", failRevocation);
        when(failMenuDao.lockByIds(Set.of(10L))).thenReturn(List.of(catalog));
        when(failMenuDao.selectMenuIdByParentIdList(List.of(10L))).thenReturn(List.of());
        when(failMenuDao.deleteByMenuIdList(List.of(10L), 99L, DeletedEnum.DELETED.getValue())).thenReturn(0);

        BusinessException rowMismatch = assertThrows(BusinessException.class,
                () -> failService.batchDeleteMenu(List.of(10L), 99L));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, rowMismatch.getErrorCode());
        verify(failDirectDao, never()).revokeByMenus(anyCollection(), any());
        verify(failRevocation, never()).refreshPermissionsAfterCommit(anyCollection());
    }

    /**
     * 验证子菜单 ID 小于父目录 ID（父 200、子 50）时，启停与编辑目录仅锁父目录 200，
     * 通过无锁 selectBatchIds 识别受影响子页面 50，绝不出现逆序 lockByIds 加锁。
     *
     * <p>执行流程：步骤一 -> 构造父目录 200 与子页面 50（50 < 200）及直接获授者 601 ->
     * 步骤二 -> 执行 updateStatus 停用 200，断言仅锁 [200]、调用 selectBatchIds 识别 50 并通知 601 权限刷新 ->
     * 步骤三 -> 执行 updateMenu 将 200 从停用改回启用，断言同样不逆序锁 50 且通知 601 权限刷新。</p>
     */
    @Test
    void catalogStatusAndUpdateWithSmallerChildIdUseNonLockingReadWithoutReverseLock() {
        Long parentCatalogId = 200L;
        Long childPageId = 50L;
        MenuEntity activeCatalog = MenuEntity.builder()
                .id(parentCatalogId).menuType(MenuTypeEnum.CATALOG.getValue())
                .menuNo("CAT_200").parentId(ROOT_MENU_ID)
                .disabledFlag(Boolean.FALSE).deleted(DeletedEnum.NOT_DELETED.getValue()).build();
        MenuEntity disabledCatalog = MenuEntity.builder()
                .id(parentCatalogId).menuType(MenuTypeEnum.CATALOG.getValue())
                .menuNo("CAT_200").parentId(ROOT_MENU_ID)
                .disabledFlag(Boolean.TRUE).deleted(DeletedEnum.NOT_DELETED.getValue()).build();
        MenuEntity childPage = MenuEntity.builder()
                .id(childPageId).menuType(MenuTypeEnum.MENU.getValue())
                .parentId(parentCatalogId).disabledFlag(Boolean.FALSE).deleted(DeletedEnum.NOT_DELETED.getValue()).build();

        when(menuDao.lockByIds(List.of(parentCatalogId))).thenReturn(List.of(activeCatalog), List.of(disabledCatalog));
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1);
        when(menuDao.selectMenuIdByParentIdList(List.of(parentCatalogId))).thenReturn(List.of(childPageId));
        when(menuDao.selectMenuIdByParentIdList(List.of(childPageId))).thenReturn(List.of());
        when(menuDao.selectBatchIds(Set.of(childPageId))).thenReturn(List.of(childPage));
        when(userDirectPermissionDao.listUserIdsByMenus(Set.of(childPageId))).thenReturn(Set.of(601L));
        UserEntity user601 = UserEntity.builder().id(601L).build();
        when(userService.listByIds(Set.of(601L))).thenReturn(List.of(user601));

        // 1. 停用父目录 200
        EnableStatusUpdateDTO statusDto = new EnableStatusUpdateDTO();
        statusDto.setId(parentCatalogId);
        statusDto.setStatus(EnableStatusEnum.DISABLED.getValue());
        menuService.updateStatus(statusDto);

        // 2. 通过 updateMenu 重新启用父目录 200
        MenuUpdateDTO editDto = buildUpdateDTO(MenuTypeEnum.CATALOG, "CAT_200");
        editDto.setId(parentCatalogId);
        editDto.setDisabledFlag(Boolean.FALSE);
        menuService.updateMenu(editDto);

        // 两次操作仅各自锁定父目录 200，绝不出现任何对子菜单 50 的 lockByIds 调用
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> lockCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(menuDao, times(2)).lockByIds(lockCaptor.capture());
        for (Collection<Long> locked : lockCaptor.getAllValues()) {
            assertEquals(List.of(parentCatalogId), List.copyOf(locked));
        }
        verify(menuDao, times(3)).selectBatchIds(Set.of(childPageId));
        verify(sessionRevocationService, times(2)).refreshPermissionsAfterCommit(List.of(user601));
    }

    /**
     * 验证子菜单 ID 小于父目录 ID（父 200 -> 子 50 -> 孙 25）时，批量删除先无锁收齐再按严格升序 [25, 50, 200] 一次加锁。
     *
     * <p>执行流程：步骤一 -> 构造父 200、子 50、孙 25 倒挂主键子树 ->
     * 步骤二 -> 调用 batchDeleteMenu([200]) 并捕获 lockByIds 参数顺序 ->
     * 步骤三 -> 断言仅加锁一次且参数迭代顺序严格为 [25, 50, 200]，随后按升序删除并撤销个人授权。</p>
     */
    @Test
    void batchDeleteWithSmallerChildIdsLocksOnceInStrictAscendingOrder() {
        MenuEntity grandPoint = MenuEntity.builder().id(25L).menuType(MenuTypeEnum.POINTS.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();
        MenuEntity childPage = MenuEntity.builder().id(50L).menuType(MenuTypeEnum.MENU.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();
        MenuEntity parentCatalog = MenuEntity.builder().id(200L).menuType(MenuTypeEnum.CATALOG.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();

        when(menuDao.selectMenuIdByParentIdList(List.of(200L))).thenReturn(List.of(50L));
        when(menuDao.selectMenuIdByParentIdList(List.of(50L))).thenReturn(List.of(25L));
        when(menuDao.selectMenuIdByParentIdList(List.of(25L))).thenReturn(List.of());
        when(menuDao.lockByIds(anyCollection())).thenReturn(List.of(grandPoint, childPage, parentCatalog));
        when(menuDao.selectMenuIdByParentIdList(List.of(25L, 50L, 200L))).thenReturn(List.of(25L, 50L));
        when(menuDao.deleteByMenuIdList(List.of(25L, 50L, 200L), 99L, DeletedEnum.DELETED.getValue())).thenReturn(3);

        menuService.batchDeleteMenu(List.of(200L), 99L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> lockCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(menuDao, times(1)).lockByIds(lockCaptor.capture());
        assertEquals(List.of(25L, 50L, 200L), List.copyOf(lockCaptor.getValue()));
        verify(menuDao).deleteByMenuIdList(List.of(25L, 50L, 200L), 99L, DeletedEnum.DELETED.getValue());
        verify(userDirectPermissionDao).revokeByMenus(List.of(25L, 50L, 200L), 99L);
    }

    /**
     * 验证删除期间并发新增/挂载更小 ID 子节点时抛出 30038 拒绝逆序加锁，而并发新增更大 ID 子节点时按升序安全补锁完成删除。
     *
     * <p>执行流程：步骤一 -> 场景一：初始父目录 200 无子节点，锁定 200 后复查出现更小子节点 50，断言抛 30038 且严禁再次调 lockByIds ->
     * 步骤二 -> 场景二：初始父 200 与子 50，锁定 [50, 200] 后复查出现更大孙节点 300，断言仅对 [300] 升序补锁后完成删除。</p>
     */
    @Test
    void batchDeleteRejectsSmallerConcurrentChildWith30038AndAllowsLargerAscendingSupplementLock() {
        // 场景一：锁定 [200] 后并发出现更小 ID 子节点 50 -> 立即抛出 30038，严禁逆序加锁
        MenuEntity parentCatalog = MenuEntity.builder().id(200L).menuType(MenuTypeEnum.CATALOG.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();
        when(menuDao.selectMenuIdByParentIdList(List.of(200L))).thenReturn(List.of(), List.of(50L));
        when(menuDao.lockByIds(Set.of(200L))).thenReturn(List.of(parentCatalog));

        BusinessException conflict = assertThrows(BusinessException.class,
                () -> menuService.batchDeleteMenu(List.of(200L), 99L));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());
        verify(menuDao, times(1)).lockByIds(anyCollection());
        verify(menuDao, never()).deleteByMenuIdList(any(), any(), any());
        verify(userDirectPermissionDao, never()).revokeByMenus(anyCollection(), any());

        // 场景二：锁定 [50, 200] 后并发新增更大 ID 子节点 300 -> 允许按升序补锁 [300] 并完成删除
        MenuServiceImpl supplementService = new MenuServiceImpl();
        MenuDao supplementMenuDao = mock(MenuDao.class);
        UserDirectPermissionDao supplementDirectDao = mock(UserDirectPermissionDao.class);
        ReflectionTestUtils.setField(supplementService, "baseMapper", supplementMenuDao);
        ReflectionTestUtils.setField(supplementService, "userDirectPermissionDao", supplementDirectDao);
        MenuEntity childPage = MenuEntity.builder().id(50L).menuType(MenuTypeEnum.MENU.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();
        MenuEntity newPoint = MenuEntity.builder().id(300L).menuType(MenuTypeEnum.POINTS.getValue()).disabledFlag(Boolean.FALSE).deleted(0).build();

        when(supplementMenuDao.selectMenuIdByParentIdList(List.of(200L))).thenReturn(List.of(50L));
        when(supplementMenuDao.selectMenuIdByParentIdList(List.of(50L))).thenReturn(List.of());
        when(supplementMenuDao.lockByIds(Set.of(50L, 200L))).thenReturn(List.of(childPage, parentCatalog));
        when(supplementMenuDao.selectMenuIdByParentIdList(List.of(50L, 200L))).thenReturn(List.of(50L, 300L));
        when(supplementMenuDao.lockByIds(Set.of(300L))).thenReturn(List.of(newPoint));
        when(supplementMenuDao.selectMenuIdByParentIdList(List.of(50L, 200L, 300L))).thenReturn(List.of(50L, 300L));
        when(supplementMenuDao.deleteByMenuIdList(List.of(50L, 200L, 300L), 99L, DeletedEnum.DELETED.getValue())).thenReturn(3);

        supplementService.batchDeleteMenu(List.of(200L), 99L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> lockOrderCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(supplementMenuDao, times(2)).lockByIds(lockOrderCaptor.capture());
        assertEquals(List.of(50L, 200L), List.copyOf(lockOrderCaptor.getAllValues().get(0)));
        assertEquals(List.of(300L), List.copyOf(lockOrderCaptor.getAllValues().get(1)));
        verify(supplementMenuDao).deleteByMenuIdList(List.of(50L, 200L, 300L), 99L, DeletedEnum.DELETED.getValue());
        verify(supplementDirectDao).revokeByMenus(List.of(50L, 200L, 300L), 99L);
    }

    /**
     * 离线校验 MenuDao.xml、RoleMenuDao.xml 与 RoleDataScopeDao.xml 新增锁定与反查 SQL 绑定正确，且空集合不扫全表。
     *
     * <p>执行流程：步骤一 -> 加载三份生产 Mapper XML ->
     * 步骤二 -> 验证 lockByIds、deleteByMenuIdList、lockMenus、listRoleIdsByMenus 与 lockScopes 的非空与空集合渲染 SQL。</p>
     *
     * @throws IOException 读取 Mapper XML 失败时抛出
     */
    @Test
    void mapperXmlLockAndBatchDeleteSqlBindSafely() throws IOException {
        MybatisConfiguration configuration = new MybatisConfiguration();
        GlobalConfig globalConfig = new GlobalConfig();
        globalConfig.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);
        configuration.setMapUnderscoreToCamelCase(true);
        for (String resource : List.of(
                "mapper/system/menu/MenuDao.xml",
                "mapper/system/role/RoleMenuDao.xml",
                "mapper/system/role/RoleDataScopeDao.xml")) {
            try (InputStream stream = Resources.getResourceAsStream(resource)) {
                new MybatisXMLMapperBuilder(stream, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }

        BoundSql lockMenuSql = configuration.getMappedStatement(MenuDao.class.getName() + ".lockByIds")
                .getBoundSql(Map.of("ids", List.of(10L, 20L)));
        assertTrue(lockMenuSql.getSql().contains("deleted = 0"));
        assertTrue(lockMenuSql.getSql().contains("ORDER BY id ASC"));
        assertTrue(lockMenuSql.getSql().contains("FOR UPDATE"));

        BoundSql emptyLockMenuSql = configuration.getMappedStatement(MenuDao.class.getName() + ".lockByIds")
                .getBoundSql(Map.of("ids", List.of()));
        assertTrue(emptyLockMenuSql.getSql().contains("1 = 0"));

        Map<String, Object> deleteParams = new HashMap<>();
        deleteParams.put("idList", List.of(10L, 20L));
        deleteParams.put("updateBy", 1L);
        deleteParams.put("deleted", 1);
        BoundSql batchDeleteSql = configuration.getMappedStatement(MenuDao.class.getName() + ".deleteByMenuIdList")
                .getBoundSql(deleteParams);
        assertTrue(batchDeleteSql.getSql().contains("WHERE deleted = 0"));
        assertTrue(batchDeleteSql.getSql().contains("AND id IN"));
        assertFalse(batchDeleteSql.getSql().contains(";"));

        BoundSql lockRoleMenusSql = configuration.getMappedStatement(RoleMenuDao.class.getName() + ".lockMenus")
                .getBoundSql(Map.of("roleId", 5L));
        assertTrue(lockRoleMenusSql.getSql().contains("FOR UPDATE"));

        BoundSql listRolesEmptySql = configuration.getMappedStatement(RoleMenuDao.class.getName() + ".listRoleIdsByMenus")
                .getBoundSql(Map.of("menuIds", List.of()));
        assertTrue(listRolesEmptySql.getSql().contains("1 = 0"));

        BoundSql lockRoleScopesSql = configuration.getMappedStatement(
                "com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao.lockScopes")
                .getBoundSql(Map.of("roleId", 5L));
        assertTrue(lockRoleScopesSql.getSql().contains("FOR UPDATE"));
    }

    /**
     * 验证目录缺少菜单编号时新增失败。
     */
    @Test
    void rejectsBlankMenuNoForCatalog() {
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.CATALOG, "   ");
        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.addMenu(addDTO));
        assertEquals("菜单编码不能为空", exception.getMessage());
        verify(menuDao, never()).insert(any(MenuEntity.class));
    }

    /**
     * 验证目录或菜单编号超过五十个字符时新增失败。
     */
    @Test
    void rejectsOverlongMenuNoForMenu() {
        String overlongMenuNo = "A".repeat(MENU_NO_OVER_LIMIT_LENGTH);
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.MENU, overlongMenuNo);
        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.addMenu(addDTO));
        assertEquals("菜单编码最多50个字符", exception.getMessage());
        verify(menuDao, never()).insert(any(MenuEntity.class));
    }

    /**
     * 验证未删除目录或菜单已有相同编号时新增失败。
     */
    @Test
    void rejectsDuplicateMenuNoForActiveCatalogOrMenu() {
        when(menuDao.selectCount(any())).thenReturn(1L);
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.CATALOG, MENU_NO);
        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.addMenu(addDTO));
        assertEquals("菜单编码已存在", exception.getMessage());
        verify(menuDao, never()).insert(any(MenuEntity.class));
    }

    /**
     * 验证更新菜单时可保留自身编号、将首尾空白规范化，且带实体更新时清空主键并由全局逻辑删除配置处理删除条件。
     */
    @Test
    void updatesMenuWithItsOwnMenuNo() {
        MenuEntity existingMenu = buildExistingMenu(MenuTypeEnum.CATALOG, MENU_NO, DeletedEnum.NOT_DELETED.getValue());
        when(menuDao.lockByIds(List.of(MENU_ID))).thenReturn(List.of(existingMenu));
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1);
        MenuUpdateDTO updateDTO = buildUpdateDTO(MenuTypeEnum.CATALOG, PADDED_MENU_NO);

        String result = menuService.updateMenu(updateDTO);
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<MenuEntity>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(menuDao).update(entityCaptor.capture(), wrapperCaptor.capture());
        MenuEntity updatedMenu = entityCaptor.getValue();
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();

        assertNull(result);
        assertNull(updatedMenu.getId());
        assertEquals(MENU_NO, updatedMenu.getMenuNo());
        assertTrue(sqlSegment.contains("id ="));
        assertFalse(sqlSegment.contains("deleted"));
    }

    /**
     * 验证逻辑删除记录的编号可被目录或菜单复用。
     */
    @Test
    void reusesMenuNoAfterLogicalDeletion() {
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.CATALOG, MENU_NO);
        menuService.addMenu(addDTO);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<MenuEntity>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(menuDao).selectCount(wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getExpression().getNormal().getSqlSegment();
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        verify(menuDao).insert(entityCaptor.capture());

        assertTrue(sqlSegment.contains("menu_no"));
        assertFalse(sqlSegment.contains("deleted"));
        assertEquals(MENU_NO, entityCaptor.getValue().getMenuNo());
    }

    /**
     * 验证功能点提交任意菜单编号时会强制保存为空字符串。
     */
    @Test
    void clearsSubmittedMenuNoForPoints() {
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.POINTS, POINT_SUBMITTED_MENU_NO);
        menuService.addMenu(addDTO);
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        verify(menuDao).insert(entityCaptor.capture());

        assertEquals("", entityCaptor.getValue().getMenuNo());
        verify(menuDao, never()).selectCount(any());
    }

    /**
     * 验证功能点切换为目录时必须补填菜单编号。
     */
    @Test
    void requiresMenuNoWhenPointChangesToCatalog() {
        MenuEntity existingMenu = buildExistingMenu(MenuTypeEnum.POINTS, "", DeletedEnum.NOT_DELETED.getValue());
        when(menuDao.lockByIds(List.of(MENU_ID))).thenReturn(List.of(existingMenu));
        MenuUpdateDTO updateDTO = buildUpdateDTO(MenuTypeEnum.CATALOG, " ");

        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.updateMenu(updateDTO));
        assertEquals("菜单编码不能为空", exception.getMessage());
        verify(menuDao, never()).update(any(MenuEntity.class), any());
    }

    /**
     * 验证目录或菜单切换为功能点时清空原菜单编号。
     */
    @Test
    void clearsMenuNoWhenCatalogChangesToPoint() {
        MenuEntity existingMenu = buildExistingMenu(MenuTypeEnum.CATALOG, MENU_NO, DeletedEnum.NOT_DELETED.getValue());
        when(menuDao.lockByIds(List.of(MENU_ID))).thenReturn(List.of(existingMenu));
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1);
        MenuUpdateDTO updateDTO = buildUpdateDTO(MenuTypeEnum.POINTS, POINT_SUBMITTED_MENU_NO);

        menuService.updateMenu(updateDTO);
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        verify(menuDao).update(entityCaptor.capture(), any());

        assertEquals("", entityCaptor.getValue().getMenuNo());
        verify(menuDao, never()).selectCount(any());
    }

    /**
     * 构造包含静态必填字段的菜单新增参数。
     *
     * <p>执行流程：步骤一 -> 填充菜单类型、编号与基础布尔属性返回。</p>
     *
     * @param menuType 菜单类型枚举
     * @param menuNo   原始菜单编号
     * @return 菜单新增参数对象
     */
    private MenuAddDTO buildAddDTO(MenuTypeEnum menuType, String menuNo) {
        MenuAddDTO addDTO = new MenuAddDTO();
        addDTO.setMenuName("菜单编号测试");
        addDTO.setMenuType(menuType.getValue());
        addDTO.setMenuNo(menuNo);
        addDTO.setParentId(ROOT_MENU_ID);
        addDTO.setFrameFlag(Boolean.FALSE);
        addDTO.setCacheFlag(Boolean.FALSE);
        addDTO.setVisibleFlag(Boolean.TRUE);
        addDTO.setDisabledFlag(Boolean.FALSE);
        return addDTO;
    }

    /**
     * 构造包含静态必填字段的菜单更新参数。
     *
     * <p>执行流程：步骤一 -> 填充主键、菜单类型、编号与基础布尔属性返回。</p>
     *
     * @param menuType 目标菜单类型枚举
     * @param menuNo   原始菜单编号
     * @return 菜单更新参数对象
     */
    private MenuUpdateDTO buildUpdateDTO(MenuTypeEnum menuType, String menuNo) {
        MenuUpdateDTO updateDTO = new MenuUpdateDTO();
        updateDTO.setId(MENU_ID);
        updateDTO.setMenuName("菜单编号测试");
        updateDTO.setMenuType(menuType.getValue());
        updateDTO.setMenuNo(menuNo);
        updateDTO.setParentId(ROOT_MENU_ID);
        updateDTO.setFrameFlag(Boolean.FALSE);
        updateDTO.setCacheFlag(Boolean.FALSE);
        updateDTO.setVisibleFlag(Boolean.TRUE);
        updateDTO.setDisabledFlag(Boolean.FALSE);
        return updateDTO;
    }

    /**
     * 构造模拟数据库中已存在菜单的实体。
     *
     * <p>执行流程：步骤一 -> 填充主键、类型、编号与逻辑删除标记返回。</p>
     *
     * @param menuType 数据库现有菜单类型
     * @param menuNo   数据库现有菜单编号
     * @param deleted  数据库现有删除状态
     * @return 模拟菜单实体
     */
    private MenuEntity buildExistingMenu(MenuTypeEnum menuType, String menuNo, Integer deleted) {
        MenuEntity menuEntity = new MenuEntity();
        menuEntity.setId(MENU_ID);
        menuEntity.setMenuType(menuType.getValue());
        menuEntity.setMenuNo(menuNo);
        menuEntity.setDeleted(deleted);
        return menuEntity;
    }

    /** 同级移动仅调整位置，两行重排后不改动操作授权。 */
    @Test
    void reorderOnlyChangesAffectedSiblings() {
        MenuEntity first = MenuEntity.builder().id(1L).parentId(0L).sort(10).menuType(1).build();
        MenuEntity second = MenuEntity.builder().id(2L).parentId(0L).sort(20).menuType(1).build();
        when(menuDao.selectList(any())).thenReturn(List.of(first, second));
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1);
        menuService.updateLayout(new MenuLayoutDTO(List.of(
                new MenuLayoutDTO.Item(2L, 0L, 20, 0L), new MenuLayoutDTO.Item(1L, 0L, 10, 0L))));
        ArgumentCaptor<MenuEntity> patches = ArgumentCaptor.forClass(MenuEntity.class);
        verify(menuDao, times(2)).update(patches.capture(), any());
        assertEquals(List.of(10, 20), patches.getAllValues().stream().map(MenuEntity::getSort).toList());
        assertNull(patches.getValue().getApiPerms());
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());
    }

    /** 循环目录、遗漏、重复、非法节点和过期快照全部在写入前拒绝。 */
    @Test
    void reorderRejectsStaleOrInvalidTreesBeforeUpdates() {
        MenuEntity root = MenuEntity.builder().id(1L).parentId(0L).sort(10).menuType(1).build();
        MenuEntity child = MenuEntity.builder().id(2L).parentId(1L).sort(10).menuType(1).build();
        when(menuDao.selectList(any())).thenReturn(List.of(root, child));
        MenuLayoutDTO.Item item = new MenuLayoutDTO.Item(2L, 1L, 10, 1L);
        for (MenuLayoutDTO.Item invalid : List.of(new MenuLayoutDTO.Item(1L, 0L, 10, 2L),
                new MenuLayoutDTO.Item(1L, 0L, 10, 99L), new MenuLayoutDTO.Item(1L, 0L, 11, 0L),
                new MenuLayoutDTO.Item(99L, 0L, 1, 0L), item)) {
            assertThrows(BusinessException.class, () -> menuService.updateLayout(new MenuLayoutDTO(List.of(invalid, item))));
        }
        assertThrows(BusinessException.class, () -> menuService.updateLayout(new MenuLayoutDTO(List.of(item))));
        verify(menuDao, never()).update(any(MenuEntity.class), any());
    }

    /** 跨目录移动页面时保留页面主键，只迁移目录和排序。 */
    @Test
    void reorderMovesPageAndPreventsPageBecomingParent() {
        MenuEntity folder = MenuEntity.builder().id(1L).parentId(0L).sort(10).menuType(1).menuName("目录").build();
        MenuEntity page = MenuEntity.builder().id(2L).parentId(0L).sort(20).menuType(2).menuName("页面").build();
        when(menuDao.selectList(any())).thenReturn(List.of(folder, page));
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1);
        assertThrows(BusinessException.class, () -> menuService.updateLayout(new MenuLayoutDTO(List.of(
                new MenuLayoutDTO.Item(1L, 0L, 10, 2L), new MenuLayoutDTO.Item(2L, 0L, 20, 0L)))));
        menuService.updateLayout(new MenuLayoutDTO(List.of(
                new MenuLayoutDTO.Item(1L, 0L, 10, 0L), new MenuLayoutDTO.Item(2L, 0L, 20, 1L))));
        ArgumentCaptor<MenuEntity> patch = ArgumentCaptor.forClass(MenuEntity.class);
        verify(menuDao).update(patch.capture(), any());
        assertEquals(1L, patch.getValue().getParentId());
        assertEquals(10, patch.getValue().getSort());
    }
}
