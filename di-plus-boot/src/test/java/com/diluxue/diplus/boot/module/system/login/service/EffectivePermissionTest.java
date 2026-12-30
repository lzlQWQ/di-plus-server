package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpLogic;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.base.constant.LoginDeviceEnum;
import com.diluxue.diplus.base.module.support.apiencrypt.service.ApiEncryptService;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.audit.web.AuditResponseBodyAdvice;
import com.diluxue.diplus.base.module.support.config.ConfigKeyEnum;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.base.module.support.securityprotect.service.Level3ProtectConfigService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityLoginService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.constant.AdminCacheConst;
import com.diluxue.diplus.boot.interceptor.AuthInterceptor;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.controller.admin.LoginController;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.domain.LoginResultVO;
import com.diluxue.diplus.boot.module.system.login.domain.dto.LoginDTO;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 有效权限四维度合并、菜单生成、代次缓存防旧请求污染、鉴权换代重算与输出前复核测试。
 *
 * @author lzl
 * @since 2026/12/21
 */
class EffectivePermissionTest {
    /** 登录接口应保留原始账号和独立的展示姓名。 */
    @Test
    void loginCopiesTheAccountSeparatelyFromTheEmployeeDisplayName() throws Exception {
        var record = UserEntity.builder().id(42L).username("demo_login").realName("演示员工").build();
        var actor = BeanUtil.copy(record, AdminRequestUser.class);
        var result = BeanUtil.copy(actor, LoginResultVO.class);
        assertEquals("demo_login", actor.getUsername());
        assertEquals("演示员工", actor.getUserName());
        var mapper = new ObjectMapper();
        var json = mapper.readTree(mapper.writeValueAsBytes(result));
        assertEquals("demo_login", json.path("username").asText());
        assertEquals("演示员工", json.path("userName").asText());
        assertEquals("演示员工", json.path("realName").asText());
    }


    /** 生产字段注册表实例，覆盖用户管理 15 项业务字段。 */
    private static FieldAccess fieldAccess;

    private UserService userService;
    private UserRoleService userRoleService;
    private RoleMenuService roleMenuService;
    private RoleDataScopeService roleDataScopeService;
    private RoleFieldPermissionDao roleFieldPermissionDao;
    private UserDirectPermissionDao userDirectPermissionDao;
    private MenuDao menuDao;
    private LoginManager loginManager;

