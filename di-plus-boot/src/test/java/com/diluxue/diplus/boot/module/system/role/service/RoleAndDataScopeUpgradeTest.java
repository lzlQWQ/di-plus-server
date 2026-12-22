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
}
