package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 部门维度数据权限解析单元测试。
 *
 * @author lzl
 */
class RoleAndDataScopeUpgradeTest {

    private UserService userService;
    private UserRoleService userRoleService;
    private RoleDataScopeService roleDataScopeService;
    private RoleService roleService;
    private DepartmentService departmentService;
    private DataScopeResolver resolver;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
        TableInfoHelper.initTableInfo(assistant, UserRoleEntity.class);
        TableInfoHelper.initTableInfo(assistant, RoleEntity.class);
        TableInfoHelper.initTableInfo(assistant, RoleDataScopeEntity.class);
        userService = mock(UserService.class);
        userRoleService = mock(UserRoleService.class);
        roleDataScopeService = mock(RoleDataScopeService.class);
        roleService = mock(RoleService.class);
        departmentService = mock(DepartmentService.class);
        resolver = new DataScopeResolver(userService, userRoleService, roleDataScopeService, roleService, departmentService);
    }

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
    }

    @Test
    void departmentAndSubResolvesSubtreeDepartmentIds() {
        AdminRequestUser user = new AdminRequestUser();
        user.setId(10L);
        user.setDepartmentId(2L);
        user.setAdministratorFlag(false);
        RequestUtil.setRequestUser(user);

        when(userService.getOne(any())).thenReturn(UserEntity.builder()
                .id(10L).departmentId(2L).administratorFlag(false).disabledFlag(false).build());
        UserRoleEntity ur = new UserRoleEntity();
        ur.setUserId(10L);
        ur.setRoleId(100L);
        when(userRoleService.list(any(Wrapper.class))).thenReturn(List.of(ur));
        RoleEntity role = new RoleEntity();
        role.setId(100L);
        when(roleService.list(any(Wrapper.class))).thenReturn(List.of(role));
        RoleDataScopeEntity rule = new RoleDataScopeEntity();
        rule.setRoleId(100L);
        rule.setDataScopeType(DataScopeTypeEnum.USER.getValue());
        rule.setViewType(DataScopeViewTypeEnum.DEPARTMENT_AND_SUB.getValue());
        when(roleDataScopeService.list(any(Wrapper.class))).thenReturn(List.of(rule));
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

        when(userService.getOne(any())).thenReturn(UserEntity.builder()
                .id(11L).departmentId(2L).administratorFlag(false).disabledFlag(false).build());
        UserRoleEntity ur1 = new UserRoleEntity();
        ur1.setRoleId(101L);
        UserRoleEntity ur2 = new UserRoleEntity();
        ur2.setRoleId(102L);
        when(userRoleService.list(any(Wrapper.class))).thenReturn(List.of(ur1, ur2));
        RoleEntity role1 = new RoleEntity();
        role1.setId(101L);
        RoleEntity role2 = new RoleEntity();
        role2.setId(102L);
        when(roleService.list(any(Wrapper.class))).thenReturn(List.of(role1, role2));
        RoleDataScopeEntity r1 = new RoleDataScopeEntity();
        r1.setDataScopeType(DataScopeTypeEnum.USER.getValue());
        r1.setViewType(DataScopeViewTypeEnum.DEPARTMENT.getValue());
        RoleDataScopeEntity r2 = new RoleDataScopeEntity();
        r2.setDataScopeType(DataScopeTypeEnum.USER.getValue());
        r2.setViewType(DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue());
        r2.setDepartmentIds(List.of(5L, 2L));
        when(roleDataScopeService.list(any(Wrapper.class))).thenReturn(List.of(r1, r2));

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

        when(userService.getOne(any())).thenReturn(UserEntity.builder()
                .id(12L).departmentId(6L).administratorFlag(false).disabledFlag(false).build());
        UserRoleEntity ur = new UserRoleEntity();
        ur.setRoleId(103L);
        when(userRoleService.list(any(Wrapper.class))).thenReturn(List.of(ur));
        RoleEntity role = new RoleEntity();
        role.setId(103L);
        when(roleService.list(any(Wrapper.class))).thenReturn(List.of(role));
        RoleDataScopeEntity rule = new RoleDataScopeEntity();
        rule.setDataScopeType(DataScopeTypeEnum.USER.getValue());
        rule.setViewType(DataScopeViewTypeEnum.ME.getValue());
        when(roleDataScopeService.list(any(Wrapper.class))).thenReturn(List.of(rule));

        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.USER);
        assertEquals(ResolvedDataScope.Kind.SELF, scope.getKind());
        assertEquals(12L, scope.getUserId());
        assertEquals(6L, scope.getDepartmentId());
    }
}
