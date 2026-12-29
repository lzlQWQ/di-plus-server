package com.diluxue.diplus.boot.module.system.user.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeService;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuSimpleTreeVO;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserDirectPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserDirectPermissionVO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户个人直接授权范围校验、按项并发原值控制、显式 null 与缺键区分、同主键恢复及与菜单删除竞争单元测试。
 *
 * @author lzl
 * @since 2026/12/21
 */
class UserDirectPermissionTest {

    /** 操作管理员主键。 */
    private static final Long OPERATOR_ID = 100L;

    /** 管理范围内的目标员工主键。 */
    private static final Long TARGET_USER_ID = 2001L;

    /** 越界或已删除的目标员工主键。 */
    private static final Long OUT_OF_SCOPE_USER_ID = 9999L;

    /** 可授予的操作节点主键。 */
    private static final Long POINT_MENU_ID = 107L;

    /** 目录节点主键（个人授权禁止新授予）。 */
    private static final Long CATALOG_MENU_ID = 1L;

    private ObjectMapper objectMapper;
    private FieldAccess fieldAccess;
    private UserDao userDao;
    private MenuDao menuDao;
    private UserDirectPermissionDao userDirectPermissionDao;
    private DepartmentService departmentService;
    private DataScopeService dataScopeService;
    private RoleMenuService roleMenuService;
    private UserService userService;
    private DataScopeResolver dataScopeResolver;
    private DataScopeOperations dataScopeOperations;
    private LoginManager loginManager;
    private SessionRevocationService sessionRevocationService;

    private UserDirectPermissionServiceImpl service;