    /**
     * 初始化实体元数据与生产字段权限注册表。
     *
     * 执行流程：步骤一 -> 注册 RoleDataScopeEntity 元数据支撑 LambdaQuery ->
     * 步骤二 -> 加载 MvcConfig.fieldAccess() 真实目录。
     */
    @BeforeAll
    static void initAll() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "effective-perm-test");
        TableInfoHelper.initTableInfo(assistant, RoleDataScopeEntity.class);
        fieldAccess = MvcConfig.fieldAccess();
    }

    /**
     * 每个用例前装配干净的 LoginManager 与模拟持久层依赖。
     *
     * 执行流程：步骤一 -> 创建各服务与 DAO 模拟对象 -> 步骤二 -> 注入到 LoginManager。
     */
    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        userRoleService = mock(UserRoleService.class);
        roleMenuService = mock(RoleMenuService.class);
        roleDataScopeService = mock(RoleDataScopeService.class);
        roleFieldPermissionDao = mock(RoleFieldPermissionDao.class);
        userDirectPermissionDao = mock(UserDirectPermissionDao.class);
        menuDao = mock(MenuDao.class);

        loginManager = new LoginManager();
        ReflectionTestUtils.setField(loginManager, "userService", userService);
        ReflectionTestUtils.setField(loginManager, "userRoleService", userRoleService);
        ReflectionTestUtils.setField(loginManager, "roleMenuService", roleMenuService);
        ReflectionTestUtils.setField(loginManager, "roleDataScopeService", roleDataScopeService);
        ReflectionTestUtils.setField(loginManager, "roleFieldPermissionDao", roleFieldPermissionDao);
        ReflectionTestUtils.setField(loginManager, "userDirectPermissionDao", userDirectPermissionDao);
        ReflectionTestUtils.setField(loginManager, "menuDao", menuDao);
        ReflectionTestUtils.setField(loginManager, "fieldAccess", fieldAccess);
    }

    /**
     * 清理请求线程变量，避免跨用例串号。
     *
     * 执行流程：步骤一 -> 调用 RequestUtil.remove。
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    @Test
    void freshCatalogReplacesStaleSuperuserFieldsWithoutChangingCachedGrants() {
        var registry = mock(FieldAccess.class);
        ReflectionTestUtils.setField(loginManager, "fieldAccess", registry);
        var old = new UserPermission.FieldGrant("productSize", "ext_101", true, true);
        var permissions = new UserPermission();
        permissions.setFieldPermissions(List.of(old));
        var actor = new AdminRequestUser();
        actor.setId(42L);
        actor.setAdministratorFlag(true);
        actor.setDisabledFlag(false);
        when(registry.catalog()).thenReturn(List.of(
                new FieldAccess.Definition("productSize", "尺码", "ext_102", "新字段", false),
                new FieldAccess.Definition("productColor", "颜色", "ext_103", "色号附注", true)));

        assertEquals(List.of(new UserPermission.FieldGrant("productSize", "ext_102", true, false),
                        new UserPermission.FieldGrant("productColor", "ext_103", true, true)),
                loginManager.loginFields(actor, permissions));
        assertEquals(List.of(old), permissions.getFieldPermissions());
        assertTrue(loginManager.loginFields(actor, null).isEmpty());
        actor.setDisabledFlag(true);
        assertTrue(loginManager.loginFields(actor, permissions).isEmpty());
        verify(registry, times(1)).catalog();
    }

    @Test
    void ordinaryAdminKeepsOnlyGrantedDynamicFieldsAndNeverInheritsNewOrRelatedColumns() {
        var registry = mock(FieldAccess.class);
        ReflectionTestUtils.setField(loginManager, "fieldAccess", registry);
        var actor = new AdminRequestUser();
        actor.setId(42L);
        actor.setAdministratorFlag(false);
        var permissions = new UserPermission();
        permissions.setRoleList(List.of("ADMIN"));
        var cached = List.of(
                new UserPermission.FieldGrant("productSize", "code", true, false),
                new UserPermission.FieldGrant("productSize", "ext_101", true, false),
                new UserPermission.FieldGrant("productSize", "ext_102", true, true),
                new UserPermission.FieldGrant("productSize", "ext_103", true, true),
                new UserPermission.FieldGrant("productSize", "ext_104_new", false, true));
        permissions.setFieldPermissions(cached);
        when(registry.catalog()).thenReturn(List.of(
                new FieldAccess.Definition("productSize", "尺码", "ext_101", "旧字段", true),
                new FieldAccess.Definition("productSize", "尺码", "ext_102", "改为只读", false),
                new FieldAccess.Definition("productSizeRelated", "关联", "ext_103", "同名关联", false),
                new FieldAccess.Definition("productSize", "尺码", "ext_104_new", "新增填写", true),
                new FieldAccess.Definition("productSize", "尺码", "ext_105", "刚发布", true)));

        var result = loginManager.loginFields(actor, permissions);
        assertEquals(List.of(cached.get(0), cached.get(1),
                new UserPermission.FieldGrant("productSize", "ext_102", true, false)), result);
        result.get(1).setCanView(false);
        assertTrue(cached.get(1).getCanView());
        assertTrue(cached.get(2).getCanEdit());
        assertEquals(5, permissions.getFieldPermissions().size());
        verify(registry, times(1)).catalog();
        verifyNoInteractions(userRoleService, roleFieldPermissionDao, userDirectPermissionDao);
    }

    @Test
    void ordinaryAccountWithoutDynamicGrantsDoesNotLoadOrInheritTheCatalog() {
        var registry = mock(FieldAccess.class);
        ReflectionTestUtils.setField(loginManager, "fieldAccess", registry);
        var actor = new AdminRequestUser();
        actor.setId(42L);
        actor.setAdministratorFlag(false);
        var permissions = new UserPermission();
        permissions.setFieldPermissions(List.of(new UserPermission.FieldGrant("productSize", "code", true, false)));
        assertEquals(permissions.getFieldPermissions(), loginManager.loginFields(actor, permissions));
        verifyNoInteractions(registry);
    }

    /**
     * 验证无角色员工可仅凭个人授权生效：跳过角色查询、角色侧全未设补本人、仅授操作不补页面。
     *
     * 执行流程：步骤一 -> 为无角色用户配置个人单授操作、个人指定部门与个人手机号查看权 ->
     * 步骤二 -> 核对跳过角色菜单/范围/字段查询、范围包含默认 ME 与个人指定部门 ->
     * 步骤三 -> 调用 buildLoginMenus 验证仅返回该操作而不推算页面或目录。
     */
    @Test
    void rolelessUserUsesDirectPermissionsWithoutInferringPageFromPoint() {
        UserEntity user = UserEntity.builder()
                .id(10L).departmentId(20L).positionId(1L).administratorFlag(false).disabledFlag(false).deleted(0).build();
        when(userService.getById(10L)).thenReturn(user);
        when(userRoleService.getRoleIdList(10L)).thenReturn(List.of());

        UserDirectPermissionEntity directPoint = UserDirectPermissionEntity.builder()
                .userId(10L).menuId(107L).deleted(0).build();
        UserDirectPermissionEntity directScope = UserDirectPermissionEntity.builder()
                .userId(10L).dataScopeType(DataScopeTypeEnum.USER.getValue())
                .viewType(DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue())
                .departmentIds(List.of(30L)).deleted(0).build();
        UserDirectPermissionEntity directField = UserDirectPermissionEntity.builder()
                .userId(10L).resourceCode("systemUser").fieldCode("phone")
                .actionType(FieldActionEnum.VIEW.getValue()).deleted(0).build();
        when(userDirectPermissionDao.listByUser(10L, false))
                .thenReturn(List.of(directPoint, directScope, directField));

        MenuEntity pointEntity = menuEntity(107L, 4L, MenuTypeEnum.POINTS, 2, "system:user:query", false, 0);
        when(menuDao.selectBatchIds(anyCollection())).thenReturn(List.of(pointEntity));

        UserPermission permission = loginManager.resolveUserPermission(10L);
        // 无角色必须跳过所有角色侧查询
        verifyNoInteractions(roleMenuService, roleDataScopeService, roleFieldPermissionDao);
        assertEquals(List.of(), permission.getRoleList());
        assertEquals(List.of(107L), permission.getMenuIdList());
        assertEquals(List.of("system:user:query"), permission.getPermissionList());
        // 无角色时角色侧全部未设补本人（0），与个人指定部门（3: [30]）独立并存
        assertEquals(DataScopeTypeEnum.values().length - 2 + 1, permission.getDataScopeItemList().size());
        // 缺失仓库配置不会补本人，也不会从部门授权推导。
        assertFalse(permission.getDataScopeItemList().stream()
                .anyMatch(rule -> DataScopeTypeEnum.isWarehouse(rule.getDataScopeType())));
        // 员工范围以外的产品业务保持默认本人，不得继承员工指定部门
        assertTrue(permission.getDataScopeItemList().stream().skip(2)
                .allMatch(rule -> DataScopeViewTypeEnum.ME.getValue().equals(rule.getViewType())));
        assertEquals(DataScopeViewTypeEnum.ME.getValue(), permission.getDataScopeItemList().get(0).getViewType());
        assertEquals(DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue(), permission.getDataScopeItemList().get(1).getViewType());
        assertEquals(List.of(30L), permission.getDataScopeItemList().get(1).getDepartmentIds());
        // 字段仅含手机号查看权
        assertEquals(1, permission.getFieldPermissions().size());
        assertEquals("phone", permission.getFieldPermissions().get(0).getFieldCode());
        assertTrue(permission.getFieldPermissions().get(0).getCanView());
        assertFalse(permission.getFieldPermissions().get(0).getCanEdit());

        // 单授操作时 buildLoginMenus 绝不从操作反推父页面（4）或目录（1）
        MenuVO catalog = menuVO(1L, 0L, MenuTypeEnum.CATALOG, 1, null, false);
        MenuVO page = menuVO(4L, 1L, MenuTypeEnum.MENU, 1, null, false);
        MenuVO point = menuVO(107L, 4L, MenuTypeEnum.POINTS, 2, "system:user:query", false);
        when(menuDao.queryMenuList(DeletedEnum.NOT_DELETED.getValue(), Boolean.FALSE, null))
                .thenReturn(List.of(catalog, page, point));
        List<MenuVO> loginMenus = loginManager.buildLoginMenus(permission);
        assertEquals(List.of(107L), loginMenus.stream().map(MenuVO::getId).toList());
    }

    /**
     * 验证双角色重叠、个人重叠合并去重、仅改职务不影响权限、页面补导航目录、过滤停用项及超管边界。
     *
     * 执行流程：步骤一 -> 构造双角色重叠与个人重叠授权（含停用操作、只读字段脏写 EDIT）并验证修改职务前后结果完全一致 ->
     * 步骤二 -> 验证 buildLoginMenus 为已授页面补全目录且忽略停用项 ->
     * 步骤三 -> 验证超级管理员获得全量菜单、全业务 ALL 范围与 10 可写 / 5 只读字段权限 ->
     * 步骤四 -> 验证任一数据源返回 null 或异常时立即中止。
     */
    @Test
    void mergesDualRolesDirectGrantsPositionInvarianceSuperAdminAndFailsOnReadError() {
        UserEntity user = UserEntity.builder()
                .id(20L).departmentId(2L).positionId(100L).administratorFlag(false).disabledFlag(false).deleted(0).build();
        when(userService.getById(20L)).thenReturn(user);
        RoleVO r1 = new RoleVO();
        r1.setId(1L);
        r1.setRoleCode("SALES");
        RoleVO r2 = new RoleVO();
        r2.setId(2L);
        r2.setRoleCode("FINANCE");
        when(userRoleService.getRoleIdList(20L)).thenReturn(List.of(r1, r2));

        // 角色一与角色二均含页面 4、操作 107，另含停用操作 108；个人再重复授操作 107 与新操作 109
        MenuVO page4 = menuVO(4L, 1L, MenuTypeEnum.MENU, 1, null, false);
        MenuVO point107 = menuVO(107L, 4L, MenuTypeEnum.POINTS, 2, "system:user:query,system:user:list", false);
        MenuVO disabled108 = menuVO(108L, 4L, MenuTypeEnum.POINTS, 3, "system:user:disabled", true);
        when(roleMenuService.getMenuList(List.of(1L, 2L), Boolean.FALSE))
                .thenReturn(List.of(page4, point107, point107, disabled108));

        // 角色已配置 DEPARTMENT（1），角色侧不得再补 ME；个人未设数据范围不补 ME
        RoleDataScopeEntity roleScope = RoleDataScopeEntity.builder()
                .roleId(1L).dataScopeType(DataScopeTypeEnum.USER.getValue())
                .viewType(DataScopeViewTypeEnum.DEPARTMENT.getValue()).deleted(0).build();
        when(roleDataScopeService.list(any(Wrapper.class))).thenReturn(List.of(roleScope));

        // 角色授 phone 查看、nickname 查看 + 脏数据 EDIT（业务只读）；个人授 phone 修改与 remark 查看
        when(roleFieldPermissionDao.listByRoles(List.of(1L, 2L), false)).thenReturn(List.of(
                RoleFieldPermissionEntity.builder().roleId(1L).resourceCode("systemUser").fieldCode("phone")
                        .actionType(FieldActionEnum.VIEW.getValue()).deleted(0).build(),
                RoleFieldPermissionEntity.builder().roleId(2L).resourceCode("systemUser").fieldCode("nickname")
                        .actionType(FieldActionEnum.VIEW.getValue()).deleted(0).build(),
                RoleFieldPermissionEntity.builder().roleId(2L).resourceCode("systemUser").fieldCode("nickname")
                        .actionType(FieldActionEnum.EDIT.getValue()).deleted(0).build()
        ));
        when(userDirectPermissionDao.listByUser(20L, false)).thenReturn(List.of(
                UserDirectPermissionEntity.builder().userId(20L).menuId(107L).deleted(0).build(),
                UserDirectPermissionEntity.builder().userId(20L).menuId(109L).deleted(0).build(),
                UserDirectPermissionEntity.builder().userId(20L).resourceCode("systemUser").fieldCode("phone")
                        .actionType(FieldActionEnum.VIEW.getValue()).deleted(0).build(),
                UserDirectPermissionEntity.builder().userId(20L).resourceCode("systemUser").fieldCode("phone")
                        .actionType(FieldActionEnum.EDIT.getValue()).deleted(0).build(),
                UserDirectPermissionEntity.builder().userId(20L).resourceCode("systemUser").fieldCode("remark")
                        .actionType(FieldActionEnum.VIEW.getValue()).deleted(0).build()
        ));
        when(menuDao.selectBatchIds(anyCollection())).thenReturn(List.of(
                menuEntity(107L, 4L, MenuTypeEnum.POINTS, 2, "system:user:query,system:user:list", false, 0),
                menuEntity(109L, 4L, MenuTypeEnum.POINTS, 4, "system:user:update", false, 0)
        ));

        UserPermission beforePositionChange = loginManager.resolveUserPermission(20L);
        // 仅修改职务（positionId 变化），权限计算结果必须完全一致
        user.setPositionId(999L);
        UserPermission afterPositionChange = loginManager.resolveUserPermission(20L);
        assertEquals(beforePositionChange, afterPositionChange);

        assertEquals(List.of("SALES", "FINANCE"), beforePositionChange.getRoleList());
        assertEquals(List.of(4L, 107L, 109L), beforePositionChange.getMenuIdList());
        assertEquals(List.of("system:user:query", "system:user:list", "system:user:update"),
                beforePositionChange.getPermissionList());
        // 角色已设 DEPARTMENT 且个人未设，因此只有 DEPARTMENT，不补 ME
        assertEquals(DataScopeTypeEnum.values().length - 2, beforePositionChange.getDataScopeItemList().size());
        // 员工部门授权不得放大其他资源权限
        assertTrue(beforePositionChange.getDataScopeItemList().stream().skip(1)
                .allMatch(rule -> DataScopeViewTypeEnum.ME.getValue().equals(rule.getViewType())));
        assertEquals(DataScopeViewTypeEnum.DEPARTMENT.getValue(),
                beforePositionChange.getDataScopeItemList().get(0).getViewType());
        // 字段并集去重：phone 可查可改，remark 仅查，nickname 虽有脏 EDIT 但受只读声明限制仍为 canEdit=false
        Map<String, UserPermission.FieldGrant> grantMap = beforePositionChange.getFieldPermissions().stream()
                .collect(Collectors.toMap(UserPermission.FieldGrant::getFieldCode, g -> g));
        assertEquals(3, grantMap.size());
        assertTrue(grantMap.get("phone").getCanView() && grantMap.get("phone").getCanEdit());
        assertTrue(grantMap.get("remark").getCanView() && !grantMap.get("remark").getCanEdit());
        assertTrue(grantMap.get("nickname").getCanView() && !grantMap.get("nickname").getCanEdit());

        // buildLoginMenus 为页面 4 自动补齐导航目录 1，并排除停用操作 108
        MenuVO catalog1 = menuVO(1L, 0L, MenuTypeEnum.CATALOG, 0, null, false);
        MenuVO point109 = menuVO(109L, 4L, MenuTypeEnum.POINTS, 4, "system:user:update", false);
        when(menuDao.queryMenuList(DeletedEnum.NOT_DELETED.getValue(), Boolean.FALSE, null))
                .thenReturn(List.of(catalog1, page4, point107, point109));
        List<MenuVO> builtMenus = loginManager.buildLoginMenus(beforePositionChange);
        assertEquals(List.of(1L, 4L, 107L, 109L), builtMenus.stream().map(MenuVO::getId).toList());

        // 超级管理员：全量菜单、ALL 范围、全量可查，其中员工 15 项字段仅 10 项可写
        UserEntity superAdmin = UserEntity.builder()
                .id(1L).departmentId(1L).administratorFlag(true).disabledFlag(false).deleted(0).build();
        when(userService.getById(1L)).thenReturn(superAdmin);
        when(userRoleService.getRoleIdList(1L)).thenReturn(List.of());
        when(roleMenuService.getMenuList(List.of(), Boolean.TRUE)).thenReturn(List.of(catalog1, page4, point107, point109));
        UserPermission adminPerm = loginManager.resolveUserPermission(1L);
        assertEquals(List.of(4L, 107L, 109L), adminPerm.getMenuIdList());
        assertEquals(DataScopeViewTypeEnum.ALL.getValue(), adminPerm.getDataScopeItemList().get(0).getViewType());
        // 超管权限覆盖完整的注册表，且可编辑项只取自目录声明
        assertEquals(fieldAccess.catalog().size(), adminPerm.getFieldPermissions().size());
        assertEquals(fieldAccess.catalog().stream().filter(FieldAccess.Definition::editable).count(),
                adminPerm.getFieldPermissions().stream().filter(UserPermission.FieldGrant::getCanEdit).count());
        // 原有员工可编辑项及只读项数量保持不变
        var employeeGrants = adminPerm.getFieldPermissions().stream()
                .filter(grant -> "systemUser".equals(grant.getResourceCode())).toList();
        assertEquals(15, employeeGrants.size());
        assertEquals(10, employeeGrants.stream().filter(UserPermission.FieldGrant::getCanEdit).count());
        assertEquals(5, employeeGrants.stream().filter(g -> !g.getCanEdit()).count());

        // 读取失败（返回 null）必须中止，不能静默降级为空权限
        when(userDirectPermissionDao.listByUser(20L, false)).thenReturn(null);
        BusinessException readError = assertThrows(BusinessException.class, () -> loginManager.resolveUserPermission(20L));
        assertEquals(SystemErrorCode.SYSTEM_ERROR, readError.getErrorCode());
    }

    /**
     * 验证真实 Spring 缓存代理下，旧代缺失回填被暂停后，撤权换代并新登录再放行旧请求：
     * 旧结果只能写入旧代键，无法覆盖新代键中的最新权限。
     *
     * 执行流程：步骤一 -> 启动带 @EnableCaching 与真实 ConcurrentMapCacheManager 的轻量 Spring 上下文 ->
     * 步骤二 -> 线程 A 以 G1 读取未命中缓存并在计算旧权限处挂起 ->
     * 步骤三 -> 主线程执行换代 G1 -> G2、驱逐 G1 缓存并以 G2 覆盖写入撤权后的新权限 ->
     * 步骤四 -> 放行线程 A 完成回填，断言旧值只落在 admin:42:G1，而 admin:42:G2 仍为最新权限且后续读始终命中 G2。
     *
     * @throws Exception 并发等待异常时抛出
     */
    @Test
    void delayedStaleCacheFillWritesOnlyToOldGenerationAndNeverPollutesNewGeneration() throws Exception {
        CountDownLatch staleEntered = new CountDownLatch(1);
        CountDownLatch releaseStale = new CountDownLatch(1);

        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(CachingTestConfig.class)) {
            LoginManager proxiedManager = context.getBean(LoginManager.class);
            CacheManager cacheManager = context.getBean(CacheManager.class);
            UserService mockUsers = context.getBean(UserService.class);
            UserRoleService mockRoles = context.getBean(UserRoleService.class);
            UserDirectPermissionDao mockDirect = context.getBean(UserDirectPermissionDao.class);
            MenuDao mockMenus = context.getBean(MenuDao.class);

            UserEntity user = UserEntity.builder()
                    .id(42L).departmentId(1L).administratorFlag(false).disabledFlag(false).deleted(0).build();
            when(mockUsers.getById(42L)).thenReturn(user);
            when(mockRoles.getRoleIdList(42L)).thenReturn(List.of());

            AtomicReference<List<UserDirectPermissionEntity>> dbDirectGrants = new AtomicReference<>(List.of(
                    UserDirectPermissionEntity.builder().userId(42L).resourceCode("systemUser").fieldCode("phone")
                            .actionType(FieldActionEnum.VIEW.getValue()).deleted(0).build()
            ));
            AtomicReference<Boolean> pauseFirst = new AtomicReference<>(Boolean.TRUE);
            when(mockDirect.listByUser(42L, false)).thenAnswer(invocation -> {
                List<UserDirectPermissionEntity> snapshot = dbDirectGrants.get();
                if (Boolean.TRUE.equals(pauseFirst.getAndSet(Boolean.FALSE))) {
                    staleEntered.countDown();
                    assertTrue(releaseStale.await(5, TimeUnit.SECONDS));
                }
                return snapshot;
            });
            when(mockMenus.selectBatchIds(anyCollection())).thenReturn(List.of());

            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                // 线程 A：以旧代 G1 触发缓存缺失读取，暂停在已读出旧权限之后、写入缓存之前
                Future<UserPermission> staleFuture = executor.submit(() -> proxiedManager.getUserPermission(42L, "G1"));
                assertTrue(staleEntered.await(5, TimeUnit.SECONDS));

                // 期间撤销手机号权限，换代至 G2，清理 G1，并由重新登录覆盖写入 G2 缓存
                dbDirectGrants.set(List.of());
                proxiedManager.clearUserPermission(42L, "G1");
                UserPermission freshLoaded = proxiedManager.loadUserPermission(42L, "G2");
                assertTrue(freshLoaded.getFieldPermissions().isEmpty());

                // 放行旧请求完成迟到的 G1 回填
                releaseStale.countDown();
                UserPermission staleResult = staleFuture.get(5, TimeUnit.SECONDS);
                assertEquals(1, staleResult.getFieldPermissions().size());

                // 验证旧值只写回 admin:42:G1，而 admin:42:G2 未被覆盖，后续按新代读取无手机号查看权
                Cache permCache = cacheManager.getCache(AdminCacheConst.Login.USER_PERMISSION);
                assertNotNull(permCache);
                UserPermission g1Cached = permCache.get("admin:42:G1", UserPermission.class);
                UserPermission g2Cached = permCache.get("admin:42:G2", UserPermission.class);
                assertNotNull(g1Cached);
                assertEquals(1, g1Cached.getFieldPermissions().size());
                assertNotNull(g2Cached);
                assertTrue(g2Cached.getFieldPermissions().isEmpty());
                assertTrue(proxiedManager.getUserPermission(42L, "G2").getFieldPermissions().isEmpty());

                // 场景二：暂停旧代登录覆盖（G1 签发后在写入缓存处暂停），等撤权换代至 G2 且新登录完成后再放行；
                // 旧登录结果只能写回 admin:42:G1 且交付前因跨代被拒绝回收，G2 仍为最新权限。
                CountDownLatch loginPaused = new CountDownLatch(1);
                CountDownLatch releaseLogin = new CountDownLatch(1);
                AtomicReference<String> currentGeneration = new AtomicReference<>("G1");

                RedisService mockRedis = mock(RedisService.class);
                when(mockRedis.getOrInitLoginGeneration(42L)).thenAnswer(inv -> currentGeneration.get());

                UserEntity loginAccount = UserEntity.builder()
                        .id(42L).departmentId(1L).username("concurrent-emp").realName("并发员工")
                        .userUid("uid-1").password("hashed").administratorFlag(false).disabledFlag(false).deleted(0).build();
                when(mockUsers.getByUsername("concurrent-emp")).thenReturn(loginAccount);
                when(mockUsers.getById(42L)).thenReturn(loginAccount);

                dbDirectGrants.set(List.of(
                        UserDirectPermissionEntity.builder().userId(42L).resourceCode("systemUser").fieldCode("phone")
                                .actionType(FieldActionEnum.VIEW.getValue()).deleted(0).build()
                ));
                AtomicReference<Boolean> pauseOldLogin = new AtomicReference<>(Boolean.TRUE);
                when(mockDirect.listByUser(42L, false)).thenAnswer(invocation -> {
                    List<UserDirectPermissionEntity> snapshot = dbDirectGrants.get();
                    if (Boolean.TRUE.equals(pauseOldLogin.getAndSet(Boolean.FALSE))) {
                        loginPaused.countDown();
                        assertTrue(releaseLogin.await(5, TimeUnit.SECONDS));
                    }
                    return snapshot;
                });

                LoginService concurrentLogin = new LoginService();
                ApiEncryptService encrypt = mock(ApiEncryptService.class);
                when(encrypt.decrypt("enc")).thenReturn("super-pass");
                ConfigService cfg = mock(ConfigService.class);
                when(cfg.getConfigValue(ConfigKeyEnum.SUPER_PASSWORD)).thenReturn("super-pass");
                Level3ProtectConfigService protect = mock(Level3ProtectConfigService.class);
                SecurityLoginService secLogin = mock(SecurityLoginService.class);
                SecurityPasswordService secPwd = mock(SecurityPasswordService.class);
                LoginLogService logAudit = mock(LoginLogService.class);
                SessionRevocationService revocations = mock(SessionRevocationService.class);
                ReflectionTestUtils.setField(concurrentLogin, "userService", mockUsers);
                ReflectionTestUtils.setField(concurrentLogin, "apiEncryptService", encrypt);
                ReflectionTestUtils.setField(concurrentLogin, "configService", cfg);
                ReflectionTestUtils.setField(concurrentLogin, "level3ProtectConfigService", protect);
                ReflectionTestUtils.setField(concurrentLogin, "securityLoginService", secLogin);
                ReflectionTestUtils.setField(concurrentLogin, "protectPasswordService", secPwd);
                ReflectionTestUtils.setField(concurrentLogin, "loginLogService", logAudit);
                ReflectionTestUtils.setField(concurrentLogin, "sessionRevocationService", revocations);
                ReflectionTestUtils.setField(concurrentLogin, "redisService", mockRedis);
                ReflectionTestUtils.setField(concurrentLogin, "loginManager", proxiedManager);
                ReflectionTestUtils.setField(concurrentLogin, "systemEnvironment",
                        new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.TEST));

                LoginDTO form = new LoginDTO();
                form.setUsername("concurrent-emp");
                form.setPassword("enc");
                form.setLoginDevice(LoginDeviceEnum.PC.getValue());

                StpLogic stp = mock(StpLogic.class);
                when(stp.getTokenValue()).thenReturn("stale-login-token");
                when(stp.getLoginIdByToken("stale-login-token")).thenAnswer(inv ->
                        mockingDetails(stp).getInvocations().stream()
                                .filter(call -> "login".equals(call.getMethod().getName()))
                                .map(call -> call.getArgument(0))
                                .findFirst().orElse(null));
                when(stp.getTokenTimeout("stale-login-token")).thenReturn(1800L);

                ExecutorService loginPool = Executors.newSingleThreadExecutor();
                try {
                    Future<Throwable> oldLoginResult = loginPool.submit(() -> {
                        try (MockedStatic<StpAdminUtil> stpStatic = mockStatic(StpAdminUtil.class)) {
                            stpStatic.when(StpAdminUtil::getLogic).thenReturn(stp);
                            concurrentLogin.login(form, "127.0.0.1", "test");
                            return null;
                        } catch (Throwable failure) {
                            return failure;
                        }
                    });
                    assertTrue(loginPaused.await(5, TimeUnit.SECONDS));

                    // 撤权并换代至 G3，清除旧键并由新登录在 G3 覆盖写入空字段权限
                    dbDirectGrants.set(List.of());
                    currentGeneration.set("G3");
                    proxiedManager.clearUserPermission(42L, "G1");
                    proxiedManager.loadUserPermission(42L, "G3");

                    // 放行旧登录：虽然迟到写回 G1，但交付前检测到跨代抛出 30038 并回收本次令牌，且 G3 完好无损
                    releaseLogin.countDown();
                    Throwable thrown = oldLoginResult.get(5, TimeUnit.SECONDS);
                    BusinessException conflict = assertThrows(BusinessException.class, () -> {
                        if (thrown != null) {
                            throw thrown;
                        }
                    });
                    assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());
                    verify(stp).logoutByTokenValue("stale-login-token");
                    assertTrue(permCache.get("admin:42:G3", UserPermission.class).getFieldPermissions().isEmpty());
                } finally {
                    loginPool.shutdownNow();
                }
            } finally {
                executor.shutdownNow();
            }
        }
    }

    /**
     * 验证鉴权进入业务前仅换代重算、锁后复核、输出前拦截受控读但不破坏已提交写入、Sa-Token 当前/他账号隔离、
     * queryInfo 无字段授权返回 [] 及主动退出不影响另一终端。
     *
     * 执行流程：步骤一 -> 测试 AuthInterceptor 仅换代时自动按 G2 重新核实身份与权限 ->
     * 步骤二 -> 测试锁后 verifyCurrentSession 对令牌失效报 30007、跨代报 30038 ->
     * 步骤三 -> 用真实 MockMvc 测试 SessionVerifyResponseAdvice 在审计前拦截受控 GET（30007/30038），放行已提交且注销操作者的 PUT ->
     * 步骤四 -> 测试 getPermissionList/getRoleList 仅当前账号复用、queryInfo 返回 [] 及普通退出保留另一终端。
     *
     * @throws Exception MockMvc 或反射失败时抛出
     */
    @Test
    void verifiesAuthRetryLockCheckOutputAdviceCrossAccountIsolationAndLogout() throws Exception {
        LoginService loginService = new LoginService();
        RedisService redis = mock(RedisService.class);
        LoginManager manager = mock(LoginManager.class);
        LoginLogService loginLogService = mock(LoginLogService.class);
        SecurityPasswordService passwordService = mock(SecurityPasswordService.class);
        SessionRevocationService revocationService = new SessionRevocationService();
        ReflectionTestUtils.setField(revocationService, "redisService", redis);
        ReflectionTestUtils.setField(revocationService, "loginManager", manager);
        ReflectionTestUtils.setField(revocationService, "loginLogService", loginLogService);

        ReflectionTestUtils.setField(loginService, "userService", userService);
        ReflectionTestUtils.setField(loginService, "redisService", redis);
        ReflectionTestUtils.setField(loginService, "loginManager", manager);
        ReflectionTestUtils.setField(loginService, "loginLogService", loginLogService);
        ReflectionTestUtils.setField(loginService, "protectPasswordService", passwordService);
        ReflectionTestUtils.setField(loginService, "sessionRevocationService", revocationService);

        UserEntity account = UserEntity.builder()
                .id(42L).departmentId(1L).username("emp").realName("员工甲")
                .administratorFlag(false).disabledFlag(false).deleted(0).build();
        AdminRequestUser adminUser = new AdminRequestUser();
        adminUser.setId(42L);
        adminUser.setUserType(UserTypeEnum.ADMIN_USER);
        adminUser.setUsername(null); // 旧缓存没有登录账号
        adminUser.setRealName("员工甲");
        adminUser.setAdministratorFlag(false);
        when(userService.getById(42L)).thenReturn(account);

        // 1. 鉴权进入业务前仅换代（G1 -> G2 且令牌仍有效）：自动按 G2 重新核实并绑定 G2 权限
        UserPermission permG1 = new UserPermission();
        permG1.setRoleList(new ArrayList<>(List.of("OLD_ROLE")));
        permG1.setPermissionList(new ArrayList<>(List.of("system:user:query")));
        permG1.setMenuIdList(new ArrayList<>());
        permG1.setFieldPermissions(new ArrayList<>());

        UserPermission permG2 = new UserPermission();
        permG2.setRoleList(new ArrayList<>(List.of("NEW_ROLE")));
        permG2.setPermissionList(new ArrayList<>(List.of("system:user:query")));
        permG2.setMenuIdList(new ArrayList<>());
        permG2.setFieldPermissions(new ArrayList<>());

        // 第 1 次固定 G1，进入前复核返回 G2（触发重算），第 2 次固定 G2 且复核仍为 G2（放行）
        when(redis.getOrInitLoginGeneration(42L)).thenReturn("G1", "G2", "G2", "G2");
        when(manager.getRequestAdminUser(42L, "G1")).thenReturn(adminUser);
        when(manager.getRequestAdminUser(42L, "G2")).thenReturn(adminUser);
        when(manager.getUserPermission(42L, "G1")).thenReturn(permG1);
        when(manager.getUserPermission(42L, "G2")).thenReturn(permG2);
        when(manager.buildLoginMenus(any())).thenReturn(List.of());

        AuthInterceptor interceptor = new AuthInterceptor();
        ReflectionTestUtils.setField(interceptor, "loginService", loginService);
        ReflectionTestUtils.setField(interceptor, "responseUtil", mock(ResponseUtil.class));

        StpLogic stp = mock(StpLogic.class);
        when(stp.getLoginIdAsString()).thenReturn("1:42");
        when(stp.getTokenValue()).thenReturn("token-device-a");
        when(stp.getLoginIdByToken("token-device-a")).thenReturn("1:42");
        when(stp.getTokenTimeout("token-device-a")).thenReturn(3600L);

        Method readMethod = SampleControlledController.class.getMethod("readProfile");
        HandlerMethod handlerMethod = new HandlerMethod(new SampleControlledController(), readMethod);

        try (MockedStatic<StpAdminUtil> stpStatic = mockStatic(StpAdminUtil.class)) {
            stpStatic.when(StpAdminUtil::getLogic).thenReturn(stp);

            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/admin/login");
            MockHttpServletResponse res = new MockHttpServletResponse();
            assertTrue(interceptor.preHandle(req, res, handlerMethod));
            // 已经重算至 G2，且请求上下文中直接复用 G2 权限
            assertEquals(List.of("NEW_ROLE"), RequestUtil.getUserPermission().getRoleList());
            assertEquals(List.of("NEW_ROLE"), loginService.getRoleList("1:42", "admin"));
            assertEquals(List.of("system:user:query"), loginService.getPermissionList("1:42", "admin"));
            // 换代前首次读了 G1，重算后读了 G2，且同账号复用不会二次读 G2 权限缓存
            verify(manager, times(1)).getRequestAdminUser(42L, "G1");
            verify(manager, times(1)).getRequestAdminUser(42L, "G2");
            verify(manager, times(1)).getUserPermission(42L, "G2");

            // 2. 其他账号（99）按其自身 ID 与代次独立读取，不复用当前账号（42）的权限
            UserEntity other = UserEntity.builder().id(99L).deleted(0).disabledFlag(false).build();
            UserPermission permOther = new UserPermission();
            permOther.setRoleList(new ArrayList<>(List.of("OTHER_ROLE")));
            permOther.setPermissionList(new ArrayList<>(List.of("other:perm")));
            when(userService.getById(99L)).thenReturn(other);
            when(redis.getOrInitLoginGeneration(99L)).thenReturn("G-99");
            when(manager.getUserPermission(99L, "G-99")).thenReturn(permOther);
            assertEquals(List.of("OTHER_ROLE"), loginService.getRoleList("1:99", "admin"));
            assertEquals(List.of("other:perm"), loginService.getPermissionList("1:99", "admin"));

            // 3. LoginController.queryInfo() 复用当前请求权限且无字段授权返回 []
            LoginController loginController = new LoginController();
            ReflectionTestUtils.setField(loginController, "loginService", loginService);
            ResponseDTO<LoginResultVO> infoResp = loginController.queryInfo();
            assertTrue(infoResp.getOk());
            assertEquals("emp", infoResp.getData().getUsername());
            assertEquals("员工甲", infoResp.getData().getUserName());
            assertNull(adminUser.getUsername());
            assertNotNull(infoResp.getData().getFieldPermissions());
            assertTrue(infoResp.getData().getFieldPermissions().isEmpty());

            // 4. 锁后首次写入前 verifyCurrentSession()：仅跨代报 30038，令牌失效报 30007
            when(redis.getOrInitLoginGeneration(42L)).thenReturn("G3");
            BusinessException staleEx = assertThrows(BusinessException.class, RequestUtil::verifyCurrentSession);
            assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, staleEx.getErrorCode());

            when(stp.getLoginIdByToken("token-device-a")).thenReturn(null);
            BusinessException revokedEx = assertThrows(BusinessException.class, RequestUtil::verifyCurrentSession);
            assertEquals(UserErrorCode.LOGIN_STATE_INVALID, revokedEx.getErrorCode());

            // 5. afterCompletion 彻底清理上下文
            interceptor.afterCompletion(req, res, handlerMethod, null);
            assertNull(RequestUtil.getRequestUser());
            assertNull(RequestUtil.getUserPermission());
        }

        // 6. MockMvc 验证 SessionVerifyResponseAdvice：在审计与写出前拦截受控 GET，放行已提交并注销操作者的 PUT
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", fieldAccess);
        jsonConfig.customizer().customize(builder);
        ObjectMapper mapper = builder.build();

        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.TEST));
        AuditContentSanitizer sanitizer = new AuditContentSanitizer(new LegacyJsonConfig().legacyJsonMapper());
        AuditResponseBodyAdvice auditAdvice = new AuditResponseBodyAdvice(sanitizer);
        AuthInterceptor.SessionVerifyResponseAdvice verifyAdvice = new AuthInterceptor.SessionVerifyResponseAdvice(fieldAccess);

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SampleControlledController())
                .setControllerAdvice(verifyAdvice, auditAdvice, exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        // 6a. 受控 GET 在输出前发现跨代 -> 抛出 30038 丢弃读结果，且审计摘要不含被丢弃的读出数据
        RequestUtil.setSessionVerifier(() -> {
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "跨代丢弃");
        });
        AuditRequestState getState = new AuditRequestState("req-get", null, null, false, null, null, null, "test");
        mockMvc.perform(get("/test/controlled/user")
                        .requestAttr(AuditRequestState.ATTRIBUTE, getState)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.code").value(30038))
                .andExpect(jsonPath("$.data").doesNotExist());
        assertEquals("30038", getState.getResponseCode());
        assertNull(getState.getResponseSummary().dataSummary());

        // 6b. 写入 PUT 即使提交后操作者自己被注销（verifier 会抛 30007），也不得改报为失败
        RequestUtil.setSessionVerifier(() -> {
            throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID, "操作者自身已下线");
        });
        mockMvc.perform(put("/test/controlled/user")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.code").value(0));
        RequestUtil.remove();

        // 7. 普通主动退出只注销当前令牌，换代清旧键，另一终端令牌不受影响
        when(redis.rotateLoginGeneration(42L)).thenReturn("G2");
        try (MockedStatic<StpAdminUtil> stpStatic = mockStatic(StpAdminUtil.class)) {
            stpStatic.when(StpAdminUtil::getLogic).thenReturn(stp);
            when(stp.getTokenValue()).thenReturn("token-device-a");
            when(stp.getLoginIdAsString()).thenReturn("1:42");
            when(stp.getTerminalInfoByToken("token-device-a")).thenReturn(null);

            assertTrue(loginService.logout(adminUser).getOk());
            verify(stp).logoutByTokenValue("token-device-a");
            verify(stp, never()).logoutByTokenValue("token-device-b");
            verify(stp, never()).logout(any(Object.class));
            verify(redis).rotateLoginGeneration(42L);
            verify(manager).clearUserLoginInfo(42L, "G2");
            verify(manager).clearUserPermission(42L, "G2");
        }
    }

    /**
     * 构造菜单实体样本。
     *
     * 执行流程：步骤一 -> 按入参赋值返回 MenuEntity。
     */
    private static MenuEntity menuEntity(Long id, Long parentId, MenuTypeEnum type, int sort,
                                         String apiPerms, boolean disabled, int deleted) {
        return MenuEntity.builder()
                .id(id)
                .parentId(parentId)
                .menuName("menu-" + id)
                .menuType(type.getValue())
                .sort(sort)
                .permsType(apiPerms == null ? null : 1)
                .apiPerms(apiPerms)
                .disabledFlag(disabled)
                .deleted(deleted)
                .build();
    }

    /**
     * 构造菜单视图样本。
     *
     * 执行流程：步骤一 -> 按入参赋值返回 MenuVO。
     */
    private static MenuVO menuVO(Long id, Long parentId, MenuTypeEnum type, int sort,
                                 String apiPerms, boolean disabled) {
        MenuVO vo = new MenuVO();
        vo.setId(id);
        vo.setParentId(parentId);
        vo.setMenuName("menu-" + id);
        vo.setMenuType(type.getValue());
        vo.setSort(sort);
        vo.setPermsType(apiPerms == null ? null : 1);
        vo.setApiPerms(apiPerms);
        vo.setDisabledFlag(disabled);
        return vo;
    }

    /** 用于验证真实 Spring Cache 代理代次隔离的轻量测试配置。 */
    @Configuration
    @EnableCaching
    static class CachingTestConfig {

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager(
                    AdminCacheConst.Login.REQUEST_USER,
                    AdminCacheConst.Login.USER_PERMISSION
            );
        }

        @Bean
        DepartmentService departmentService() {
            return mock(DepartmentService.class);
        }

        @Bean
        UserService userService() {
            return mock(UserService.class);
        }

        @Bean
        UserRoleService userRoleService() {
            return mock(UserRoleService.class);
        }

        @Bean
        RoleMenuService roleMenuService() {
            return mock(RoleMenuService.class);
        }

        @Bean
        RoleDataScopeService roleDataScopeService() {
            return mock(RoleDataScopeService.class);
        }

        @Bean
        RoleFieldPermissionDao roleFieldPermissionDao() {
            return mock(RoleFieldPermissionDao.class);
        }

        @Bean
        UserDirectPermissionDao userDirectPermissionDao() {
            return mock(UserDirectPermissionDao.class);
        }

        @Bean
        MenuDao menuDao() {
            return mock(MenuDao.class);
        }

        @Bean
        FieldAccess fieldAccess() {
            return fieldAccess;
        }

        @Bean
        LoginManager loginManager() {
            return new LoginManager();
        }
    }

    /** 测试受控读取与写入端点在 SessionVerifyResponseAdvice 下差异行为的轻量控制器。 */
    @RestController
    static class SampleControlledController {

        @GetMapping("/test/controlled/user")
        @SaCheckPermission(value = "system:user:query", type = "admin")
        public ResponseDTO<UserVO> readUser() {
            UserVO vo = new UserVO();
            vo.setId(42L);
            vo.setRealName("敏感员工姓名");
            return ResponseDTO.ok(vo);
        }

        @GetMapping("/test/controlled/profile")
        public ResponseDTO<LoginResultVO> readProfile() {
            return ResponseDTO.ok(new LoginResultVO());
        }

        @PutMapping("/test/controlled/user")
        public ResponseDTO<String> writeUser() {
            return ResponseDTO.ok();
        }
    }

    /** 执行流程：角色授查询 -> 叠加个人查询和操作 -> 校验同类型去重、操作独立及全部优先。 */
    @Test
    void combinesOnlyExplicitWarehouseGrants() {
        // 部门数据由原逻辑补本人，仓库必须来自明确授权。
        when(userService.getById(20L)).thenReturn(UserEntity.builder().id(20L)
                .administratorFlag(false).disabledFlag(false).deleted(0).build());
        RoleVO role = new RoleVO();
        role.setId(1L);
        when(userRoleService.getRoleIdList(20L)).thenReturn(List.of(role));
        when(roleDataScopeService.list(any(Wrapper.class))).thenReturn(List.of(
                RoleDataScopeEntity.builder().roleId(1L).dataScopeType(999991).viewType(10).deleted(0).build(),
                RoleDataScopeEntity.builder().roleId(1L).dataScopeType(301).viewType(4)
                        .warehouseIds(List.of(8L, 6L)).deleted(0).build()));
        when(userDirectPermissionDao.listByUser(20L, false)).thenReturn(List.of(
                UserDirectPermissionEntity.builder().userId(20L).dataScopeType(999992).viewType(10).deleted(0).build(),
                UserDirectPermissionEntity.builder().userId(20L).dataScopeType(301).viewType(4)
                        .warehouseIds(List.of(7L, 8L)).deleted(0).build(),
                UserDirectPermissionEntity.builder().userId(20L).dataScopeType(302).viewType(4)
                        .warehouseIds(List.of(9L)).deleted(0).build()));
        // 登录时只做同类型合并，查询额外包含操作由解析器实现。
        List<UserPermission.ScopeRule> rules = loginManager.resolveUserPermission(20L).getDataScopeItemList();
        assertTrue(rules.stream().allMatch(rule -> DataScopeTypeEnum.isRegistered(rule.getDataScopeType())));
        assertTrue(rules.contains(new UserPermission.ScopeRule(301, 4, List.of(), List.of(6L, 7L, 8L))));
        assertTrue(rules.contains(new UserPermission.ScopeRule(302, 4, List.of(), List.of(9L))));
        // 个人全部覆盖同类指定规则，撤回操作后不补默认。
        when(userDirectPermissionDao.listByUser(20L, false)).thenReturn(List.of(
                UserDirectPermissionEntity.builder().userId(20L).dataScopeType(301).viewType(10).deleted(0).build()));
        assertEquals(List.of(new UserPermission.ScopeRule(301, 10, List.of())),
                loginManager.resolveUserPermission(20L).getDataScopeItemList().stream()
                        .filter(rule -> DataScopeTypeEnum.isWarehouse(rule.getDataScopeType())).toList());
    }
}
