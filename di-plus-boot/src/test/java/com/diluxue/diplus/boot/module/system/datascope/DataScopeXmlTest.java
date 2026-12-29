package com.diluxue.diplus.boot.module.system.datascope;

import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleMenuDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 无数据库验证复杂 XML 在商户与本人数据权限下的动态分支、参数绑定与失败关闭行为。
 *
 * @author Codex
 * @since 2026/09/08
 */
class DataScopeXmlTest {

    /**
     * 测试用户主键常量。
     */
    private static final long TEST_USER_ID = 100L;

    /**
     * 第一个授权商户主键常量。
     */
    private static final long FIRST_MERCHANT_ID = 10L;

    /**
     * 第二个授权商户主键常量。
     */
    private static final long SECOND_MERCHANT_ID = 20L;

    /**
     * 更新语句使用的业务标记值常量。
     */
    private static final int TARGET_MARKER = 9;

    /**
     * 两个商户主键时的期望参数个数。
     */
    private static final int TWO_PARAMS_COUNT = 2;

    /**
     * 单个更新值时的期望参数个数。
     */
    private static final int SINGLE_PARAM_COUNT = 1;

    /**
     * 每个测试用例独立初始化的 MyBatis 配置，避免映射状态串扰。
     */
    private MybatisConfiguration configuration;

    /**
     * 初始化真实动态 XML 与实体映射配置。
     *
     * 执行流程：步骤一 -> 创建独立 MyBatisConfiguration -> 步骤二 -> 注册测试实体与动态 XML 映射。
     *
     * @throws IOException 资源加载异常时使测试失败
     */
    @BeforeEach
    void initialize() throws IOException {
        // 创建独立配置验证真实动态语句，无需连接开发数据库
        configuration = new MybatisConfiguration();
        // 同时注册内置 CRUD 与自定义 Mapper 验证真实接入结构
        DataScopeSqlFixture.register(configuration);
    }

    /**
     * 验证指定商户集合在静态场景列上的占位符绑定与逻辑删除隔离。
     *
     * 执行流程：步骤一 -> 构造 MERCHANTS 范围对象 -> 步骤二 -> 分别渲染来源商户与接收商户 SQL ->
     * 步骤三 -> 断言场景列名、占位符参数数量、实际绑定值及主从表逻辑删除条件。
     */
    @Test
    void bindsMerchantValuesToStaticScenarioColumns() {
        // 构造包含两个有效商户主键的指定商户范围对象
        ResolvedDataScope scope = new ResolvedDataScope(
                Kind.DEPARTMENTS, TEST_USER_ID, List.of(FIRST_MERCHANT_ID, SECOND_MERCHANT_ID));
        // 渲染来源商户场景的最终 SQL 及参数映射
        BoundSql source = sql("selectSource", scope);
        // 渲染接收商户联查场景的最终 SQL 及参数映射
        BoundSql receive = sql("selectReceive", scope);
        assertTrue(source.getSql().contains("task.source_merchant_id IN"));
        assertTrue(receive.getSql().contains("task.receive_merchant_id IN"));
        assertEquals(TWO_PARAMS_COUNT, receive.getParameterMappings().size());
        // 提取 foreach 生成的附加参数列表核对原始长整型商户主键
        List<Object> boundMerchantIds = receive.getParameterMappings().stream()
                .map(mapping -> receive.getAdditionalParameter(mapping.getProperty()))
                .toList();
        assertEquals(List.of(FIRST_MERCHANT_ID, SECOND_MERCHANT_ID), boundMerchantIds);
        assertTrue(receive.getSql().contains("peer.deleted = 0"));
        assertTrue(receive.getSql().contains("task.deleted = 0"));
    }

