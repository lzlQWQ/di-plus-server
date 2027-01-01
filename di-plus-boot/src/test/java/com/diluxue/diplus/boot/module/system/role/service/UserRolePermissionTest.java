package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.role.service.impl.UserRoleServiceImpl;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 角色成员管理的数据范围校验、严格加锁顺序、差异更新、会话复核、差异审计与提交后刷新权限单元测试。
 *
 * @author lzl
 * @since 2026/12/21
 */
class UserRolePermissionTest {

    /** 测试用角色主键。 */
    private static final Long ROLE_ID = 10L;

    /** 默认操作者员工主键。 */
    private static final Long OPERATOR_ID = 100L;

    /** 角色成员持久层模拟对象。 */
    private UserRoleDao userRoleDao;

    /** 角色持久层模拟对象。 */
    private RoleDao roleDao;

    /** 员工持久层模拟对象。 */
    private UserDao userDao;

    /** 员工服务模拟对象。 */
    private UserService userService;

    /** 数据范围解析器模拟对象。 */
    private DataScopeResolver dataScopeResolver;

    /** 真实四参数据范围包装器。 */
    private DataScopeOperations dataScopeOperations;

    /** 会话撤销服务模拟对象。 */
    private SessionRevocationService sessionRevocationService;

    /** 雪花发号器模拟对象。 */
    private SnowflakeIdGenerator snowflakeIdGenerator;

    /** 会话复核回调模拟对象。 */
    private Runnable sessionVerifier;

    /** 当前测试请求审计状态。 */
    private AuditRequestState auditState;

    /** 待测角色成员服务实现。 */
    private UserRoleServiceImpl service;

