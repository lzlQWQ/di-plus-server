package com.diluxue.diplus.boot.module.system.datascope;

import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;

import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;

import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;

import org.apache.ibatis.io.Resources;

import java.io.InputStream;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import org.apache.ibatis.mapping.BoundSql;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertTrue(configuration.getResultMap(namespace + ".DataScopeRoleEntity").getResultMappings().stream()
                .anyMatch(mapping -> mapping.getProperty().equals("departmentIds")
                        && mapping.getTypeHandler() instanceof LongJsonListTypeHandler));
    }

}