    /**
     * 验证缺失权限参数与显式 NONE 范围在全部读写语句中均失败关闭。
     *
     * 执行流程：步骤一 -> 遍历全部六个自定义查询与更新语句 ->
     * 步骤二 -> 分别传入 null 与 Kind.NONE 断言均包含恒假条件 AND 1 = 0。
     */
    @Test
    void failsClosedForMissingAndEmptyScopeAcrossReadsAndWrites() {
        // 汇总全部自定义读写语句名称逐一回归
        List<String> methods = List.of("selectSource", "selectReceive", "selectReceivePage",
                "countReceive", "updateReceive", "deleteReceive");
        for (String method : methods) {
            // 断言缺失权限对象时生成恒假过滤条件
            assertTrue(sql(method, null).getSql().contains("AND 1 = 0"), method);
            // 断言显式无权限范围同样生成恒假过滤条件
            assertTrue(sql(method, new ResolvedDataScope(Kind.NONE, TEST_USER_ID, List.of()))
                    .getSql().contains("AND 1 = 0"), method);
        }
    }

    /**
     * 验证本人范围（含商户工作人员归属边界）与全部范围的业务 OR 分组保留。
     *
     * 执行流程：步骤一 -> 渲染平台本人范围与商户本人范围联查 SQL 并核对列与参数 ->
     * 步骤二 -> 渲染全部范围受控更新 SQL 并核对业务 OR 括号与逻辑删除条件。
     */
    @Test
    void keepsSelfColumnMerchantBoundaryAndBusinessGrouping() {
        // 渲染平台人员本人范围联查 SQL
        BoundSql platformSelf = sql("selectReceive", new ResolvedDataScope(Kind.SELF, TEST_USER_ID, List.of()));
        assertTrue(platformSelf.getSql().contains("task.create_by = ?"));
        assertEquals("dataScope.userId", platformSelf.getParameterMappings().get(0).getProperty());

        // 渲染商户工作人员本人范围联查 SQL，验证同时附加创建人与所属商户双重边界
        BoundSql merchantSelf = sql(
                "selectReceive",
                new ResolvedDataScope(Kind.SELF, TEST_USER_ID, List.of(), FIRST_MERCHANT_ID));
        assertTrue(merchantSelf.getSql().contains("task.create_by = ?"));
        assertTrue(merchantSelf.getSql().contains("task.receive_merchant_id = ?"));
        assertEquals(TWO_PARAMS_COUNT, merchantSelf.getParameterMappings().size());

        // 渲染全部范围更新语句，确认仅跳过系统数据权限且保留业务 OR 括号与逻辑删除
        BoundSql all = sql("updateReceive", new ResolvedDataScope(Kind.ALL, TEST_USER_ID, List.of()));
        assertTrue(all.getSql().contains("(task.marker = 1 OR task.marker = 2)"));
        assertTrue(all.getSql().contains("task.deleted = 0"));
        assertEquals(SINGLE_PARAM_COUNT, all.getParameterMappings().size());
    }

    /**
     * 根据方法名与权限对象求值动态节点生成绑定 SQL。
     *
     * 执行流程：步骤一 -> 构造包含权限对象与更新标记的参数容器 ->
     * 步骤二 -> 从配置读取 MappedStatement 求值并返回 BoundSql。
     *
     * @param method 测试 Mapper 方法名称
     * @param scope 数据权限范围对象，允许为空以验证失败关闭
     * @return 求值后的绑定 SQL 对象
     */
    private BoundSql sql(String method, ResolvedDataScope scope) {
        // 创建允许 null 值的参数映射容器模拟真实 MyBatis 调用
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("dataScope", scope);
        parameters.put("marker", TARGET_MARKER);
        // 加载对应 MappedStatement 并执行动态 OGNL 求值返回绑定 SQL
        return configuration.getMappedStatement(DataScopeSqlFixture.Mapper.class.getName() + "." + method)
                .getBoundSql(parameters);
    }

