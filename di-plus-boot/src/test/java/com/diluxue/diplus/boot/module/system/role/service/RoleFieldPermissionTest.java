package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeService;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleMenuDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleAddDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleDataScopeUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleFieldPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleMenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleMenuEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleFieldPermissionVO;
import com.diluxue.diplus.boot.module.system.role.service.impl.RoleDataScopeServiceImpl;
import com.diluxue.diplus.boot.module.system.role.service.impl.RoleFieldPermissionServiceImpl;
import com.diluxue.diplus.boot.module.system.role.service.impl.RoleMenuServiceImpl;
import com.diluxue.diplus.boot.module.system.role.service.impl.RoleServiceImpl;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 角色字段权限按项保存、角色菜单与数据范围整栏原值并发控制及角色删除重建联动单元测试。
 *
 * @author lzl
 * @since 2026/12/21
 */
class RoleFieldPermissionTest {

    /** 测试用角色主键。 */
    private static final Long ROLE_ID = 301L;

    /** 测试用操作管理员主键。 */
    private static final Long OPERATOR_ID = 1L;

    /** 角色有效成员主键甲。 */
    private static final Long MEMBER_A = 1001L;

    /** 角色有效成员主键乙。 */
    private static final Long MEMBER_B = 1002L;

    private FieldAccess fieldAccess;
    private RoleDao roleDao;
    private RoleFieldPermissionDao roleFieldPermissionDao;
    private RoleMenuDao roleMenuDao;
    private RoleDataScopeDao roleDataScopeDao;
    private UserRoleDao userRoleDao;
    private MenuDao menuDao;
    private DataScopeResolver dataScopeResolver;
    private DepartmentService departmentService;
    private DataScopeService dataScopeService;
    private UserService userService;
    private SessionRevocationService sessionRevocationService;

    private RoleFieldPermissionServiceImpl roleFieldPermissionService;
    private RoleMenuServiceImpl roleMenuService;
    private RoleDataScopeServiceImpl roleDataScopeService;
    private RoleServiceImpl roleService;

