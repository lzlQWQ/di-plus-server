package com.diluxue.diplus.boot.module.system.user.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserBatchUpdateDepartmentDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateAvatarDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateCenterDTO;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.query.UserQueryDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 员工管理服务数据范围、字段差异合并、角色关联与快捷操作单元测试。
 *
 * @author lzl
 */
class UserServiceImplTest {

    /** 默认操作者主键（员工甲）。 */
    private static final Long OPERATOR_ID = 100L;

    /** 目标员工主键。 */
    private static final Long TARGET_USER_ID = 200L;

    private UserDao userDao;
    private UserRoleDao userRoleDao;
    private UserDirectPermissionDao userDirectPermissionDao;
    private UserRoleService userRoleService;
    private DepartmentService departmentService;
    private SecurityPasswordService securityPasswordService;
    private SessionRevocationService sessionRevocationService;
    private DataScopeResolver dataScopeResolver;
    private DataScopeOperations dataScopeOperations;
    private FieldAccess fieldAccess;
    private Runnable sessionVerifier;
    private UserServiceImpl userService;

    /**
     * 初始化 UserEntity 表信息元数据以支撑 LambdaUpdateWrapper 生成 SQL。
     *
     * 执行流程：步骤一 -> 注册 UserEntity 表结构元数据。
     */
    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "user-service-test"), UserEntity.class);
    }

    /**
     * 初始化测试用真实 FieldAccess、DataScopeOperations 及各依赖模拟对象。
     *
     * 执行流程：步骤一 -> 构建全部 mock 依赖并注入 UserServiceImpl ->
     * 步骤二 -> 绑定普通管理端操作者上下文、默认全范围与会话复核回调。
     */
    @BeforeEach
    void setUp() {
        userDao = mock(UserDao.class);
        userRoleDao = mock(UserRoleDao.class);
        userDirectPermissionDao = mock(UserDirectPermissionDao.class);
        userRoleService = mock(UserRoleService.class);
        departmentService = mock(DepartmentService.class);
        securityPasswordService = mock(SecurityPasswordService.class);
        sessionRevocationService = mock(SessionRevocationService.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        dataScopeOperations = new DataScopeOperations(dataScopeResolver);
        fieldAccess = new FieldAccess(UserVO.class, UserAddDTO.class, UserUpdateDTO.class);
        sessionVerifier = mock(Runnable.class);

        userService = new UserServiceImpl();
        ReflectionTestUtils.setField(userService, "baseMapper", userDao);
        ReflectionTestUtils.setField(userService, "userRoleDao", userRoleDao);
        ReflectionTestUtils.setField(userService, "userDirectPermissionDao", userDirectPermissionDao);
        ReflectionTestUtils.setField(userService, "userRoleService", userRoleService);
        ReflectionTestUtils.setField(userService, "departmentService", departmentService);
        ReflectionTestUtils.setField(userService, "securityPasswordService", securityPasswordService);
        ReflectionTestUtils.setField(userService, "sessionRevocationService", sessionRevocationService);
        ReflectionTestUtils.setField(userService, "dataScopeResolver", dataScopeResolver);
        ReflectionTestUtils.setField(userService, "dataScopeOperations", dataScopeOperations);
        ReflectionTestUtils.setField(userService, "fieldAccess", fieldAccess);

        AdminRequestUser operator = new AdminRequestUser();
        operator.setId(OPERATOR_ID);
        operator.setAdministratorFlag(Boolean.FALSE);
        RequestUtil.setRequestUser(operator);
        RequestUtil.setSessionVerifier(sessionVerifier);
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER))
                .thenReturn(new ResolvedDataScope(Kind.ALL, OPERATOR_ID, List.of()));
    }

    /**
     * 清理当前线程上下文，避免用例间权限或提交记录串扰。
     *
     * 执行流程：步骤一 -> 调用 RequestUtil.remove 清理线程变量。
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /** 头像和个人中心两条路径只能引用本人的真实图片，省略头像时不影响普通资料保存。 */
    @Test
    void avatarAndProfileUpdatesRequireOwnFilesAndCanonicalFolders() {
        // 头像组件实际上传通用目录，历史专用目录仍可使用。
        var owner = new UserEntity();
        owner.setId(OPERATOR_ID);
        when(userDao.selectById(OPERATOR_ID)).thenReturn(owner);
        var avatar = new UserUpdateAvatarDTO();
        avatar.setId(OPERATOR_ID);
        var center = new UserUpdateCenterDTO();
        center.setId(OPERATOR_ID);
        for (String key : List.of("private/common/foreign.png", "private/product/tech-archive/demo.png",
                "private/common/../demo.jpg", "private/common/%2e%2e/demo.png", "private/common/a.png,b.png")) {
            avatar.setAvatar(key);
            center.setAvatar(key);
            assertThrows(BusinessException.class, () -> userService.updateAvatar(avatar));
            assertThrows(BusinessException.class, () -> userService.updateCenter(center));
        }
        // 即使另一个账号拥有该头像也不能通过当前账号提交。
        var other = new UserEntity();
        other.setId(TARGET_USER_ID);
        when(userDao.selectById(TARGET_USER_ID)).thenReturn(other);
        avatar.setId(TARGET_USER_ID);
        avatar.setAvatar("private/common/other.png");
        assertThrows(BusinessException.class, () -> userService.updateAvatar(avatar));
        verify(userDao, never()).updateById(any(UserEntity.class));
        verifyNoInteractions(sessionRevocationService);

        avatar.setId(OPERATOR_ID);
        avatar.setAvatar("private/common/own.png");
        when(userDao.ownsAvatar(OPERATOR_ID, avatar.getAvatar(), 1, 1)).thenReturn(true);
        userService.updateAvatar(avatar);
        center.setAvatar("private/user/avatar/own.jpg");
        when(userDao.ownsAvatar(OPERATOR_ID, center.getAvatar(), 12, 1)).thenReturn(true);
        userService.updateCenter(center);
        center.setAvatar(null);
        userService.updateCenter(center);
        verify(userDao, times(3)).updateById(any(UserEntity.class));
        verify(sessionRevocationService, times(3)).clearCaches(owner);
    }

    /** 身份缓存重建时重新核验头像。无效旧键不得返回原键或生成签名，也不应覆盖用户资料。 */
    @Test
    void loginSignsOnlyTheVerifiedAvatarWithoutChangingStoredHistory() {
        // 使用真实账号服务和登录投影，只模拟数据库回执与存储签名。
        var manager = new LoginManager();
        var storage = mock(IFileStorageService.class);
        ReflectionTestUtils.setField(manager, "userService", userService);
        ReflectionTestUtils.setField(manager, "fileStorageService", storage);
        var owner = new UserEntity();
        owner.setId(OPERATOR_ID);
        owner.setAvatar("private/common/prior.png");
        assertNull(manager.loadLoginInfo(owner, "current").getAvatar());
        verifyNoInteractions(storage);
        assertEquals("private/common/prior.png", owner.getAvatar());
        when(userDao.ownsAvatar(OPERATOR_ID, owner.getAvatar(), 1, 1)).thenReturn(true);
        when(storage.getFileUrl(owner.getAvatar())).thenReturn(ResponseDTO.ok("preview"));
        assertEquals("preview", manager.loadLoginInfo(owner, "current").getAvatar());
        verify(userDao, never()).updateById(any(UserEntity.class));
    }

    /**
     * 验证筛选部门不存在时返回空分页，且正常分页与下拉选项遵守范围与字段查看权。
     *
     * 执行流程：步骤一 -> 验证无效部门返回空分页且先解析 USER 范围 ->
     * 步骤二 -> 验证 queryOptions 在 4 种字段查看权组合下仅拼接可见文字，无可用文字回退员工 ID。
     */
    @Test
    void queryPageAndOptionsRespectDataScopeAndVisibleFieldLabels() {
        UserQueryDTO queryDTO = new UserQueryDTO();
        queryDTO.setPageNum(1L);
        queryDTO.setPageSize(10L);
        queryDTO.setDepartmentId(999L);
        when(departmentService.listDescendantDepartmentIds(999L)).thenReturn(List.of());

        PageResult<UserVO> result = userService.queryPage(queryDTO);
        assertEquals(0L, result.getTotal());
        assertEquals(List.of(), result.getList());

        ResolvedDataScope scope = new ResolvedDataScope(Kind.SELF, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        UserVO staff = new UserVO();
        staff.setId(OPERATOR_ID);
        staff.setRealName("甲员工");
        staff.setDepartmentName("研发部");
        when(userDao.queryOptions(0, scope)).thenReturn(List.of(staff));

        // 姓名和部门均可见 -> 拼接「姓名（部门）」
        grantFields(grant("realName", true, false), grant("departmentId", true, false));
        List<SelectOptionVO> bothVisible = userService.queryOptions();
        assertEquals("甲员工（研发部）", bothVisible.get(0).getLabel());

        // 仅姓名可见 -> 不暴露部门名称
        grantFields(grant("realName", true, false));
        assertEquals("甲员工", userService.queryOptions().get(0).getLabel());

        // 仅部门可见 -> 不暴露姓名也不拼出 null
        grantFields(grant("departmentId", true, false));
        assertEquals("研发部", userService.queryOptions().get(0).getLabel());

        // 均不可见 -> 回退员工主键字符串
        grantFields();
        assertEquals("—", userService.queryOptions().get(0).getLabel());
    }

    /**
     * 验证编辑员工只保存有权且实际改动的列，忽略无权夹带值、保留最新库值、跳过未变字段查重。
     *
     * 执行流程：步骤一 -> 仅授 remark 修改权；数据库原记录已被他人改成新邮箱 ->
     * 步骤二 -> 提交 remark 夹带无权 phone 与空 roleIdList ->
     * 步骤三 -> 断言只给 remark 赋值更新、不查重手机邮箱登录名、不调角色服务且仅换代清缓存不下线。
     */
    @Test
    void updateUserMergesLatestRowAndSavesOnlyAuthorizedRemarkDiff() {
        grantFields(grant("remark", true, true));
        ResolvedDataScope scope = new ResolvedDataScope(Kind.SELF_OR_DEPARTMENTS, OPERATOR_ID, List.of(1L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);

        UserEntity latest = buildExistingUser(TARGET_USER_ID, 1L, false, false);
        latest.setEmail("updated-by-other@example.com");
        when(userDao.lockTarget(TARGET_USER_ID, scope)).thenReturn(latest);
        when(userDao.update(any(UserEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);

        UserUpdateDTO input = new UserUpdateDTO();
        input.setId(TARGET_USER_ID);
        input.setRemark("新备注");
        // 即使输入对象夹带了无权手机号和空角色列表，也不得生效
        input.setPhone("13999999999");
        input.setRoleIdList(List.of());
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "remark"));

        userService.updateUser(input);

        ArgumentCaptor<UserEntity> entityCaptor = ArgumentCaptor.forClass(UserEntity.class);
        ArgumentCaptor<LambdaUpdateWrapper<UserEntity>> wrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(userDao).update(entityCaptor.capture(), wrapperCaptor.capture());
        assertNull(entityCaptor.getValue().getId());
        assertEquals("新备注", entityCaptor.getValue().getRemark());
        assertNull(entityCaptor.getValue().getPhone());
        assertNull(entityCaptor.getValue().getEmail());
        assertNull(entityCaptor.getValue().getUsername());
        // 更新条件包含四参 USER 组合范围括号
        assertTrue(wrapperCaptor.getValue().getTargetSql().contains("AND (id = ? OR department_id IN (?))"));

        // 未改部门、账号、手机、邮箱与角色时，零查重、零角色读写、不下线，仅换代清缓存
        verify(departmentService, never()).existsDepartment(any());
        verify(userDao, never()).getByUsername(any(), any());
        verify(userDao, never()).getByPhone(any(), any());
        verify(userDao, never()).getByEmail(any(), any());
        verifyNoInteractions(userRoleDao, userRoleService);
        verify(sessionVerifier).run();
        verify(sessionRevocationService).clearCaches(latest);
        verify(sessionRevocationService, never()).revokeSessionsAfterCommit(anyCollection());
    }

    /**
     * 验证主动清空可空单值（邮箱、职务、备注）使用显式 set null，且必填校验失败、唯一冲突与原样提交符合规则。
     *
     * 执行流程：步骤一 -> 主动清空邮箱、职务、备注为 null，核对 sqlSet 含显式置空且不触发邮箱查重 ->
     * 步骤二 -> 清空必填姓名或性别置空，断言 merge 抛 30001 且零写库 ->
     * 步骤三 -> 原样提交相同备注，断言零写库、零清缓存、零注销 ->
     * 步骤四 -> 手机号冲突触发 DuplicateKeyException 转换为 ALREADY_EXIST。
     */
    @Test
    void updateUserHandlesExplicitNullClearsValidationErrorsDuplicateConflictAndNoOp() {
        grantFields(
                grant("email", true, true),
                grant("positionId", true, true),
                grant("remark", true, true),
                grant("realName", true, true),
                grant("gender", true, true),
                grant("phone", true, true)
        );
        ResolvedDataScope scope = new ResolvedDataScope(Kind.ALL, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        UserEntity latest = buildExistingUser(TARGET_USER_ID, 1L, false, false);
        when(userDao.lockTarget(TARGET_USER_ID, scope)).thenReturn(latest);
        when(userDao.update(any(UserEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);

        // 1. 主动清空邮箱、职务与备注
        UserUpdateDTO clearInput = new UserUpdateDTO();
        clearInput.setId(TARGET_USER_ID);
        clearInput.setEmail(null);
        clearInput.setPositionId(null);
        clearInput.setRemark(null);
        RequestUtil.recordSubmittedProperties(clearInput, Set.of("id", "email", "positionId", "remark"));

        userService.updateUser(clearInput);
        ArgumentCaptor<LambdaUpdateWrapper<UserEntity>> clearWrapper = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(userDao).update(any(UserEntity.class), clearWrapper.capture());
        String sqlSet = clearWrapper.getValue().getSqlSet();
        assertTrue(sqlSet.contains("email="), sqlSet);
        assertTrue(sqlSet.contains("position_id="), sqlSet);
        assertTrue(sqlSet.contains("remark="), sqlSet);
        verify(userDao, never()).getByEmail(any(), any());

        // 2. 必填项性别置 null -> 抛 30001，不触发更新
        UserUpdateDTO invalidGender = new UserUpdateDTO();
        invalidGender.setId(TARGET_USER_ID);
        invalidGender.setGender(null);
        RequestUtil.recordSubmittedProperties(invalidGender, Set.of("id", "gender"));
        BusinessException paramErr = assertThrows(BusinessException.class, () -> userService.updateUser(invalidGender));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), paramErr.getErrorCode().getCode());
        verify(userDao, times(1)).update(any(UserEntity.class), any(LambdaUpdateWrapper.class));

        // 3. 原样提交相同备注 -> 不更新主表、不改时间、不清缓存
        UserUpdateDTO sameInput = new UserUpdateDTO();
        sameInput.setId(TARGET_USER_ID);
        sameInput.setRemark(latest.getRemark());
        RequestUtil.recordSubmittedProperties(sameInput, Set.of("id", "remark"));
        userService.updateUser(sameInput);
        verify(userDao, times(1)).update(any(UserEntity.class), any(LambdaUpdateWrapper.class));
        verify(sessionRevocationService, times(1)).clearCaches(latest);

        // 4. 改手机号触发唯一索引冲突 -> 转为 ALREADY_EXIST
        UserUpdateDTO dupPhoneInput = new UserUpdateDTO();
        dupPhoneInput.setId(TARGET_USER_ID);
        dupPhoneInput.setPhone("13900001111");
        RequestUtil.recordSubmittedProperties(dupPhoneInput, Set.of("id", "phone"));
        when(userDao.getByPhone("13900001111", 0)).thenReturn(null);
        when(userDao.update(any(UserEntity.class), any(LambdaUpdateWrapper.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key 'uk_user_phone'"));
        BusinessException dupEx = assertThrows(BusinessException.class, () -> userService.updateUser(dupPhoneInput));
        assertEquals(UserErrorCode.ALREADY_EXIST.getCode(), dupEx.getErrorCode().getCode());
    }

    /**
     * 验证员工编辑中的角色处理：缺项、null、重排均不改关系，显式空列表清空不改主表时间，越界或关系失败整次拒绝。
     *
     * 执行流程：步骤一 -> 分别提交缺项、null、重排 [2, 1]，断言零更新、零注销 ->
     * 步骤二 -> 提交显式空列表 []，断言只改角色不调 userDao.update 且登记一次提交后注销 ->
     * 步骤三 -> 模拟锁等待后员工越界/被删（lockTarget 返回 null）或 changeRoles 失败，断言均不留脏更新与注销 ->
     * 步骤四 -> 同时改角色且禁用，断言只调用一次 revokeSessionsAfterCommit 且不额外清缓存。
     */
    @Test
    void updateUserRoleHandlingCoversOmitNullReorderClearOutOfScopeAndCombinedDisable() {
        grantFields(grant("roleIdList", true, true), grant("disabledFlag", true, true));
        ResolvedDataScope scope = new ResolvedDataScope(Kind.ALL, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        UserEntity latest = buildExistingUser(TARGET_USER_ID, 1L, false, false);
        when(userDao.lockTarget(TARGET_USER_ID, scope)).thenReturn(latest);
        when(userRoleDao.selectRoleIdByUserId(TARGET_USER_ID)).thenReturn(List.of(1L, 2L));

        // 1. 缺项：不读不改角色
        UserUpdateDTO omit = new UserUpdateDTO();
        omit.setId(TARGET_USER_ID);
        RequestUtil.recordSubmittedProperties(omit, Set.of("id"));
        userService.updateUser(omit);
        verifyNoInteractions(userRoleService);

        // 2. 显式传 null：不读不改角色
        UserUpdateDTO nullRole = new UserUpdateDTO();
        nullRole.setId(TARGET_USER_ID);
        nullRole.setRoleIdList(null);
        RequestUtil.recordSubmittedProperties(nullRole, Set.of("id", "roleIdList"));
        userService.updateUser(nullRole);
        verifyNoInteractions(userRoleService);

        // 3. 仅重排 [2, 1]：changeRoles 返回 false -> 不改主表也不注销
        UserUpdateDTO reorder = new UserUpdateDTO();
        reorder.setId(TARGET_USER_ID);
        reorder.setRoleIdList(List.of(2L, 1L));
        RequestUtil.recordSubmittedProperties(reorder, Set.of("id", "roleIdList"));
        when(userRoleService.changeRoles(TARGET_USER_ID, Set.of(1L, 2L), Set.of(1L, 2L))).thenReturn(false);
        userService.updateUser(reorder);
        verify(userDao, never()).update(any(UserEntity.class), any(LambdaUpdateWrapper.class));
        verifyNoInteractions(sessionRevocationService);

        // 4. 显式 [] 清空全部角色：不调 userDao.update（不改 updateTime），登记一次权限刷新
        UserUpdateDTO clearRoles = new UserUpdateDTO();
        clearRoles.setId(TARGET_USER_ID);
        clearRoles.setRoleIdList(new ArrayList<>());
        RequestUtil.recordSubmittedProperties(clearRoles, Set.of("id", "roleIdList"));
        when(userRoleService.changeRoles(TARGET_USER_ID, Set.of(1L, 2L), Set.of())).thenReturn(true);
        userService.updateUser(clearRoles);
        verify(userDao, never()).update(any(UserEntity.class), any(LambdaUpdateWrapper.class));
        verify(sessionRevocationService).refreshPermissionsAfterCommit(List.of(latest));
        verify(sessionRevocationService, never()).revokeSessionsAfterCommit(anyCollection());

        // 5. 同时改角色且禁用：同一账号仍只登记一次注销，不重复调用 clearCaches
        UserUpdateDTO roleAndDisable = new UserUpdateDTO();
        roleAndDisable.setId(TARGET_USER_ID);
        roleAndDisable.setDisabledFlag(Boolean.TRUE);
        roleAndDisable.setRoleIdList(List.of(3L));
        RequestUtil.recordSubmittedProperties(roleAndDisable, Set.of("id", "disabledFlag", "roleIdList"));
        when(userRoleService.changeRoles(TARGET_USER_ID, Set.of(1L, 2L), Set.of(3L))).thenReturn(true);
        when(userDao.update(any(UserEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        userService.updateUser(roleAndDisable);
        verify(sessionRevocationService, times(1)).revokeSessionsAfterCommit(List.of(latest));
        verify(sessionRevocationService, never()).clearCaches(any());

        // 6. 写关系失败时不得更新主表或触发注销
        when(userRoleService.changeRoles(TARGET_USER_ID, Set.of(1L, 2L), Set.of(9L)))
                .thenThrow(new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在"));
        UserUpdateDTO failRole = new UserUpdateDTO();
        failRole.setId(TARGET_USER_ID);
        failRole.setDisabledFlag(Boolean.TRUE);
        failRole.setRoleIdList(List.of(9L));
        RequestUtil.recordSubmittedProperties(failRole, Set.of("id", "disabledFlag", "roleIdList"));
        assertThrows(BusinessException.class, () -> userService.updateUser(failRole));
        verify(userDao, times(1)).update(any(UserEntity.class), any(LambdaUpdateWrapper.class));
        verify(sessionRevocationService, times(1)).revokeSessionsAfterCommit(List.of(latest));

        // 7. 并发锁等待后员工调出范围或被删除（lockTarget 返回 null）-> 整次拒绝
        when(userDao.lockTarget(TARGET_USER_ID, scope)).thenReturn(null);
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(),
                assertThrows(BusinessException.class, () -> userService.updateUser(clearRoles))
                        .getErrorCode().getCode());
    }

    /** 责任人仍有在办任务时，快捷停用、编辑停用和批量删除均在任何写入前拒绝。 */
    @Test
    void openTasksPreventDisablingOrDeletingAssignees() {
        grantFields(grant("disabledFlag", true, true));
        var scope = new ResolvedDataScope(Kind.ALL, OPERATOR_ID, List.of());
        when(userDao.lockTarget(TARGET_USER_ID, scope)).thenReturn(buildExistingUser(TARGET_USER_ID, 1L, false, false));
        when(userDao.lockTarget(201L, scope)).thenReturn(buildExistingUser(201L, 1L, false, false));
        when(userDao.hasOpenOrderTasks(List.of(TARGET_USER_ID))).thenReturn(true);
        when(userDao.hasOpenOrderTasks(List.of(TARGET_USER_ID, 201L))).thenReturn(true);
        var input = new UserUpdateDTO();
        input.setId(TARGET_USER_ID);
        input.setDisabledFlag(true);
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "disabledFlag"));
        assertThrows(BusinessException.class, () -> userService.updateUser(input));
        assertThrows(BusinessException.class, () -> userService.updateDisableFlag(TARGET_USER_ID));
        assertThrows(BusinessException.class, () -> userService.batchUpdateDeleteFlag(List.of(201L, TARGET_USER_ID)));
        verify(userDao, times(2)).hasOpenOrderTasks(List.of(TARGET_USER_ID));
        verify(userDao).hasOpenOrderTasks(List.of(TARGET_USER_ID, 201L));
        verify(userDao, never()).update(any(UserEntity.class), any(LambdaUpdateWrapper.class));
        verify(userDao, never()).deleteAccounts(anyList(), any(), any(), any());
        verify(sessionVerifier, never()).run();
    }

    /**
     * 验证列表启停与批量调部门校验字段修改权、保护超管、整批拒绝越界及处理 30039 缓存清理失败。
     *
     * 执行流程：步骤一 -> 缺少 disabledFlag/departmentId 修改权时直接抛 30005 ->
     * 步骤二 -> 有状态权时验证超管保护、禁用走注销、启用走换代清缓存及清理失败报 30039 ->
     * 步骤三 -> 有部门权时验证目标部门校验、混入越界员工整批拒绝、仅改归属变化员工。
     */
    @Test
    void quickStatusAndBatchDepartmentEnforceFieldEditPermissionScopeAndCleanupErrors() {
        // 无状态修改权 -> 直接 30005
        grantFields(grant("disabledFlag", true, false), grant("departmentId", true, false));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> userService.updateDisableFlag(TARGET_USER_ID))
                        .getErrorCode().getCode());

        UserBatchUpdateDepartmentDTO deptDto = new UserBatchUpdateDepartmentDTO();
        deptDto.setDepartmentId(88L);
        deptDto.setUserIdList(List.of(10L, 11L));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> userService.batchUpdateDepartment(deptDto))
                        .getErrorCode().getCode());

        // 授予状态与所属部门修改权
        grantFields(grant("disabledFlag", true, true), grant("departmentId", true, true));
        ResolvedDataScope scope = new ResolvedDataScope(Kind.DEPARTMENTS, OPERATOR_ID, List.of(1L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);

        // 超管禁止禁用
        when(userDao.lockTarget(1L, scope)).thenReturn(buildExistingUser(1L, 1L, false, true));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> userService.updateDisableFlag(1L))
                        .getErrorCode().getCode());

        // 正常启用且缓存清理失败 -> 抛出 30039 且携带失败账号清单
        UserEntity disabledUser = buildExistingUser(TARGET_USER_ID, 1L, true, false);
        when(userDao.lockTarget(TARGET_USER_ID, scope)).thenReturn(disabledUser);
        when(userDao.update(any(UserEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        doThrow(new RuntimeException("redis down")).when(sessionRevocationService).clearCaches(disabledUser);
        BusinessException cleanupErr = assertThrows(BusinessException.class,
                () -> userService.updateDisableFlag(TARGET_USER_ID));
        assertEquals(UserErrorCode.SESSION_CLEANUP_INCOMPLETE.getCode(), cleanupErr.getErrorCode().getCode());
        SessionRevocationService.CleanupFailureData failureData =
                (SessionRevocationService.CleanupFailureData) cleanupErr.getData();
        assertNotNull(failureData);
        assertEquals(List.of(TARGET_USER_ID), failureData.failedUserIds());

        // 批量调部门：目标部门不存在抛异常
        when(departmentService.existsDepartment(88L)).thenReturn(false);
        assertThrows(BusinessException.class, () -> userService.batchUpdateDepartment(deptDto));

        // 批量调部门：混入越界员工 11L -> 整批拒绝不更新
        deptDto.setDepartmentId(2L);
        when(departmentService.existsDepartment(2L)).thenReturn(true);
        when(userDao.lockTarget(10L, scope)).thenReturn(buildExistingUser(10L, 1L, false, false));
        when(userDao.lockTarget(11L, scope)).thenReturn(null);
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(),
                assertThrows(BusinessException.class, () -> userService.batchUpdateDepartment(deptDto))
                        .getErrorCode().getCode());

        // 批量调部门：10L 需变更、11L 已在 2L -> 仅更新并清缓存 10L
        UserEntity u10 = buildExistingUser(10L, 1L, false, false);
        UserEntity u11 = buildExistingUser(11L, 2L, false, false);
        when(userDao.lockTarget(10L, scope)).thenReturn(u10);
        when(userDao.lockTarget(11L, scope)).thenReturn(u11);
        when(userDao.update(any(UserEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        userService.batchUpdateDepartment(deptDto);
        verify(sessionRevocationService).clearCaches(u10);
        verify(sessionRevocationService, never()).clearCaches(u11);
    }

    /**
     * 验证新增、批量删除（含个人授权撤销）、重置密码（清理失败不暴露密码）与重试下线的范围与事务行为。
     *
     * 执行流程：步骤一 -> 验证 addUser 保留性别 null 由库默认取未知，并按升序写入初始角色 ->
     * 步骤二 -> 验证 batchUpdateDeleteFlag 越界拒绝，通过时带范围删除并撤销个人授权且提交后注销 ->
     * 步骤三 -> 验证 resetPassword 带范围锁定更新，清理失败时抛出 30039 且绝不返回密码 ->
     * 步骤四 -> 验证 revokeSessions 按范围读取含已删除账号，越界拒绝。
     */
    @Test
    void addDeleteResetAndRevokeSessionsRespectScopeAndRevokeDirectPermissions() {
        ResolvedDataScope scope = new ResolvedDataScope(Kind.DEPARTMENTS, OPERATOR_ID, List.of(1L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);

        // 1. 新增员工：性别省略保持 null 交给数据库默认 0（未知）
        when(departmentService.existsDepartment(1L)).thenReturn(true);
        when(securityPasswordService.randomPassword()).thenReturn("InitPwd#2026");
        when(userDao.insert(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity e = inv.getArgument(0);
            e.setId(301L);
            return 1;
        });
        UserAddDTO addDTO = new UserAddDTO();
        addDTO.setDepartmentId(1L);
        addDTO.setRealName("新员工");
        addDTO.setUsername("newstaff");
        addDTO.setPhone("13800138001");
        addDTO.setDisabledFlag(Boolean.FALSE);
        addDTO.setRoleIdList(List.of(2L, 1L));
        String pwd = userService.addUser(addDTO);
        assertEquals("InitPwd#2026", pwd);
        ArgumentCaptor<UserEntity> insertCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userDao).insert(insertCaptor.capture());
        assertNull(insertCaptor.getValue().getGender(), "省略性别时须保持 null 由数据库默认取未知");
        verify(userRoleService).batchInsert(anyList());

        // 2. 批量删除：范围删除 + 同事务撤销个人直接授权 + 提交后注销
        UserEntity delTarget = buildExistingUser(201L, 1L, false, false);
        when(userDao.lockTarget(201L, scope)).thenReturn(delTarget);
        when(userDao.deleteAccounts(eq(List.of(201L)), eq(OPERATOR_ID), any(), eq(scope))).thenReturn(1);
        userService.batchUpdateDeleteFlag(List.of(201L));
        verify(userDirectPermissionDao).revokeByUsers(List.of(201L), OPERATOR_ID);
        verify(sessionRevocationService).revokeSessionsAfterCommit(List.of(delTarget));

        // 3. 重置密码：提交后清理失败抛出 30039，不向调用方返回明文密码
        UserEntity resetTarget = buildExistingUser(202L, 1L, false, false);
        resetTarget.setUserUid("uid202");
        when(userDao.lockTarget(202L, scope)).thenReturn(resetTarget);
        when(userDao.update(any(UserEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        when(securityPasswordService.randomPassword()).thenReturn("ResetSecret#99");
        doThrow(new BusinessException(UserErrorCode.SESSION_CLEANUP_INCOMPLETE, "清理失败",
                new SessionRevocationService.CleanupFailureData(List.of(202L))))
                .when(sessionRevocationService).revokeSessionsAfterCommit(List.of(resetTarget));
        BusinessException resetFail = assertThrows(BusinessException.class, () -> userService.resetPassword(202L));
        assertEquals(UserErrorCode.SESSION_CLEANUP_INCOMPLETE.getCode(), resetFail.getErrorCode().getCode());
        assertTrue(!resetFail.getMessage().contains("ResetSecret#99"));

        // 4. 重试下线：越界返回 DATA_NOT_EXIST，范围内含已删除账号可重试
        when(userDao.getAccountIncludingDeleted(999L, scope)).thenReturn(null);
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(),
                assertThrows(BusinessException.class, () -> userService.revokeSessions(999L))
                        .getErrorCode().getCode());
        UserEntity deletedInScope = buildExistingUser(203L, 1L, false, false);
        deletedInScope.setDeleted(1);
        when(userDao.getAccountIncludingDeleted(203L, scope)).thenReturn(deletedInScope);
        userService.revokeSessions(203L);
        verify(sessionRevocationService).revokeAll(List.of(deletedInScope));
    }

    private UserEntity buildExistingUser(Long id, Long deptId, boolean disabled, boolean admin) {
        return UserEntity.builder()
                .id(id)
                .userUid("uid-" + id)
                .departmentId(deptId)
                .realName("员工" + id)
                .username("user" + id)
                .activeUsername("user" + id)
                .phone("13800138000")
                .activePhone("13800138000")
                .email("old@example.com")
                .gender(1)
                .positionId(5L)
                .remark("原备注")
                .disabledFlag(disabled)
                .administratorFlag(admin)
                .deleted(0)
                .build();
    }

    private void grantFields(UserPermission.FieldGrant... grants) {
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(List.of(grants));
        RequestUtil.setPermissionSource(() -> permission);
    }

    private UserPermission.FieldGrant grant(String fieldCode, boolean canView, boolean canEdit) {
        return new UserPermission.FieldGrant("systemUser", fieldCode, canView, canEdit);
    }
}
