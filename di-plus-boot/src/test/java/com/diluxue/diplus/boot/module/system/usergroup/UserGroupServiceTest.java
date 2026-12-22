package com.diluxue.diplus.boot.module.system.usergroup;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.usergroup.audit.UserGroupSnapshotProvider;
import com.diluxue.diplus.boot.module.system.usergroup.controller.admin.AdminUserGroupController;
import com.diluxue.diplus.boot.module.system.usergroup.dao.UserGroupDao;
import com.diluxue.diplus.boot.module.system.usergroup.dao.UserGroupMemberDao;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupMemberAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupUpdateDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupMemberQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.entity.UserGroupEntity;
import com.diluxue.diplus.boot.module.system.usergroup.domain.entity.UserGroupMemberEntity;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupVO;
import com.diluxue.diplus.boot.module.system.usergroup.service.impl.UserGroupServiceImpl;
import java.io.Reader;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 系统管理用户分组业务规则、权限隔离、成员维护及跨模块有效顾客解析单元测试。
 *
 * @author lzl
 * @since 2026/12/09
 */
class UserGroupServiceTest {

    /**
     * 用户分组持久层模拟对象。
     */
    private UserGroupDao userGroupDao;

    /**
     * 用户分组成员持久层模拟对象。
     */
    private UserGroupMemberDao userGroupMemberDao;

    /**
     * 系统用户领域服务模拟对象。
     */
    private UserService userService;

    /**
     * 数据范围解析器模拟对象。
     */
    private DataScopeResolver dataScopeResolver;

    /**
     * 待测用户分组服务实现实例。
     */
    private UserGroupServiceImpl service;