    /**
     * 初始化实体元数据、真实 FieldAccess 与个人授权服务协作者桩。
     *
     * <p>执行流程：步骤一 -> 注册实体表元数据 ->
     * 步骤二 -> 构造服务实例并配置默认操作者范围、目标员工及目录桩。</p>
     */
    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, UserDirectPermissionEntity.class);
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);

        objectMapper = new ObjectMapper();
        fieldAccess = new FieldAccess(UserVO.class);
        userDao = mock(UserDao.class);
        menuDao = mock(MenuDao.class);
        userDirectPermissionDao = mock(UserDirectPermissionDao.class);
        departmentService = mock(DepartmentService.class);
        dataScopeService = new DataScopeService(departmentService);
        roleMenuService = mock(RoleMenuService.class);
        userService = mock(UserService.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        dataScopeOperations = new DataScopeOperations(dataScopeResolver);
        loginManager = mock(LoginManager.class);
        sessionRevocationService = mock(SessionRevocationService.class);

        ResolvedDataScope operatorScope = new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, OPERATOR_ID, List.of(10L, 20L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(operatorScope);

        UserEntity targetUser = UserEntity.builder()
                .id(TARGET_USER_ID).departmentId(10L).administratorFlag(false).disabledFlag(false).build();
        when(userDao.lockTarget(TARGET_USER_ID, operatorScope)).thenReturn(targetUser);
        when(userDao.lockTarget(OUT_OF_SCOPE_USER_ID, operatorScope)).thenReturn(null);
        when(departmentService.existsDepartment(10L)).thenReturn(true);
        when(departmentService.existsDepartment(20L)).thenReturn(true);
        when(departmentService.existsDepartment(999L)).thenReturn(false);

        MenuSimpleTreeVO treeNode = new MenuSimpleTreeVO();
        treeNode.setId(POINT_MENU_ID);
        treeNode.setMenuName("个人授权");
        treeNode.setMenuType(MenuTypeEnum.POINTS.getValue());
        treeNode.setChildren(List.of());
        when(roleMenuService.getMenuTree()).thenReturn(List.of(treeNode));

        when(menuDao.lockByIds(Set.of(POINT_MENU_ID))).thenReturn(List.of(
                MenuEntity.builder().id(POINT_MENU_ID).menuType(MenuTypeEnum.POINTS.getValue())
                        .disabledFlag(false).deleted(0).build()
        ));
        when(menuDao.lockByIds(Set.of(CATALOG_MENU_ID))).thenReturn(List.of(
                MenuEntity.builder().id(CATALOG_MENU_ID).menuType(MenuTypeEnum.CATALOG.getValue())
                        .disabledFlag(false).deleted(0).build()
        ));

        service = new UserDirectPermissionServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", userDirectPermissionDao);
        ReflectionTestUtils.setField(service, "userDao", userDao);
        ReflectionTestUtils.setField(service, "menuDao", menuDao);
        ReflectionTestUtils.setField(service, "fieldAccess", fieldAccess);
        ReflectionTestUtils.setField(service, "dataScopeService", dataScopeService);
        ReflectionTestUtils.setField(service, "roleMenuService", roleMenuService);
        ReflectionTestUtils.setField(service, "userService", userService);
        ReflectionTestUtils.setField(service, "dataScopeOperations", dataScopeOperations);
        ReflectionTestUtils.setField(service, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(service, "loginManager", loginManager);
        ReflectionTestUtils.setField(service, "sessionRevocationService", sessionRevocationService);
    }

    /**
     * 清理线程上下文与 HTTP 请求属性。
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
        RequestContextHolder.resetRequestAttributes();
    }

    /**
     * 验证个人授权查询直接组装三类目录、不依赖部门管理查询接口、按目标身份重算有效权限且越界目标被拒绝，
     * 并验证操作者可给自己授予自身尚未拥有的权限、保存响应序列化不含三类目录键。
     *
     * <p>执行流程：步骤一 -> 越界目标 query/update 均抛 30002 ->
     * 步骤二 -> 范围内目标 query 返回三类目录与双集合，且部门服务未调 queryTree/queryList ->
     * 步骤三 -> 操作者给本人（OPERATOR_ID）授予其原先没有的手机号查看权成功，保存结果 JSON 不含目录键。</p>
     */
    @Test
    void enforcesTargetScopeAllowsSelfGrantAndOmitsCatalogsOnUpdateResponse() throws Exception {
        // 1. 越界或已删除目标：query 与 update 均拒绝
        when(userService.getOne(any())).thenReturn(null);
        BusinessException queryDenied = assertThrows(BusinessException.class, () -> service.query(OUT_OF_SCOPE_USER_ID));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, queryDenied.getErrorCode());

        UserDirectPermissionUpdateDTO outOfScopeUpdate = updateDto(OUT_OF_SCOPE_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, false, true)
        ));
        BusinessException updateDenied = assertThrows(BusinessException.class, () -> service.update(outOfScopeUpdate));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, updateDenied.getErrorCode());

        // 2. 范围内目标查询：直接组装三类目录，有效集合通过目标账号重算且不读写登录缓存
        UserEntity target = UserEntity.builder()
                .id(TARGET_USER_ID).departmentId(10L).administratorFlag(false).disabledFlag(false).build();
        when(userService.getOne(any())).thenReturn(target);
        when(userDirectPermissionDao.listByUser(TARGET_USER_ID, false)).thenReturn(List.of());
        UserPermission effective = emptyPermission();
        effective.setMenuIdList(List.of(POINT_MENU_ID));
        when(loginManager.resolveUserPermission(TARGET_USER_ID)).thenReturn(effective);
        ResolvedDataScope resolvedScope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, TARGET_USER_ID, List.of());
        when(dataScopeResolver.resolveFor(target, DataScopeTypeEnum.USER, effective)).thenReturn(resolvedScope);
        when(dataScopeResolver.toEffectiveScopeRules(DataScopeTypeEnum.USER, resolvedScope))
                .thenReturn(List.of(new UserPermission.ScopeRule(1, 0, List.of())));

        UserDirectPermissionVO queried = service.query(TARGET_USER_ID);
        assertEquals(TARGET_USER_ID, queried.getUserId());
        assertNotNull(queried.getMenuTreeList());
        assertNotNull(queried.getDataScopeList());
        assertNotNull(queried.getFieldGroups());
        assertEquals(List.of(POINT_MENU_ID), queried.getEffectivePermissions().getMenuIdList());
        // 验证未依赖部门管理查询接口，也未调用登录缓存读写方法
        verify(departmentService, never()).queryTree();
        verify(departmentService, never()).queryList();
        verify(loginManager, never()).loadUserPermission(any(), any());
        verify(loginManager, never()).getUserPermission(any(), any());

        // 3. 管理员有权给本人授予目录中自己尚无的权限，且保存响应 JSON 不含目录键
        ResolvedDataScope operatorScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        UserEntity selfEntity = UserEntity.builder()
                .id(OPERATOR_ID).departmentId(10L).administratorFlag(false).disabledFlag(false).build();
        when(userDao.lockTarget(OPERATOR_ID, operatorScope)).thenReturn(selfEntity);
        Map<String, UserDirectPermissionEntity> selfStore = new LinkedHashMap<>();
        bindDirectStore(OPERATOR_ID, selfStore, new AtomicLong(8000L));
        when(loginManager.resolveUserPermission(OPERATOR_ID)).thenReturn(emptyPermission());
        when(dataScopeResolver.resolveFor(eq(selfEntity), eq(DataScopeTypeEnum.USER), any()))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, OPERATOR_ID, List.of()));
        when(dataScopeResolver.toEffectiveScopeRules(eq(DataScopeTypeEnum.USER), any()))
                .thenReturn(List.of(new UserPermission.ScopeRule(1, 0, List.of())));

        UserDirectPermissionVO saved = service.update(updateDto(OPERATOR_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forField(
                        "systemUser", "phone",
                        new UserDirectPermissionUpdateDTO.FieldState(false, false),
                        new UserDirectPermissionUpdateDTO.FieldState(true, false))
        )));
        assertNull(saved.getMenuTreeList());
        assertNull(saved.getDataScopeList());
        assertNull(saved.getFieldGroups());
        JsonNode serialized = objectMapper.readTree(objectMapper.writeValueAsString(saved));
        assertFalse(serialized.has("menuTreeList"));
        assertFalse(serialized.has("dataScopeList"));
        assertFalse(serialized.has("fieldGroups"));
        assertTrue(serialized.has("directPermissions"));
        assertTrue(serialized.has("effectivePermissions"));
        verify(sessionRevocationService).refreshPermissionsAfterCommit(List.of(selfEntity));
    }

    /**
     * 验证 JSON 反序列化严格区分范围显式 {@code null} 与缺键（缺 before 或缺 after 均报 30001），
     * 并拒绝未知字段、混合定位、非法部门、只改不看、只读字段修改及目录节点授予。
     *
     * <p>执行流程：步骤一 -> 分别反序列化缺键、显式 null、未知键、混合定位 JSON 核对 DTO 解析与 30001 拒绝 ->
     * 步骤二 -> 验证非法部门、只改不看、只读字段修改和目录节点均整批报 30001 且零写入、零权限刷新。</p>
     */
    @Test
    void distinguishesExplicitNullFromMissingKeyAndRejectsMalformedBatch() throws Exception {
        // 1. 显式 before: null（原来未设）与 after: {viewType: 0} 合法解析
        String explicitNullJson = """
                {
                  "userId": "2001",
                  "changes": [
                    {
                      "dataScopeType": 1,
                      "before": null,
                      "after": {"viewType": 0, "departmentIds": []}
                    }
                  ]
                }
                """;
        UserDirectPermissionUpdateDTO validNullDto = objectMapper.readValue(
                explicitNullJson, UserDirectPermissionUpdateDTO.class);
        assertEquals(1, validNullDto.getChanges().size());
        assertTrue(validNullDto.getChanges().get(0).isBeforePresent());
        assertTrue(validNullDto.getChanges().get(0).isAfterPresent());
        assertNull(validNullDto.getChanges().get(0).getBeforeScope());
        assertEquals(0, validNullDto.getChanges().get(0).getAfterScope().getViewType());

        // 2. 缺 before 键或缺 after 键必须报 30001
        List<String> invalidJsons = List.of(
                """
                {"userId":"2001","changes":[{"dataScopeType":1,"after":{"viewType":0,"departmentIds":[]}}]}
                """,
                """
                {"userId":"2001","changes":[{"dataScopeType":1,"before":null}]}
                """,
                """
                {"userId":"2001","changes":[{"menuId":"107","dataScopeType":1,"before":false,"after":true}]}
                """,
                """
                {"userId":"2001","changes":[{"menuId":"107","before":null,"after":true}]}
                """,
                """
                {"userId":"2001","changes":[{"menuId":"107","before":false,"after":true,"extra":"bad"}]}
                """
        );
        for (String json : invalidJsons) {
            UserDirectPermissionUpdateDTO dto = objectMapper.readValue(json, UserDirectPermissionUpdateDTO.class);
            BusinessException ex = assertThrows(BusinessException.class, () -> service.update(dto));
            assertEquals(UserErrorCode.PARAM_ERROR, ex.getErrorCode());
        }

        // 3. 混入不存在部门、只改不看、只读字段修改、重复定位、授予目录节点全部整批报 30001
        when(userDirectPermissionDao.listByUser(TARGET_USER_ID, true)).thenReturn(List.of());
        List<UserDirectPermissionUpdateDTO> invalidDomainRequests = List.of(
                updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forScope(1, null,
                                new UserDirectPermissionUpdateDTO.ScopeState(3, List.of(999L)))
                )),
                updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forField("systemUser", "phone",
                                new UserDirectPermissionUpdateDTO.FieldState(false, false),
                                new UserDirectPermissionUpdateDTO.FieldState(false, true))
                )),
                updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forField("systemUser", "avatar",
                                new UserDirectPermissionUpdateDTO.FieldState(false, false),
                                new UserDirectPermissionUpdateDTO.FieldState(true, true))
                )),
                updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, false, true),
                        UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, false, false)
                )),
                // 目录节点（CATALOG）不可作为个人授权新授予
                updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forMenu(CATALOG_MENU_ID, false, true)
                ))
        );
        for (UserDirectPermissionUpdateDTO request : invalidDomainRequests) {
            BusinessException ex = assertThrows(BusinessException.class, () -> service.update(request));
            assertEquals(UserErrorCode.PARAM_ERROR, ex.getErrorCode());
        }
        verify(userDirectPermissionDao, never()).insert(any(UserDirectPermissionEntity.class));
        verify(userDirectPermissionDao, never()).batchInsertFields(anyList());
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());
    }

    /**
     * 验证不同个人项先后成功、同项冲突报 30038、指定部门仅重排不写、撤销最后一项后再授权复用原主键、
     * 菜单被并发删除后新授权被锁后拒绝、写入失败回滚及 30039 清理失败仍可读已提交数据。
     *
     * <p>执行流程：步骤一 -> 管理员甲授菜单、管理员乙授指定部门 [10, 20] 先后成功 ->
     * 步骤二 -> 指定部门仅重排 [20, 10] 不写库不刷新权限 ->
     * 步骤三 -> 范围改为仅本人（0）显式清空 department_ids，随后撤销为 null 触发本人权限刷新，再授同一范围复用原行 ID ->
     * 步骤四 -> 撤销个人最后一项后再次授予复用原菜单行 ID，且并发菜单已删除时锁定结果为空拒绝授予 ->
     * 步骤五 -> 模拟写入影响行数 0 回滚、30039 清理失败保留已提交结果与审计状态。</p>
     */
    @Test
    void supportsDisjointSavesRestoreSameRowIdMenuDeleteRaceRollbackAnd30039() {
        Map<String, UserDirectPermissionEntity> store = new LinkedHashMap<>();
        AtomicLong idSeq = new AtomicLong(9000L);
        bindDirectStore(TARGET_USER_ID, store, idSeq);
        when(loginManager.resolveUserPermission(TARGET_USER_ID)).thenReturn(emptyPermission());
        when(dataScopeResolver.resolveFor(any(), eq(DataScopeTypeEnum.USER), any()))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, TARGET_USER_ID, List.of()));
        when(dataScopeResolver.toEffectiveScopeRules(eq(DataScopeTypeEnum.USER), any()))
                .thenReturn(List.of(new UserPermission.ScopeRule(1, 0, List.of())));
        AuditRequestState auditState = attachAuditRequest("PUT", "/admin/user/direct-permissions");

        // 1. 管理员甲授予菜单 107，管理员乙并发授予指定部门 [10, 20]，不同项先后成功
        service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, false, true)
        )));
        service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forScope(1, null,
                        new UserDirectPermissionUpdateDTO.ScopeState(3, List.of(20L, 10L)))
        )));
        Long originalMenuRowId = store.get("M:" + POINT_MENU_ID).getId();
        Long originalScopeRowId = store.get("S:1").getId();
        assertEquals(List.of(10L, 20L), store.get("S:1").getDepartmentIds());
        verify(sessionRevocationService, times(2)).refreshPermissionsAfterCommit(anyCollection());

        // 2. 同项原值冲突报 30038
        BusinessException conflict = assertThrows(BusinessException.class, () ->
                service.update(updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, false, true)
                ))));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());

        // 3. 指定部门仅重排顺序（[20, 10] vs [10, 20]）无实际差异，不写库、不刷新权限
        service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forScope(1,
                        new UserDirectPermissionUpdateDTO.ScopeState(3, List.of(10L, 20L)),
                        new UserDirectPermissionUpdateDTO.ScopeState(3, List.of(20L, 10L)))
        )));
        verify(sessionRevocationService, times(2)).refreshPermissionsAfterCommit(anyCollection());

        // 4. 指定部门改为仅本人（viewType=0），显式置空 department_ids，随后撤销为 null，再恢复复用原主键
        service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forScope(1,
                        new UserDirectPermissionUpdateDTO.ScopeState(3, List.of(10L, 20L)),
                        new UserDirectPermissionUpdateDTO.ScopeState(0, List.of()))
        )));
        assertEquals(0, store.get("S:1").getViewType());
        assertNull(store.get("S:1").getDepartmentIds());

        // 撤销范围与菜单（删除最后一项），均只刷新该员工本人的权限
        UserDirectPermissionVO afterRevokeAll = service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forScope(1,
                        new UserDirectPermissionUpdateDTO.ScopeState(0, List.of()), null),
                UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, true, false)
        )));
        assertTrue(afterRevokeAll.getDirectPermissions().getMenuIdList().isEmpty());
        assertTrue(afterRevokeAll.getDirectPermissions().getDataScopeItemList().isEmpty());

        // 再次授予同一范围和同一菜单，复用原行主键调用 restore
        service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forScope(1, null,
                        new UserDirectPermissionUpdateDTO.ScopeState(3, List.of(10L))),
                UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, false, true)
        )));
        assertEquals(originalScopeRowId, store.get("S:1").getId());
        assertEquals(List.of(10L), store.get("S:1").getDepartmentIds());
        assertEquals(originalMenuRowId, store.get("M:" + POINT_MENU_ID).getId());
        assertFalse(auditState.getGrantChanges().isEmpty());

        // 5. 多层菜单删除与新授权竞争：删除先提交导致 lockByIds 返回空，新授权拒绝不写入
        Long deletedChildMenuId = 888L;
        when(menuDao.lockByIds(Set.of(deletedChildMenuId))).thenReturn(List.of());
        BusinessException menuDeleted = assertThrows(BusinessException.class, () ->
                service.update(updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forMenu(deletedChildMenuId, false, true)
                ))));
        assertEquals(UserErrorCode.PARAM_ERROR, menuDeleted.getErrorCode());
        assertNull(store.get("M:" + deletedChildMenuId));

        // 6. 写入失败（insert 返回 0）触发整批回滚且不调用权限刷新
        UserDirectPermissionDao failingDao = mock(UserDirectPermissionDao.class);
        SessionRevocationService neverRevoke = mock(SessionRevocationService.class);
        UserDirectPermissionServiceImpl failService = new UserDirectPermissionServiceImpl();
        ReflectionTestUtils.setField(failService, "baseMapper", failingDao);
        ReflectionTestUtils.setField(failService, "userDao", userDao);
        ReflectionTestUtils.setField(failService, "menuDao", menuDao);
        ReflectionTestUtils.setField(failService, "fieldAccess", fieldAccess);
        ReflectionTestUtils.setField(failService, "dataScopeService", dataScopeService);
        ReflectionTestUtils.setField(failService, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(failService, "loginManager", loginManager);
        ReflectionTestUtils.setField(failService, "sessionRevocationService", neverRevoke);
        when(failingDao.listByUser(TARGET_USER_ID, true)).thenReturn(List.of());
        when(failingDao.insert(any(UserDirectPermissionEntity.class))).thenReturn(0);

        BusinessException writeFail = assertThrows(BusinessException.class, () ->
                failService.update(updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forMenu(POINT_MENU_ID, false, true)
                ))));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, writeFail.getErrorCode());
        verify(neverRevoke, never()).refreshPermissionsAfterCommit(anyCollection());

        // 7. 30039 清理失败仍能查到已提交的新字段授权，且审计保留 committed=true
        AuditRequestState state30039 = attachAuditRequest("PUT", "/admin/user/direct-permissions");
        doAnswer(invocation -> {
            state30039.finishGrantChanges(true, List.of(TARGET_USER_ID));
            throw new BusinessException(UserErrorCode.SESSION_CLEANUP_INCOMPLETE, "清理失败",
                    new SessionRevocationService.CleanupFailureData(List.of(TARGET_USER_ID)));
        }).when(sessionRevocationService).refreshPermissionsAfterCommit(anyCollection());

        BusinessException cleanupEx = assertThrows(BusinessException.class, () ->
                service.update(updateDto(TARGET_USER_ID, List.of(
                        UserDirectPermissionUpdateDTO.ChangeItem.forField("systemUser", "email",
                                new UserDirectPermissionUpdateDTO.FieldState(false, false),
                                new UserDirectPermissionUpdateDTO.FieldState(true, false))
                ))));
        assertEquals(UserErrorCode.SESSION_CLEANUP_INCOMPLETE, cleanupEx.getErrorCode());
        assertEquals(DeletedEnum.NOT_DELETED.getValue(),
                store.get("F:systemUser\0email\0" + FieldActionEnum.VIEW.getValue()).getDeleted());
        AuditRequestState.GrantChangeAudit snapshot = state30039.snapshotGrantChanges();
        assertNotNull(snapshot);
        assertTrue(snapshot.committed());
        assertEquals(List.of(TARGET_USER_ID), snapshot.failedUserIds());
    }

    /**
     * 个人授权按动作行而非字段数拆批，末批写入不足时中止保存。
     *
     * <p>执行流程：步骤一 -> 构造 250 个查看和修改授权及一个查看授权 ->
     * 步骤二 -> 首批写入成功，末批少写一行，核对冲突错误且不刷新权限。</p>
     */
    @Test
    void splitsFieldActionsAtFiveHundredAndRejectsIncompleteLastBatch() {
        // 模拟可授权字段目录，使批次边界不依赖实际业务目录的增长。
        FieldAccess catalog = mock(FieldAccess.class);
        when(catalog.definition(eq("resource"), any())).thenAnswer(invocation ->
                new FieldAccess.Definition("resource", "资源", invocation.getArgument(1), "字段", true));
        ReflectionTestUtils.setField(service, "fieldAccess", catalog);
        // 前 250 个字段每个占两行，最后一个字段只占一行。
        List<UserDirectPermissionUpdateDTO.ChangeItem> changes = new ArrayList<>();
        for (int i = 0; i <= 250; i++) {
            changes.add(UserDirectPermissionUpdateDTO.ChangeItem.forField("resource", "field" + i,
                    new UserDirectPermissionUpdateDTO.FieldState(false, false),
                    new UserDirectPermissionUpdateDTO.FieldState(true, i < 250)));
        }
        // 记录每条新增 SQL 的动作数，并让最后一批实际写入零行。
        List<Integer> sizes = new ArrayList<>();
        when(userDirectPermissionDao.batchInsertFields(anyList())).thenAnswer(invocation -> {
            // 同一字段的查看和修改必须拆成独立记录。
            List<UserDirectPermissionEntity> rows = invocation.getArgument(0);
            sizes.add(rows.size());
            return sizes.size() == 1 ? rows.size() : 0;
        });
        // 写入失败必须终止保存，不得继续按成功处理。
        BusinessException failure = assertThrows(BusinessException.class,
                () -> service.update(updateDto(TARGET_USER_ID, changes)));
        assertEquals(List.of(500, 1), sizes);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, failure.getErrorCode());
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());
    }

    /**
     * 未登记范围不能阻塞个人授权，也不能被请求修改。
     * 执行流程：准备未知历史范围 -> 查询并保存已登记项 -> 验证旧行仍在且拒绝撤销未知项。
     */
    @Test
    void preservesUnregisteredScopeWithoutExposingOrAcceptingIt() {
        // 以目录外编码模拟历史版本，避免将来新业务注册后与测试冲突。
        UserDirectPermissionEntity legacy = UserDirectPermissionEntity.builder().id(1L).userId(TARGET_USER_ID)
                .dataScopeType(Integer.MAX_VALUE).viewType(DataScopeViewTypeEnum.ALL.getValue())
                .deleted(DeletedEnum.NOT_DELETED.getValue()).build();
        // 同一份内存存储模拟读取、锁定和保存后查询。
        Map<String, UserDirectPermissionEntity> store = new LinkedHashMap<>();
        store.put(rowKey(legacy), legacy);
        bindDirectStore(TARGET_USER_ID, store, new AtomicLong(10L));
        // 仅使用管理员范围内的目标员工。
        when(userService.getOne(any())).thenReturn(UserEntity.builder().id(TARGET_USER_ID)
                .departmentId(10L).administratorFlag(false).disabledFlag(false).build());
        when(loginManager.resolveUserPermission(TARGET_USER_ID)).thenReturn(emptyPermission());
        assertTrue(service.query(TARGET_USER_ID).getDirectPermissions().getDataScopeItemList().isEmpty());
        // 保存用户管理范围，回显仅含已登记类型。
        UserDirectPermissionVO saved = service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forScope(DataScopeTypeEnum.USER.getValue(), null,
                        new UserDirectPermissionUpdateDTO.ScopeState(DataScopeViewTypeEnum.ME.getValue(), List.of())))));
        assertEquals(1, saved.getDirectPermissions().getDataScopeItemList().size());
        assertEquals(DataScopeTypeEnum.USER.getValue(),
                saved.getDirectPermissions().getDataScopeItemList().getFirst().getDataScopeType());
        // 客户端即使知道原值也不能主动撤销未知项。
        BusinessException invalid = assertThrows(BusinessException.class, () -> service.update(updateDto(TARGET_USER_ID,
                List.of(UserDirectPermissionUpdateDTO.ChangeItem.forScope(legacy.getDataScopeType(),
                        new UserDirectPermissionUpdateDTO.ScopeState(legacy.getViewType(), List.of()), null)))));
        assertEquals(UserErrorCode.PARAM_ERROR, invalid.getErrorCode());
        assertEquals(DeletedEnum.NOT_DELETED.getValue(), store.get(rowKey(legacy)).getDeleted());
    }

    /**
     * 同一字段可同时恢复查看和新增修改，撤销其他字段仅使用原主键。
     *
     * <p>执行流程：步骤一 -> 准备已撤销的查看与仍有效的查看 ->
     * 步骤二 -> 混合提交，核对新增、恢复、撤销的分组及统一刷新。</p>
     */
    @Test
    void separatesFieldInsertsRestoresAndRevocationsForOneUser() {
        // 用真实字段目录校验两项变更，首次授予的修改权不能覆盖已撤销的查看行。
        Map<String, UserDirectPermissionEntity> store = new LinkedHashMap<>();
        bindDirectStore(TARGET_USER_ID, store, new AtomicLong(10L));
        // 手机号查看行已撤销，邮箱查看行仍然有效。
        UserDirectPermissionEntity phone = UserDirectPermissionEntity.builder().id(1L).userId(TARGET_USER_ID)
                .resourceCode("systemUser").fieldCode("phone").actionType(FieldActionEnum.VIEW.getValue())
                .deleted(DeletedEnum.DELETED.getValue()).build();
        UserDirectPermissionEntity email = UserDirectPermissionEntity.builder().id(2L).userId(TARGET_USER_ID)
                .resourceCode("systemUser").fieldCode("email").actionType(FieldActionEnum.VIEW.getValue())
                .deleted(DeletedEnum.NOT_DELETED.getValue()).build();
        store.put(rowKey(phone), phone);
        store.put(rowKey(email), email);
        // 仅允许目标用户、原主键与正确的状态迁移匹配。
        when(userDirectPermissionDao.batchUpdateFieldStatus(eq(TARGET_USER_ID), eq(List.of(1L)),
                eq(DeletedEnum.NOT_DELETED.getValue()), eq(OPERATOR_ID), any())).thenAnswer(invocation -> {
            phone.setDeleted(DeletedEnum.NOT_DELETED.getValue());
            return 1;
        });
        when(userDirectPermissionDao.batchUpdateFieldStatus(eq(TARGET_USER_ID), eq(List.of(2L)),
                eq(DeletedEnum.DELETED.getValue()), eq(OPERATOR_ID), any())).thenAnswer(invocation -> {
            email.setDeleted(DeletedEnum.DELETED.getValue());
            return 1;
        });
        // 重算有效授权时使用目标用户自身的数据范围。
        when(loginManager.resolveUserPermission(TARGET_USER_ID)).thenReturn(emptyPermission());
        when(dataScopeResolver.resolveFor(any(), eq(DataScopeTypeEnum.USER), any()))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, TARGET_USER_ID, List.of()));
        // 两个字段的三项动作只触发一次权限刷新。
        service.update(updateDto(TARGET_USER_ID, List.of(
                UserDirectPermissionUpdateDTO.ChangeItem.forField("systemUser", "phone",
                        new UserDirectPermissionUpdateDTO.FieldState(false, false),
                        new UserDirectPermissionUpdateDTO.FieldState(true, true)),
                UserDirectPermissionUpdateDTO.ChangeItem.forField("systemUser", "email",
                        new UserDirectPermissionUpdateDTO.FieldState(true, false),
                        new UserDirectPermissionUpdateDTO.FieldState(false, false)))));
        // 查看权沿用原行，修改权单独新增，邮箱查看权已撤销。
        assertEquals(DeletedEnum.NOT_DELETED.getValue(), phone.getDeleted());
        assertEquals(DeletedEnum.DELETED.getValue(), email.getDeleted());
        assertEquals(11L, store.get("F:systemUser\0phone\0" + FieldActionEnum.EDIT.getValue()).getId());
        verify(userDirectPermissionDao).batchInsertFields(anyList());
        verify(userDirectPermissionDao, never()).insert(any(UserDirectPermissionEntity.class));
        verify(sessionRevocationService).refreshPermissionsAfterCommit(anyCollection());
    }

    /**
     * 将个人授权 DAO Mock 绑定到内存存储，完整模拟 listByUser、insert、restore、条件更新与逻辑撤销。
     *
     * <p>执行流程：步骤一 -> 分别配置查询、插入、按原主键恢复、带实体更新及条件撤销桩逻辑。</p>
     *
     * @param userId 目标用户主键
     * @param store  内存存储映射
     * @param idSeq  主键序列
     */
    private void bindDirectStore(Long userId, Map<String, UserDirectPermissionEntity> store, AtomicLong idSeq) {
        when(userDirectPermissionDao.listByUser(userId, true))
                .thenAnswer(invocation -> new ArrayList<>(store.values()));
        when(userDirectPermissionDao.listByUser(userId, false))
                .thenAnswer(invocation -> store.values().stream()
                        .filter(row -> DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted()))
                        .toList());
        when(userDirectPermissionDao.insert(any(UserDirectPermissionEntity.class))).thenAnswer(invocation -> {
            UserDirectPermissionEntity row = invocation.getArgument(0);
            row.setId(idSeq.incrementAndGet());
            store.put(rowKey(row), row);
            return 1;
        });
        // 模拟多行插入时为每个新增字段动作分配独立主键。
        when(userDirectPermissionDao.batchInsertFields(anyList())).thenAnswer(invocation -> {
            // 仅首次授权的字段动作应出现在新增集合中。
            List<UserDirectPermissionEntity> rows = invocation.getArgument(0);
            for (UserDirectPermissionEntity row : rows) {
                row.setId(idSeq.incrementAndGet());
                assertNull(store.put(rowKey(row), row));
            }
            return rows.size();
        });
        when(userDirectPermissionDao.restore(any(UserDirectPermissionEntity.class))).thenAnswer(invocation -> {
            UserDirectPermissionEntity req = invocation.getArgument(0);
            for (UserDirectPermissionEntity row : store.values()) {
                if (row.getId().equals(req.getId())
                        && row.getUserId().equals(req.getUserId())
                        && DeletedEnum.DELETED.getValue().equals(row.getDeleted())) {
                    row.setDeleted(DeletedEnum.NOT_DELETED.getValue());
                    row.setViewType(req.getViewType());
                    row.setDepartmentIds(req.getDepartmentIds());
                    row.setWarehouseIds(req.getWarehouseIds());
                    row.setUpdateBy(req.getUpdateBy());
                    row.setUpdateTime(req.getUpdateTime());
                    return 1;
                }
            }
            return 0;
        });
        doAnswer(invocation -> {
            UserDirectPermissionEntity entity = invocation.getArgument(0);
            @SuppressWarnings("unchecked")
            LambdaUpdateWrapper<UserDirectPermissionEntity> wrapper = invocation.getArgument(1);
            // 触发 MyBatis-Plus 惰性 SQL 片段求值，填充 paramNameValuePairs 参数表
            String sqlSegment = wrapper.getSqlSegment();
            assertTrue(sqlSegment.contains("id ="));
            assertTrue(sqlSegment.contains("user_id ="));
            Map<String, Object> params = wrapper.getParamNameValuePairs();
            int updated = 0;
            for (UserDirectPermissionEntity row : store.values()) {
                if (!DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted())) {
                    continue;
                }
                if (params == null || !params.containsValue(row.getId())) {
                    continue;
                }
                if (entity == null) {
                    // 条件逻辑撤销
                    row.setDeleted(DeletedEnum.DELETED.getValue());
                } else {
                    // 数据范围带实体更新，并按 wrapper 显式置空 department_ids
                    row.setViewType(entity.getViewType());
                    row.setWarehouseIds(entity.getWarehouseIds());
                    String sqlSet = wrapper.getSqlSet();
                    if (sqlSet != null && sqlSet.contains("department_ids")) {
                        row.setDepartmentIds(null);
                    } else {
                        row.setDepartmentIds(entity.getDepartmentIds());
                    }
                }
                updated++;
            }
            return updated;
        }).when(userDirectPermissionDao).update(nullable(UserDirectPermissionEntity.class), any());
    }

    /**
     * 为个人授权实体生成唯一存储键。
     */
    private String rowKey(UserDirectPermissionEntity row) {
        if (row.getMenuId() != null) {
            return "M:" + row.getMenuId();
        }
        if (row.getDataScopeType() != null) {
            return "S:" + row.getDataScopeType();
        }
        return "F:" + row.getResourceCode() + "\0" + row.getFieldCode() + "\0" + row.getActionType();
    }

    /**
     * 构造空的 UserPermission 对象。
     */
    private UserPermission emptyPermission() {
        UserPermission permission = new UserPermission();
        permission.setRoleList(new ArrayList<>());
        permission.setPermissionList(new ArrayList<>());
        permission.setMenuIdList(new ArrayList<>());
        permission.setDataScopeItemList(new ArrayList<>());
        permission.setFieldPermissions(new ArrayList<>());
        return permission;
    }

    /**
     * 构造个人授权保存请求。
     */
    private UserDirectPermissionUpdateDTO updateDto(Long userId, List<UserDirectPermissionUpdateDTO.ChangeItem> changes) {
        UserDirectPermissionUpdateDTO dto = new UserDirectPermissionUpdateDTO();
        dto.setUserId(userId);
        dto.setChanges(changes);
        return dto;
    }

    /**
     * 在当前线程绑定 MockHttpServletRequest 与 AuditRequestState。
     */
    private AuditRequestState attachAuditRequest(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        AuditRequestState state = new AuditRequestState("req-direct-test", null, null, false, null, null, null, "test");
        request.setAttribute(AuditRequestState.ATTRIBUTE, state);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return state;
    }

    /** 执行流程：解析混合提交 -> 保存、并发冲突与无变化 -> 改全部、撤回、恢复并核对注销回调。 */
    @Test
    void changesWarehousesAndRevokesOnlyAfterActualChange() throws Exception {
        // 目标只在已授予用户管理范围内，仓库权限另算。
        Map<String, UserDirectPermissionEntity> store = new LinkedHashMap<>();
        bindDirectStore(TARGET_USER_ID, store, new AtomicLong(9000L));
        RoleDataScopeDao warehouses = mock(RoleDataScopeDao.class);
        ReflectionTestUtils.setField(dataScopeService, "roleDataScopeDao", warehouses);
        ReflectionTestUtils.setField(dataScopeService, "dataScopeResolver", dataScopeResolver);
        // 非安全整数不能在接口里缩短。
        List<Long> ids = List.of(1234567890123456789L);
        when(warehouses.listExistingWarehouseIds(ids)).thenReturn(ids);
        UserDirectPermissionUpdateDTO request = objectMapper.readValue("""
                {"userId":"2001","changes":[{"menuId":"107","before":false,"after":true},
                {"dataScopeType":302,"before":null,"after":{"viewType":4,"departmentIds":[],
                "warehouseIds":["1234567890123456789"]}}]}
                """, UserDirectPermissionUpdateDTO.class);
        // 一次混合提交只触发一次注销，不另注册权限刷新。
        UserDirectPermissionVO result = service.update(request);
        assertEquals(ids, store.get("S:302").getWarehouseIds());
        assertTrue(objectMapper.valueToTree(result.getDirectPermissions()).at("/dataScopeItemList/0/warehouseIds/0").isTextual());
        verify(sessionRevocationService, never()).refreshPermissionsAfterCommit(anyCollection());
        // 不变和冲突均不多注销。
        UserDirectPermissionUpdateDTO.ScopeState selected = request.getChanges().get(1).getAfterScope();
        service.update(updateDto(TARGET_USER_ID, List.of(UserDirectPermissionUpdateDTO.ChangeItem.forScope(302, selected, selected))));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, assertThrows(BusinessException.class, () ->
                service.update(updateDto(TARGET_USER_ID, List.of(request.getChanges().get(1))))).getErrorCode());
        verify(sessionRevocationService).revokeSessionsAfterCommit(anyCollection());
        // 改为全部须清空仓库，撤销恢复复用原主键。
        Long id = store.get("S:302").getId();
        UserDirectPermissionUpdateDTO.ScopeState all = new UserDirectPermissionUpdateDTO.ScopeState(10, List.of());
        service.update(updateDto(TARGET_USER_ID, List.of(UserDirectPermissionUpdateDTO.ChangeItem.forScope(302, selected, all))));
        assertEquals(List.of(), store.get("S:302").getWarehouseIds());
        service.update(updateDto(TARGET_USER_ID, List.of(UserDirectPermissionUpdateDTO.ChangeItem.forScope(302, all, null))));
        service.update(updateDto(TARGET_USER_ID, List.of(UserDirectPermissionUpdateDTO.ChangeItem.forScope(302, null, selected))));
        assertEquals(id, store.get("S:302").getId());
        assertEquals(ids, store.get("S:302").getWarehouseIds());
        verify(sessionRevocationService, times(4)).revokeSessionsAfterCommit(anyCollection());
    }
}