    @Test
    void roleXmlIncludesDepartmentJsonMapping() throws Exception {
        String resource = "mapper/system/role/RoleDataScopeDao.xml";
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            new MybatisXMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String namespace = RoleDataScopeDao.class.getName();
        String listSql = configuration.getMappedStatement(namespace + ".listByRoleId").getBoundSql(Map.of("roleId", 1L)).getSql();
        assertTrue(listSql.contains("department_ids"), listSql);
        // 两种读取都必须保留仓库 JSON，不能用部门集合代替。
        assertTrue(listSql.contains("warehouse_ids"), listSql);
        assertTrue(configuration.getMappedStatement(namespace + ".lockScopes")
                .getBoundSql(Map.of("roleId", 1L)).getSql().contains("warehouse_ids"));
        assertTrue(configuration.getResultMap(namespace + ".DataScopeRoleEntity").getResultMappings().stream()
                .anyMatch(mapping -> mapping.getProperty().equals("warehouseIds")
                        && mapping.getTypeHandler() instanceof LongJsonListTypeHandler));
        // 只核未删除主键，不排除停用仓；当前读阻止核验和删除交错。
        BoundSql existing = configuration.getMappedStatement(namespace + ".listExistingWarehouseIds")
                .getBoundSql(Map.of("ids", List.of(1L, 2L)));
        assertEquals(2, existing.getParameterMappings().size());
        assertTrue(existing.getSql().contains("deleted = 0 AND id IN"));
        assertTrue(existing.getSql().contains("FOR SHARE"));
        assertTrue(configuration.getResultMap(namespace + ".DataScopeRoleEntity").getResultMappings().stream()
                .anyMatch(mapping -> mapping.getProperty().equals("departmentIds")
                        && mapping.getTypeHandler() instanceof LongJsonListTypeHandler));
    }

