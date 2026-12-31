package com.diluxue.diplus.boot.module.system.user.service.impl;

import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.role.controller.admin.UserRoleController;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleRemoveDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.user.controller.admin.UserController;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserBatchUpdateDepartmentDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserIdDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.query.UserQueryDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.usergroup.dao.UserGroupMemberDao;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupMemberQueryDTO;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import jakarta.validation.Validation;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 员工、角色成员、用户组成员与部门映射的数据范围 SQL、锁语句及控制器防重/审计契约验证。
 *
 * @author lzl
 * @since 2026/12/21
 */
class UserPermissionSqlTest {

    /** 模拟员工甲的主键标识，用于验证 SELF 仅匹配自身而非其创建的员工乙。 */
    private static final Long STAFF_A_ID = 1001L;

    /** 模拟员工丙所在的指定授权部门主键。 */
    private static final Long DEPT_C_ID = 3001L;

    /** 模拟第二授权部门主键，用于验证多部门 IN 参数绑定。 */
    private static final Long DEPT_D_ID = 3002L;

    /** 离线解析全部目标 XML 映射后的共享 MyBatis 配置。 */
    private static MybatisConfiguration configuration;

    /**
     * 解析员工、角色成员、用户组成员和部门四份真实 MyBatis XML 映射并初始化实体元数据。
     *
     * 执行流程：步骤一 -> 构造 MybatisConfiguration 并加载四份 DAO XML ->
     * 步骤二 -> 注册 UserEntity 表信息以支持 LambdaWrapper SQL 生成校验。
     *
     * @throws Exception XML 资源读取失败时抛出
     */
    @BeforeAll
    static void initMappers() throws Exception {
        configuration = new MybatisConfiguration();
        // UserDao 的删除检查包含共享外协反向引用，独立测试也需注册该片段。
        ExtensionSqlFixture.registerCooperation(configuration);
        // 解析实际账号及文件来源映射，复核权限过滤条件。
        String[] resources = {
                "mapper/support/FileDao.xml",
                "mapper/system/user/UserDao.xml",
                "mapper/system/role/UserRoleDao.xml",
                "mapper/system/usergroup/UserGroupMemberDao.xml",
                "mapper/system/department/DepartmentDao.xml"
        };
        for (String resource : resources) {
            try (InputStream input = Resources.getResourceAsStream(resource)) {
                new MybatisXMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        // 注册 UserEntity 实体元数据，供 DataScopeOperations 四参 SQL 验证使用
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "user-perm-sql-test"), UserEntity.class);
    }

