package com.diluxue.diplus.boot.module.system.role.service;

import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.ResultMapping;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 离线验证字段级权限的 SQL 脚本一致性、两表与主体锁的 MyBatis 动态 SQL 及大整数 JSON 映射。
 *
 * @author lzl
 * @since 2026/12/21
 */
class PermissionMappingTest {

    /**
     * 第一个超过 JavaScript 安全整数上限的测试部门主键，用于校验 JSON 映射与参数绑定精度。
     */
    private static final long FIRST_LARGE_DEPT_ID = 9007199254740993L;

    /**
     * 第二个超过 JavaScript 安全整数上限的测试部门主键，用于校验多部门集合往返精度。
     */
    private static final long SECOND_LARGE_DEPT_ID = 9007199254740995L;

    /**
     * 用于离线渲染真实 DAO XML 的独立 MyBatis 配置，每个测试用例重新初始化避免状态串扰。
     */
    private MybatisConfiguration configuration;

    /**
     * 初始化独立 MyBatis 配置并加载本次交付的四组生产 DAO XML 映射。
     *
     * 执行流程：步骤一 -> 构建含默认逻辑删除约定的 MybatisConfiguration ->
     * 步骤二 -> 注册角色、员工、角色字段授权和用户直接授权四份生产 XML 映射。
     *
     * @throws IOException 读取生产 XML 资源失败时抛出
     */
    @BeforeEach
    void setUp() throws IOException {
        // 创建离线测试独占的 MyBatis 配置容器
        configuration = new MybatisConfiguration();
        // 配置默认逻辑删除与主键约定，与生产环境保持一致
        GlobalConfig globalConfig = new GlobalConfig();
        globalConfig.setDbConfig(new GlobalConfig.DbConfig());
        // 使用固定测试节点，验证 XML 集合参数也走 ASSIGN_ID 主键分配。
        globalConfig.setIdentifierGenerator(new DefaultIdentifierGenerator(1L, 1L));
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);
        // 启用下划线到驼峰自动映射，匹配生产配置
        configuration.setMapUnderscoreToCamelCase(true);
        // 依次解析本次涉及的四份生产 Mapper XML，验证真实 SQL 节点
        parseMapper("mapper/system/user/UserDirectPermissionDao.xml");
        parseMapper("mapper/system/role/RoleFieldPermissionDao.xml");
        parseMapper("mapper/system/role/RoleDao.xml");
        // 成员写入使用独立的自定义映射，不能依赖实体自动填充。
        parseMapper("mapper/system/role/UserRoleDao.xml");
        // UserDao 的删除检查包含共享外协反向引用，独立测试也需注册该片段。
        ExtensionSqlFixture.registerCooperation(configuration);
        parseMapper("mapper/system/user/UserDao.xml");
    }

    /**
     * 通过实际映射渲染验证角色与成员的新建、恢复及撤回审计。
     *
     * <p>执行流程：步骤一 -> 核对新增角色及多成员绑定参数 -> 步骤二 -> 验证恢复保留创建人 ->
     * 步骤三 -> 校验四种撤销只操作有效关系，空集合不得扩大范围。</p>
     */
    @Test
    void roleAndMembershipStatementsBindTheCurrentOperator() {
        // 新增绑定两列，恢复只绑定更新人，原创建人与创建时间保留。
        BoundSql role = boundSql(RoleDao.class.getName() + ".insertOrRestore",
                Map.of("id", 1L, "roleName", "测试", "roleCode", "DEMO", "remark", "", "createBy", 8L, "updateBy", 8L));
        assertEquals(List.of("id", "roleName", "roleCode", "remark", "createBy", "updateBy", "roleName", "remark", "updateBy"),
                role.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
        // 以两名目标成员为例，插入每人各两列，恢复语句共用一个操作人。
        String namespace = UserRoleDao.class.getName() + ".";
        BoundSql members = boundSql(namespace + "insertOrRestoreBatch", Map.of("operatorId", 8L, "entityList", List.of(
                Map.of("id", 2L, "roleId", 1L, "userId", 3L), Map.of("id", 4L, "roleId", 1L, "userId", 5L))));
        assertEquals(5L, members.getParameterMappings().stream()
                .filter(mapping -> "operatorId".equals(mapping.getProperty())).count());
        // 必须先检查逻辑删除状态，再恢复，重复授予不能刷新生效关系的审计人。
        for (BoundSql statement : List.of(role, members)) {
            String sql = normalize(statement.getSql());
            assertTrue(sql.contains("deleted, create_by, update_by, update_time)"), sql);
            String restore = sql.substring(sql.indexOf("ON DUPLICATE KEY UPDATE"));
            assertFalse(restore.contains("create_by"), sql);
            assertFalse(restore.contains("create_time"), sql);
            assertTrue(restore.endsWith("update_by = IF(deleted = 1, ?, update_by), "
                    + "update_time = IF(deleted = 1, CURRENT_TIMESTAMP, update_time), deleted = 0"), sql);
        }
        // 批量、单条、按人员及按角色撤销均要明确操作人并保留创建人。
        for (String key : List.of("deleteByUserId", "deleteByRoleId", "deleteByUserIdRoleId", "batchDeleteUserRole")) {
            BoundSql stmt = boundSql(namespace + key,
                    Map.of("operatorId", 8L, "userIds", List.of(3L), "userId", 3L, "roleId", 1L));
            String sql = normalize(stmt.getSql());
            assertEquals("operatorId", stmt.getParameterMappings().get(0).getProperty());
            assertTrue(sql.contains("SET deleted = 1, update_by = ?, update_time = CURRENT_TIMESTAMP"), sql);
            assertTrue(sql.contains("AND deleted = 0"), sql);
            assertFalse(sql.contains("create_by"), sql);
        }
        // 空的批量撤销仍然不能更新任意人员。
        assertTrue(normalize(boundSql(namespace + "batchDeleteUserRole",
                Map.of("operatorId", 8L, "roleId", 1L, "userIds", List.of())).getSql()).contains("AND 1 = 0"));
    }

    /**
     * 核对全量与增量建表脚本中两张授权表的结构、索引、字符集与枚举说明一致，且全量初始化不含预置授权行。
     *
     * 执行流程：步骤一 -> 读取全量脚本与增量建表脚本 ->
     * 步骤二 -> 提取并逐字比对两表的 CREATE TABLE 语句与枚举注释 ->
     * 步骤三 -> 校验四条唯一索引不含 deleted、增量脚本不含 DROP TABLE、全量脚本两表初始为空。
     *
     * @throws IOException 读取 SQL 文件失败时抛出
     */
    @Test
    void fullAndIncrementalSchemaMatchAndStartEmpty() throws IOException {
        // 读取全量初始化脚本，作为新库基线对照源
        String fullSql = readSqlFile("di_plus.sql");
        // 读取存量库增量建表脚本，核对其与全量建表定义完全一致
        String incrementalSql = readSqlFile("261221_字段级权限.sql");

        // 存量增量脚本禁止包含删表语句，防止误删已有数据
        assertFalse(incrementalSql.contains("DROP TABLE"), "存量建表脚本不得包含 DROP TABLE");

        // 逐表比对两张新表的建表 DDL 与紧随其后的枚举说明注释
        for (String tableName : List.of("role_field_permission", "user_direct_permission")) {
            // 从全量脚本提取建表与枚举说明块
            String fullBlock = extractCreateTableBlock(fullSql, tableName);
            // 从增量脚本提取建表与枚举说明块
            String incrementalBlock = extractCreateTableBlock(incrementalSql, tableName);
            assertEquals(fullBlock, incrementalBlock, "全量与增量建表定义不一致：" + tableName);
            assertTrue(fullBlock.contains("DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs"), tableName);
            assertFalse(fullBlock.contains("AUTO_INCREMENT"), tableName);
            // 校验全量初始化脚本未向两张新表写入任何预置授权记录
            assertFalse(fullSql.contains("INSERT INTO `" + tableName + "`"), "授权表初始应为空：" + tableName);
        }

        // 逐条核对四条唯一索引均已建立且不包含 deleted 字段
        String userDirectDdl = extractCreateTableBlock(fullSql, "user_direct_permission");
        assertTrue(userDirectDdl.contains("UNIQUE KEY `uk_user_direct_permission_menu` (`user_id`,`menu_id`)"));
        assertTrue(userDirectDdl.contains("UNIQUE KEY `uk_user_direct_permission_scope` (`user_id`,`data_scope_type`)"));
        assertTrue(userDirectDdl.contains(
                "UNIQUE KEY `uk_user_direct_permission_field` (`user_id`,`resource_code`,`field_code`,`action_type`)"));

        String roleFieldDdl = extractCreateTableBlock(fullSql, "role_field_permission");
        assertTrue(roleFieldDdl.contains(
                "UNIQUE KEY `uk_role_field_permission` (`role_id`,`resource_code`,`field_code`,`action_type`)"));
    }

    /**
     * 核对全量与增量菜单脚本中的两项新增操作定义一致，使用 MAX(id) 递增且均不预授给 role_menu。
     *
     * 执行流程：步骤一 -> 读取全量脚本与增量菜单脚本并核对 USER/ROLE 基线父页面 ID ->
     * 步骤二 -> 比对两项操作的名称、类型、父级、所属页面与权限码 ->
     * 步骤三 -> 断言增量脚本按 MAX(id) 顺序递增且不写入 role_menu，全量脚本也未向 role_menu 预授。
     *
     * @throws IOException 读取 SQL 文件失败时抛出
     */
    @Test
    void fullAndIncrementalMenuRegistrationsMatchWithoutRolePreGrant() throws IOException {
        // 读取全量初始化脚本与存量菜单增量脚本
        String fullSql = readSqlFile("di_plus.sql");
        String incrementalMenuSql = readSqlFile("261221_字段级权限_菜单.sql");

        // 核对全量脚本中 USER 与 ROLE 页面保持基线主键 4 与 7
        assertTrue(fullSql.contains("(4, 'USER', '用户管理', 2, 1,"));
        assertTrue(fullSql.contains("(7, 'ROLE', '角色管理', 2, 1,"));

        // 核对增量脚本按 MAX(id) 初始化变量并逐条递增，且有效 SQL 语句不操作 role_menu
        assertTrue(incrementalMenuSql.contains("SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM `menu`);"));
        assertEquals(2, countOccurrences(incrementalMenuSql, "SET @menu_id = @menu_id + 1;"));
        String incrementalMenuStatements = incrementalMenuSql.replaceAll("(?m)^--.*$", "");
        assertFalse(incrementalMenuStatements.contains("role_menu"), "增量菜单脚本禁止插入 role_menu");

        // 定义全量与增量脚本中两条新增操作的公共字段片段（除主键与时间戳外应完全一致）
        String userPermTail = ", '', '个人授权', 3, 4, 11, NULL, NULL, 1, "
                + "'system:user:permission:update', 'system:user:permission:update', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1,";
        String roleFieldTail = ", '', '字段权限', 3, 7, 2, NULL, NULL, 1, "
                + "'system:role:field:update', 'system:role:field:update', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1,";

        assertTrue(fullSql.contains("(517" + userPermTail), "全量脚本缺少个人授权操作定义");
        assertTrue(incrementalMenuSql.contains("(@menu_id" + userPermTail), "增量脚本个人授权操作定义与全量不一致");
        assertTrue(fullSql.contains("(518" + roleFieldTail), "全量脚本缺少字段权限操作定义");
        assertTrue(incrementalMenuSql.contains("(@menu_id" + roleFieldTail), "增量脚本字段权限操作定义与全量不一致");

        // 提取全量脚本中的 role_menu 插入区段，确认未预授菜单 517 与 518
        String roleMenuSection = fullSql.substring(fullSql.indexOf("INSERT INTO `role_menu`"));
        assertFalse(roleMenuSection.contains(", 517, 0,"), "role_menu 禁止预授个人授权操作");
        assertFalse(roleMenuSection.contains(", 518, 0,"), "role_menu 禁止预授字段权限操作");
    }

    /**
     * 验证个人直接授权 DAO 的普通读、保存锁读、同主键恢复、级联撤销及大整数部门 JSON 映射。
     *
     * 执行流程：步骤一 -> 校验 listByUser 在 includeRevoked 为 false/true 时的删除过滤与行锁差异 ->
     * 步骤二 -> 校验 restore 绑定原主键、用户归属、已撤销前置条件及 LongJsonListTypeHandler ->
     * 步骤三 -> 校验 listUserIdsByMenus、revokeByMenus、revokeByUsers 的有效行过滤与空集合保护 ->
     * 步骤四 -> 校验超过 JavaScript 安全整数的两个部门 ID 经 JSON 映射原样返回。
     */
    @Test
    void userDirectPermissionSqlCoversReadLockRestoreRevokeAndLargeDepartmentIds() {
        // 个人授权 DAO 的完整 MyBatis 命名空间前缀
        String namespace = UserDirectPermissionDao.class.getName();

        // 普通读取仅查询有效授权行且不加行锁
        BoundSql normalRead = boundSql(namespace + ".listByUser", Map.of("userId", 101L, "includeRevoked", false));
        String normalReadSql = normalize(normalRead.getSql());
        assertTrue(normalReadSql.contains("WHERE user_id = ? AND deleted = 0"), normalReadSql);
        assertFalse(normalReadSql.contains("FOR UPDATE"), normalReadSql);

        // 保存前锁读包含已撤销历史行并使用 FOR UPDATE 串行化
        BoundSql lockRead = boundSql(namespace + ".listByUser", Map.of("userId", 101L, "includeRevoked", true));
        String lockReadSql = normalize(lockRead.getSql());
        assertFalse(lockReadSql.contains("deleted = 0"), lockReadSql);
        assertTrue(lockReadSql.endsWith("FOR UPDATE"), lockReadSql);

        // 构造待恢复的范围授权实体，包含两个超过 JavaScript 安全整数上限的部门 ID
        List<Long> largeDepartmentIds = List.of(FIRST_LARGE_DEPT_ID, SECOND_LARGE_DEPT_ID);
        UserDirectPermissionEntity restoreRow = UserDirectPermissionEntity.builder()
                .id(8001L)
                .userId(101L)
                .viewType(3)
                .departmentIds(largeDepartmentIds)
                .updateBy(1L)
                .updateTime(LocalDateTime.of(2026, 12, 21, 10, 0))
                .build();
        // 渲染恢复 SQL 并核对原主键、用户归属、已撤销前置状态及参数处理器绑定
        BoundSql restoreBound = boundSql(namespace + ".restore", restoreRow);
        String restoreSql = normalize(restoreBound.getSql());
        assertTrue(restoreSql.contains("SET deleted = 0, view_type = ?, department_ids = ?, warehouse_ids = ?"), restoreSql);
        // 读取和恢复统一使用长整型集合，不丢失雪花主键精度。
        assertTrue(restoreBound.getParameterMappings().stream().anyMatch(mapping ->
                "warehouseIds".equals(mapping.getProperty()) && mapping.getTypeHandler() instanceof LongJsonListTypeHandler));
        assertTrue(configuration.getResultMap(namespace + ".UserDirectPermissionResultMap").getResultMappings().stream()
                .anyMatch(mapping -> "warehouseIds".equals(mapping.getProperty())
                        && mapping.getTypeHandler() instanceof LongJsonListTypeHandler));
        assertTrue(restoreSql.contains("WHERE id = ? AND user_id = ? AND deleted = 1"), restoreSql);
        // 确认 restore 参数映射对 departmentIds 显式绑定 LongJsonListTypeHandler
        ParameterMapping departmentParam = restoreBound.getParameterMappings().stream()
                .filter(item -> "departmentIds".equals(item.getProperty()))
                .findFirst()
                .orElseThrow();
        assertEquals(LongJsonListTypeHandler.class, departmentParam.getTypeHandler().getClass());

        // 核对结果映射的 LongJsonListTypeHandler 对超过 JS 安全整数的两个部门 ID 原样往返
        ResultMapping departmentResult = configuration.getResultMap(namespace + ".UserDirectPermissionResultMap")
                .getResultMappings().stream()
                .filter(item -> "departmentIds".equals(item.getProperty()))
                .findFirst()
                .orElseThrow();
        LongJsonListTypeHandler handler = assertInstanceOf(LongJsonListTypeHandler.class, departmentResult.getTypeHandler());
        assertEquals(largeDepartmentIds, handler.parse(handler.toJson(largeDepartmentIds)));

        // 校验按菜单收集直接获授者：仅查有效行，空集合失败关闭
        BoundSql listUsersByMenus = boundSql(namespace + ".listUserIdsByMenus", Map.of("menuIds", List.of(10L, 11L)));
        assertTrue(normalize(listUsersByMenus.getSql()).contains("SELECT DISTINCT user_id FROM user_direct_permission WHERE deleted = 0 AND menu_id IN ( ? , ? )"));
        BoundSql emptyListUsersByMenus = boundSql(namespace + ".listUserIdsByMenus", Map.of("menuIds", List.of()));
        assertTrue(normalize(emptyListUsersByMenus.getSql()).contains("AND 1 = 0"));

        // 校验按菜单撤销与按用户撤销：只改 deleted = 0 的有效行以保证重复撤销不改时间，空集合失败关闭
        BoundSql revokeMenus = boundSql(namespace + ".revokeByMenus", Map.of("menuIds", List.of(10L), "operatorId", 1L));
        String revokeMenusSql = normalize(revokeMenus.getSql());
        assertTrue(revokeMenusSql.contains("SET deleted = 1, update_by = COALESCE(?, 0), update_time = CURRENT_TIMESTAMP"), revokeMenusSql);
        assertTrue(revokeMenusSql.contains("WHERE deleted = 0 AND menu_id IN ( ? )"), revokeMenusSql);
        assertTrue(normalize(boundSql(namespace + ".revokeByMenus", Map.of("menuIds", List.of(), "operatorId", 1L)).getSql())
                .contains("AND 1 = 0"));

        BoundSql revokeUsers = boundSql(namespace + ".revokeByUsers", Map.of("userIds", List.of(101L, 102L), "operatorId", 1L));
        String revokeUsersSql = normalize(revokeUsers.getSql());
        assertTrue(revokeUsersSql.contains("SET deleted = 1, update_by = COALESCE(?, 0), update_time = CURRENT_TIMESTAMP"), revokeUsersSql);
        assertTrue(revokeUsersSql.contains("WHERE deleted = 0 AND user_id IN ( ? , ? )"), revokeUsersSql);
        assertTrue(normalize(boundSql(namespace + ".revokeByUsers", Map.of("userIds", List.of(), "operatorId", 1L)).getSql())
                .contains("AND 1 = 0"));
    }

    /**
     * 验证角色字段授权枚举与 DAO 的普通读、保存锁读及空角色集合防全表查询行为。
     *
     * 执行流程：步骤一 -> 校验 FieldActionEnum 查看/修改编码与描述 ->
     * 步骤二 -> 校验 listByRoles 在有效角色、空角色集合和 null 角色集合下的 SQL。
     */
    @Test
    void roleFieldPermissionSqlExcludesRevokedOnReadLocksOnSaveAndGuardsEmptyRoles() {
        // 核对字段动作枚举值与业务定义完全一致
        assertEquals(1, FieldActionEnum.VIEW.getValue());
        assertEquals("查看", FieldActionEnum.VIEW.getDesc());
        assertEquals(2, FieldActionEnum.EDIT.getValue());
        assertEquals("修改", FieldActionEnum.EDIT.getDesc());

        // 角色字段授权 DAO 的完整 MyBatis 命名空间前缀
        String namespace = RoleFieldPermissionDao.class.getName();

        // 普通读取仅返回有效行且不加锁
        BoundSql normalRead = boundSql(namespace + ".listByRoles",
                Map.of("roleIds", List.of(1L, 2L), "includeRevoked", false));
        String normalReadSql = normalize(normalRead.getSql());
        assertTrue(normalReadSql.contains("WHERE role_id IN ( ? , ? ) AND deleted = 0"), normalReadSql);
        assertFalse(normalReadSql.contains("FOR UPDATE"), normalReadSql);

        // 保存时按角色加行锁读取含已撤销行的历史关系
        BoundSql lockRead = boundSql(namespace + ".listByRoles",
                Map.of("roleIds", List.of(1L), "includeRevoked", true));
        String lockReadSql = normalize(lockRead.getSql());
        assertTrue(lockReadSql.contains("WHERE role_id IN ( ? )"), lockReadSql);
        assertFalse(lockReadSql.contains("deleted = 0"), lockReadSql);
        assertTrue(lockReadSql.endsWith("FOR UPDATE"), lockReadSql);

        // 空角色集合或 null 角色集合必须生成 1 = 0，避免查询全表
        BoundSql emptyRead = boundSql(namespace + ".listByRoles",
                Map.of("roleIds", List.of(), "includeRevoked", false));
        assertTrue(normalize(emptyRead.getSql()).contains("WHERE 1 = 0 AND deleted = 0"));
        Map<String, Object> nullRoleParams = new HashMap<>();
        nullRoleParams.put("roleIds", null);
        nullRoleParams.put("includeRevoked", false);
        assertTrue(normalize(boundSql(namespace + ".listByRoles", nullRoleParams).getSql())
                .contains("WHERE 1 = 0 AND deleted = 0"));

    }

    /**
     * 验证同一字段的两个动作在一条 SQL 中分别获得并绑定独立主键。
     *
     * <p>执行流程：步骤一 -> 分别构造角色及个人的查看、修改记录 ->
     * 步骤二 -> 通过各自真实 XML 绑定 JDBC 参数并核对主键。</p>
     *
     * @throws SQLException 参数绑定失败时抛出
     */
    @Test
    void batchInsertsBindSeparateGeneratedIdsForEachAction() throws SQLException {
        // 两个动作共享业务字段，不能因主键缺失或复用而丢失任一授权。
        List<RoleFieldPermissionEntity> roles = List.of(FieldActionEnum.VIEW, FieldActionEnum.EDIT).stream()
                .<RoleFieldPermissionEntity>map(action -> RoleFieldPermissionEntity.builder().roleId(2L).resourceCode("systemUser")
                        .fieldCode("realName").actionType(action.getValue()).deleted(0).build()).toList();
        // 在绑定后读取实体主键，与语句收到的实际值比较。
        PreparedStatement roleStatement = bindFieldInsert(RoleFieldPermissionDao.class, roles);
        assertBoundIds(roleStatement, roles.getFirst().getId(), roles.getLast().getId());

        // 个人直接授权使用独立表和实体映射，同样需要逐行分配主键。
        List<UserDirectPermissionEntity> users = List.of(FieldActionEnum.VIEW, FieldActionEnum.EDIT).stream()
                .<UserDirectPermissionEntity>map(action -> UserDirectPermissionEntity.builder().userId(101L).resourceCode("systemUser")
                        .fieldCode("realName").actionType(action.getValue()).deleted(0).build()).toList();
        // 验证个人授权的两个动作也仅生成一条插入语句。
        PreparedStatement userStatement = bindFieldInsert(UserDirectPermissionDao.class, users);
        assertBoundIds(userStatement, users.getFirst().getId(), users.getLast().getId());
    }

    /**
     * 使用实际参数处理器绑定批量 SQL，只替换 JDBC 连接上的语句对象。
     *
     * <p>执行流程：步骤一 -> 渲染两行多值插入 -> 步骤二 -> 触发主键填充和参数绑定。</p>
     *
     * @throws SQLException 参数绑定失败时抛出
     */
    private PreparedStatement bindFieldInsert(Class<?> dao, List<?> rows) throws SQLException {
        // 按 DAO 集合参数名加载真实的批量新增映射。
        MappedStatement insert = configuration.getMappedStatement(dao.getName() + ".batchInsertFields");
        // 使用与 Mapper 方法相同的参数别名，确保 foreach 能取到两个实体。
        Map<String, Object> params = Map.of("entityList", rows, "param1", rows);
        // 两行必须共用一个 VALUES 子句，禁止拆为多条独立语句。
        BoundSql bound = insert.getBoundSql(params);
        assertTrue(normalize(bound.getSql()).matches("INSERT INTO .* VALUES \\(.*\\)\\s*,\\s*\\(.*\\)"), bound.getSql());
        // 保留真实 MyBatis-Plus 处理器，只模拟最终 JDBC 调用。
        PreparedStatement statement = mock(PreparedStatement.class);
        configuration.newParameterHandler(insert, params, bound).setParameters(statement);
        return statement;
    }

    /**
     * 检查两行主键的唯一性和实际绑定值。
     * <p>执行流程：步骤一 -> 核对主键都已生成且不同 -> 步骤二 -> 检查各自只绑定一次。</p>
     */
    private void assertBoundIds(PreparedStatement statement, Long first, Long second) throws SQLException {
        // 主键不能只回填到实体，还必须传入数据库语句。
        assertNotNull(first);
        assertNotNull(second);
        assertNotEquals(first, second);
        // 两种授权每行均绑定十列，主键应分别位于第一行和第二行的首列。
        verify(statement).setLong(1, first);
        verify(statement).setLong(11, second);
    }

    /**
     * 验证批量恢复和撤销不能越过目标主体、原始状态与主键集合。
     * <p>执行流程：步骤一 -> 分别渲染恢复与撤销 SQL -> 步骤二 -> 核对角色归属及个人字段限定条件。</p>
     */
    @Test
    void batchUpdatesRestrictOwnerOriginalStatusAndActionIds() {
        // 目标为有效时仅能恢复已撤销行，目标为撤销时仅能处理有效行。
        for (int deleted : List.of(0, 1)) {
            // 使用相同的主键集合覆盖个人、角色两份 SQL 的条件分支。
            Map<String, Object> params = Map.of("roleId", 2L, "userId", 101L, "ids", List.of(9001L, 9002L),
                    "deleted", deleted, "updateBy", 1L, "updateTime", LocalDateTime.of(2026, 12, 21, 10, 0));
            // 从原状态到当前状态只允许一次更新。
            String guard = "AND deleted = " + (1 - deleted) + " AND id IN ( ? , ? )";
            // 角色授权按角色主键限制。
            String role = normalize(boundSql(RoleFieldPermissionDao.class.getName() + ".batchUpdateFieldStatus", params).getSql());
            assertTrue(role.contains("WHERE role_id = ?") && role.contains(guard), role);
            // 个人授权与菜单、数据范围共表，只能修改字段动作。
            String user = normalize(boundSql(UserDirectPermissionDao.class.getName() + ".batchUpdateFieldStatus", params).getSql());
            assertTrue(user.contains("WHERE user_id = ?") && user.contains("action_type IS NOT NULL")
                    && user.contains("menu_id IS NULL") && user.contains("data_scope_type IS NULL") && user.contains(guard), user);
        }
    }

    /**
     * 验证角色主体锁与员工范围主体锁的各范围分支、OR 括号分组与失败关闭行为。
     *
     * 执行流程：步骤一 -> 校验 RoleDao.lockById 的未删除条件与 FOR UPDATE ->
     * 步骤二 -> 依次校验 UserDao.lockTarget 在 ALL、SELF、DEPARTMENTS、SELF_OR_DEPARTMENTS 下的条件与参数 ->
     * 步骤三 -> 校验 NONE、null 及无法识别范围均输出 AND 1 = 0 匹配零行。
     */
    @Test
    void subjectLocksCoverRoleAndAllUserDataScopeBranches() {
        // 核对角色锁限定未删除并使用 FOR UPDATE
        BoundSql roleLock = boundSql(RoleDao.class.getName() + ".lockById", Map.of("roleId", 7L));
        String roleLockSql = normalize(roleLock.getSql());
        assertTrue(roleLockSql.contains("FROM role WHERE id = ? AND deleted = 0 FOR UPDATE"), roleLockSql);

        // 员工锁方法的完整 MyBatis 语句标识
        String userLockId = UserDao.class.getName() + ".lockTarget";

        // ALL 范围：仅保留主键、未删除与 FOR UPDATE，不额外限制范围
        BoundSql allScope = boundSql(userLockId,
                Map.of("userId", 200L, "dataScope", new ResolvedDataScope(Kind.ALL, 1L, List.of())));
        String allSql = normalize(allScope.getSql());
        assertTrue(allSql.contains("WHERE `user`.id = ? AND `user`.deleted = 0 FOR UPDATE"), allSql);
        assertFalse(allSql.contains("1 = 0"), allSql);

        // SELF 范围：限定 user.id 等于当前登录账号，WHERE 条件不关联 create_by
        BoundSql selfScope = boundSql(userLockId,
                Map.of("userId", 200L, "dataScope", new ResolvedDataScope(Kind.SELF, 100L, List.of())));
        String selfSql = normalize(selfScope.getSql());
        String selfWhereClause = selfSql.substring(selfSql.indexOf("WHERE"));
        assertTrue(selfWhereClause.contains("WHERE `user`.id = ? AND `user`.deleted = 0 AND `user`.id = ? FOR UPDATE"), selfSql);
        assertFalse(selfWhereClause.contains("create_by"), selfSql);
        assertEquals(List.of("userId", "dataScope.userId"),
                selfScope.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());

        // DEPARTMENTS 范围：限定所属部门在非空授权部门集合内，验证超安全整数部门 ID 绑定
        List<Long> largeDepartmentIds = List.of(FIRST_LARGE_DEPT_ID, SECOND_LARGE_DEPT_ID);
        BoundSql deptScope = boundSql(userLockId,
                Map.of("userId", 200L, "dataScope", new ResolvedDataScope(Kind.DEPARTMENTS, 100L, largeDepartmentIds)));
        String deptSql = normalize(deptScope.getSql());
        assertTrue(deptSql.contains("AND `user`.department_id IN ( ? , ? ) FOR UPDATE"), deptSql);
        // 提取部门 IN 参数值核对顺序与精度
        List<Object> boundDeptValues = deptScope.getParameterMappings().stream()
                .skip(1)
                .map(mapping -> deptScope.getAdditionalParameter(mapping.getProperty()))
                .toList();
        assertEquals(largeDepartmentIds, boundDeptValues);

        // SELF_OR_DEPARTMENTS 范围：用与枚举同形的测试对象验证括号分组，避免 OR 绕过主条件
        ScopeStub selfOrDeptStub = new ScopeStub(new KindStub("SELF_OR_DEPARTMENTS"), 100L, largeDepartmentIds);
        BoundSql selfOrDeptScope = boundSql(userLockId, Map.of("userId", 200L, "dataScope", selfOrDeptStub));
        String selfOrDeptSql = normalize(selfOrDeptScope.getSql());
        assertTrue(selfOrDeptSql.contains("AND ( `user`.id = ? OR `user`.department_id IN ( ? , ? ) ) FOR UPDATE"), selfOrDeptSql);
        // 核对组合范围的前两个固定参数及后两个大整数部门集合参数绑定顺序
        assertEquals("userId", selfOrDeptScope.getParameterMappings().get(0).getProperty());
        assertEquals("dataScope.userId", selfOrDeptScope.getParameterMappings().get(1).getProperty());
        List<Object> selfOrDeptBoundValues = selfOrDeptScope.getParameterMappings().stream()
                .skip(2)
                .map(mapping -> selfOrDeptScope.getAdditionalParameter(mapping.getProperty()))
                .toList();
        assertEquals(largeDepartmentIds, selfOrDeptBoundValues);

        // NONE、null、无法识别的范围及空部门集合的组合范围均必须失败关闭（AND 1 = 0）
        assertTrue(normalize(boundSql(userLockId,
                Map.of("userId", 200L, "dataScope", new ResolvedDataScope(Kind.NONE, 100L, List.of()))).getSql())
                .contains("AND 1 = 0"));

        Map<String, Object> nullScopeParams = new HashMap<>();
        nullScopeParams.put("userId", 200L);
        nullScopeParams.put("dataScope", null);
        assertTrue(normalize(boundSql(userLockId, nullScopeParams).getSql()).contains("AND 1 = 0"));

        ScopeStub unknownStub = new ScopeStub(new KindStub("UNSUPPORTED_SCOPE"), 100L, List.of());
        assertTrue(normalize(boundSql(userLockId, Map.of("userId", 200L, "dataScope", unknownStub)).getSql())
                .contains("AND 1 = 0"));

        ScopeStub emptySelfOrDeptStub = new ScopeStub(new KindStub("SELF_OR_DEPARTMENTS"), 100L, List.of());
        assertTrue(normalize(boundSql(userLockId, Map.of("userId", 200L, "dataScope", emptySelfOrDeptStub)).getSql())
                .contains("AND 1 = 0"));
    }

    /**
     * 解析类路径下的生产 Mapper XML 并注册到当前测试独占的 MyBatis 配置。
     *
     * 执行流程：步骤一 -> 打开类路径 XML 流 -> 步骤二 -> 使用 MybatisXMLMapperBuilder 解析注册语句。
     *
     * @param resource Mapper XML 在类路径中的相对路径
     * @throws IOException 资源不存在或读取异常时抛出
     */
    private void parseMapper(String resource) throws IOException {
        // 加载真实生产 XML 资源，不手写测试副本 SQL
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            new MybatisXMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
    }

    /**
     * 根据语句标识与参数渲染 MyBatis BoundSql。
     *
     * 执行流程：步骤一 -> 从配置读取对应 MappedStatement -> 步骤二 -> 传入测试参数求值动态 SQL。
     *
     * @param statementId 完整语句标识（命名空间.方法名）
     * @param parameter 传递给 MyBatis 的参数对象或参数映射
     * @return 求值后的 BoundSql 实例
     */
    private BoundSql boundSql(String statementId, Object parameter) {
        // 执行 MyBatis 动态节点求值，返回实际占位符 SQL 与参数映射
        return configuration.getMappedStatement(statementId).getBoundSql(parameter);
    }

    /**
     * 读取 sql/mysql 目录下的指定 SQL 脚本内容，兼容从聚合根或模块根目录执行测试。
     *
     * 执行流程：步骤一 -> 检查当前工作目录及父级目录下的 sql/mysql 路径 -> 步骤二 -> 按 UTF-8 读取全文。
     *
     * @param fileName SQL 脚本文件名
     * @return 脚本完整文本
     * @throws IOException 文件缺失或读取异常时抛出
     */
    private String readSqlFile(String fileName) throws IOException {
        // 优先从 di-plus-server 根目录定位脚本，若在 di-plus-boot 子目录执行则向上退一级
        Path direct = Path.of("sql", "mysql", fileName);
        Path target = Files.exists(direct) ? direct : Path.of("..", "sql", "mysql", fileName);
        return Files.readString(target, StandardCharsets.UTF_8);
    }

    /**
     * 从 SQL 脚本中提取指定表的 CREATE TABLE 语句及紧随其后的枚举说明注释行。
     *
     * 执行流程：步骤一 -> 正则匹配目标表的建表语句与可选枚举注释行 ->
     * 步骤二 -> 统一换行符并去除首尾空白返回。
     *
     * @param sql 完整 SQL 脚本文本
     * @param tableName 目标数据表名称
     * @return 规范化换行后的建表与枚举说明片段
     */
    private String extractCreateTableBlock(String sql, String tableName) {
        // 匹配单张表的完整建表语句以及紧随其后的单行枚举注释
        Pattern pattern = Pattern.compile(
                "CREATE TABLE `" + Pattern.quote(tableName) + "`[\\s\\S]*?\\) ENGINE[^\\r\\n]*;(?:\\r?\\n-- 枚举说明：[^\\r\\n]*)?");
        Matcher matcher = pattern.matcher(sql);
        assertTrue(matcher.find(), "未找到建表语句：" + tableName);
        return matcher.group().replace("\r\n", "\n").trim();
    }

    /**
     * 统计指定子串在文本中的精确出现次数。
     *
     * 执行流程：步骤一 -> 顺序扫描文本中下一次出现位置 -> 步骤二 -> 累加计数直至不再匹配。
     *
     * @param text 待检索文本
     * @param token 待统计子串
     * @return 出现次数
     */
    private int countOccurrences(String text, String token) {
        // 已命中的子串累计次数
        int count = 0;
        // 当前扫描起始偏移量，每次命中后向前推进一个子串长度
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0) {
            count++;
            index += token.length();
        }
        return count;
    }

    /**
     * 将 SQL 中连续空白折叠为单个空格并去掉首尾空白，便于断言完整条件结构。
     *
     * 执行流程：步骤一 -> 替换连续空白字符为单空格 -> 步骤二 -> 去除首尾空白返回。
     *
     * @param sql 原始动态渲染 SQL
     * @return 规范化后的单行 SQL
     */
    private String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    /**
     * 模拟与 {@link Kind} 相同 {@code name()} 契约的测试枚举存根，用于离线验证尚未引入枚举项的 OGNL 分支。
     *
     * @param name 模拟范围类型名称
     */
    record KindStub(String name) {
    }

    /**
     * 模拟数据范围对象的测试存根，用于离线覆盖 {@code SELF_OR_DEPARTMENTS} 与未知范围类型分支。
     *
     * @param kind 模拟范围类型对象
     * @param userId 当前用户主键
     * @param departmentIds 授权部门主键列表
     */
    record ScopeStub(KindStub kind, Long userId, List<Long> departmentIds) {
        /** 提供给 MyBatis OGNL 读取的范围类型访问方法。 */
        public KindStub getKind() {
            return kind;
        }

        /** 提供给 MyBatis OGNL 读取的用户主键访问方法。 */
        public Long getUserId() {
            return userId;
        }

        /** 提供给 MyBatis OGNL 读取的部门集合访问方法。 */
        public List<Long> getDepartmentIds() {
            return departmentIds;
        }
    }
}