    /**
     * 注册实体表信息以支撑 LambdaWrapper 字段解析。
     *
     * 执行流程：步骤一 -> 注册 UserEntity 与 RoleEntity 元数据。
     */
    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "user-role-perm-test");
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
        TableInfoHelper.initTableInfo(assistant, RoleEntity.class);
    }

    /**
     * 初始化隔离的依赖模拟对象、请求上下文与审计状态。
     *
     * 执行流程：步骤一 -> 构造各 mock 并注入 UserRoleServiceImpl ->
     * 步骤二 -> 绑定普通管理端请求上下文、空字段权限（验证成员管理不依赖员工角色修改权）及审计容器。
     */
    @BeforeEach
    void setUp() {
        userRoleDao = mock(UserRoleDao.class);
        roleDao = mock(RoleDao.class);
        userDao = mock(UserDao.class);
        userService = mock(UserService.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        dataScopeOperations = new DataScopeOperations(dataScopeResolver);
        sessionRevocationService = mock(SessionRevocationService.class);
        snowflakeIdGenerator = mock(SnowflakeIdGenerator.class);
        sessionVerifier = mock(Runnable.class);

        AtomicLong idSeq = new AtomicLong(5000L);
        when(snowflakeIdGenerator.nextLongId()).thenAnswer(inv -> idSeq.incrementAndGet());

        service = new UserRoleServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", userRoleDao);
        ReflectionTestUtils.setField(service, "roleDao", roleDao);
        ReflectionTestUtils.setField(service, "userDao", userDao);
        ReflectionTestUtils.setField(service, "userService", userService);
        ReflectionTestUtils.setField(service, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(service, "dataScopeOperations", dataScopeOperations);
        ReflectionTestUtils.setField(service, "sessionRevocationService", sessionRevocationService);
        ReflectionTestUtils.setField(service, "snowflakeIdGenerator", snowflakeIdGenerator);

        // 配置无字段修改权的普通操作者，验证成员管理沿用原分配权限而非员工角色字段修改权
        AdminRequestUser operator = new AdminRequestUser();
        operator.setId(OPERATOR_ID);
        operator.setAdministratorFlag(Boolean.FALSE);
        RequestUtil.setRequestUser(operator);
        UserPermission emptyFieldPerm = new UserPermission();
        emptyFieldPerm.setFieldPermissions(List.of());
        RequestUtil.setPermissionSource(() -> emptyFieldPerm);
        RequestUtil.setSessionVerifier(sessionVerifier);

        MockHttpServletRequest request = new MockHttpServletRequest();
        auditState = new AuditRequestState("req-1", "127.0.0.1", "", false, "junit",
                AuditClientTypeEnum.PC, AuditSourceAppEnum.ADMIN, "test");
        request.setAttribute(AuditRequestState.ATTRIBUTE, auditState);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    /**
     * 清理线程绑定上下文防止用例间串号。
     *
     * 执行流程：步骤一 -> 清理 RequestUtil 与 RequestContextHolder。
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
        RequestContextHolder.resetRequestAttributes();
    }

    /**
     * 验证批量添加成员严格遵守“员工升序 -> 角色 -> 关系”锁顺序、仅补齐缺失关系、审计差异且只刷新新加入员工的权限。
     *
     * 执行流程：步骤一 -> 构造包含倒序员工 [300, 200] 的添加请求（其中 200 已在角色内、300 缺失） ->
     * 步骤二 -> 验证先锁 200 再锁 300、再锁角色、再锁关系、再复核会话、再插入并写后核对 ->
     * 步骤三 -> 验证只对实际新增的 300 触发提交后刷新权限并记录前后差异审计。
     */
    @Test
    void batchAddUserRoleFollowsLockOrderAndRevokesOnlyNewlyAddedMembers() {
        ResolvedDataScope scope = new ResolvedDataScope(Kind.DEPARTMENTS, OPERATOR_ID, List.of(1L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        UserEntity user200 = UserEntity.builder().id(200L).departmentId(1L).build();
        UserEntity user300 = UserEntity.builder().id(300L).departmentId(1L).build();
        when(userDao.lockTarget(200L, scope)).thenReturn(user200);
        when(userDao.lockTarget(300L, scope)).thenReturn(user300);
        when(roleDao.lockById(ROLE_ID)).thenReturn(RoleEntity.builder().id(ROLE_ID).build());
        // 写前锁读显示 200 已是成员，写后核对显示 300 已生效
        when(userRoleDao.lockMemberIds(eq(ROLE_ID), eq(new LinkedHashSet<>(List.of(200L, 300L)))))
                .thenReturn(Set.of(200L));
        when(userRoleDao.lockMemberIds(eq(ROLE_ID), eq(Set.of(300L))))
                .thenReturn(Set.of(300L));

        UserRoleUpdateDTO dto = new UserRoleUpdateDTO();
        dto.setRoleId(ROLE_ID);
        dto.setUserIdList(new LinkedHashSet<>(List.of(300L, 200L)));
        service.batchAddUserRole(dto);

        // 严格验证加锁顺序：先员工按 ID 升序 (200 -> 300)，再角色，再成员关系，再复核会话，再写入与写后核对
        InOrder order = inOrder(userDao, roleDao, userRoleDao, sessionVerifier, sessionRevocationService);
        order.verify(userDao).lockTarget(200L, scope);
        order.verify(userDao).lockTarget(300L, scope);
        order.verify(roleDao).lockById(ROLE_ID);
        order.verify(userRoleDao).lockMemberIds(ROLE_ID, new LinkedHashSet<>(List.of(200L, 300L)));
        order.verify(sessionVerifier).run();
        order.verify(userRoleDao).insertOrRestoreBatch(anyList(), eq(OPERATOR_ID));
        order.verify(userRoleDao).lockMemberIds(ROLE_ID, Set.of(300L));
        order.verify(sessionRevocationService).refreshPermissionsAfterCommit(List.of(user300));

        // 核对授权差异审计只记录成员主键集合前后变化，不含员工资料值
        assertEquals(1, auditState.getGrantChanges().size());
        assertEquals(List.of(200L), auditState.getGrantChanges().get(0).before());
        assertEquals(List.of(200L, 300L), auditState.getGrantChanges().get(0).after());
    }

    /**
     * 验证重复添加已存在成员与重复移除不存在成员均不写库、不记审计、不触发权限刷新。
     *
     * 执行流程：步骤一 -> 批量添加全部已存在的成员，断言无写入与未刷新权限 ->
     * 步骤二 -> 移除已不存在的成员，断言无删除与未刷新权限。
     */
    @Test
    void duplicateAddAndRemoveAreNoOpWithoutRevocation() {
        ResolvedDataScope scope = new ResolvedDataScope(Kind.ALL, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        when(userDao.lockTarget(200L, scope)).thenReturn(UserEntity.builder().id(200L).build());
        when(roleDao.lockById(ROLE_ID)).thenReturn(RoleEntity.builder().id(ROLE_ID).build());

        // 重复添加：锁读显示 200 已在角色中
        when(userRoleDao.lockMemberIds(ROLE_ID, new LinkedHashSet<>(List.of(200L)))).thenReturn(Set.of(200L));
        UserRoleUpdateDTO addDto = new UserRoleUpdateDTO();
        addDto.setRoleId(ROLE_ID);
        addDto.setUserIdList(Set.of(200L));
        service.batchAddUserRole(addDto);

        // 重复移除：锁读显示 200 已不在角色中
        when(userRoleDao.lockMemberIds(ROLE_ID, new LinkedHashSet<>(List.of(200L)))).thenReturn(Set.of());
        service.removeUserRole(200L, ROLE_ID);

        verify(userRoleDao, never()).insertOrRestoreBatch(anyList(), any());
        verify(userRoleDao, never()).deleteByUserIdRoleId(any(), any(), any());
        verify(sessionVerifier, never()).run();
        verifyNoInteractions(sessionRevocationService);
        assertTrue(auditState.getGrantChanges().isEmpty());
    }

    /**
     * 验证混入越界员工整批拒绝，且移除影响行数不符时抛出冲突异常不触发权限刷新。
     *
     * 执行流程：步骤一 -> 批次含越界员工 300，断言抛 DATA_NOT_EXIST 且零写入 ->
     * 步骤二 -> 模拟 batchDeleteUserRole 返回行数不符，断言抛 30038 且未刷新权限。
     */
    @Test
    void rejectsOutOfScopeBatchAndConflictRowCountOnRemove() {
        ResolvedDataScope scope = new ResolvedDataScope(Kind.DEPARTMENTS, OPERATOR_ID, List.of(1L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        when(userDao.lockTarget(200L, scope)).thenReturn(UserEntity.builder().id(200L).departmentId(1L).build());
        when(userDao.lockTarget(300L, scope)).thenReturn(null);

        UserRoleUpdateDTO outOfScopeDto = new UserRoleUpdateDTO();
        outOfScopeDto.setRoleId(ROLE_ID);
        outOfScopeDto.setUserIdList(Set.of(200L, 300L));
        BusinessException notExist = assertThrows(BusinessException.class,
                () -> service.batchRemoveUserRole(outOfScopeDto));
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), notExist.getErrorCode().getCode());
        verify(roleDao, never()).lockById(any());
        verifyNoInteractions(sessionRevocationService);

        // 模拟合法批次但删除影响行数不符（并发已被改写）
        when(userDao.lockTarget(300L, scope)).thenReturn(UserEntity.builder().id(300L).departmentId(1L).build());
        when(roleDao.lockById(ROLE_ID)).thenReturn(RoleEntity.builder().id(ROLE_ID).build());
        when(userRoleDao.lockMemberIds(ROLE_ID, new LinkedHashSet<>(List.of(200L, 300L))))
                .thenReturn(Set.of(200L, 300L));
        when(userRoleDao.batchDeleteUserRole(ROLE_ID, new LinkedHashSet<>(List.of(200L, 300L)), OPERATOR_ID))
                .thenReturn(1);

        BusinessException conflict = assertThrows(BusinessException.class,
                () -> service.batchRemoveUserRole(outOfScopeDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), conflict.getErrorCode().getCode());
        verifyNoInteractions(sessionRevocationService);
    }

    /**
     * 验证员工编辑调用 changeRoles 时仅重排不写、显式清空移除全部角色、增减按升序锁角色并写后核对。
     *
     * 执行流程：步骤一 -> 传入同集合角色，断言返回 false 且零写库 ->
     * 步骤二 -> 传入空集合 []，断言按升序移除全部原角色并记录差异审计返回 true ->
     * 步骤三 -> 传入替换集合 {2, 3}（原 {1, 2}），断言按 1 -> 2 -> 3 锁角色、删 1、插 3、锁读复核并记录审计。
     */
    @Test
    void changeRolesSkipsReorderClearsOnEmptyAndAppliesSetDiffWithVerification() {
        when(roleDao.lockById(1L)).thenReturn(RoleEntity.builder().id(1L).build());
        when(roleDao.lockById(2L)).thenReturn(RoleEntity.builder().id(2L).build());
        when(roleDao.lockById(3L)).thenReturn(RoleEntity.builder().id(3L).build());

        // 场景一：仅顺序不同、集合一致 -> 返回 false 不写不审
        when(userRoleDao.lockRoleIds(200L)).thenReturn(Set.of(1L, 2L));
        assertFalse(service.changeRoles(200L, Set.of(1L, 2L), Set.of(2L, 1L)));
        verify(userRoleDao, never()).deleteByUserIdRoleId(any(), any(), any());
        verify(userRoleDao, never()).insertOrRestoreBatch(anyList(), any());

        // 场景二：明确传空集合 [] -> 清空全部角色
        when(userRoleDao.deleteByUserIdRoleId(200L, 1L, OPERATOR_ID)).thenReturn(1);
        when(userRoleDao.deleteByUserIdRoleId(200L, 2L, OPERATOR_ID)).thenReturn(1);
        assertTrue(service.changeRoles(200L, Set.of(1L, 2L), Set.of()));
        verify(userRoleDao).deleteByUserIdRoleId(200L, 1L, OPERATOR_ID);
        verify(userRoleDao).deleteByUserIdRoleId(200L, 2L, OPERATOR_ID);
        assertEquals(1, auditState.getGrantChanges().size());
        assertEquals(List.of(), auditState.getGrantChanges().get(0).after());

        // 场景三：原 {1, 2} -> 目标 {2, 3}，验证按 ID 升序锁角色、写后复核并记差异
        when(userRoleDao.lockRoleIds(200L)).thenReturn(Set.of(1L, 2L), Set.of(2L, 3L));
        assertTrue(service.changeRoles(200L, Set.of(1L, 2L), Set.of(3L, 2L)));
        verify(userRoleDao).insertOrRestoreBatch(anyList(), eq(OPERATOR_ID));
        assertEquals(2, auditState.getGrantChanges().size());
        assertEquals(List.of(1L, 2L), auditState.getGrantChanges().get(1).before());
        assertEquals(List.of(2L, 3L), auditState.getGrantChanges().get(1).after());
    }

    /**
     * 验证查询角色成员与员工已选角色均遵守 USER 范围，且 selected 字段受 roleIdList 查看权控制。
     *
     * 执行流程：步骤一 -> 校验 queryPage 与 getAllUserByRoleId 传入 USER 范围 ->
     * 步骤二 -> 校验 getRoleInfoListByUserId 对越界员工抛 DATA_NOT_EXIST ->
     * 步骤三 -> 对范围内员工返回角色选项，并用真实 FieldAccess 序列化验证无权时省略 selected 而保留角色定义。
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void roleMemberReadsEnforceUserScopeAndHideSelectedWithoutFieldViewPermission() throws Exception {
        ResolvedDataScope scope = new ResolvedDataScope(Kind.SELF, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);

        UserRoleQueryDTO queryDTO = new UserRoleQueryDTO();
        queryDTO.setPageNum(1L);
        queryDTO.setPageSize(10L);
        queryDTO.setRoleId("10");
        when(userRoleDao.selectUserRoleByName(any(), eq(queryDTO), eq(scope))).thenReturn(List.of());
        PageResult<UserVO> pageResult = service.queryPage(queryDTO);
        assertNotNull(pageResult);
        verify(userRoleDao).selectUserRoleByName(any(), eq(queryDTO), eq(scope));

        when(userRoleDao.selectUserByRoleId(ROLE_ID, scope)).thenReturn(List.of());
        assertTrue(service.getAllUserByRoleId(ROLE_ID).isEmpty());
        verify(userRoleDao).selectUserByRoleId(ROLE_ID, scope);

        // 越界员工不可查询已选角色
        when(userService.getOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(),
                assertThrows(BusinessException.class, () -> service.getRoleInfoListByUserId(999L))
                        .getErrorCode().getCode());

        // 范围内员工返回候选角色，但无 systemUser.roleIdList 查看权时序列化必须省略 selected 键
        when(userService.getOne(any(LambdaQueryWrapper.class))).thenReturn(UserEntity.builder().id(OPERATOR_ID).build());
        when(userRoleDao.selectRoleIdByUserId(OPERATOR_ID)).thenReturn(List.of(ROLE_ID));
        when(roleDao.selectList(any())).thenReturn(List.of(RoleEntity.builder().id(ROLE_ID).roleName("运营").roleCode("OPS").build()));
        List<RoleSelectedVO> selections = service.getRoleInfoListByUserId(OPERATOR_ID);
        assertEquals(1, selections.size());
        assertTrue(selections.get(0).getSelected());

        FieldAccess fieldAccess = new FieldAccess(UserVO.class, RoleSelectedVO.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(fieldAccess.jacksonModule());
        JsonNode json = mapper.readTree(mapper.writeValueAsString(selections.get(0)));
        assertEquals("运营", json.get("roleName").asText());
        assertFalse(json.has("selected"), "无角色字段查看权时不得输出 selected 键");
    }

    /**
     * 无有效操作人的关系写入必须在访问更新语句之前被拒绝。
     *
     * <p>执行流程：步骤一 -> 准备待移除的一条有效关系 -> 步骤二 -> 分别缺失和置零操作人 ->
     * 步骤三 -> 校验未调用任何关系变更方法。</p>
     */
    @Test
    void rejectsRoleChangesWithoutAnAuditableOperator() {
        // 当前的成员关系确实发生变化，不能以无需调整提前返回。
        when(roleDao.lockById(1L)).thenReturn(RoleEntity.builder().id(1L).build());
        when(userRoleDao.lockRoleIds(200L)).thenReturn(Set.of(1L));
        // 上下文缺少操作人和默认零两种情况均应中止。
        AdminRequestUser operator = new AdminRequestUser();
        RequestUtil.setRequestUser(operator);
        assertThrows(BusinessException.class, () -> service.changeRoles(200L, Set.of(1L), Set.of()));
        operator.setId(0L);
        assertThrows(BusinessException.class, () -> service.changeRoles(200L, Set.of(1L), Set.of()));
        // 不允许以系统默认值或目标员工主键代替。
        verify(userRoleDao, never()).deleteByUserIdRoleId(any(), any(), any());
        verify(userRoleDao, never()).insertOrRestoreBatch(anyList(), any());
    }
}