    /**
     * 专号和应用展示名都能直接粘贴到用户管理查询框。
     * 执行流程：步骤一 -> 校验完整账号和带后缀名称 -> 步骤二 -> 校验超长关键词仍然被拒绝。
     */
    @Test
    void acceptsFullApplicationAccountAndDisplayNameAsKeyword() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // 与用户分页入口使用同一套关键词校验约束，独立于每页条数配置。
            var validator = factory.getValidator();
            assertTrue(validator.validateValue(UserQueryDTO.class, "keyword", "api" + "a".repeat(32)).isEmpty());
            assertTrue(validator.validateValue(UserQueryDTO.class, "keyword", "甲".repeat(40) + "（API）").isEmpty());
            assertFalse(validator.validateValue(UserQueryDTO.class, "keyword", "甲".repeat(46)).isEmpty());
        }
    }

    /** 头像校验要排除历史款图和技术资料绑定，受保护的产品技术目录不进入通用分页。 */
    @Test
    void avatarLookupAndFilePageExcludePrivateProductSources() {
        var avatar = boundSql(UserDao.class.getName() + ".ownsAvatar", Map.of(
                "userId", STAFF_A_ID, "fileKey", "private/common/photo.png", "folder", 1, "creatorType", 1));
        String statement = normalize(avatar.getSql());
        assertTrue(statement.contains("f.deleted = 0 AND f.folder_type = ? AND f.create_by = ?"), statement);
        assertTrue(statement.contains("f.creator_user_type = ?") && statement.contains("u.id = f.create_by"), statement);
        assertTrue(statement.contains("CAST(u.avatar AS BINARY)") && statement.contains("CAST(f.file_key AS BINARY)"), statement);
        for (String source : List.of("product_item_image", "product_item_color", "product_item_attachment", "product_item_tech_file")) {
            assertTrue(statement.contains("NOT EXISTS (SELECT 1 FROM " + source), statement);
        }
        // 通用文件名、对象键与业务主键均属于敏感元数据。
        var page = boundSql(com.diluxue.diplus.base.module.support.file.dao.FileDao.class.getName() + ".queryPage",
                Map.of("queryDTO", new com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO()));
        assertTrue(normalize(page.getSql()).contains("file.folder_type != 15"));
    }

    /**
     * 验证 UserDao 全部受控读写语句覆盖全部范围分支、隐藏手机号关键词搜索及移除旧无范围启停语句。
     *
     * 执行流程：步骤一 -> 确认旧 updateDisableFlag 语句已移除、lockTarget 保留并含 user_uid ->
     * 步骤二 -> 对 queryPage 验证手机号关键词与 SELF、SELF_OR_DEPARTMENTS、ALL、NONE/null 四类范围共存 ->
     * 步骤三 -> 依次验证 getUserById、queryOptions、selectUserByDisabledAndDeleted、deleteAccounts 与 getAccountIncludingDeleted 的范围 SQL 与参数绑定。
     */
    @Test
    void userDaoStatementsApplyUserDataScopeAcrossReadAndWriteOperations() {
        String ns = UserDao.class.getName();
        // 在任员工只限制未完结且未删除的本人任务，历史保留不应妨碍停用。
        var tasks = boundSql(ns + ".hasOpenOrderTasks", Map.of("ids", List.of(STAFF_A_ID, 1002L)));
        var taskSql = normalize(tasks.getSql());
        assertTrue(taskSql.contains("FROM trade_order_task WHERE deleted = 0 AND status IN ('PENDING', 'ACCEPTED') AND assignee_id IN"), taskSql);
        assertTrue(taskSql.contains("FOR SHARE"), taskSql);
        assertEquals(2, tasks.getParameterMappings().size());
        // 确认旧的无范围 updateDisableFlag 已从映射中彻底移除
        assertFalse(configuration.hasStatement(ns + ".updateDisableFlag"));
        // 确认 lockTarget 保留且读取重置密码所需的 user_uid
        BoundSql lockBound = boundSql(ns + ".lockTarget", Map.of(
                "userId", STAFF_A_ID,
                "dataScope", new ResolvedDataScope(Kind.SELF, STAFF_A_ID, List.of())));
        String lockSql = normalize(lockBound.getSql());
        assertTrue(lockSql.contains("`user`.user_uid"), lockSql);
        assertTrue(lockSql.contains("WHERE `user`.id = ? AND `user`.deleted = 0 AND `user`.id = ? FOR UPDATE"), lockSql);

        // 构造只命中隐藏手机号的关键词查询，核对 SELF 仅匹配 user.id（不含 create_by）
        UserQueryDTO queryDTO = new UserQueryDTO();
        queryDTO.setKeyword("13800138");
        queryDTO.setDeleted(0);
        ResolvedDataScope selfScope = new ResolvedDataScope(Kind.SELF, STAFF_A_ID, List.of());
        BoundSql selfPage = boundSql(ns + ".queryPage", Map.of(
                "page", new Page<>(1, 10), "queryDTO", queryDTO, "dataScope", selfScope));
        String selfPageSql = normalize(selfPage.getSql());
        assertTrue(selfPageSql.contains("OR INSTR(`user`.username, ?)"), selfPageSql);
        assertTrue(selfPageSql.contains("`user`.user_uid LIKE 'open:%' AS username_managed"), selfPageSql);
        assertTrue(selfPageSql.contains("`user`.user_uid LIKE 'open:%' AS real_name_managed"), selfPageSql);
        assertTrue(selfPageSql.contains("OR INSTR(`user`.phone, ?)"), selfPageSql);
        assertTrue(selfPageSql.contains("AND `user`.id = ?"), selfPageSql);
        assertFalse(selfPageSql.contains("create_by"), selfPageSql);

        // 核对 SELF_OR_DEPARTMENTS 在 queryPage 上生成独立括号并准确绑定本人与指定部门参数
        ResolvedDataScope selfOrDepts = new ResolvedDataScope(
                Kind.SELF_OR_DEPARTMENTS, STAFF_A_ID, List.of(DEPT_C_ID, DEPT_D_ID));
        BoundSql comboPage = boundSql(ns + ".queryPage", Map.of(
                "page", new Page<>(1, 10), "queryDTO", queryDTO, "dataScope", selfOrDepts));
        String comboPageSql = normalize(comboPage.getSql());
        assertTrue(comboPageSql.contains("AND ( `user`.id = ? OR `user`.department_id IN ( ? , ? ) )"), comboPageSql);
        List<String> comboProps = comboPage.getParameterMappings().stream().map(ParameterMapping::getProperty).toList();
        assertTrue(comboProps.contains("dataScope.userId"), comboProps.toString());

        // 核对 ALL 不追加范围限制，NONE 与 null 回退 AND 1 = 0
        BoundSql allPage = boundSql(ns + ".queryPage", Map.of(
                "page", new Page<>(1, 10), "queryDTO", queryDTO,
                "dataScope", new ResolvedDataScope(Kind.ALL, 1L, List.of())));
        assertFalse(normalize(allPage.getSql()).contains("1 = 0"));
        assertTrue(normalize(boundSql(ns + ".queryPage", nullableMap(
                "page", new Page<>(1, 10), "queryDTO", queryDTO, "dataScope", null)).getSql()).contains("AND 1 = 0"));
        assertTrue(normalize(boundSql(ns + ".queryPage", Map.of(
                "page", new Page<>(1, 10), "queryDTO", queryDTO,
                "dataScope", new ResolvedDataScope(Kind.NONE, STAFF_A_ID, List.of()))).getSql()).contains("AND 1 = 0"));

        // 核对 getUserById、queryOptions、selectUserByDisabledAndDeleted 均限定 USER 范围
        String detailSql = normalize(boundSql(ns + ".getUserById", Map.of("id", 200L, "dataScope", selfOrDepts)).getSql());
        assertTrue(detailSql.contains("WHERE `user`.id = ? AND `user`.deleted = 0 AND ( `user`.id = ? OR `user`.department_id IN ( ? , ? ) )"), detailSql);

        String optionsSql = normalize(boundSql(ns + ".queryOptions", Map.of("deleted", 0, "dataScope", selfScope)).getSql());
        assertTrue(optionsSql.contains("WHERE `user`.deleted = ? AND `user`.id = ? ORDER BY `user`.create_time DESC"), optionsSql);

        String listSql = normalize(boundSql(ns + ".selectUserByDisabledAndDeleted", Map.of(
                "disabledFlag", Boolean.FALSE, "deleted", 0, "dataScope", selfOrDepts)).getSql());
        assertTrue(listSql.contains("AND `user`.disabled_flag = ?"), listSql);
        assertTrue(listSql.contains("AND ( `user`.id = ? OR `user`.department_id IN ( ? , ? ) )"), listSql);

        // 核对 deleteAccounts 同时限定未删除、目标 ID 集合与范围，且空 ID 集合回退 1 = 0
        String deleteSql = normalize(boundSql(ns + ".deleteAccounts", Map.of(
                "ids", List.of(200L, 201L),
                "operatorId", STAFF_A_ID,
                "updateTime", LocalDateTime.of(2026, 12, 21, 12, 0),
                "dataScope", selfOrDepts)).getSql());
        assertTrue(deleteSql.contains("SET deleted = 1, active_phone = NULL, active_username = NULL"), deleteSql);
        assertTrue(deleteSql.contains("AND `user`.id IN ( ? , ? ) AND ( `user`.id = ? OR `user`.department_id IN ( ? , ? ) )"), deleteSql);
        String emptyDeleteSql = normalize(boundSql(ns + ".deleteAccounts", Map.of(
                "ids", List.of(),
                "operatorId", STAFF_A_ID,
                "updateTime", LocalDateTime.of(2026, 12, 21, 12, 0),
                "dataScope", new ResolvedDataScope(Kind.ALL, 1L, List.of()))).getSql());
        assertTrue(emptyDeleteSql.contains("AND 1 = 0"), emptyDeleteSql);

        // 核对 getAccountIncludingDeleted 不加 deleted = 0 但带范围（支持已删账号按原归属重试下线）
        String retrySql = normalize(boundSql(ns + ".getAccountIncludingDeleted", Map.of(
                "id", 200L, "dataScope", new ResolvedDataScope(Kind.DEPARTMENTS, STAFF_A_ID, List.of(DEPT_C_ID)))).getSql());
        assertTrue(retrySql.contains("WHERE `user`.id = ? AND `user`.department_id IN ( ? )"), retrySql);
        assertFalse(retrySql.contains("deleted = 0"), retrySql);
    }

    /**
     * 验证 UserRoleDao 的范围查询、全集下线名单保留、关系行锁及空集防护 SQL。
     *
     * 执行流程：步骤一 -> 验证 selectAdminUserIdsByRoleId 保持全集查询语义不受范围限制 ->
     * 步骤二 -> 验证 selectUserRoleByName 与 selectUserByRoleId 在员工表附加范围且保留角色限定 ->
     * 步骤三 -> 验证 lockRoleIds、lockMemberIds 与 batchDeleteUserRole 的加锁、排序与空集保护。
     */
    @Test
    void userRoleDaoAppliesScopeToQueriesAndLocksRelationsSafely() {
        String ns = UserRoleDao.class.getName();
        // 全集下线名单查询保持原语义不变，供 T4 收集全体有效成员使用
        String adminIdsSql = normalize(boundSql(ns + ".selectAdminUserIdsByRoleId", Map.of("roleId", 9L)).getSql());
        assertTrue(adminIdsSql.contains("WHERE ur.role_id = ? AND ur.deleted = 0"), adminIdsSql);
        assertFalse(adminIdsSql.contains("department_id"), adminIdsSql);

        ResolvedDataScope selfOrDepts = new ResolvedDataScope(
                Kind.SELF_OR_DEPARTMENTS, STAFF_A_ID, List.of(DEPT_C_ID));
        UserRoleQueryDTO queryDTO = new UserRoleQueryDTO();
        queryDTO.setRoleId("9");
        queryDTO.setKeywords("138");
        String pageSql = normalize(boundSql(ns + ".selectUserRoleByName", Map.of(
                "page", new Page<>(1, 10), "queryDTO", queryDTO, "dataScope", selfOrDepts)).getSql());
        assertTrue(pageSql.contains("AND user_role.role_id = ?"), pageSql);
        assertTrue(pageSql.contains("AND ( `user`.id = ? OR `user`.department_id IN ( ? ) )"), pageSql);

        String listSql = normalize(boundSql(ns + ".selectUserByRoleId", Map.of(
                "roleId", 9L, "dataScope", new ResolvedDataScope(Kind.NONE, STAFF_A_ID, List.of()))).getSql());
        assertTrue(listSql.contains("WHERE user_role.role_id = ? AND user_role.deleted = 0 AND 1 = 0"), listSql);

        // 验证员工角色关系锁与角色成员关系锁均按升序 FOR UPDATE 且空集合回退 1 = 0
        String lockRoleSql = normalize(boundSql(ns + ".lockRoleIds", Map.of("userId", STAFF_A_ID)).getSql());
        assertTrue(lockRoleSql.contains("WHERE ur.user_id = ? AND ur.deleted = 0 ORDER BY ur.role_id ASC FOR UPDATE"), lockRoleSql);

        String lockMemberSql = normalize(boundSql(ns + ".lockMemberIds", Map.of(
                "roleId", 9L, "userIds", Set.of(1001L, 1002L))).getSql());
        assertTrue(lockMemberSql.contains("AND ur.user_id IN ( ? , ? ) ORDER BY ur.user_id ASC FOR UPDATE"), lockMemberSql);

        String emptyLockMemberSql = normalize(boundSql(ns + ".lockMemberIds", Map.of(
                "roleId", 9L, "userIds", Set.of())).getSql());
        assertTrue(emptyLockMemberSql.contains("AND 1 = 0 ORDER BY ur.user_id ASC FOR UPDATE"), emptyLockMemberSql);

        String emptyBatchDeleteSql = normalize(boundSql(ns + ".batchDeleteUserRole", Map.of(
                "roleId", 9L, "userIds", Set.of())).getSql());
        assertTrue(emptyBatchDeleteSql.contains("AND 1 = 0"), emptyBatchDeleteSql);
    }

    /**
     * 验证用户组成员范围加在员工别名 u 上，且部门负责人范围写入 LEFT JOIN ON 而非 WHERE。
     *
     * 执行流程：步骤一 -> 渲染 UserGroupMemberDao.selectMemberPage 核对 u 别名范围、组别条件与排序 ->
     * 步骤二 -> 渲染 DepartmentDao.listAll 与 selectDetailById 核对范围位于 LEFT JOIN ON 内且 WHERE 不剔除部门行。
     */
    @Test
    void userGroupAndDepartmentDaoApplyScopeOnProperTableAndJoinClause() {
        ResolvedDataScope selfOrDepts = new ResolvedDataScope(
                Kind.SELF_OR_DEPARTMENTS, STAFF_A_ID, List.of(DEPT_C_ID));

        // 1. 用户组成员：范围作用在员工别名 u，保留分组条件、关键词与入组时间排序
        UserGroupMemberQueryDTO memberQuery = new UserGroupMemberQueryDTO();
        memberQuery.setKeywords("138");
        String memberSql = normalize(boundSql(UserGroupMemberDao.class.getName() + ".selectMemberPage", Map.of(
                "page", new Page<>(1, 10), "groupId", 7L, "query", memberQuery, "dataScope", selfOrDepts)).getSql());
        assertTrue(memberSql.contains("WHERE m.user_group_id = ? AND ( u.id = ? OR u.department_id IN ( ? ) )"), memberSql);
        assertTrue(memberSql.contains("ORDER BY m.create_time DESC, m.id DESC"), memberSql);

        // 2. 部门列表与详情：范围必须在 LEFT JOIN `user` u ON 内部，WHERE 仅限定 department 自身
        String deptListSql = normalize(boundSql(DepartmentDao.class.getName() + ".listAll", Map.of(
                "dataScope", new ResolvedDataScope(Kind.NONE, STAFF_A_ID, List.of()))).getSql());
        int listWhereIdx = deptListSql.indexOf("WHERE");
        String listJoinPart = deptListSql.substring(0, listWhereIdx);
        String listWherePart = deptListSql.substring(listWhereIdx);
        assertTrue(listJoinPart.contains("LEFT JOIN `user` u ON u.id = d.manager_id AND u.deleted = 0 AND 1 = 0"), listJoinPart);
        assertEquals("WHERE d.deleted = 0 ORDER BY d.sort ASC, d.id ASC", listWherePart);

        String deptDetailSql = normalize(boundSql(DepartmentDao.class.getName() + ".selectDetailById", Map.of(
                "id", DEPT_C_ID, "dataScope", selfOrDepts)).getSql());
        int detailWhereIdx = deptDetailSql.indexOf("WHERE");
        String detailJoinPart = deptDetailSql.substring(0, detailWhereIdx);
        String detailWherePart = deptDetailSql.substring(detailWhereIdx);
        assertTrue(detailJoinPart.contains("LEFT JOIN `user` u ON u.id = d.manager_id AND u.deleted = 0 AND ( u.id = ? OR u.department_id IN ( ? ) )"),
                detailJoinPart);
        assertEquals("WHERE d.id = ? AND d.deleted = 0", detailWherePart);
    }

    /**
     * 验证四参 DataScopeOperations 对员工查询和更新使用 user.id 作为本人列（不匹配 create_by）且组合范围带括号。
     *
     * 执行流程：步骤一 -> 构造 SELF 与 SELF_OR_DEPARTMENTS 范围 ->
     * 步骤二 -> 验证四参 query 与 update 生成的 SQL 使用 id 列并包裹组合 OR 括号。
     */
    @Test
    void dataScopeOperationsUsesUserIdForSelfOnUserQueriesAndUpdates() {
        DataScopeResolver resolver = mock(DataScopeResolver.class);
        DataScopeOperations operations = new DataScopeOperations(resolver);

        // SELF 场景下四参查询应限定 id = ? 而非 create_by = ?
        when(resolver.resolve(DataScopeTypeEnum.USER))
                .thenReturn(new ResolvedDataScope(Kind.SELF, STAFF_A_ID, List.of()));
        LambdaQueryWrapper<UserEntity> selfQuery = Wrappers.lambdaQuery(UserEntity.class)
                .eq(UserEntity::getId, 2002L);
        operations.query(selfQuery, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        String selfSql = selfQuery.getTargetSql();
        assertTrue(selfSql.contains("(id = ?)") && selfSql.contains("AND (id = ?)"), selfSql);
        assertFalse(selfSql.contains("create_by"), selfSql);

        // SELF_OR_DEPARTMENTS 场景下四参更新应生成独立括号保护前置条件
        when(resolver.resolve(DataScopeTypeEnum.USER))
                .thenReturn(new ResolvedDataScope(Kind.SELF_OR_DEPARTMENTS, STAFF_A_ID, List.of(DEPT_C_ID)));
        LambdaUpdateWrapper<UserEntity> comboUpdate = Wrappers.lambdaUpdate(UserEntity.class)
                .eq(UserEntity::getId, STAFF_A_ID)
                .eq(UserEntity::getDisabledFlag, Boolean.FALSE);
        operations.update(comboUpdate, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        String updateSql = comboUpdate.getTargetSql();
        assertTrue(updateSql.contains("AND (id = ? OR department_id IN (?))"), updateSql);
        assertFalse(updateSql.contains("create_by"), updateSql);
    }

    /**
     * 验证员工与角色成员控制器全部关键写入口均已配置防重注解及密码响应脱敏关闭配置。
     *
     * 执行流程：步骤一 -> 核对 UserController 7 个写方法的 @RepeatSubmit 及 create/reset 的 recordResponseData=false ->
     * 步骤二 -> 核对 UserRoleController 的类级 @OperateLog 与 3 个写方法的 @RepeatSubmit。
     *
     * @throws NoSuchMethodException 目标控制器方法签名变更时失败
     */
    @Test
    void controllersDeclareRepeatSubmitAndSensitiveResponseAuditGuards() throws NoSuchMethodException {
        Method createUser = UserController.class.getMethod("create", UserAddDTO.class);
        Method updateUser = UserController.class.getMethod("update", UserUpdateDTO.class);
        Method updateStatus = UserController.class.getMethod("updateStatus", UserIdDTO.class);
        Method batchUpdateDept = UserController.class.getMethod("batchUpdateDepartment", UserBatchUpdateDepartmentDTO.class);
        Method batchDeleteUser = UserController.class.getMethod("batchDelete", List.class);
        Method resetPwd = UserController.class.getMethod("reset", UserIdDTO.class);
        Method deleteSessions = UserController.class.getMethod("deleteSessions", UserIdDTO.class);

        for (Method writeMethod : List.of(createUser, updateUser, updateStatus, batchUpdateDept, batchDeleteUser, resetPwd, deleteSessions)) {
            assertNotNull(writeMethod.getAnnotation(RepeatSubmit.class), writeMethod.getName());
        }
        // 创建员工与重置密码均必须关闭响应体 data 审计采集，防止密码写入操作日志
        OperateLog createLog = createUser.getAnnotation(OperateLog.class);
        OperateLog resetLog = resetPwd.getAnnotation(OperateLog.class);
        assertNotNull(createLog);
        assertFalse(createLog.recordResponseData());
        assertNotNull(resetLog);
        assertFalse(resetLog.recordResponseData());

        // 核对角色成员控制器类级审计与三处写入口防重
        assertNotNull(UserRoleController.class.getAnnotation(OperateLog.class));
        assertNotNull(UserRoleController.class.getMethod("create", UserRoleUpdateDTO.class).getAnnotation(RepeatSubmit.class));
        assertNotNull(UserRoleController.class.getMethod("delete", UserRoleRemoveDTO.class).getAnnotation(RepeatSubmit.class));
        assertNotNull(UserRoleController.class.getMethod("batchDelete", UserRoleUpdateDTO.class).getAnnotation(RepeatSubmit.class));
    }

    private BoundSql boundSql(String statementId, Map<String, Object> params) {
        return configuration.getMappedStatement(statementId).getBoundSql(params);
    }

    private Map<String, Object> nullableMap(Object... keyValues) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }
}