    /**
     * 初始化实体元数据、真实 FieldAccess 注册表及全部角色授权服务测试桩。
     *
     * <p>执行流程：步骤一 -> 注册实体表结构元数据 ->
     * 步骤二 -> 用真实 UserVO 构造 FieldAccess ->
     * 步骤三 -> 装配角色字段、角色菜单、角色范围及角色维护服务并绑定请求审计状态。</p>
     */
    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, RoleFieldPermissionEntity.class);
        TableInfoHelper.initTableInfo(assistant, RoleMenuEntity.class);
        TableInfoHelper.initTableInfo(assistant, RoleDataScopeEntity.class);
        TableInfoHelper.initTableInfo(assistant, RoleEntity.class);

        fieldAccess = new FieldAccess(UserVO.class);
        roleDao = mock(RoleDao.class);
        roleFieldPermissionDao = mock(RoleFieldPermissionDao.class);
        roleMenuDao = mock(RoleMenuDao.class);
        roleDataScopeDao = mock(RoleDataScopeDao.class);
        userRoleDao = mock(UserRoleDao.class);
        menuDao = mock(MenuDao.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        departmentService = mock(DepartmentService.class);
        dataScopeService = new DataScopeService(departmentService);
        userService = mock(UserService.class);
        sessionRevocationService = mock(SessionRevocationService.class);

        when(dataScopeResolver.requireAdmin()).thenReturn(UserEntity.builder().id(OPERATOR_ID).disabledFlag(false).build());
        when(roleDao.selectById(ROLE_ID)).thenReturn(RoleEntity.builder().id(ROLE_ID).roleCode("SALES").deleted(0).build());
        when(roleDao.lockById(ROLE_ID)).thenReturn(RoleEntity.builder().id(ROLE_ID).roleCode("SALES").deleted(0).build());
        when(userRoleDao.selectAdminUserIdsByRoleId(ROLE_ID)).thenReturn(Set.of(MEMBER_A, MEMBER_B));
        when(userService.listByIds(Set.of(MEMBER_A, MEMBER_B))).thenReturn(List.of(
                UserEntity.builder().id(MEMBER_A).build(),
                UserEntity.builder().id(MEMBER_B).build()
        ));

        roleFieldPermissionService = new RoleFieldPermissionServiceImpl();
        ReflectionTestUtils.setField(roleFieldPermissionService, "baseMapper", roleFieldPermissionDao);
        ReflectionTestUtils.setField(roleFieldPermissionService, "roleDao", roleDao);
        ReflectionTestUtils.setField(roleFieldPermissionService, "userRoleDao", userRoleDao);
        ReflectionTestUtils.setField(roleFieldPermissionService, "fieldAccess", fieldAccess);
        ReflectionTestUtils.setField(roleFieldPermissionService, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(roleFieldPermissionService, "userService", userService);
        ReflectionTestUtils.setField(roleFieldPermissionService, "sessionRevocationService", sessionRevocationService);

        roleMenuService = new RoleMenuServiceImpl();
        ReflectionTestUtils.setField(roleMenuService, "baseMapper", roleMenuDao);
        ReflectionTestUtils.setField(roleMenuService, "roleDao", roleDao);
        ReflectionTestUtils.setField(roleMenuService, "menuDao", menuDao);
        ReflectionTestUtils.setField(roleMenuService, "userRoleDao", userRoleDao);
        ReflectionTestUtils.setField(roleMenuService, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(roleMenuService, "userService", userService);
        ReflectionTestUtils.setField(roleMenuService, "sessionRevocationService", sessionRevocationService);

        roleDataScopeService = new RoleDataScopeServiceImpl();
        ReflectionTestUtils.setField(roleDataScopeService, "baseMapper", roleDataScopeDao);
        ReflectionTestUtils.setField(roleDataScopeService, "roleDao", roleDao);
        ReflectionTestUtils.setField(roleDataScopeService, "userRoleDao", userRoleDao);
        ReflectionTestUtils.setField(roleDataScopeService, "dataScopeService", dataScopeService);
        ReflectionTestUtils.setField(roleDataScopeService, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(roleDataScopeService, "userService", userService);
        ReflectionTestUtils.setField(roleDataScopeService, "sessionRevocationService", sessionRevocationService);

        roleService = new RoleServiceImpl();
        ReflectionTestUtils.setField(roleService, "baseMapper", roleDao);
        ReflectionTestUtils.setField(roleService, "roleMenuDao", roleMenuDao);
        ReflectionTestUtils.setField(roleService, "userRoleDao", userRoleDao);
        ReflectionTestUtils.setField(roleService, "snowflakeIdGenerator", mock(SnowflakeIdGenerator.class));
        ReflectionTestUtils.setField(roleService, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(roleService, "roleDataScopeService", roleDataScopeService);
        ReflectionTestUtils.setField(roleService, "roleFieldPermissionService", roleFieldPermissionService);
    }

    /**
     * 清理线程请求上下文与 Spring MVC 请求绑定。
     *
     * <p>执行流程：步骤一 -> 清理 RequestUtil 与 RequestContextHolder。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
        RequestContextHolder.resetRequestAttributes();
    }

    /**
     * 验证角色字段按项保存允许不同字段先后成功，同项冲突报 30038，撤销后再授权复用原主键，且验证审计差异与会话复核。
     *
     * <p>执行流程：步骤一 -> 用内存行存储模拟数据库状态 ->
     * 步骤二 -> 管理员甲改 phone、管理员乙并发改 email 均成功，且记录全体角色成员权限刷新 ->
     * 步骤三 -> 旧原值改 phone 报 30038（即使目标恰好等于现值也报 30038） ->
     * 步骤四 -> 撤销 phone 后再次授予 phone 复用原主键行 ID ->
     * 步骤五 -> 锁后会话复核失败时中止写入不落盘。</p>
     */
    @Test
    void fieldChangesAllowDisjointSavesRejectSameItemConflictAndRestoreOriginalRowId() {
        Map<String, RoleFieldPermissionEntity> store = new LinkedHashMap<>();
        AtomicLong idSeq = new AtomicLong(5000L);
        bindFieldStore(store, idSeq);
        AuditRequestState auditState = attachAuditRequest("PUT", "/admin/role/field-permissions");

        // 1. 管理员甲授予 phone 查看与修改
        RoleFieldPermissionUpdateDTO adminA = fieldUpdate(ROLE_ID, List.of(
                fieldChange("systemUser", "phone", actionState(false, false), actionState(true, true))
        ));
        RoleFieldPermissionVO afterA = roleFieldPermissionService.update(adminA);
        RoleFieldPermissionVO.FieldItem phoneAfterA = findField(afterA, "systemUser", "phone");
        assertTrue(phoneAfterA.getCanView());
        assertTrue(phoneAfterA.getCanEdit());
        Long originalPhoneViewRowId = store.get("systemUser\0phone\0" + FieldActionEnum.VIEW.getValue()).getId();
        assertNotNull(originalPhoneViewRowId);
        verify(sessionRevocationService, times(1)).refreshPermissionsAfterCommit(anyCollection());
        assertFalse(auditState.getGrantChanges().isEmpty());

        // 2. 管理员乙基于较早打开的表单只改不同字段 email，先后成功且不覆盖 phone
        RoleFieldPermissionUpdateDTO adminB = fieldUpdate(ROLE_ID, List.of(
                fieldChange("systemUser", "email", actionState(false, false), actionState(true, false))
        ));
        RoleFieldPermissionVO afterB = roleFieldPermissionService.update(adminB);
        assertTrue(findField(afterB, "systemUser", "phone").getCanEdit());
        assertTrue(findField(afterB, "systemUser", "email").getCanView());
        assertFalse(findField(afterB, "systemUser", "email").getCanEdit());

        // 3. 用过期原值再次修改 phone（即便目标恰好等于现值 true/true）必须报 30038
        RoleFieldPermissionUpdateDTO staleSameTarget = fieldUpdate(ROLE_ID, List.of(
                fieldChange("systemUser", "phone", actionState(false, false), actionState(true, true))
        ));
        BusinessException conflict = assertThrows(BusinessException.class,
                () -> roleFieldPermissionService.update(staleSameTarget));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());

        // 4. 撤销 phone 查看（连带撤销修改）后再次授予 phone 查看，必须复用原行主键
        roleFieldPermissionService.update(fieldUpdate(ROLE_ID, List.of(
                fieldChange("systemUser", "phone", actionState(true, true), actionState(false, false))
        )));
        assertEquals(DeletedEnum.DELETED.getValue(),
                store.get("systemUser\0phone\0" + FieldActionEnum.VIEW.getValue()).getDeleted());

        roleFieldPermissionService.update(fieldUpdate(ROLE_ID, List.of(
                fieldChange("systemUser", "phone", actionState(false, false), actionState(true, false))
        )));
        RoleFieldPermissionEntity restoredViewRow = store.get("systemUser\0phone\0" + FieldActionEnum.VIEW.getValue());
        assertEquals(originalPhoneViewRowId, restoredViewRow.getId());
        assertEquals(DeletedEnum.NOT_DELETED.getValue(), restoredViewRow.getDeleted());

        // 5. 锁后首次写入前会话复核失败（如 30007）必须拒绝写入，不修改数据库也不刷新权限
        RequestUtil.setSessionVerifier(() -> {
            throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID, "会话已失效");
        });
        int countBeforeVerifyFail = store.size();
        BusinessException sessionInvalid = assertThrows(BusinessException.class, () ->
                roleFieldPermissionService.update(fieldUpdate(ROLE_ID, List.of(
                        fieldChange("systemUser", "remark", actionState(false, false), actionState(true, false))
                ))));
        assertEquals(UserErrorCode.LOGIN_STATE_INVALID, sessionInvalid.getErrorCode());
        assertEquals(countBeforeVerifyFail, store.size());
    }

    /**
     * 验证按动作行而非字段数分批，重新授予和撤销均保留既有授权行。
     *
     * <p>执行流程：步骤一 -> 251 个字段共授予 501 个动作 -> 步骤二 -> 全部撤销并恢复，核对每批行数及原主键。</p>
     */
    @Test
    void splitsInsertRevokeAndRestoreByActionRowCount() {
        // 用内存行存储核对每一批的实际动作，不依赖真实业务目录的字段总数。
        Map<String, RoleFieldPermissionEntity> store = new LinkedHashMap<>();
        bindFieldStore(store, new AtomicLong(7000L));
        RoleFieldPermissionUpdateDTO grants = largeFieldUpdate();

        // 前 250 个字段各两行，最后一个字段只查看，拆为 500 行及 1 行。
        roleFieldPermissionService.update(grants);
        assertEquals(501, store.size());
        verify(roleFieldPermissionDao).batchInsertFields(argThat(rows -> rows.size() == 500));
        verify(roleFieldPermissionDao).batchInsertFields(argThat(rows -> rows.size() == 1));
        List<Long> originalIds = store.values().stream().map(RoleFieldPermissionEntity::getId).toList();

        // 反向提交全部动作，撤销后重新授予时不得重复新增历史记录。
        List<RoleFieldPermissionUpdateDTO.FieldChange> revocations = grants.getChanges().stream()
                .map(change -> fieldChange(change.getResourceCode(), change.getFieldCode(),
                        change.getAfter(), change.getBefore())).toList();
        roleFieldPermissionService.update(fieldUpdate(ROLE_ID, revocations));
        assertTrue(store.values().stream().allMatch(row -> DeletedEnum.DELETED.getValue().equals(row.getDeleted())));
        roleFieldPermissionService.update(grants);
        assertTrue(store.values().stream().allMatch(row -> DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted())));
        assertEquals(originalIds, store.values().stream().map(RoleFieldPermissionEntity::getId).toList());
        // 每次变更只登记一次刷新，不随 SQL 批次数重复。
        for (Integer deleted : List.of(DeletedEnum.DELETED.getValue(), DeletedEnum.NOT_DELETED.getValue())) {
            verify(roleFieldPermissionDao).batchUpdateFieldStatus(eq(ROLE_ID), argThat(ids -> ids.size() == 500),
                    eq(deleted), eq(OPERATOR_ID), any());
            verify(roleFieldPermissionDao).batchUpdateFieldStatus(eq(ROLE_ID), argThat(ids -> ids.size() == 1),
                    eq(deleted), eq(OPERATOR_ID), any());
        }
        verify(sessionRevocationService, times(3)).refreshPermissionsAfterCommit(anyCollection());
    }

    /**
     * 第二批行数异常时，抛出冲突交给外层事务回滚，不能登记权限刷新。
     *
     * <p>执行流程：步骤一 -> 第一批返回 500 行、第二批返回 0 行 -> 步骤二 -> 断言冲突及副作用边界。</p>
     */
    @Test
    void rejectsShortSecondBatchBeforeSchedulingPermissionRefresh() {
        // 预期第二批写入一行，模拟数据库未写入。
        RoleFieldPermissionUpdateDTO grants = largeFieldUpdate();
        when(roleFieldPermissionDao.batchInsertFields(any())).thenReturn(500, 0);
        BusinessException conflict = assertThrows(BusinessException.class, () -> roleFieldPermissionService.update(grants));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());
        verify(roleFieldPermissionDao, times(2)).batchInsertFields(any());
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());
    }

    /**
     * 用可编辑字段定义模拟大目录，构造跨越批次边界的 501 行授权。
     *
     * <p>执行流程：步骤一 -> 注册模拟目录 -> 步骤二 -> 构造 250 个双动作字段和一个仅查看字段。</p>
     */
    private RoleFieldPermissionUpdateDTO largeFieldUpdate() {
        // 沿用真实字段的可编辑约束，为大批量用例提供独立的字段标识。
        FieldAccess catalog = mock(FieldAccess.class);
        when(catalog.definition(eq("systemUser"), any())).thenReturn(fieldAccess.definition("systemUser", "phone"));
        ReflectionTestUtils.setField(roleFieldPermissionService, "fieldAccess", catalog);
        // 前 250 个字段形成完整批次，最后一个字段单独验证尾批。
        List<RoleFieldPermissionUpdateDTO.FieldChange> changes = new ArrayList<>();
        for (int i = 0; i < 251; i++) {
            changes.add(fieldChange("systemUser", "field" + i, actionState(false, false), actionState(true, i < 250)));
        }
        return fieldUpdate(ROLE_ID, changes);
    }

    /**
     * 验证角色字段保存对重复定位、未知字段、只改不看、只读字段修改和空变更整批返回 30001，不写库也不刷新权限。
     *
     * <p>执行流程：步骤一 -> 分别构造五种非法请求提交 ->
     * 步骤二 -> 断言均返回 30001 且从未调用任何写入或权限刷新方法。</p>
     */
    @Test
    void rejectsInvalidFieldPermissionChangesWithoutWritingOrRevoking() {
        List<RoleFieldPermissionUpdateDTO> invalidRequests = List.of(
                // 空变更
                fieldUpdate(ROLE_ID, List.of()),
                // 重复定位
                fieldUpdate(ROLE_ID, List.of(
                        fieldChange("systemUser", "phone", actionState(false, false), actionState(true, false)),
                        fieldChange("systemUser", "phone", actionState(false, false), actionState(true, true))
                )),
                // 未知字段
                fieldUpdate(ROLE_ID, List.of(
                        fieldChange("systemUser", "unknownField", actionState(false, false), actionState(true, false))
                )),
                // 只改不看
                fieldUpdate(ROLE_ID, List.of(
                        fieldChange("systemUser", "phone", actionState(false, false), actionState(false, true))
                )),
                // 业务只读字段（nickname）授予修改
                fieldUpdate(ROLE_ID, List.of(
                        fieldChange("systemUser", "nickname", actionState(false, false), actionState(true, true))
                ))
        );
        for (RoleFieldPermissionUpdateDTO request : invalidRequests) {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> roleFieldPermissionService.update(request));
            assertEquals(UserErrorCode.PARAM_ERROR, ex.getErrorCode());
        }
        verify(roleFieldPermissionDao, never()).batchInsertFields(any());
        verify(roleFieldPermissionDao, never()).batchUpdateFieldStatus(any(), any(), any(), any(), any());
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());
    }

    /**
     * 验证角色菜单整栏保存：缺原值报 30001 带刷新提示、旧原值报 30038、空列表可清空、保留未动历史项并刷新全体成员的权限。
     *
     * <p>执行流程：步骤一 -> 缺 beforeMenuIdList 抛 30001 且含刷新提示 ->
     * 步骤二 -> 当前角色已有 [10, 20]，传原值 [10, 20] 目标 [10, 30] 仅撤 20 增 30，保留 10 不动 ->
     * 步骤三 -> 旧原值 [10, 20] 再次提交报 30038 ->
     * 步骤四 -> 用当前原值 [10, 30] 提交目标 [] 成功清空整栏。</p>
     */
    @Test
    void roleMenuWholeBarUpdateValidatesBeforeSnapshotPreservesUntouchedAndAllowsClear() {
        // 1. 缺少原值报 30001 并带刷新提示
        RoleMenuUpdateDTO missingBefore = new RoleMenuUpdateDTO();
        missingBefore.setRoleId(ROLE_ID);
        missingBefore.setMenuIdList(List.of(10L));
        BusinessException paramEx = assertThrows(BusinessException.class,
                () -> roleMenuService.updateRoleMenu(missingBefore));
        assertEquals(UserErrorCode.PARAM_ERROR, paramEx.getErrorCode());
        assertTrue(paramEx.getMessage().contains("刷新"));

        // 2. 初始有效行：[10(rowId=1), 20(rowId=2)]；改 20 -> 30，保留 10 不改
        List<RoleMenuEntity> currentRows = new ArrayList<>(List.of(
                RoleMenuEntity.builder().id(1L).roleId(ROLE_ID).menuId(10L).deleted(0).build(),
                RoleMenuEntity.builder().id(2L).roleId(ROLE_ID).menuId(20L).deleted(0).build()
        ));
        when(roleMenuDao.lockMenus(ROLE_ID)).thenAnswer(invocation -> new ArrayList<>(currentRows));
        when(menuDao.lockByIds(Set.of(30L))).thenReturn(List.of(
                MenuEntity.builder().id(30L).menuType(MenuTypeEnum.POINTS.getValue()).disabledFlag(false).deleted(0).build()
        ));
        when(roleMenuDao.update(eq(null), any())).thenAnswer(invocation -> {
            currentRows.removeIf(r -> r.getMenuId().equals(20L));
            return 1;
        });
        when(roleMenuDao.insert(any(RoleMenuEntity.class))).thenAnswer(invocation -> {
            RoleMenuEntity inserted = invocation.getArgument(0);
            inserted.setId(3L);
            currentRows.add(inserted);
            return 1;
        });

        RoleMenuUpdateDTO diffUpdate = new RoleMenuUpdateDTO();
        diffUpdate.setRoleId(ROLE_ID);
        diffUpdate.setBeforeMenuIdList(List.of(20L, 10L));
        diffUpdate.setMenuIdList(List.of(10L, 30L));
        roleMenuService.updateRoleMenu(diffUpdate);

        // 确认未改动历史行 id=1 原样保留，仅撤销 20 并新增 30
        assertEquals(List.of(10L, 30L), currentRows.stream().map(RoleMenuEntity::getMenuId).toList());
        assertEquals(1L, currentRows.get(0).getId());
        verify(roleMenuDao, never()).deleteByRoleId(any());
        verify(sessionRevocationService, times(1)).refreshPermissionsAfterCommit(anyCollection());

        // 3. 另一名管理员使用旧原值 [10, 20] 提交报 30038
        RoleMenuUpdateDTO staleUpdate = new RoleMenuUpdateDTO();
        staleUpdate.setRoleId(ROLE_ID);
        staleUpdate.setBeforeMenuIdList(List.of(10L, 20L));
        staleUpdate.setMenuIdList(List.of(10L, 30L));
        BusinessException conflict = assertThrows(BusinessException.class,
                () -> roleMenuService.updateRoleMenu(staleUpdate));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());

        // 4. 目标传 [] 可清空整栏
        when(roleMenuDao.update(eq(null), any())).thenAnswer(invocation -> {
            int size = currentRows.size();
            currentRows.clear();
            return size;
        });
        RoleMenuUpdateDTO clearAll = new RoleMenuUpdateDTO();
        clearAll.setRoleId(ROLE_ID);
        clearAll.setBeforeMenuIdList(List.of(10L, 30L));
        clearAll.setMenuIdList(List.of());
        roleMenuService.updateRoleMenu(clearAll);
        assertTrue(currentRows.isEmpty());
    }

    /**
     * 验证角色数据范围读取与整栏原值保存：非指定部门返回空数组、缺原值报 30001、仅重排部门不写、旧原值报 30038、[] 可清空。
     *
     * <p>执行流程：步骤一 -> 读取非指定部门返回 departmentIds=[] ->
     * 步骤二 -> 缺 beforeDataScopeItemList 报 30001 带刷新提示 ->
     * 步骤三 -> 仅重排指定部门顺序无变化不写库不刷新权限 ->
     * 步骤四 -> 管理员甲修改范围成功，管理员乙用旧原值报 30038，随后用最新原值传 [] 清空。</p>
     */
    @Test
    void roleDataScopeValidatesBeforeSnapshotNormalizesEmptyDepartmentsAndAllowsClear() {
        // 1. 读取时非指定部门对外返回空数组
        when(roleDataScopeDao.listByRoleId(ROLE_ID)).thenReturn(List.of(
                RoleDataScopeEntity.builder()
                        .id(11L).roleId(ROLE_ID)
                        .dataScopeType(DataScopeTypeEnum.USER.getValue())
                        .viewType(DataScopeViewTypeEnum.ME.getValue())
                        .departmentIds(null).deleted(0).build()
        ));
        List<RoleDataScopeVO> queried = roleDataScopeService.getRoleDataScopeList(ROLE_ID);
        assertEquals(1, queried.size());
        assertEquals(List.of(), queried.get(0).getDepartmentIds());

        // 2. 缺原值报 30001 并带刷新提示
        RoleDataScopeUpdateDTO missingBefore = new RoleDataScopeUpdateDTO();
        missingBefore.setRoleId(ROLE_ID);
        missingBefore.setDataScopeItemList(List.of());
        BusinessException paramEx = assertThrows(BusinessException.class,
                () -> roleDataScopeService.updateRoleDataScopeList(missingBefore));
        assertEquals(UserErrorCode.PARAM_ERROR, paramEx.getErrorCode());
        assertTrue(paramEx.getMessage().contains("刷新"));

        // 3. 仅重排指定部门顺序，规范化后相等，不写库、不刷新权限
        when(departmentService.existsDepartment(10L)).thenReturn(true);
        when(departmentService.existsDepartment(20L)).thenReturn(true);
        List<RoleDataScopeEntity> currentScopes = new ArrayList<>(List.of(
                RoleDataScopeEntity.builder()
                        .id(21L).roleId(ROLE_ID)
                        .dataScopeType(DataScopeTypeEnum.USER.getValue())
                        .viewType(DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue())
                        .departmentIds(List.of(10L, 20L)).deleted(0).build()
        ));
        when(roleDataScopeDao.lockScopes(ROLE_ID)).thenAnswer(invocation -> new ArrayList<>(currentScopes));

        RoleDataScopeUpdateDTO reorderOnly = new RoleDataScopeUpdateDTO();
        reorderOnly.setRoleId(ROLE_ID);
        reorderOnly.setBeforeDataScopeItemList(List.of(scopeItem(1, 3, List.of(10L, 20L))));
        reorderOnly.setDataScopeItemList(List.of(scopeItem(1, 3, List.of(20L, 10L))));
        roleDataScopeService.updateRoleDataScopeList(reorderOnly);
        verify(roleDataScopeDao, never()).update(any(), any());
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());

        // 4. 改范围：指定部门 -> 全部，然后旧原值报 30038，最后 [] 清空
        when(roleDataScopeDao.update(any(RoleDataScopeEntity.class), any())).thenAnswer(invocation -> {
            RoleDataScopeEntity entity = invocation.getArgument(0);
            currentScopes.get(0).setViewType(entity.getViewType());
            currentScopes.get(0).setDepartmentIds(entity.getDepartmentIds());
            return 1;
        });
        RoleDataScopeUpdateDTO toAll = new RoleDataScopeUpdateDTO();
        toAll.setRoleId(ROLE_ID);
        toAll.setBeforeDataScopeItemList(List.of(scopeItem(1, 3, List.of(10L, 20L))));
        toAll.setDataScopeItemList(List.of(scopeItem(1, 10, List.of())));
        roleDataScopeService.updateRoleDataScopeList(toAll);
        assertEquals(DataScopeViewTypeEnum.ALL.getValue(), currentScopes.get(0).getViewType());
        verify(sessionRevocationService, times(1)).refreshPermissionsAfterCommit(anyCollection());

        // 旧原值再改必报 30038
        BusinessException conflict = assertThrows(BusinessException.class,
                () -> roleDataScopeService.updateRoleDataScopeList(toAll));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());

        // 目标传 [] 清空整栏
        when(roleDataScopeDao.update(eq(null), any())).thenAnswer(invocation -> {
            int size = currentScopes.size();
            currentScopes.clear();
            return size;
        });
        RoleDataScopeUpdateDTO clearAll = new RoleDataScopeUpdateDTO();
        clearAll.setRoleId(ROLE_ID);
        clearAll.setBeforeDataScopeItemList(List.of(scopeItem(1, 10, List.of())));
        clearAll.setDataScopeItemList(List.of());
        roleDataScopeService.updateRoleDataScopeList(clearAll);
        assertTrue(currentScopes.isEmpty());
    }

    /**
     * 验证角色删除锁角色、校验无成员、撤销字段授权，以及同编码重建复用原 ID 后不带回旧字段授权；
     * 同时验证写入失败整批回滚及 30039 清理失败仍可读已提交数据。
     *
     * <p>执行流程：步骤一 -> 角色有成员时 deleteRole 拒绝 ->
     * 步骤二 -> 清空成员后 deleteRole 锁角色并撤销字段授权，随后同编码重建复用原 ID 查询字段全为 false ->
     * 步骤三 -> 强制 insert 返回 0 验证整批抛出异常不触发权限刷新；模拟 30039 清理失败验证已提交字段仍可读。</p>
     */
    @Test
    void roleDeleteRevokesFieldsNotRestoredOnRecreateAndHandlesWriteFailureAnd30039() {
        // 1. 有成员时禁止删除
        when(userRoleDao.existsByRoleId(ROLE_ID)).thenReturn(1);
        BusinessException hasMembers = assertThrows(BusinessException.class, () -> roleService.deleteRole(ROLE_ID));
        assertEquals(UserErrorCode.ALREADY_EXIST, hasMembers.getErrorCode());

        // 2. 角色无成员时删除并同事务撤销字段授权
        Map<String, RoleFieldPermissionEntity> fieldStore = new LinkedHashMap<>();
        AtomicLong idSeq = new AtomicLong(6000L);
        bindFieldStore(fieldStore, idSeq);
        roleFieldPermissionService.update(fieldUpdate(ROLE_ID, List.of(
                fieldChange("systemUser", "phone", actionState(false, false), actionState(true, false))
        )));
        assertTrue(findField(roleFieldPermissionService.query(ROLE_ID), "systemUser", "phone").getCanView());

        when(userRoleDao.existsByRoleId(ROLE_ID)).thenReturn(null);
        when(roleDao.update(isNull(), any())).thenReturn(1);
        doAnswer(invocation -> {
            int count = 0;
            for (RoleFieldPermissionEntity row : fieldStore.values()) {
                if (DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted())) {
                    row.setDeleted(DeletedEnum.DELETED.getValue());
                    count++;
                }
            }
            return count;
        }).when(roleFieldPermissionDao).update(isNull(), any());

        roleService.deleteRole(ROLE_ID);

        // 同编码重建复用原 ROLE_ID 后，字段权限必须全为 false（不带回旧字段授权）
        RoleAddDTO recreate = new RoleAddDTO();
        recreate.setRoleName("销售员重建");
        recreate.setRoleCode("SALES");
        when(roleDao.getByRoleName("销售员重建")).thenReturn(null);
        when(roleDao.getByRoleCode("SALES")).thenReturn(null,
                RoleEntity.builder().id(ROLE_ID).roleCode("SALES").deleted(0).build());
        String recreatedId = roleService.addRole(recreate);
        assertEquals(String.valueOf(ROLE_ID), recreatedId);
        // 删除关系带上原管理员，新建与同码恢复的入参均不能退回默认零。
        verify(userRoleDao).deleteByRoleId(ROLE_ID, OPERATOR_ID);
        verify(roleDao).insertOrRestore(argThat(row -> OPERATOR_ID.equals(row.getCreateBy())
                && OPERATOR_ID.equals(row.getUpdateBy())));
        RoleFieldPermissionVO afterRecreate = roleFieldPermissionService.query(ROLE_ID);
        assertFalse(findField(afterRecreate, "systemUser", "phone").getCanView());

        // 3. 强制写入失败（批量新增返回 0）触发异常回滚且不调用权限刷新
        RoleFieldPermissionDao failingDao = mock(RoleFieldPermissionDao.class);
        SessionRevocationService neverRevoke = mock(SessionRevocationService.class);
        RoleFieldPermissionServiceImpl failService = new RoleFieldPermissionServiceImpl();
        ReflectionTestUtils.setField(failService, "baseMapper", failingDao);
        ReflectionTestUtils.setField(failService, "roleDao", roleDao);
        ReflectionTestUtils.setField(failService, "userRoleDao", userRoleDao);
        ReflectionTestUtils.setField(failService, "fieldAccess", fieldAccess);
        ReflectionTestUtils.setField(failService, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(failService, "userService", userService);
        ReflectionTestUtils.setField(failService, "sessionRevocationService", neverRevoke);
        when(failingDao.listByRoles(List.of(ROLE_ID), true)).thenReturn(List.of());
        when(failingDao.batchInsertFields(any())).thenReturn(0);

        BusinessException writeFail = assertThrows(BusinessException.class, () ->
                failService.update(fieldUpdate(ROLE_ID, List.of(
                        fieldChange("systemUser", "email", actionState(false, false), actionState(true, false))
                ))));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, writeFail.getErrorCode());
        verify(neverRevoke, never()).refreshPermissionsAfterCommit(anyCollection());

        // 4. 30039 清理失败：数据库已写入的 email 仍可读到，审计标记 committed=true
        AuditRequestState state30039 = attachAuditRequest("PUT", "/admin/role/field-permissions");
        AtomicBoolean invokedCleanup = new AtomicBoolean(false);
        doAnswer(invocation -> {
            invokedCleanup.set(true);
            state30039.finishGrantChanges(true, List.of(MEMBER_A));
            throw new BusinessException(UserErrorCode.SESSION_CLEANUP_INCOMPLETE, "部分清理失败",
                    new SessionRevocationService.CleanupFailureData(List.of(MEMBER_A)));
        }).when(sessionRevocationService).refreshPermissionsAfterCommit(anyCollection());

        BusinessException cleanupIncomplete = assertThrows(BusinessException.class, () ->
                roleFieldPermissionService.update(fieldUpdate(ROLE_ID, List.of(
                        fieldChange("systemUser", "email", actionState(false, false), actionState(true, false))
                ))));
        assertEquals(UserErrorCode.SESSION_CLEANUP_INCOMPLETE, cleanupIncomplete.getErrorCode());
        assertTrue(invokedCleanup.get());
        // 数据库中的新授权保持已生效
        assertTrue(findField(roleFieldPermissionService.query(ROLE_ID), "systemUser", "email").getCanView());
        AuditRequestState.GrantChangeAudit snapshot = state30039.snapshotGrantChanges();
        assertNotNull(snapshot);
        assertTrue(snapshot.committed());
        assertEquals(AuditRequestState.GrantChangeResult.COMMITTED_CLEANUP_INCOMPLETE, snapshot.result());
        assertEquals(List.of(MEMBER_A), snapshot.failedUserIds());
    }

    /**
     * 将角色字段 DAO Mock 绑定到内存行存储，真实模拟 锁读、批量新增、恢复与条件撤销。
     *
     * <p>执行流程：步骤一 -> 绑定读取、新增、恢复与逻辑撤销桩方法。</p>
     *
     * @param store 内存动作行存储
     * @param idSeq 递增主键生成器
     */
    private void bindFieldStore(Map<String, RoleFieldPermissionEntity> store, AtomicLong idSeq) {
        when(roleFieldPermissionDao.listByRoles(eq(List.of(ROLE_ID)), eq(true)))
                .thenAnswer(invocation -> new ArrayList<>(store.values()));
        when(roleFieldPermissionDao.listByRoles(eq(List.of(ROLE_ID)), eq(false)))
                .thenAnswer(invocation -> store.values().stream()
                        .filter(row -> DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted()))
                        .toList());
        when(roleFieldPermissionDao.batchInsertFields(any())).thenAnswer(invocation -> {
            List<RoleFieldPermissionEntity> rows = invocation.getArgument(0);
            for (RoleFieldPermissionEntity row : rows) {
                row.setId(idSeq.incrementAndGet());
                store.put(row.getResourceCode() + "\0" + row.getFieldCode() + "\0" + row.getActionType(), row);
            }
            return rows.size();
        });
        when(roleFieldPermissionDao.batchUpdateFieldStatus(eq(ROLE_ID), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    List<Long> ids = invocation.getArgument(1);
                    Integer deleted = invocation.getArgument(2);
                    int updated = 0;
                    for (RoleFieldPermissionEntity row : store.values()) {
                        if (ids.contains(row.getId()) && ROLE_ID.equals(row.getRoleId())
                                && !deleted.equals(row.getDeleted())) {
                            row.setDeleted(deleted);
                            row.setUpdateBy(invocation.getArgument(3));
                            row.setUpdateTime(invocation.getArgument(4));
                            updated++;
                        }
                    }
                    return updated;
                });
    }

    /**
     * 在当前线程绑定 MockHttpServletRequest 与 AuditRequestState，便于断言授权差异审计。
     *
     * <p>执行流程：步骤一 -> 创建请求与审计状态并注册至 RequestContextHolder。</p>
     *
     * @param method HTTP 方法
     * @param uri    请求路径
     * @return 绑定后的请求审计状态
     */
    private AuditRequestState attachAuditRequest(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        AuditRequestState state = new AuditRequestState("req-role-test", null, null, false, null, null, null, "test");
        request.setAttribute(AuditRequestState.ATTRIBUTE, state);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return state;
    }

    /**
     * 构造角色字段权限保存请求。
     */
    private RoleFieldPermissionUpdateDTO fieldUpdate(Long roleId, List<RoleFieldPermissionUpdateDTO.FieldChange> changes) {
        RoleFieldPermissionUpdateDTO dto = new RoleFieldPermissionUpdateDTO();
        dto.setRoleId(roleId);
        dto.setChanges(changes);
        return dto;
    }

    /**
     * 构造字段动作状态对。
     */
    private RoleFieldPermissionUpdateDTO.FieldActionState actionState(boolean canView, boolean canEdit) {
        return new RoleFieldPermissionUpdateDTO.FieldActionState(canView, canEdit);
    }

    /**
     * 构造单条字段权限变更项。
     */
    private RoleFieldPermissionUpdateDTO.FieldChange fieldChange(String resourceCode,
                                                                 String fieldCode,
                                                                 RoleFieldPermissionUpdateDTO.FieldActionState before,
                                                                 RoleFieldPermissionUpdateDTO.FieldActionState after) {
        return new RoleFieldPermissionUpdateDTO.FieldChange(resourceCode, fieldCode, before, after);
    }

    /**
     * 构造单条角色数据范围表单项。
     */
    private RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem scopeItem(int type, int viewType, List<Long> deptIds) {
        RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem item = new RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem();
        item.setDataScopeType(type);
        item.setViewType(viewType);
        item.setDepartmentIds(deptIds);
        return item;
    }

    /**
     * 从角色字段视图中查找指定业务字段项。
     */
    private RoleFieldPermissionVO.FieldItem findField(RoleFieldPermissionVO vo, String resourceCode, String fieldCode) {
        return vo.getFieldGroups().stream()
                .filter(group -> resourceCode.equals(group.getResourceCode()))
                .flatMap(group -> group.getFields().stream())
                .filter(field -> fieldCode.equals(field.getFieldCode()))
                .findFirst()
                .orElseThrow();
    }
}