    /**
     * 直接加载员工映射 UserDao.xml 与 RoleMenuDao.xml，并对照 DataScopeOperations 核对组合括号与绑定值。
     *
     * 执行流程：步骤一 -> 解析 UserDao.xml 并渲染 lockTarget 的全部范围分支（含 SELF_OR_DEPARTMENTS 括号与参数绑定） ->
     * 步骤二 -> 验证 DataScopeOperations 在普通/链式查询与更新中对 SELF_OR_DEPARTMENTS 生成成组括号（含三参 createBy 与四参 user.id） ->
     * 步骤三 -> 解析 RoleMenuDao.xml 验证全量查询已移除角色关系限制且按角色查询保留逻辑删除过滤。
     *
     * @throws Exception XML 加载失败时抛出
     */
    @Test
    void verifiesUserLockTargetSelfOrDepartmentsOperationsAndRoleMenuFullQuery() throws Exception {
        // 1. 直接加载真实 UserDao.xml 验证 lockTarget 的 SELF_OR_DEPARTMENTS 括号分组与绑定参数
        String userXml = "mapper/system/user/UserDao.xml";
        // UserDao 的删除检查包含共享外协反向引用，独立测试也需注册该片段。
        ExtensionSqlFixture.registerCooperation(configuration);
        try (InputStream input = Resources.getResourceAsStream(userXml)) {
            new MybatisXMLMapperBuilder(input, configuration, userXml, configuration.getSqlFragments()).parse();
        }
        String lockStatement = UserDao.class.getName() + ".lockTarget";
        ResolvedDataScope selfOrDepts = new ResolvedDataScope(
                Kind.SELF_OR_DEPARTMENTS, TEST_USER_ID, List.of(FIRST_MERCHANT_ID, SECOND_MERCHANT_ID));
        BoundSql lockBound = configuration.getMappedStatement(lockStatement)
                .getBoundSql(Map.of("userId", 500L, "dataScope", selfOrDepts));
        String lockSql = lockBound.getSql().replaceAll("\\s+", " ");
        assertTrue(lockSql.contains("WHERE `user`.id = ? AND `user`.deleted = 0 AND ( `user`.id = ? OR `user`.department_id IN ( ? , ? ) ) FOR UPDATE"),
                lockSql);
        assertEquals(4, lockBound.getParameterMappings().size());
        assertEquals(FIRST_MERCHANT_ID, lockBound.getAdditionalParameter(lockBound.getParameterMappings().get(2).getProperty()));
        assertEquals(SECOND_MERCHANT_ID, lockBound.getAdditionalParameter(lockBound.getParameterMappings().get(3).getProperty()));

        // 验证 lockTarget 的 SELF 使用 user.id 而非 create_by（仅核对 WHERE 条件片段），NONE 与 null 失败关闭
        BoundSql selfBound = configuration.getMappedStatement(lockStatement)
                .getBoundSql(Map.of("userId", 500L, "dataScope", new ResolvedDataScope(Kind.SELF, TEST_USER_ID, List.of())));
        String selfWhere = selfBound.getSql().substring(selfBound.getSql().indexOf("WHERE"));
        assertTrue(selfWhere.contains("AND `user`.id = ?"), selfWhere);
        assertFalse(selfWhere.contains("create_by"), selfWhere);
        Map<String, Object> nullScopeParam = new HashMap<>();
        nullScopeParam.put("userId", 500L);
        nullScopeParam.put("dataScope", null);
        assertTrue(configuration.getMappedStatement(lockStatement).getBoundSql(nullScopeParam).getSql().contains("AND 1 = 0"));

        // 2. 验证 DataScopeOperations 普通与链式 query/update 的成组括号（四参 user.id 与三参默认 create_by）
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
        TableInfoHelper.initTableInfo(assistant, DataScopeSqlFixture.Row.class);
        DataScopeResolver mockResolver = mock(DataScopeResolver.class);
        when(mockResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(selfOrDepts);
        DataScopeOperations operations = new DataScopeOperations(mockResolver);

        // 本人关联仅用于 read。即使业务查询自身存在 OR，也不能越过业务条件或改变写入范围。
        var links=new ResolvedDataScope.ReadLinks("productionOrder", List.of("ownerId"),List.of("ext_11"));
        when(mockResolver.read(DataScopeTypeEnum.USER)).thenReturn(new ResolvedDataScope(Kind.SELF,TEST_USER_ID,List.of(),null,List.of(),links));
        var linkedQuery=Wrappers.lambdaQuery(UserEntity.class).eq(UserEntity::getUsername,"x").or().eq(UserEntity::getUsername,"y");
        operations.read(linkedQuery,DataScopeTypeEnum.USER,UserEntity::getDepartmentId,UserEntity::getId);
        String linkedSql=linkedQuery.getTargetSql();
        assertTrue(linkedSql.contains("(username = ? OR username = ?) AND (id = ? OR owner_id IN (?) OR id IN ("),linkedSql);
        assertTrue(linkedQuery.getParamNameValuePairs().containsValue("ext_11"));

        // 无业务条件的普通查询也必须对 SELF_OR_DEPARTMENTS 加括号，防止绕过逻辑删除
        LambdaQueryWrapper<UserEntity> bareUserQuery = Wrappers.lambdaQuery(UserEntity.class);
        operations.query(bareUserQuery, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        String bareSql = bareUserQuery.getTargetSql();
        assertTrue(bareSql.startsWith("(") && bareSql.endsWith(")"), bareSql);
        assertTrue(bareSql.contains("id = ?") && bareSql.contains("OR department_id IN (?,?)"), bareSql);
        assertTrue(bareUserQuery.getParamNameValuePairs().values().containsAll(List.of(TEST_USER_ID, FIRST_MERCHANT_ID, SECOND_MERCHANT_ID)));

        // 带原业务 OR 条件的普通更新：业务条件与权限条件各自独立成组括号
        LambdaUpdateWrapper<UserEntity> userUpdate = Wrappers.lambdaUpdate(UserEntity.class)
                .eq(UserEntity::getUsername, "alice")
                .or()
                .eq(UserEntity::getUsername, "bob");
        operations.update(userUpdate, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        String updateSql = userUpdate.getTargetSql();
        assertTrue(updateSql.contains("(username = ? OR username = ?) AND (id = ? OR department_id IN (?,?))"), updateSql);

        // 三参链式查询：非员工业务默认使用 create_by 列并成组括号
        LambdaQueryChainWrapper<DataScopeSqlFixture.Row> chainQuery = new LambdaQueryChainWrapper<>(DataScopeSqlFixture.Row.class)
                .eq(DataScopeSqlFixture.Row::getMarker, 1);
        operations.query(chainQuery, DataScopeTypeEnum.USER, DataScopeSqlFixture.Row::getReceiveMerchantId);
        String chainQuerySql = chainQuery.getWrapper().getTargetSql();
        assertTrue(chainQuerySql.contains("(marker = ?) AND (create_by = ? OR receive_merchant_id IN (?,?))"), chainQuerySql);

        // 四参链式更新：员工业务显式使用 id 列并成组括号
        LambdaUpdateChainWrapper<UserEntity> chainUpdate = new LambdaUpdateChainWrapper<>(UserEntity.class)
                .eq(UserEntity::getDisabledFlag, Boolean.FALSE);
        operations.update(chainUpdate, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        String chainUpdateSql = chainUpdate.getWrapper().getTargetSql();
        assertTrue(chainUpdateSql.contains("(disabled_flag = ?) AND (id = ? OR department_id IN (?,?))"), chainUpdateSql);

        // 3. 加载 RoleMenuDao.xml 验证全量查询去掉角色关系限制，按角色查询保留 role_menu 逻辑删除过滤
        String roleMenuXml = "mapper/system/role/RoleMenuDao.xml";
        try (InputStream input = Resources.getResourceAsStream(roleMenuXml)) {
            new MybatisXMLMapperBuilder(input, configuration, roleMenuXml, configuration.getSqlFragments()).parse();
        }
        String roleMenuStmt = RoleMenuDao.class.getName() + ".selectMenuListByRoleIdList";
        BoundSql fullMenus = configuration.getMappedStatement(roleMenuStmt)
                .getBoundSql(Map.of("roleIdList", List.of(), "deleted", 0));
        assertFalse(fullMenus.getSql().toLowerCase().contains("role_menu"), fullMenus.getSql());
        assertTrue(fullMenus.getSql().contains("menu.deleted = ?"), fullMenus.getSql());

        BoundSql byRoles = configuration.getMappedStatement(roleMenuStmt)
                .getBoundSql(Map.of("roleIdList", List.of(10L, 20L), "deleted", 0));
        assertTrue(byRoles.getSql().toLowerCase().contains("inner join role_menu"), byRoles.getSql());
        assertTrue(byRoles.getSql().contains("role_menu.deleted = 0"), byRoles.getSql());
        assertTrue(byRoles.getSql().contains("role_menu.role_id in"), byRoles.getSql());
    }

    /**
     * 验证排产三档数据范围枚举独立编码，并在 DataScopeOperations 下按创建人和建档部门隔离生成范围条件。
     *
     * 执行流程：步骤一 -> 核对 APS_NODE/APS_WORKFLOW/APS_PERIOD 的枚举编码唯一且非仓库类型 ->
     * 步骤二 -> 为三档分别配置不同范围（SELF、DEPARTMENTS、SELF_OR_DEPARTMENTS 及 NONE） ->
     * 步骤三 -> 调用三参 DataScopeOperations.query 验证条件彼此隔离、成组加括号且默认使用 create_by。
     */
    @Test
    void apsDataScopeTypesAreIndependentAndUseCreateByAndDepartmentId() {
        // 核对三档数据范围编码为 801/802/803，且在枚举全集中无重复编码、均不使用仓库范围规则。
        assertEquals(801, DataScopeTypeEnum.APS_NODE.getValue());
        assertEquals(802, DataScopeTypeEnum.APS_WORKFLOW.getValue());
        assertEquals(803, DataScopeTypeEnum.APS_PERIOD.getValue());
        long distinctValues = Arrays.stream(DataScopeTypeEnum.values())
                .map(DataScopeTypeEnum::getValue).distinct().count();
        assertEquals(DataScopeTypeEnum.values().length, distinctValues);
        for (DataScopeTypeEnum type : List.of(DataScopeTypeEnum.APS_NODE, DataScopeTypeEnum.APS_WORKFLOW, DataScopeTypeEnum.APS_PERIOD)) {
            assertFalse(DataScopeTypeEnum.isWarehouse(type.getValue()), type.name());
        }

        // 初始化实体元数据并为三档分别绑定不同数据范围，核验互不串权。
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, DataScopeSqlFixture.Row.class);
        DataScopeResolver resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.APS_NODE))
                .thenReturn(new ResolvedDataScope(Kind.SELF, TEST_USER_ID, List.of()));
        when(resolver.resolve(DataScopeTypeEnum.APS_WORKFLOW))
                .thenReturn(new ResolvedDataScope(Kind.DEPARTMENTS, TEST_USER_ID, List.of(FIRST_MERCHANT_ID)));
        when(resolver.resolve(DataScopeTypeEnum.APS_PERIOD))
                .thenReturn(new ResolvedDataScope(Kind.SELF_OR_DEPARTMENTS, TEST_USER_ID, List.of(FIRST_MERCHANT_ID, SECOND_MERCHANT_ID)));
        DataScopeOperations operations = new DataScopeOperations(resolver);

        // 生产节点仅本人范围应匹配 create_by。
        LambdaQueryWrapper<DataScopeSqlFixture.Row> nodeQuery = Wrappers.lambdaQuery(DataScopeSqlFixture.Row.class);
        operations.query(nodeQuery, DataScopeTypeEnum.APS_NODE, DataScopeSqlFixture.Row::getReceiveMerchantId);
        assertTrue(nodeQuery.getTargetSql().contains("create_by = ?"), nodeQuery.getTargetSql());
        assertFalse(nodeQuery.getTargetSql().contains("receive_merchant_id"), nodeQuery.getTargetSql());

        // 生产流程指定部门范围应仅匹配部门列，不附加 create_by。
        LambdaQueryWrapper<DataScopeSqlFixture.Row> workflowQuery = Wrappers.lambdaQuery(DataScopeSqlFixture.Row.class);
        operations.query(workflowQuery, DataScopeTypeEnum.APS_WORKFLOW, DataScopeSqlFixture.Row::getReceiveMerchantId);
        assertTrue(workflowQuery.getTargetSql().contains("receive_merchant_id IN (?)"), workflowQuery.getTargetSql());
        assertFalse(workflowQuery.getTargetSql().contains("create_by"), workflowQuery.getTargetSql());

        // 生产周期本人或部门范围必须成组加括号，避免与前置业务条件优先级错乱。
        LambdaQueryWrapper<DataScopeSqlFixture.Row> periodQuery = Wrappers.lambdaQuery(DataScopeSqlFixture.Row.class)
                .eq(DataScopeSqlFixture.Row::getMarker, 1);
        operations.query(periodQuery, DataScopeTypeEnum.APS_PERIOD, DataScopeSqlFixture.Row::getReceiveMerchantId);
        assertTrue(periodQuery.getTargetSql().contains("(marker = ?) AND (create_by = ? OR receive_merchant_id IN (?,?))"),
                periodQuery.getTargetSql());

        // 无权限范围 NONE 必须失败关闭为恒假条件。
        when(resolver.resolve(DataScopeTypeEnum.APS_PERIOD))
                .thenReturn(new ResolvedDataScope(Kind.NONE, TEST_USER_ID, List.of()));
        LambdaQueryWrapper<DataScopeSqlFixture.Row> blockedQuery = Wrappers.lambdaQuery(DataScopeSqlFixture.Row.class);
        operations.query(blockedQuery, DataScopeTypeEnum.APS_PERIOD, DataScopeSqlFixture.Row::getReceiveMerchantId);
        assertTrue(blockedQuery.getTargetSql().contains("receive_merchant_id IS NULL AND receive_merchant_id IS NOT NULL"),
                blockedQuery.getTargetSql());
    }

}