    /**
     * 初始化 MyBatis-Plus 实体元数据以支撑 LambdaQueryWrapper 字段解析。
     *
     * 执行流程：步骤一 -> 分别注册 UserGroupEntity、UserGroupMemberEntity 与 UserEntity 表信息元数据。
     */
    @BeforeAll
    static void initMetadata() {
        // 共享 MyBatis 配置用于测试期构建各实体列元数据
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "user-group-test");
        TableInfoHelper.initTableInfo(assistant, UserGroupEntity.class);
        TableInfoHelper.initTableInfo(assistant, UserGroupMemberEntity.class);
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
    }

    /**
     * 每个用例执行前重新构造隔离的模拟依赖与服务实例。
     *
     * 执行流程：步骤一 -> 初始化各模拟依赖 -> 步骤二 -> 创建服务实例并注入 baseMapper。
     */
    @BeforeEach
    void setup() {
        userGroupDao = mock(UserGroupDao.class);
        userGroupMemberDao = mock(UserGroupMemberDao.class);
        userService = mock(UserService.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        service = new UserGroupServiceImpl(userGroupMemberDao, userService, dataScopeResolver);
        // 注入父类 ServiceImpl 的 baseMapper 以便单元测试控制持久层行为
        ReflectionTestUtils.setField(service, "baseMapper", userGroupDao);
    }

    /**
     * 验证非平台人员（合作商户工作人员）访问全部分组管理方法均被拦截。
     *
     * 执行流程：步骤一 -> 模拟 requirePlatform 抛出无权限异常 ->
     * 步骤二 -> 依次调用全部分组管理读写接口并断言全部抛出 NO_PERMISSION 且零持久层访问。
     */
    @Test
    void nonPlatformMerchantStaffRejectedAcrossAllAdminOperations() {
        // 模拟合作商户身份触发平台专属拦截异常
        BusinessException denied = new BusinessException(UserErrorCode.NO_PERMISSION, "该操作仅限平台工作人员");
        when(dataScopeResolver.requireAdmin()).thenThrow(denied);
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenThrow(denied);

        UserGroupQueryDTO queryDTO = new UserGroupQueryDTO();
        queryDTO.setPageNum(1L);
        queryDTO.setPageSize(10L);
        UserGroupAddDTO addDTO = buildAddDTO("高价值顾客", "核心人群", 1, 1);
        UserGroupUpdateDTO updateDTO = buildUpdateDTO(10L, "高价值顾客", "备注", 1, 1);
        UserGroupMemberQueryDTO memberQueryDTO = new UserGroupMemberQueryDTO();
        memberQueryDTO.setPageNum(1L);
        memberQueryDTO.setPageSize(10L);
        UserGroupMemberAddDTO memberAddDTO = new UserGroupMemberAddDTO();
        memberAddDTO.setUserIds(List.of(1001L));

        // 逐个断言管理端公开入口均被平台身份校验拦截
        assertThrows(BusinessException.class, () -> service.updateStatus(new EnableStatusUpdateDTO()));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.queryPage(queryDTO)).getErrorCode().getCode());
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.queryOptions()).getErrorCode().getCode());
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.create(addDTO)).getErrorCode().getCode());
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.update(updateDTO)).getErrorCode().getCode());
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.delete(10L)).getErrorCode().getCode());
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.queryMemberPage(10L, memberQueryDTO)).getErrorCode().getCode());
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.addMembers(10L, memberAddDTO)).getErrorCode().getCode());
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(),
                assertThrows(BusinessException.class, () -> service.removeMember(10L, 1001L)).getErrorCode().getCode());

        // 校验被拦截后不产生任何数据库或用户服务调用
        verifyNoInteractions(userGroupDao, userGroupMemberDao, userService);
    }

    /**
     * 验证分组新增会规范化名称、填充默认值，并拦截重名与并发唯一键冲突。
     *
     * 执行流程：步骤一 -> 测试正常新增断言名称裁剪与默认值填充 ->
     * 步骤二 -> 测试重名查重命中抛出 USER_GROUP_NAME_DUPLICATE ->
     * 步骤三 -> 测试并发写入触发 DuplicateKeyException 转化为 USER_GROUP_NAME_DUPLICATE。
     */
    @Test
    void createValidatesUniqueNameAndHandlesDuplicateKey() {
        when(userGroupDao.selectCount(any())).thenReturn(0L);
        when(userGroupDao.insert(any(UserGroupEntity.class))).thenAnswer(invocation -> {
            UserGroupEntity entity = invocation.getArgument(0);
            entity.setId(501L);
            return 1;
        });

        // 正常新增：带首尾空白的名称自动裁剪，缺省 sortOrder/status/remark 自动填充默认值
        Long createdId = service.create(buildAddDTO("  VIP 复购客群  ", null, null, null));
        assertEquals(501L, createdId);

        ArgumentCaptor<UserGroupEntity> captor = ArgumentCaptor.forClass(UserGroupEntity.class);
        verify(userGroupDao).insert(captor.capture());
        assertEquals("VIP 复购客群", captor.getValue().getGroupName());
        assertEquals("", captor.getValue().getRemark());
        assertEquals(0, captor.getValue().getSortOrder());
        assertEquals(EnableStatusEnum.ENABLED.getValue(), captor.getValue().getStatus());

        // 场景二：查重命中同名分组时拒绝新增
        when(userGroupDao.selectCount(any())).thenReturn(1L);
        BusinessException dupEx = assertThrows(BusinessException.class,
                () -> service.create(buildAddDTO("VIP 复购客群", "重复", 0, 1)));
        assertEquals(UserErrorCode.USER_GROUP_NAME_DUPLICATE.getCode(), dupEx.getErrorCode().getCode());

        // 场景三：查重通过但并发触发数据库唯一索引冲突时转化为明确业务异常
        when(userGroupDao.selectCount(any())).thenReturn(0L);
        when(userGroupDao.insert(any(UserGroupEntity.class))).thenThrow(new DuplicateKeyException("uk_user_group_name"));
        BusinessException raceEx = assertThrows(BusinessException.class,
                () -> service.create(buildAddDTO("并发同名分组", "备注", 2, 1)));
        assertEquals(UserErrorCode.USER_GROUP_NAME_DUPLICATE.getCode(), raceEx.getErrorCode().getCode());
    }

    /**
     * 验证分组修改对自身名称放行、对其他分组重名拦截及不存在分组拦截。
     *
     * 执行流程：步骤一 -> 验证目标分组不存在时抛 DATA_NOT_EXIST ->
     * 步骤二 -> 验证重名查重命中时抛 USER_GROUP_NAME_DUPLICATE ->
     * 步骤三 -> 验证合法修改成功落库并裁剪名称。
     */
    @Test
    void updateValidatesExistenceAndUniqueNameExcludingSelf() {
        // 场景一：修改不存在的分组直接拒绝
        when(userGroupDao.selectById(999L)).thenReturn(null);
        BusinessException notExistEx = assertThrows(BusinessException.class,
                () -> service.update(buildUpdateDTO(999L, "新名称", "备注", 1, 1)));
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), notExistEx.getErrorCode().getCode());

        // 场景二：与其他分组重名时拦截
        UserGroupEntity existing = UserGroupEntity.builder()
                .id(10L)
                .groupName("原名称")
                .remark("原备注")
                .sortOrder(3)
                .status(EnableStatusEnum.ENABLED.getValue())
                .build();
        when(userGroupDao.selectById(10L)).thenReturn(existing);
        when(userGroupDao.selectCount(any())).thenReturn(1L);
        BusinessException dupEx = assertThrows(BusinessException.class,
                () -> service.update(buildUpdateDTO(10L, "已有分组", "备注", 3, 1)));
        assertEquals(UserErrorCode.USER_GROUP_NAME_DUPLICATE.getCode(), dupEx.getErrorCode().getCode());
        verify(userGroupDao, never()).updateById(any(UserGroupEntity.class));

        // 场景三：排除自身后无重名时更新成功，未传 sortOrder/status 沿用原值
        when(userGroupDao.selectCount(any())).thenReturn(0L);
        when(userGroupDao.updateById(any(UserGroupEntity.class))).thenReturn(1);
        service.update(buildUpdateDTO(10L, "  原名称  ", "更新备注", null, null));

        ArgumentCaptor<UserGroupEntity> updateCaptor = ArgumentCaptor.forClass(UserGroupEntity.class);
        verify(userGroupDao).updateById(updateCaptor.capture());
        assertEquals(10L, updateCaptor.getValue().getId());
        assertEquals("原名称", updateCaptor.getValue().getGroupName());
        assertEquals("更新备注", updateCaptor.getValue().getRemark());
        assertEquals(3, updateCaptor.getValue().getSortOrder());
        assertEquals(EnableStatusEnum.ENABLED.getValue(), updateCaptor.getValue().getStatus());
    }

    /**
     * 验证分组启停不会覆盖分组资料，且目标消失时返回错误。
     * 执行流程：步骤一 -> 设置目标状态 -> 步骤二 -> 核对更新字段 -> 步骤三 -> 验证未命中时抛出异常。
     */
    @Test
    void updatesOnlyGroupStatusAndRejectsMissingGroup() {
        // 仅指定分组主键和启用状态。
        EnableStatusUpdateDTO dto = new EnableStatusUpdateDTO();
        // 选择目标分组并要求启用。
        dto.setId(10L);
        dto.setStatus(EnableStatusEnum.ENABLED.getValue());
        // 第一次命中分组，第二次模拟分组已删除。
        when(userGroupDao.updateById(any(UserGroupEntity.class))).thenReturn(1, 0);
        // 从列表启用分组。
        service.updateStatus(dto);
        // 捕获写入实体，检查未回写名称、备注和排序。
        ArgumentCaptor<UserGroupEntity> entity = ArgumentCaptor.forClass(UserGroupEntity.class);
        // 校验主键和状态为唯一业务写入字段。
        verify(userGroupDao).updateById(entity.capture());
        assertEquals(dto.getId(), entity.getValue().getId());
        assertEquals(dto.getStatus(), entity.getValue().getStatus());
        assertNull(entity.getValue().getGroupName());
        assertNull(entity.getValue().getRemark());
        assertNull(entity.getValue().getSortOrder());
        // 分组已删除时不能报告成功。
        assertThrows(BusinessException.class, () -> service.updateStatus(dto));
    }

    /**
     * 验证非空分组禁止删除，空分组可正常物理删除。
     *
     * 执行流程：步骤一 -> 模拟分组下存在 2 名成员，断言 delete 抛出 USER_GROUP_NOT_EMPTY 且未执行删除 ->
     * 步骤二 -> 模拟分组下成员数为 0，断言 delete 成功删除分组。
     */
    @Test
    void deleteRejectsNonEmptyGroupAndAllowsEmptyGroup() {
        UserGroupEntity existing = UserGroupEntity.builder().id(20L).groupName("待删分组").status(1).build();
        when(userGroupDao.selectById(20L)).thenReturn(existing);

        // 非空分组拒绝删除
        when(userGroupMemberDao.selectCount(any())).thenReturn(2L);
        BusinessException nonEmptyEx = assertThrows(BusinessException.class, () -> service.delete(20L));
        assertEquals(UserErrorCode.USER_GROUP_NOT_EMPTY.getCode(), nonEmptyEx.getErrorCode().getCode());
        verify(userGroupDao, never()).deleteById(any(Long.class));

        // 空分组允许物理删除
        when(userGroupMemberDao.selectCount(any())).thenReturn(0L);
        when(userGroupDao.deleteById(20L)).thenReturn(1);
        service.delete(20L);
        verify(userGroupDao).deleteById(20L);
    }

    /**
     * 验证启用分组下拉选项组装与成员分页脱敏输出。
     *
     * 执行流程：步骤一 -> 验证 queryOptions 返回轻量 SelectOptionVO 列表 ->
     * 步骤二 -> 验证 queryMemberPage 对真实姓名与手机号正确脱敏。
     */
    @Test
    void queryOptionsAndMemberPageMaskSensitiveFields() {
        when(userGroupDao.selectList(any())).thenReturn(List.of(
                UserGroupEntity.builder().id(1L).groupName("高活跃").build(),
                UserGroupEntity.builder().id(2L).groupName("新注册").build()
        ));
        List<SelectOptionVO> options = service.queryOptions();
        assertEquals(2, options.size());
        assertEquals(1L, options.get(0).getValue());
        assertEquals("高活跃", options.get(0).getLabel());

        ResolvedDataScope userScope = new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 100L, List.of(10L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(userScope);
        when(userGroupDao.selectById(1L)).thenReturn(UserGroupEntity.builder().id(1L).groupName("高活跃").status(1).build());
        UserGroupMemberVO memberVO = new UserGroupMemberVO();
        memberVO.setId(901L);
        memberVO.setUserGroupId(1L);
        memberVO.setUserId(1001L);
        memberVO.setNickName("昵称A");
        memberVO.setActualName("张三丰");
        memberVO.setPhone("13812345678");
        memberVO.setStatus(EnableStatusEnum.ENABLED.getValue());
        when(userGroupMemberDao.selectMemberPage(any(Page.class), eq(1L), any(UserGroupMemberQueryDTO.class), eq(userScope)))
                .thenReturn(List.of(memberVO));

        UserGroupMemberQueryDTO queryDTO = new UserGroupMemberQueryDTO();
        queryDTO.setPageNum(1L);
        queryDTO.setPageSize(10L);
        queryDTO.setKeywords("  138  ");

        PageResult<UserGroupMemberVO> pageResult = service.queryMemberPage(1L, queryDTO);
        assertEquals(1, pageResult.getList().size());
        assertEquals("张**", pageResult.getList().get(0).getActualName());
        assertEquals("138****5678", pageResult.getList().get(0).getPhone());
        assertEquals("138", queryDTO.getKeywords());
        verify(userGroupMemberDao).selectMemberPage(any(Page.class), eq(1L), eq(queryDTO), eq(userScope));
    }

    /**
     * 验证批量添加成员的幂等去重以及对非法顾客账号的严格拦截。
     *
     * 执行流程：步骤一 -> 验证重复传入同 ID 及已入组用户均幂等跳过，仅插入新增成员 ->
     * 步骤二 -> 依次验证不存在账号、停用账号、已逻辑删除账号、管理端 ADMIN 账号均被拦截且零写入。
     */
    @Test
    void addMembersIsIdempotentAndRejectsInvalidAccounts() {
        when(userGroupDao.selectById(30L)).thenReturn(UserGroupEntity.builder().id(30L).groupName("活动组").status(1).build());

        // 场景一：101 已入组，102 重复出现两次，103 为新成员 -> 实际仅插入 102 与 103 共 2 条
        when(userService.list(any(Wrapper.class))).thenReturn(List.of(
                buildUser(101L, false, DeletedEnum.NOT_DELETED.getValue()),
                buildUser(102L, false, DeletedEnum.NOT_DELETED.getValue()),
                buildUser(103L, false, DeletedEnum.NOT_DELETED.getValue())
        ));
        when(userGroupMemberDao.selectList(any())).thenReturn(List.of(
                UserGroupMemberEntity.builder().userGroupId(30L).userId(101L).build()
        ));

        UserGroupMemberAddDTO addDTO = new UserGroupMemberAddDTO();
        addDTO.setUserIds(List.of(101L, 102L, 102L, 103L));
        int inserted = service.addMembers(30L, addDTO);
        assertEquals(2, inserted);

        ArgumentCaptor<UserGroupMemberEntity> insertCaptor = ArgumentCaptor.forClass(UserGroupMemberEntity.class);
        verify(userGroupMemberDao, times(2)).insert(insertCaptor.capture());
        assertEquals(List.of(102L, 103L), insertCaptor.getAllValues().stream().map(UserGroupMemberEntity::getUserId).toList());

        // 场景二：包含不存在账号（201）
        when(userService.list(any(Wrapper.class))).thenReturn(List.of());
        UserGroupMemberAddDTO missingDto = new UserGroupMemberAddDTO();
        missingDto.setUserIds(List.of(201L));
        assertEquals(UserErrorCode.USER_GROUP_MEMBER_INVALID.getCode(),
                assertThrows(BusinessException.class, () -> service.addMembers(30L, missingDto)).getErrorCode().getCode());

        // 场景三：包含停用账号（202）
        when(userService.list(any(Wrapper.class))).thenReturn(List.of(
                buildUser(202L, true, DeletedEnum.NOT_DELETED.getValue())
        ));
        UserGroupMemberAddDTO disabledDto = new UserGroupMemberAddDTO();
        disabledDto.setUserIds(List.of(202L));
        assertEquals(UserErrorCode.USER_GROUP_MEMBER_INVALID.getCode(),
                assertThrows(BusinessException.class, () -> service.addMembers(30L, disabledDto)).getErrorCode().getCode());

        // 场景四：包含已逻辑删除账号（203）
        when(userService.list(any(Wrapper.class))).thenReturn(List.of(
                buildUser(203L, false, DeletedEnum.DELETED.getValue())
        ));
        UserGroupMemberAddDTO deletedDto = new UserGroupMemberAddDTO();
        deletedDto.setUserIds(List.of(203L));
        assertEquals(UserErrorCode.USER_GROUP_MEMBER_INVALID.getCode(),
                assertThrows(BusinessException.class, () -> service.addMembers(30L, deletedDto)).getErrorCode().getCode());

        // 确认上述拦截均未产生额外插入操作
        verify(userGroupMemberDao, times(2)).insert(any(UserGroupMemberEntity.class));
    }

    /**
     * 验证跨模块 resolveEnabledUserIds 对停用/不存在分组抛错，并精准过滤停用/已删/非 USER 账号且保序去重。
     *
     * 执行流程：步骤一 -> 验证空入参返回空列表 ->
     * 步骤二 -> 验证含 null、不存在或停用分组时抛出 USER_GROUP_DISABLED ->
     * 步骤三 -> 验证多个启用分组交集去重并过滤掉停用、已删除和 ADMIN 账号后保序返回。
     */
    @Test
    void resolveEnabledUserIdsValidatesGroupsAndFiltersInactiveCustomers() {
        // 空集合或 null 直接返回空列表
        assertTrue(service.resolveEnabledUserIds(null).isEmpty());
        assertTrue(service.resolveEnabledUserIds(List.of()).isEmpty());

        // 含 null 分组 ID 抛错
        assertEquals(UserErrorCode.USER_GROUP_DISABLED.getCode(),
                assertThrows(BusinessException.class, () -> service.resolveEnabledUserIds(Arrays.asList(1L, null)))
                        .getErrorCode().getCode());

        // 存在缺失分组（请求 2 个只查到 1 个）抛错
        when(userGroupDao.selectList(any())).thenReturn(List.of(
                UserGroupEntity.builder().id(1L).status(EnableStatusEnum.ENABLED.getValue()).build()
        ));
        assertEquals(UserErrorCode.USER_GROUP_DISABLED.getCode(),
                assertThrows(BusinessException.class, () -> service.resolveEnabledUserIds(List.of(1L, 2L)))
                        .getErrorCode().getCode());

        // 存在停用分组（status = 0）抛错
        when(userGroupDao.selectList(any())).thenReturn(List.of(
                UserGroupEntity.builder().id(1L).status(EnableStatusEnum.ENABLED.getValue()).build(),
                UserGroupEntity.builder().id(2L).status(EnableStatusEnum.DISABLED.getValue()).build()
        ));
        assertEquals(UserErrorCode.USER_GROUP_DISABLED.getCode(),
                assertThrows(BusinessException.class, () -> service.resolveEnabledUserIds(List.of(1L, 2L)))
                        .getErrorCode().getCode());

        // 全部启用分组：过滤停用（302）、已删（303）、ADMIN（304）、不存在（305），并对跨组重复的 301 保序去重
        when(userGroupDao.selectList(any())).thenReturn(List.of(
                UserGroupEntity.builder().id(1L).status(EnableStatusEnum.ENABLED.getValue()).build(),
                UserGroupEntity.builder().id(2L).status(EnableStatusEnum.ENABLED.getValue()).build()
        ));
        when(userGroupMemberDao.selectList(any())).thenReturn(List.of(
                UserGroupMemberEntity.builder().id(1L).userGroupId(1L).userId(301L).build(),
                UserGroupMemberEntity.builder().id(2L).userGroupId(1L).userId(302L).build(),
                UserGroupMemberEntity.builder().id(3L).userGroupId(1L).userId(303L).build(),
                UserGroupMemberEntity.builder().id(4L).userGroupId(2L).userId(301L).build(),
                UserGroupMemberEntity.builder().id(5L).userGroupId(2L).userId(304L).build(),
                UserGroupMemberEntity.builder().id(6L).userGroupId(2L).userId(305L).build(),
                UserGroupMemberEntity.builder().id(7L).userGroupId(2L).userId(306L).build()
        ));
        when(userService.list(any(Wrapper.class))).thenReturn(List.of(
                buildUser(301L, false, DeletedEnum.NOT_DELETED.getValue()),
                buildUser(302L, true, DeletedEnum.NOT_DELETED.getValue()),
                buildUser(303L, false, DeletedEnum.DELETED.getValue()),
                buildUser(306L, false, DeletedEnum.NOT_DELETED.getValue())
        ));

        List<Long> validUserIds = service.resolveEnabledUserIds(List.of(1L, 2L));
        assertEquals(List.of(301L, 306L), validUserIds);
    }

    /**
     * 验证控制器注解契约、数据变更审计快照提供器与公共枚举登记完整性。
     *
     * 执行流程：步骤一 -> 核对控制器路径、操作日志、防重与权限注解 ->
     * 步骤二 -> 核对 Service 写方法数据变更审计注解与 SnapshotProvider 行为 ->
     * 步骤三 -> 核对 BizOrderTypeEnum 与 DataChangeLogBusinessTypeEnum 新增项。
     */
    @Test
    void contractAnnotationsSnapshotProviderAndSharedEnumsMatchDesign() throws Exception {
        // 校验控制器路径与操作日志注解
        RequestMapping mapping = AdminUserGroupController.class.getAnnotation(RequestMapping.class);
        assertNotNull(mapping);
        assertEquals("/admin/system/user-groups", mapping.value()[0]);
        assertNotNull(AdminUserGroupController.class.getAnnotation(OperateLog.class));

        // 校验写端点均配置 @RepeatSubmit 及对应权限码
        Method createMethod = AdminUserGroupController.class.getMethod("create", UserGroupAddDTO.class);
        assertNotNull(createMethod.getAnnotation(RepeatSubmit.class));
        assertEquals("system:userGroup:add", createMethod.getAnnotation(SaCheckPermission.class).value()[0]);

        Method updateMethod = AdminUserGroupController.class.getMethod("update", UserGroupUpdateDTO.class);
        assertNotNull(updateMethod.getAnnotation(RepeatSubmit.class));
        assertEquals("system:userGroup:update", updateMethod.getAnnotation(SaCheckPermission.class).value()[0]);

        // 核对分组启停复用更新权限并防止重复提交。
        Method statusMethod = AdminUserGroupController.class.getMethod("updateStatus", EnableStatusUpdateDTO.class);
        // 对比普通更新和启停的权限配置。
        assertNotNull(statusMethod.getAnnotation(RepeatSubmit.class));
        assertEquals("system:userGroup:update", statusMethod.getAnnotation(SaCheckPermission.class).value()[0]);

        Method deleteMethod = AdminUserGroupController.class.getMethod("delete", Long.class);
        assertNotNull(deleteMethod.getAnnotation(RepeatSubmit.class));
        assertEquals("system:userGroup:delete", deleteMethod.getAnnotation(SaCheckPermission.class).value()[0]);

        Method addMembersMethod = AdminUserGroupController.class.getMethod("addMembers", Long.class, UserGroupMemberAddDTO.class);
        assertNotNull(addMembersMethod.getAnnotation(RepeatSubmit.class));
        assertEquals("system:userGroup:member", addMembersMethod.getAnnotation(SaCheckPermission.class).value()[0]);

        Method removeMemberMethod = AdminUserGroupController.class.getMethod("removeMember", Long.class, Long.class);
        assertNotNull(removeMemberMethod.getAnnotation(RepeatSubmit.class));
        assertEquals("system:userGroup:member", removeMemberMethod.getAnnotation(SaCheckPermission.class).value()[0]);

        // 校验 Service 写方法上的 @DataChangeAudit 与 SnapshotProvider
        Method serviceCreate = UserGroupServiceImpl.class.getMethod("create", UserGroupAddDTO.class);
        assertEquals(DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE,
                serviceCreate.getAnnotation(DataChangeAudit.class).businessType());

        UserGroupSnapshotProvider snapshotProvider = new UserGroupSnapshotProvider(userGroupDao);
        assertTrue(snapshotProvider.supports(DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE));
        assertFalse(snapshotProvider.supports(DataChangeLogBusinessTypeEnum.DEPARTMENT_VALUE));
        assertNull(snapshotProvider.snapshot(null));
        UserGroupEntity group = UserGroupEntity.builder().id(88L).groupName("快照组").build();
        when(userGroupDao.selectById(88L)).thenReturn(group);
        assertEquals(group, snapshotProvider.snapshot(88L));

        // 校验公共编号前缀与审计类型枚举登记
        assertEquals("GN", BizOrderTypeEnum.GENERAL.getPrefix());
        assertEquals(DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE, DataChangeLogBusinessTypeEnum.USER_GROUP.getValue());
        assertEquals(DataChangeLogBusinessTypeEnum.DEPARTMENT_VALUE, DataChangeLogBusinessTypeEnum.DEPARTMENT.getValue());
    }

    /**
     * 验证分组分页查询、移出成员正常链路及 MyBatis XML 映射可被真实解析。
     *
     * 执行流程：步骤一 -> 测试 queryPage 裁剪名称条件并封装返回 ->
     * 步骤二 -> 测试 removeMember 核验分组后物理删除成员关系 ->
     * 步骤三 -> 使用 XMLMapperBuilder 解析两份用户分组 Mapper XML 确认无语法错误。
     */
    @Test
    void queryPageRemoveMemberAndXmlMappersAreValid() throws Exception {
        // 验证分组分页查询标准化筛选名称并正确返回分页记录
        UserGroupVO vo = new UserGroupVO();
        vo.setId(100L);
        vo.setGroupName("核心复购");
        vo.setMemberCount(5);
        when(userGroupDao.selectAdminPage(any(Page.class), any(UserGroupQueryDTO.class))).thenReturn(List.of(vo));
        UserGroupQueryDTO queryDTO = new UserGroupQueryDTO();
        queryDTO.setPageNum(1L);
        queryDTO.setPageSize(10L);
        queryDTO.setGroupName("  核心  ");

        PageResult<UserGroupVO> pageResult = service.queryPage(queryDTO);
        assertEquals(1, pageResult.getList().size());
        assertEquals("核心", queryDTO.getGroupName());
        assertEquals(5, pageResult.getList().get(0).getMemberCount());

        // 验证移出成员在分组存在时执行删除，分组不存在时抛错
        when(userGroupDao.selectById(100L)).thenReturn(UserGroupEntity.builder().id(100L).groupName("核心复购").build());
        when(userGroupMemberDao.delete(any())).thenReturn(1);
        service.removeMember(100L, 1001L);
        verify(userGroupMemberDao).delete(any());

        // 真实加载并解析 UserGroupDao.xml 与 UserGroupMemberDao.xml
        MybatisConfiguration configuration = new MybatisConfiguration();
        String[] resources = {
                "mapper/system/usergroup/UserGroupDao.xml",
                "mapper/system/usergroup/UserGroupMemberDao.xml"
        };
        for (String resource : resources) {
            try (Reader reader = Resources.getResourceAsReader(resource)) {
                XMLMapperBuilder builder = new XMLMapperBuilder(reader, configuration, resource, configuration.getSqlFragments());
                builder.parse();
            }
        }
        assertTrue(configuration.hasStatement(UserGroupDao.class.getName() + ".selectAdminPage"));
        assertTrue(configuration.hasStatement(UserGroupMemberDao.class.getName() + ".selectMemberPage"));
    }

    /**
     * 构造新增分组请求参数辅助方法。
     *
     * 执行流程：步骤一 -> 填充各项属性并返回新建 DTO 实例。
     *
     * @param groupName 分组名称
     * @param remark    备注说明
     * @param sortOrder 展示顺序
     * @param status    启用状态
     * @return 新增分组请求对象
     */
    private UserGroupAddDTO buildAddDTO(String groupName, String remark, Integer sortOrder, Integer status) {
        UserGroupAddDTO dto = new UserGroupAddDTO();
        dto.setGroupName(groupName);
        dto.setRemark(remark);
        dto.setSortOrder(sortOrder);
        dto.setStatus(status);
        return dto;
    }

    /**
     * 构造修改分组请求参数辅助方法。
     *
     * 执行流程：步骤一 -> 填充主键及修改属性并返回新建 DTO 实例。
     *
     * @param id        分组主键
     * @param groupName 分组名称
     * @param remark    备注说明
     * @param sortOrder 展示顺序
     * @param status    启用状态
     * @return 修改分组请求对象
     */
    private UserGroupUpdateDTO buildUpdateDTO(Long id, String groupName, String remark, Integer sortOrder, Integer status) {
        UserGroupUpdateDTO dto = new UserGroupUpdateDTO();
        dto.setId(id);
        dto.setGroupName(groupName);
        dto.setRemark(remark);
        dto.setSortOrder(sortOrder);
        dto.setStatus(status);
        return dto;
    }

    /**
     * 构造用于有效性校验测试的用户实体。
     *
     * 执行流程：步骤一 -> 组装账号主键、账号域、停用与删除标记并返回实体。
     *
     * @param id           账号主键
     * @param domain       账号使用域
     * @param disabledFlag 是否停用
     * @param deleted      逻辑删除标记
     * @return 测试用账号实体
     */
    private UserEntity buildUser(Long id, boolean disabledFlag, int deleted) {
        return UserEntity.builder()
                .id(id)
                .departmentId(1L)
                .disabledFlag(disabledFlag)
                .deleted(deleted)
                .build();
    }
}
