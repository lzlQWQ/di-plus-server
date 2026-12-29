package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeService;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleDataScopeUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.service.impl.RoleDataScopeServiceImpl;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import org.springframework.test.util.ReflectionTestUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 基于统一有效权限与部门组织树的数据权限范围解析单元测试。
 *
 * @author lzl
 */
class RoleAndDataScopeUpgradeTest {

    private UserService userService;
    private DepartmentService departmentService;
    private DataScopeResolver resolver;

    /**
     * 初始化实体元数据与精简后的两参 DataScopeResolver。
     *
     * 执行流程：步骤一 -> 注册 UserEntity 元数据 -> 步骤二 -> 创建模拟依赖并构造 DataScopeResolver。
     */
    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
        userService = mock(UserService.class);
        departmentService = mock(DepartmentService.class);
        resolver = new DataScopeResolver(userService, departmentService);
    }

    /**
     * 清理请求线程上下文，防止用例间污染。
     *
     * 执行流程：步骤一 -> 调用 RequestUtil.remove。
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    @Test
    void superAdminResolvesToAll() {
        AdminRequestUser admin = new AdminRequestUser();
        admin.setId(1L);
        admin.setDepartmentId(1L);
        admin.setAdministratorFlag(true);
        RequestUtil.setRequestUser(admin);
        when(userService.getOne(any())).thenReturn(UserEntity.builder()
                .id(1L).departmentId(1L).administratorFlag(true).disabledFlag(false).build());

        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.USER);
        assertEquals(ResolvedDataScope.Kind.ALL, scope.getKind());
        List<UserPermission.ScopeRule> effective = resolver.toEffectiveScopeRules(DataScopeTypeEnum.USER, scope);
        assertEquals(1, effective.size());
        assertEquals(DataScopeViewTypeEnum.ALL.getValue(), effective.get(0).getViewType());
        assertEquals(List.of(), effective.get(0).getDepartmentIds());
    }

    @Test
    void departmentAndSubResolvesSubtreeDepartmentIds() {
        AdminRequestUser user = new AdminRequestUser();
        user.setId(10L);
        user.setDepartmentId(2L);
        user.setAdministratorFlag(false);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permissionWithRules(List.of(
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.DEPARTMENT_AND_SUB.getValue(), new ArrayList<>())
        )));

        when(userService.getOne(any())).thenReturn(UserEntity.builder()
                .id(10L).departmentId(2L).administratorFlag(false).disabledFlag(false).build());
        when(departmentService.listDescendantDepartmentIds(2L)).thenReturn(List.of(2L, 3L, 4L));

        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.USER);
        assertEquals(ResolvedDataScope.Kind.DEPARTMENTS, scope.getKind());
        assertEquals(List.of(2L, 3L, 4L), scope.getDepartmentIds());
    }

    @Test
    void customDepartmentsMergesDistinctValidIds() {
        AdminRequestUser user = new AdminRequestUser();
        user.setId(11L);
        user.setDepartmentId(2L);
        user.setAdministratorFlag(false);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permissionWithRules(List.of(
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.DEPARTMENT.getValue(), new ArrayList<>()),
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue(), new ArrayList<>(List.of(5L, 2L)))
        )));

        when(userService.getOne(any())).thenReturn(UserEntity.builder()
                .id(11L).departmentId(2L).administratorFlag(false).disabledFlag(false).build());

        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.USER);
        assertEquals(ResolvedDataScope.Kind.DEPARTMENTS, scope.getKind());
        assertEquals(List.of(2L, 5L), scope.getDepartmentIds());
    }

    @Test
    void meViewTypeResolvesToSelfWithDepartmentBoundary() {
        AdminRequestUser user = new AdminRequestUser();
        user.setId(12L);
        user.setDepartmentId(6L);
        user.setAdministratorFlag(false);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permissionWithRules(List.of(
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.ME.getValue(), new ArrayList<>())
        )));

        when(userService.getOne(any())).thenReturn(UserEntity.builder()
                .id(12L).departmentId(6L).administratorFlag(false).disabledFlag(false).build());

        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.USER);
        assertEquals(ResolvedDataScope.Kind.SELF, scope.getKind());
        assertEquals(12L, scope.getUserId());
        assertEquals(6L, scope.getDepartmentId());
    }

    /**
     * 验证本人与部门并存、全范围覆盖、无范围 NONE 以及预览按目标账号而非操作者归属展开。
     *
     * 执行流程：步骤一 -> 设置操作者归属部门 99 ->
     * 步骤二 -> 对归属部门 20 的目标账号依次验证 SELF_OR_DEPARTMENTS（与 0/3 有效条目）、ALL、NONE ->
     * 步骤三 -> 验证权限读取异常时拒绝放行。
     */
    @Test
    void resolvesSelfOrDepartmentsNoneAndPreviewByTargetDepartment() {
        // 当前操作者属于 99 部门，预览目标账号属于 20 部门
        AdminRequestUser operator = new AdminRequestUser();
        operator.setId(1L);
        operator.setDepartmentId(99L);
        operator.setAdministratorFlag(true);
        RequestUtil.setRequestUser(operator);

        UserEntity target = UserEntity.builder()
                .id(50L).departmentId(20L).administratorFlag(false).disabledFlag(false).build();
        when(departmentService.listDescendantDepartmentIds(20L)).thenReturn(List.of(20L, 21L));

        // 1. 本人 + 本部门及以下 + 指定部门 30 -> SELF_OR_DEPARTMENTS(50, [20, 21, 30])，使用目标 20 而非操作者 99
        UserPermission selfAndDepts = permissionWithRules(List.of(
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.ME.getValue(), new ArrayList<>()),
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.DEPARTMENT_AND_SUB.getValue(), new ArrayList<>()),
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue(), new ArrayList<>(List.of(30L, 20L)))
        ));
        ResolvedDataScope combined = resolver.resolveFor(target, DataScopeTypeEnum.USER, selfAndDepts);
        assertEquals(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, combined.getKind());
        assertEquals(50L, combined.getUserId());
        assertEquals(List.of(20L, 21L, 30L), combined.getDepartmentIds());
        verify(departmentService).listDescendantDepartmentIds(20L);

        // 有效集合应拆分为 viewType=0（本人）与 viewType=3（[20, 21, 30]）两项
        List<UserPermission.ScopeRule> effectiveRules = resolver.toEffectiveScopeRules(DataScopeTypeEnum.USER, combined);
        assertEquals(2, effectiveRules.size());
        assertEquals(DataScopeViewTypeEnum.ME.getValue(), effectiveRules.get(0).getViewType());
        assertEquals(List.of(), effectiveRules.get(0).getDepartmentIds());
        assertEquals(DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue(), effectiveRules.get(1).getViewType());
        assertEquals(List.of(20L, 21L, 30L), effectiveRules.get(1).getDepartmentIds());

        // 2. 任一来源为 ALL 时单列 ALL（10）
        UserPermission allAndMe = permissionWithRules(List.of(
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.ME.getValue(), new ArrayList<>()),
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.ALL.getValue(), new ArrayList<>())
        ));
        ResolvedDataScope allScope = resolver.resolveFor(target, DataScopeTypeEnum.USER, allAndMe);
        assertEquals(ResolvedDataScope.Kind.ALL, allScope.getKind());
        List<UserPermission.ScopeRule> allEffective = resolver.toEffectiveScopeRules(DataScopeTypeEnum.USER, allScope);
        assertEquals(1, allEffective.size());
        assertEquals(DataScopeViewTypeEnum.ALL.getValue(), allEffective.get(0).getViewType());

        // 3. 角色设了本部门但目标无部门且无本人配置 -> NONE，有效集合为空
        UserEntity deptlessTarget = UserEntity.builder()
                .id(51L).departmentId(null).administratorFlag(false).disabledFlag(false).build();
        UserPermission deptOnly = permissionWithRules(List.of(
                new UserPermission.ScopeRule(DataScopeTypeEnum.USER.getValue(),
                        DataScopeViewTypeEnum.DEPARTMENT.getValue(), new ArrayList<>())
        ));
        ResolvedDataScope noneScope = resolver.resolveFor(deptlessTarget, DataScopeTypeEnum.USER, deptOnly);
        assertEquals(ResolvedDataScope.Kind.NONE, noneScope.getKind());
        assertEquals(List.of(), resolver.toEffectiveScopeRules(DataScopeTypeEnum.USER, noneScope));

        // 4. 权限读取失败（未绑定或抛异常）不得放行
        AdminRequestUser ordinary = new AdminRequestUser();
        ordinary.setId(50L);
        ordinary.setAdministratorFlag(false);
        RequestUtil.setRequestUser(ordinary);
        RequestUtil.setPermissionSource(() -> {
            throw new IllegalStateException("redis unavailable");
        });
        when(userService.getOne(any())).thenReturn(target);
        BusinessException failure = assertThrows(BusinessException.class, () -> resolver.resolve(DataScopeTypeEnum.USER));
        assertEquals(UserErrorCode.NO_PERMISSION, failure.getErrorCode());
    }

    /**
     * 构造仅含指定范围规则列表的测试用 UserPermission。
     *
     * 执行流程：步骤一 -> 初始化各列表并写入规则返回。
     *
     * @param rules 范围规则列表
     * @return 测试权限对象
     */
    private UserPermission permissionWithRules(List<UserPermission.ScopeRule> rules) {
        UserPermission permission = new UserPermission();
        permission.setRoleList(new ArrayList<>());
        permission.setPermissionList(new ArrayList<>());
        permission.setMenuIdList(new ArrayList<>());
        permission.setDataScopeItemList(new ArrayList<>(rules));
        permission.setFieldPermissions(new ArrayList<>());
        return permission;
    }

    /** 执行流程：读取旧规则 -> 分别解析查询和操作 -> 核对预览、全部及撤销结果。 */
    @Test
    void warehousePreviewUnionsOnlyForReading() throws Exception {
        // 未携带新数组的旧缓存不产生仓库权限。
        UserEntity target = UserEntity.builder().id(31L).departmentId(9L).build();
        UserPermission old = new ObjectMapper().readValue("""
                {"dataScopeItemList":[{"dataScopeType":1,"viewType":0,"departmentIds":[]}]}
                """, UserPermission.class);
        assertEquals(ResolvedDataScope.Kind.NONE, resolver.resolveFor(target, DataScopeTypeEnum.WAREHOUSE_QUERY, old).kind());
        // 父子仓独立，不从部门继承。
        UserPermission rules = permissionWithRules(List.of(new UserPermission.ScopeRule(301, 4, List.of(), List.of(7L)),
                new UserPermission.ScopeRule(302, 4, List.of(), List.of(8L))));
        ResolvedDataScope query = resolver.resolveFor(target, DataScopeTypeEnum.WAREHOUSE_QUERY, rules);
        assertEquals(List.of(7L, 8L), query.warehouseIds());
        assertEquals(List.of(8L), resolver.resolveFor(target, DataScopeTypeEnum.WAREHOUSE_OPERATE, rules).warehouseIds());
        assertEquals(List.of(new UserPermission.ScopeRule(301, 4, List.of(), List.of(7L, 8L))),
                resolver.toEffectiveScopeRules(DataScopeTypeEnum.WAREHOUSE_QUERY, query));
        // 移除操作只剩查询；全部操作蕴含全部查询。
        rules.getDataScopeItemList().remove(1);
        assertEquals(List.of(7L), resolver.resolveFor(target, DataScopeTypeEnum.WAREHOUSE_QUERY, rules).warehouseIds());
        rules.getDataScopeItemList().add(new UserPermission.ScopeRule(302, 10, List.of()));
        assertEquals(ResolvedDataScope.Kind.ALL, resolver.resolveFor(target, DataScopeTypeEnum.WAREHOUSE_QUERY, rules).kind());
    }

    /** 执行流程：核对目录与互斥 -> 失效项撤销、只读交集及跨范围授权。 */
    @Test
    void warehouseChoicesAndValidationAreIndependent() {
        // 真实规范化校验，固定操作者只管理两个原始主键。
        DataScopeService scopes = new DataScopeService(departmentService);
        DataScopeResolver operator = mock(DataScopeResolver.class);
        RoleDataScopeDao dao = mock(RoleDataScopeDao.class);
        ReflectionTestUtils.setField(scopes, "dataScopeResolver", operator);
        ReflectionTestUtils.setField(scopes, "roleDataScopeDao", dao);
        when(operator.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(5L, 7L)));
        scopes.dataScopeList().forEach(item -> assertEquals(
                DataScopeTypeEnum.isWarehouse(item.getDataScopeType()) ? List.of(4, 10) : List.of(0, 1, 2, 3, 10),
                item.getViewTypeList().stream().map(view -> view.getViewType()).toList()));
        assertThrows(BusinessException.class, () -> scopes.normalizeScope(301, 4, List.of(), List.of()));
        assertThrows(BusinessException.class, () -> scopes.normalizeScope(301, 4, List.of(3L), List.of(7L)));
        assertThrows(BusinessException.class, () -> scopes.normalizeScope(1, 4, List.of(), List.of(7L)));
        assertThrows(BusinessException.class, () -> scopes.normalizeScope(1, 10, List.of(), List.of(7L)));
        // 7 已删，5 仍存在；编辑原值保留，失效可撤销但不能重新授予。
        RoleDataScopeVO original = scopes.normalizeScope(301, 4, null, List.of(7L, 5L, 5L));
        when(dao.listExistingWarehouseIds(List.of(5L, 7L))).thenReturn(List.of(5L));
        scopes.describeWarehouses(original, true);
        assertEquals(List.of(5L, 7L), original.getWarehouseIds());
        assertEquals(List.of(7L), original.getInvalidWarehouseIds());
        scopes.verifyWarehouseChange(301, original, null);
        assertThrows(BusinessException.class, () -> scopes.verifyWarehouseChange(301, null, original));
        RoleDataScopeVO all = scopes.normalizeScope(301, 10, null, null);
        scopes.verifyWarehouseChange(301, original, all);
        // 授权编辑可以选择本人范围外的有效仓库，只读仍只显示交集。
        RoleDataScopeVO selected = scopes.normalizeScope(301, 4, null, List.of(5L, 8L));
        when(dao.listExistingWarehouseIds(List.of(5L, 8L))).thenReturn(List.of(5L, 8L));
        scopes.describeWarehouses(selected, true);
        assertEquals(List.of(5L, 8L), selected.getWarehouseIds());
        scopes.verifyWarehouseChange(301, all, selected);
        scopes.verifyWarehouseChange(301, selected, null);
        scopes.describeWarehouses(selected, false);
        assertEquals(List.of(5L), selected.getWarehouseIds());
    }

    /** 执行流程：加载有历史授权的角色 -> 原样保存 -> 拒绝客户端增改未登记类型。 */
    @Test
    void unknownStoredTypeIsPreservedButNeverAcceptedFromClient() {
        RoleDao roles = mock(RoleDao.class);
        RoleDataScopeDao rows = mock(RoleDataScopeDao.class);
        RoleDataScopeServiceImpl service = new RoleDataScopeServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", rows);
        ReflectionTestUtils.setField(service, "roleDao", roles);
        ReflectionTestUtils.setField(service, "dataScopeResolver", mock(DataScopeResolver.class));
        ReflectionTestUtils.setField(service, "dataScopeService", new DataScopeService(departmentService));
        RoleEntity role = RoleEntity.builder().id(2L).deleted(0).build();
        when(roles.selectById(2L)).thenReturn(role);
        when(roles.lockById(2L)).thenReturn(role);
        List<RoleDataScopeEntity> stored = List.of(
                RoleDataScopeEntity.builder().roleId(2L).dataScopeType(999991).viewType(10).build(),
                RoleDataScopeEntity.builder().roleId(2L).dataScopeType(1).viewType(10).build());
        when(rows.listByRoleId(2L)).thenReturn(stored);
        when(rows.lockScopes(2L)).thenReturn(stored);
        assertEquals(List.of(1), service.getRoleDataScopeList(2L).stream().map(RoleDataScopeVO::getDataScopeType).toList());
        RoleDataScopeUpdateDTO body = new RoleDataScopeUpdateDTO();
        body.setRoleId(2L);
        var item = new RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem();
        item.setDataScopeType(1);
        item.setViewType(10);
        body.setBeforeDataScopeItemList(List.of(item));
        body.setDataScopeItemList(List.of(item));
        service.updateRoleDataScopeList(body);
        var unknown = new RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem();
        unknown.setDataScopeType(999991);
        unknown.setViewType(10);
        body.setDataScopeItemList(List.of(unknown));
        assertEquals(UserErrorCode.PARAM_ERROR, assertThrows(BusinessException.class,
                () -> service.updateRoleDataScopeList(body)).getErrorCode());
        body.setBeforeDataScopeItemList(List.of(unknown));
        body.setDataScopeItemList(List.of(item));
        assertEquals(UserErrorCode.PARAM_ERROR, assertThrows(BusinessException.class,
                () -> service.updateRoleDataScopeList(body)).getErrorCode());
        verify(rows).listByRoleId(2L);
        verify(rows).lockScopes(2L);
        verifyNoMoreInteractions(rows);
    }

    /** 执行流程：锁后核对缺失原值 -> 不变与更新冲突均不注销 -> 仅改仓库主键也须注销全体角色成员。 */
    @Test
    void roleWarehouseChangeRevokesAllMembersOnce() {
        // 角色成员不受操作者的员工展示范围限制。
        RoleDao roles = mock(RoleDao.class);
        UserRoleDao members = mock(UserRoleDao.class);
        RoleDataScopeDao rows = mock(RoleDataScopeDao.class);
        SessionRevocationService sessions = mock(SessionRevocationService.class);
        DataScopeResolver operator = mock(DataScopeResolver.class);
        DataScopeService scopes = new DataScopeService(departmentService);
        RoleDataScopeServiceImpl service = new RoleDataScopeServiceImpl();
        // 两个保存入口均使用真实的共享范围校验。
        ReflectionTestUtils.setField(scopes, "dataScopeResolver", operator);
        ReflectionTestUtils.setField(scopes, "roleDataScopeDao", rows);
        ReflectionTestUtils.setField(service, "baseMapper", rows);
        ReflectionTestUtils.setField(service, "roleDao", roles);
        ReflectionTestUtils.setField(service, "userRoleDao", members);
        ReflectionTestUtils.setField(service, "dataScopeResolver", operator);
        ReflectionTestUtils.setField(service, "dataScopeService", scopes);
        ReflectionTestUtils.setField(service, "userService", userService);
        ReflectionTestUtils.setField(service, "sessionRevocationService", sessions);
        // 锁定目标角色，当前原值只有查询仓 7。
        when(operator.requireAdmin()).thenReturn(UserEntity.builder().id(1L).disabledFlag(false).build());
        when(roles.lockById(2L)).thenReturn(RoleEntity.builder().id(2L).deleted(0).build());
        when(rows.lockScopes(2L)).thenReturn(List.of(
                RoleDataScopeEntity.builder().id(4L).roleId(2L).dataScopeType(999991).viewType(10).deleted(0).build(),
                RoleDataScopeEntity.builder()
                .id(3L).roleId(2L).dataScopeType(301).viewType(4).warehouseIds(List.of(7L)).deleted(0).build()));
        when(rows.listExistingWarehouseIds(List.of(8L))).thenReturn(List.of(8L));
        // 旧客户端未加载仓库权限，传空数组不能清空原值。
        RoleDataScopeUpdateDTO body = new RoleDataScopeUpdateDTO();
        body.setRoleId(2L);
        body.setBeforeDataScopeItemList(List.of());
        body.setDataScopeItemList(List.of());
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, assertThrows(BusinessException.class,
                () -> service.updateRoleDataScopeList(body)).getErrorCode());
        // 规范化后无变化，不登记任何会话清理。
        RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem before = new RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem();
        before.setDataScopeType(301);
        before.setViewType(4);
        before.setWarehouseIds(List.of(7L));
        body.setBeforeDataScopeItemList(List.of(before));
        body.setDataScopeItemList(List.of(before));
        service.updateRoleDataScopeList(body);
        // 先模拟更新失败，随后成功更新同一条记录。
        RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem after = new RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem();
        after.setDataScopeType(301);
        after.setViewType(4);
        after.setWarehouseIds(List.of(8L));
        body.setDataScopeItemList(List.of(after));
        when(rows.update(any(RoleDataScopeEntity.class), any())).thenReturn(0, 1);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, assertThrows(BusinessException.class,
                () -> service.updateRoleDataScopeList(body)).getErrorCode());
        verifyNoInteractions(sessions);
        // 两个成员合并为一次提交后回调，不重复注册普通刷新。
        List<UserEntity> affected = List.of(UserEntity.builder().id(12L).build(), UserEntity.builder().id(13L).build());
        when(members.selectAdminUserIdsByRoleId(2L)).thenReturn(Set.of(12L, 13L));
        when(userService.listByIds(Set.of(12L, 13L))).thenReturn(affected);
        service.updateRoleDataScopeList(body);
        verify(sessions).revokeSessionsAfterCommit(affected);
        verifyNoMoreInteractions(sessions);
    }
}
