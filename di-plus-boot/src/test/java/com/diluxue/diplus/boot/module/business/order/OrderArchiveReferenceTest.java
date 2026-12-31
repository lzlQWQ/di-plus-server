package com.diluxue.diplus.boot.module.business.order;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.apache.ibatis.cursor.Cursor;
import org.apache.ibatis.executor.BaseExecutor;
import org.apache.ibatis.executor.BatchResult;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.scripting.defaults.DefaultParameterHandler;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.defaults.DefaultSqlSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * 离线验证排产档案删除与不兼容变更前对生产订单及周期节点明细的三条引用反查 SQL、参数绑定及命中边界。
 *
 * @author lzl
 * @since 2026/12/28
 */
class OrderArchiveReferenceTest {

    /** 生产订单单据类型存储编码，复用业务枚举避免与生产代码漂移。 */
    private static final String PRODUCTION_ORDER_KIND = OrderKind.PRODUCTION_ORDER.name();

    /** 非生产订单单据类型存储编码，用于验证反查只覆盖生产订单。 */
    private static final String FABRIC_PURCHASE_KIND = OrderKind.FABRIC_PURCHASE.name();

    /** 生产周期反查测试使用的目标雪花主键，超过 JavaScript 安全整数上限以同时校验长整型绑定精度。 */
    private static final long TARGET_PERIOD_ID = 9007199254740993L;

    /** 生产节点反查测试使用的目标雪花主键。 */
    private static final long TARGET_NODE_ID = 9007199254740995L;

    /** 生产流程行反查测试使用的目标雪花主键。 */
    private static final long TARGET_WORKFLOW_ROW_ID = 9007199254740997L;

    /** 未被目标查询选中的干扰档案主键，用于验证不会错误命中其他档案的绑定。 */
    private static final long OTHER_ARCHIVE_ID = 9007199254740999L;

    /** 用于构造同名历史文本行的周期方案名称，验证反查不按名称匹配。 */
    private static final String SHARED_PERIOD_NAME = "标准大货周期";

    /** 用于构造同名历史文本行的生产节点名称，验证反查不按名称匹配。 */
    private static final String SHARED_NODE_NAME = "裁剪";

    /** 已审核进行中订单状态编码。 */
    private static final String STATUS_APPROVED = "APPROVED";

    /** 已完工结案订单状态编码。 */
    private static final String STATUS_CLOSED = "CLOSED";

    /** 已作废订单状态编码。 */
    private static final String STATUS_CANCELLED = "CANCELLED";

    /** 未删除逻辑标记值。 */
    private static final int NOT_DELETED = 0;

    /** 已删除逻辑标记值。 */
    private static final int DELETED = 1;

    /** 跨部门建档部门主键，用于验证引用反查不受当前操作人数据范围限制。 */
    private static final long OTHER_DEPARTMENT_ID = 8801L;

    /** 跨用户创建人主键，用于验证引用反查不受当前操作人本人范围限制。 */
    private static final long OTHER_CREATOR_ID = 9901L;

    /** 已完工明细行的实际完成日期样例。 */
    private static final LocalDate COMPLETED_DATE = LocalDate.of(2026, 12, 20);

    /** TradeOrderDao 生产映射 XML 的类路径位置。 */
    private static final String TRADE_ORDER_MAPPER_XML = "mapper/business/order/TradeOrderDao.xml";

    /** ProductionMilestoneDao 生产映射 XML 的类路径位置。 */
    private static final String PRODUCTION_MILESTONE_MAPPER_XML = "mapper/business/order/ProductionMilestoneDao.xml";

    /** 离线测试独占的 MyBatis-Plus 配置容器，每个用例重建避免状态残留。 */
    private MybatisConfiguration configuration;

    /**
     * 初始化 MyBatis-Plus 配置并加载两份真实生产 DAO XML 映射。
     *
     * 执行流程：步骤一 -> 创建独立 MybatisConfiguration 并装配默认逻辑删除全局配置 ->
     * 步骤二 -> 解析 TradeOrderDao.xml 与 ProductionMilestoneDao.xml，注册真实 MappedStatement 与接口代理。
     *
     * @throws IOException 读取生产 Mapper XML 资源失败时抛出
     */
    @BeforeEach
    void setUp() throws IOException {
        // 创建离线测试独占配置，模拟生产环境 MyBatis-Plus 映射解析器
        configuration = new MybatisConfiguration();
        // 装配全局数据库默认配置，保障 MybatisXMLMapperBuilder 正常注册 BaseMapper 元数据
        GlobalConfig globalConfig = new GlobalConfig();
        globalConfig.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);
        // 依次解析两份正式订单域 Mapper XML，检验命名空间与 SQL 语法合法性
        parseMapper(TRADE_ORDER_MAPPER_XML);
        parseMapper(PRODUCTION_MILESTONE_MAPPER_XML);
    }

    /** 执行流程：绑定实际共用锁映射 -> 核对各款类和本人部门交集 -> 确认物料不受款类限制。 */
    @Test
    void itemLockRequiresResolvedStageAndKeepsMaterialScopeSeparate() {
        // 订单、库存和合作使用同一查询，不能仅检查调用前的可见列表。
        var lock = statement(TradeOrderDao.class, "lockItems");
        var args = new HashMap<String, Object>();
        args.put("ids", List.of(42L));
        args.put("product", true);
        args.put("itemScope", null);
        assertTrue(normalize(lock.getBoundSql(args).getSql()).contains("AND 1 = 0"));
        for (var stage : ResolvedDataScope.ProductStage.values()) {
            // 旧范围未解析款类、无授权、单授权和双授权必须走各自条件。
            args.put("itemScope", new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 11L, List.of()).withProductStage(stage));
            String sql = normalize(lock.getBoundSql(args).getSql()).replace(" ", "");
            assertTrue(sql.contains(switch (stage) {
                case FORMAL -> "ANDp.design_flag=0";
                case DESIGN -> "ANDp.design_flag=1";
                case BOTH -> "ANDp.design_flagIN(0,1)";
                default -> "AND1=0";
            }), sql);
            assertTrue(sql.endsWith("FORSHARE"), sql);
        }
        // 本人和部门的并集必须整体与款类求交，不能让本人分支跳过限制。
        args.put("itemScope", new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 11L, List.of(12L))
                .withProductStage(ResolvedDataScope.ProductStage.FORMAL));
        String scoped = normalize(lock.getBoundSql(args).getSql()).replace(" ", "");
        assertTrue(scoped.contains("AND(p.department_idIN(?)ORp.create_by=?)ANDp.design_flag=0"), scoped);
        args.put("product", false);
        String material = normalize(lock.getBoundSql(args).getSql());
        assertTrue(material.contains("material_item"), material);
        assertFalse(material.contains("design_flag") || material.contains("department_id"), material);
    }

    /** 执行流程：装载共享款号片段 -> 核对样单和路线锁 -> 核对删除反查始终命中且不回显无权主键。 */
    @Test
    void sampleAndRouteUseStageScopeBeforeProjectionAndLock() throws IOException {
        // 使用正式的款号阶段片段，未装载的跨域反查与本组 SQL 无关。
        parseMapper("mapper/system/design/PageRecordDao.xml");
        parseMapper("mapper/business/product/item/ProductItemDao.xml");
        parseMapper("mapper/business/product/ProductItemRouteDao.xml");
        parseMapper("mapper/business/sample/SampleDocumentDao.xml");
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 11L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        var sample = configuration.getMappedStatement(SampleDocumentDao.class.getName() + ".lockStyle", false);
        String locked = normalize(sample.getBoundSql(Map.of("id", 42L, "scope", scope)).getSql()).replace(" ", "");
        assertTrue(locked.contains("ANDp.design_flag=1") && locked.endsWith("FORSHARE"), locked);
        // 内建子款和外部关联款走不同归属分支，两支都核对实际款类。
        var route = configuration.getMappedStatement(ProductItemRouteDao.class.getName() + ".selectVisibleItems", false);
        String children = normalize(route.getBoundSql(Map.of("itemIds", List.of(42L), "scope", scope,
                "parentId", 11L, "lock", true)).getSql()).replace(" ", "");
        assertTrue(children.contains("p.owner_set_id=?ANDp.design_flag=1"), children);
        assertTrue(children.contains("p.owner_set_idISNULLANDp.design_flag=1") && children.endsWith("FORSHARE"), children);
        // 隐藏关联不删除有效引用；左联只控制可回显的款号，不得将主键作为备用标签。
        var lookup = configuration.getMappedStatement(ProductItemRouteDao.class.getName()
                + ".selectReferencingItemCodesByPartIds", false);
        String referenced = normalize(lookup.getBoundSql(Map.of("partIds", List.of(42L), "scope", scope, "limit", 10))
                .getSql()).replace(" ", "");
        assertTrue(referenced.contains("LEFTJOINproduct_item") && referenced.contains("ANDp.design_flag=1WHEREr.deleted=0"), referenced);
        assertTrue(referenced.contains("COALESCE(p.code,'')") && !referenced.contains("CAST(r.item_id"), referenced);
    }

    /**
     * 核对三条引用反查的缓存策略、返回类型、SQL 过滤条件顺序、联表关系与参数绑定。
     *
     * 执行流程：步骤一 -> 读取并校验 referencesPeriod 的当前读缓存属性、SQL 过滤顺序与 periodId 参数绑定 ->
     * 步骤二 -> 读取并校验 referencesNode 的联表关系、双表逻辑删除、生产订单限定与 nodeId 参数绑定 ->
     * 步骤三 -> 读取并校验 referencesWorkflowRow 的联表关系、双表逻辑删除、生产订单限定与 workflowRowId 参数绑定。
     *
     * @throws SQLException 模拟参数绑定调用触发受检异常时抛出
     */
    @Test
    void referenceQueriesBindRealKeysWithCurrentReadAndNoScopeOrNameFilters() throws SQLException {
        // 获取周期反查语句元数据并验证锁定当前读与布尔返回类型
        MappedStatement periodStatement = statement(TradeOrderDao.class, "referencesPeriod");
        assertCurrentReadBooleanStatement(periodStatement);
        // 按 @Param("periodId") 渲染真实周期反查 BoundSql
        BoundSql periodBoundSql = periodStatement.getBoundSql(Map.of("periodId", TARGET_PERIOD_ID));
        // 规范化周期反查 SQL 文本，用于核对索引前缀顺序与锁定读子句
        String periodSql = normalize(periodBoundSql.getSql());
        assertEquals(
                "SELECT EXISTS( SELECT 1 FROM trade_order WHERE kind = 'PRODUCTION_ORDER' AND deleted = 0 AND period_id = ? FOR SHARE )",
                periodSql);
        // 核对单参数属性名、JDBC 绑定精度以及不包含名称、状态和数据范围条件
        assertSingleLongParameter(periodStatement, periodBoundSql, "periodId", TARGET_PERIOD_ID);
        assertNoForbiddenFilters(periodSql, "period_name");

        // 获取节点反查语句元数据并验证锁定当前读与布尔返回类型
        MappedStatement nodeStatement = statement(ProductionMilestoneDao.class, "referencesNode");
        assertCurrentReadBooleanStatement(nodeStatement);
        // 按 @Param("nodeId") 渲染真实节点反查 BoundSql
        BoundSql nodeBoundSql = nodeStatement.getBoundSql(Map.of("nodeId", TARGET_NODE_ID));
        // 规范化节点反查 SQL 文本，用于核对联表关系与双表逻辑删除条件
        String nodeSql = normalize(nodeBoundSql.getSql());
        assertEquals(
                "SELECT EXISTS( SELECT 1 FROM trade_order_milestone m JOIN trade_order h ON h.id = m.order_id WHERE m.node_id = ? AND m.deleted = 0 AND h.kind = 'PRODUCTION_ORDER' AND h.deleted = 0 FOR SHARE )",
                nodeSql);
        // 核对单参数属性名、JDBC 绑定精度以及不包含名称、状态、完工日和数据范围条件
        assertSingleLongParameter(nodeStatement, nodeBoundSql, "nodeId", TARGET_NODE_ID);
        assertNoForbiddenFilters(nodeSql, "node_name");

        // 获取流程行反查语句元数据并验证锁定当前读与布尔返回类型
        MappedStatement rowStatement = statement(ProductionMilestoneDao.class, "referencesWorkflowRow");
        assertCurrentReadBooleanStatement(rowStatement);
        // 按 @Param("workflowRowId") 渲染真实流程行反查 BoundSql
        BoundSql rowBoundSql = rowStatement.getBoundSql(Map.of("workflowRowId", TARGET_WORKFLOW_ROW_ID));
        // 规范化流程行反查 SQL 文本，用于核对联表关系与双表逻辑删除条件
        String rowSql = normalize(rowBoundSql.getSql());
        assertEquals(
                "SELECT EXISTS( SELECT 1 FROM trade_order_milestone m JOIN trade_order h ON h.id = m.order_id WHERE m.workflow_row_id = ? AND m.deleted = 0 AND h.kind = 'PRODUCTION_ORDER' AND h.deleted = 0 FOR SHARE )",
                rowSql);
        // 核对单参数属性名、JDBC 绑定精度以及不包含名称、状态、完工日和数据范围条件
        assertSingleLongParameter(rowStatement, rowBoundSql, "workflowRowId", TARGET_WORKFLOW_ROW_ID);
        assertNoForbiddenFilters(rowSql, "node_name");
    }

    /**
     * 通过真实 TradeOrderDao 代理结合内存合成行，验证周期反查仅命中有效或已完工未删除的生产订单绑定。
     *
     * 执行流程：步骤一 -> 准备同名无来源历史单、已删除生产订单、非生产订单及绑定其他周期的干扰行 ->
     * 步骤二 -> 验证纯干扰集合与空参数均不命中 ->
     * 步骤三 -> 分别加入有效跨部门进行中生产订单、已完工未删除生产订单与已作废未删除生产订单，验证全部命中。
     */
    @Test
    void referencesPeriodMatchesOnlyActiveOrCompletedLiveProductionOrders() {
        // 构造全部应被排除的干扰订单行，覆盖同名无来源历史单、已删除单、非生产单及其他周期单
        List<OrderRow> noiseOrders = List.of(
                new OrderRow(1L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null),
                new OrderRow(2L, PRODUCTION_ORDER_KIND, DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, TARGET_PERIOD_ID),
                new OrderRow(3L, FABRIC_PURCHASE_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, TARGET_PERIOD_ID),
                new OrderRow(4L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, OTHER_ARCHIVE_ID));
        // 仅含干扰行时必须返回未引用，且传入 null 不得误命中 period_id 为空的历史订单
        try (SqlSession session = openMemorySession(noiseOrders, List.of())) {
            // 通过真实 MyBatis Mapper 代理调用周期反查，走完接口参数解析与 SQL 绑定链路
            TradeOrderDao orderDao = session.getMapper(TradeOrderDao.class);
            assertFalse(orderDao.referencesPeriod(TARGET_PERIOD_ID));
            assertFalse(orderDao.referencesPeriod(null));
        }

        // 在干扰行基础上加入有效跨部门且方案快照已改名的进行中生产订单，验证按主键命中
        List<OrderRow> withActiveBinding = append(noiseOrders,
                new OrderRow(5L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, "旧快照已更名", TARGET_PERIOD_ID));
        try (SqlSession session = openMemorySession(withActiveBinding, List.of())) {
            // 获取真实 Mapper 代理并断言有效生产订单绑定命中
            TradeOrderDao orderDao = session.getMapper(TradeOrderDao.class);
            assertTrue(orderDao.referencesPeriod(TARGET_PERIOD_ID));
        }

        // 在干扰行基础上加入已完工结案但未删除的生产订单，验证历史完工单同样受保护
        List<OrderRow> withCompletedBinding = append(noiseOrders,
                new OrderRow(6L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_CLOSED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, TARGET_PERIOD_ID));
        try (SqlSession session = openMemorySession(withCompletedBinding, List.of())) {
            // 获取真实 Mapper 代理并断言已完工未删除生产订单绑定命中
            TradeOrderDao orderDao = session.getMapper(TradeOrderDao.class);
            assertTrue(orderDao.referencesPeriod(TARGET_PERIOD_ID));
        }

        // 在干扰行基础上加入已作废但未删除的生产订单，验证不按状态过滤
        List<OrderRow> withCancelledBinding = append(noiseOrders,
                new OrderRow(7L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_CANCELLED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, TARGET_PERIOD_ID));
        try (SqlSession session = openMemorySession(withCancelledBinding, List.of())) {
            // 获取真实 Mapper 代理并断言未删除历史作废单仍保留引用保护
            TradeOrderDao orderDao = session.getMapper(TradeOrderDao.class);
            assertTrue(orderDao.referencesPeriod(TARGET_PERIOD_ID));
        }
    }

    /**
     * 通过真实 ProductionMilestoneDao 代理结合内存合成行，验证节点反查仅命中有效或已完工未删除生产订单的未删除节点行。
     *
     * 执行流程：步骤一 -> 准备同名无来源明细、已删除明细、已删除单头、非生产订单单头、孤儿明细及其他节点绑定干扰数据 ->
     * 步骤二 -> 验证干扰数据与空参数均不命中 ->
     * 步骤三 -> 分别加入有效未完工绑定与已完工未删除生产订单绑定，验证两者均能命中。
     */
    @Test
    void referencesNodeMatchesOnlyLiveMilestoneOnActiveOrCompletedProductionOrders() {
        // 准备覆盖正常、已完工、已删除与非生产四类单头记录
        List<OrderRow> orders = List.of(
                new OrderRow(11L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null),
                new OrderRow(12L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_CLOSED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null),
                new OrderRow(13L, PRODUCTION_ORDER_KIND, DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null),
                new OrderRow(14L, FABRIC_PURCHASE_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null));
        // 准备全部应被排除的节点明细干扰行：同名无来源、已删除明细、已删除单头、非生产单头、孤儿明细与其他节点
        List<MilestoneRow> noiseMilestones = List.of(
                new MilestoneRow(101L, 11L, NOT_DELETED, SHARED_NODE_NAME, null, null, null),
                new MilestoneRow(102L, 11L, DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, null, null),
                new MilestoneRow(103L, 13L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, null, null),
                new MilestoneRow(104L, 14L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, null, null),
                new MilestoneRow(105L, 999L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, null, null),
                new MilestoneRow(106L, 11L, NOT_DELETED, SHARED_NODE_NAME, OTHER_ARCHIVE_ID, null, null));
        // 仅含干扰行时不得命中，且传入 null 不得误命中 node_id 为空的历史文本行
        try (SqlSession session = openMemorySession(orders, noiseMilestones)) {
            // 获取真实 Mapper 代理并验证纯干扰场景与空参均不命中
            ProductionMilestoneDao milestoneDao = session.getMapper(ProductionMilestoneDao.class);
            assertFalse(milestoneDao.referencesNode(TARGET_NODE_ID));
            assertFalse(milestoneDao.referencesNode(null));
        }

        // 加入有效进行中生产订单下的改名节点绑定行，验证按 node_id 命中且不依赖名称
        List<MilestoneRow> withActiveBinding = append(noiseMilestones,
                new MilestoneRow(107L, 11L, NOT_DELETED, "历史裁剪别名", TARGET_NODE_ID, null, null));
        try (SqlSession session = openMemorySession(orders, withActiveBinding)) {
            // 获取真实 Mapper 代理并校验有效生产订单节点绑定命中
            ProductionMilestoneDao milestoneDao = session.getMapper(ProductionMilestoneDao.class);
            assertTrue(milestoneDao.referencesNode(TARGET_NODE_ID));
        }

        // 加入已完工未删除生产订单下的已填实际完成日期节点行，验证历史完工记录受保护
        List<MilestoneRow> withCompletedBinding = append(noiseMilestones,
                new MilestoneRow(108L, 12L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, null, COMPLETED_DATE));
        try (SqlSession session = openMemorySession(orders, withCompletedBinding)) {
            // 获取真实 Mapper 代理并校验已完工未删除生产订单节点绑定命中
            ProductionMilestoneDao milestoneDao = session.getMapper(ProductionMilestoneDao.class);
            assertTrue(milestoneDao.referencesNode(TARGET_NODE_ID));
        }
    }

    /**
     * 通过真实 ProductionMilestoneDao 代理结合内存合成行，验证流程行反查仅命中有效或已完工未删除生产订单的自动来源行。
     *
     * 执行流程：步骤一 -> 准备同名无流程行来源明细、已删除明细、已删除单头、非生产单头、孤儿明细及其他流程行干扰数据 ->
     * 步骤二 -> 验证干扰数据与空参数均不命中 ->
     * 步骤三 -> 分别加入有效未完工绑定与已完工未删除生产订单绑定，验证两者均能命中。
     */
    @Test
    void referencesWorkflowRowMatchesOnlyLiveMilestoneOnActiveOrCompletedProductionOrders() {
        // 准备覆盖正常、已完工、已删除与非生产四类单头记录
        List<OrderRow> orders = List.of(
                new OrderRow(21L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null),
                new OrderRow(22L, PRODUCTION_ORDER_KIND, NOT_DELETED, STATUS_CLOSED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null),
                new OrderRow(23L, PRODUCTION_ORDER_KIND, DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null),
                new OrderRow(24L, FABRIC_PURCHASE_KIND, NOT_DELETED, STATUS_APPROVED, OTHER_DEPARTMENT_ID, OTHER_CREATOR_ID, SHARED_PERIOD_NAME, null));
        // 准备全部应被排除的流程行干扰数据：含手选同节点但无流程行来源、纯文本无来源、已删除明细、已删除单头、非生产单头与孤儿明细
        List<MilestoneRow> noiseMilestones = List.of(
                new MilestoneRow(201L, 21L, NOT_DELETED, SHARED_NODE_NAME, null, null, null),
                new MilestoneRow(202L, 21L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, null, null),
                new MilestoneRow(203L, 21L, DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, TARGET_WORKFLOW_ROW_ID, null),
                new MilestoneRow(204L, 23L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, TARGET_WORKFLOW_ROW_ID, null),
                new MilestoneRow(205L, 24L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, TARGET_WORKFLOW_ROW_ID, null),
                new MilestoneRow(206L, 999L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, TARGET_WORKFLOW_ROW_ID, null),
                new MilestoneRow(207L, 21L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, OTHER_ARCHIVE_ID, null));
        // 仅含干扰行时不得命中，且传入 null 不得误命中 workflow_row_id 为空的历史或手工行
        try (SqlSession session = openMemorySession(orders, noiseMilestones)) {
            // 获取真实 Mapper 代理并验证纯干扰场景与空参均不命中
            ProductionMilestoneDao milestoneDao = session.getMapper(ProductionMilestoneDao.class);
            assertFalse(milestoneDao.referencesWorkflowRow(TARGET_WORKFLOW_ROW_ID));
            assertFalse(milestoneDao.referencesWorkflowRow(null));
        }

        // 加入有效进行中生产订单下的自动流程行绑定，验证按 workflow_row_id 命中
        List<MilestoneRow> withActiveBinding = append(noiseMilestones,
                new MilestoneRow(208L, 21L, NOT_DELETED, "历史流程节点名", TARGET_NODE_ID, TARGET_WORKFLOW_ROW_ID, null));
        try (SqlSession session = openMemorySession(orders, withActiveBinding)) {
            // 获取真实 Mapper 代理并校验有效自动流程行绑定命中
            ProductionMilestoneDao milestoneDao = session.getMapper(ProductionMilestoneDao.class);
            assertTrue(milestoneDao.referencesWorkflowRow(TARGET_WORKFLOW_ROW_ID));
        }

        // 加入已完工未删除生产订单下的已完工自动流程行绑定，验证历史完工记录受保护
        List<MilestoneRow> withCompletedBinding = append(noiseMilestones,
                new MilestoneRow(209L, 22L, NOT_DELETED, SHARED_NODE_NAME, TARGET_NODE_ID, TARGET_WORKFLOW_ROW_ID, COMPLETED_DATE));
        try (SqlSession session = openMemorySession(orders, withCompletedBinding)) {
            // 获取真实 Mapper 代理并校验已完工未删除自动流程行绑定命中
            ProductionMilestoneDao milestoneDao = session.getMapper(ProductionMilestoneDao.class);
            assertTrue(milestoneDao.referencesWorkflowRow(TARGET_WORKFLOW_ROW_ID));
        }
    }

    /**
     * 解析指定类路径下的生产 Mapper XML 并注册到测试配置中。
     *
     * 执行流程：步骤一 -> 打开类路径 XML 输入流 -> 步骤二 -> 使用 MybatisXMLMapperBuilder 解析并注册语句与接口映射。
     *
     * @param resource Mapper XML 相对类路径
     * @throws IOException 读取类路径资源失败时抛出
     */
    private void parseMapper(String resource) throws IOException {
        // 打开类路径中的真实生产 XML 流，确保测试直接验证正式映射文件
        try (InputStream stream = Resources.getResourceAsStream(resource)) {
            // 使用与运行期一致的 MyBatis-Plus XML 解析器构建语句元数据
            new MybatisXMLMapperBuilder(stream, configuration, resource, configuration.getSqlFragments()).parse();
        }
    }

    /**
     * 从测试配置中读取指定 DAO 接口与方法对应的 MappedStatement。
     *
     * 执行流程：步骤一 -> 拼接接口全限定名与方法名 -> 步骤二 -> 从配置获取对应的 MappedStatement。
     *
     * @param mapperType DAO 接口类型
     * @param methodName 映射方法名称
     * @return 对应的 MappedStatement
     */
    private MappedStatement statement(Class<?> mapperType, String methodName) {
        // 组合标准 MyBatis 语句标识并从配置中检索已注册的语句元数据
        return configuration.getMappedStatement(mapperType.getName() + "." + methodName);
    }

    /**
     * 校验引用反查语句配置为刷新缓存、禁用二级缓存且返回布尔值。
     *
     * 执行流程：步骤一 -> 断言启用 flushCache 与关闭 useCache -> 步骤二 -> 断言结果映射类型为布尔类型。
     *
     * @param mappedStatement 待校验的语句定义
     */
    private void assertCurrentReadBooleanStatement(MappedStatement mappedStatement) {
        // 锁定当前读必须每次刷新一级缓存且不读二级缓存，防止命中事务内过时快照
        assertTrue(mappedStatement.isFlushCacheRequired(), mappedStatement.getId());
        assertFalse(mappedStatement.isUseCache(), mappedStatement.getId());
        // 校验 resultType 映射为布尔值，与 EXISTS 返回 0/1 的语义一致
        assertEquals(1, mappedStatement.getResultMaps().size(), mappedStatement.getId());
        assertEquals(Boolean.class, mappedStatement.getResultMaps().getFirst().getType(), mappedStatement.getId());
    }

    /**
     * 通过 MyBatis 默认参数处理器核对单长整型参数名称与 JDBC 绑定值。
     *
     * 执行流程：步骤一 -> 校验参数映射列表恰好包含目标属性名 -> 步骤二 -> 触发 DefaultParameterHandler 写入代理 PreparedStatement 并核对位置 1 的绑定值。
     *
     * @param mappedStatement 语句定义
     * @param boundSql 渲染后的 BoundSql
     * @param expectedProperty 期望的 @Param 属性名
     * @param expectedValue 期望绑定的长整型主键值
     * @throws SQLException 模拟参数绑定调用失败时抛出
     */
    private void assertSingleLongParameter(MappedStatement mappedStatement, BoundSql boundSql,
                                           String expectedProperty, long expectedValue) throws SQLException {
        // 提取 SQL 占位符对应的参数映射定义并校验属性名
        List<ParameterMapping> mappings = boundSql.getParameterMappings();
        assertEquals(1, mappings.size(), mappedStatement.getId());
        assertEquals(expectedProperty, mappings.getFirst().getProperty(), mappedStatement.getId());
        // 触发真实参数处理器，核验长整型主键在 JDBC 位置 1 上无精度丢失绑定
        List<Object> boundValues = extractBoundParameters(mappedStatement, boundSql);
        assertEquals(List.of(expectedValue), boundValues);
    }

    /**
     * 核对反查 SQL 不包含名称匹配、订单状态、完工日期或数据范围过滤列。
     *
     * 执行流程：步骤一 -> 构造禁止出现的列名清单 -> 步骤二 -> 逐项断言规范化 SQL 不包含这些列名。
     *
     * @param normalizedSql 已折叠空白的单行 SQL
     * @param nameColumn 该表对应的历史快照名称列
     */
    private void assertNoForbiddenFilters(String normalizedSql, String nameColumn) {
        // 禁止按名称匹配、按状态或完工日期排除历史记录，以及按部门或创建人施加数据范围
        List<String> forbiddenTokens = List.of(nameColumn, "status", "actual_date", "department_id", "create_by");
        for (String token : forbiddenTokens) {
            // 逐个排查违规过滤列，避免静默缩小反查覆盖面
            assertFalse(normalizedSql.contains(token), "反查 SQL 不应包含过滤项：" + token + " -> " + normalizedSql);
        }
    }

    /**
     * 创建绑定到指定内存合成行集合的真实 MyBatis SqlSession。
     *
     * 执行流程：步骤一 -> 构建按真实 BoundSql 谓词执行求值的内存执行器 -> 步骤二 -> 包装为 DefaultSqlSession 返回。
     *
     * @param orders 内存合成的订单单头行集合
     * @param milestones 内存合成的周期节点明细行集合
     * @return 可直接获取真实 DAO 代理的 SqlSession
     */
    private SqlSession openMemorySession(List<OrderRow> orders, List<MilestoneRow> milestones) {
        // 构建仅响应真实 SQL 求值的离线执行器，将 Mapper 接口调用直接接入内存数据集
        MemoryReferenceExecutor executor = new MemoryReferenceExecutor(configuration, orders, milestones);
        // 包装为官方 DefaultSqlSession，使 getMapper 走完整的 MyBatis 动态代理链路
        return new DefaultSqlSession(configuration, executor, false);
    }

    /**
     * 使用 MyBatis DefaultParameterHandler 提取本次 BoundSql 按占位符顺序实际绑定的 JDBC 参数值列表。
     *
     * 执行流程：步骤一 -> 创建记录 JDBC 设参位置的动态代理 PreparedStatement ->
     * 步骤二 -> 调用 DefaultParameterHandler.setParameters 完成真实参数绑定 ->
     * 步骤三 -> 按 1 到 N 的占位符顺序组装参数值列表返回。
     *
     * @param mappedStatement 语句定义
     * @param boundSql 渲染后的 BoundSql
     * @return 按占位符顺序排列的绑定参数值列表
     * @throws SQLException 模拟 PreparedStatement 设参抛出异常时传播
     */
    private static List<Object> extractBoundParameters(MappedStatement mappedStatement, BoundSql boundSql)
            throws SQLException {
        // 按 1-based JDBC 参数序号记录实际写入的参数值
        Map<Integer, Object> indexedValues = new HashMap<>();
        // 创建仅捕获设参调用的轻量 PreparedStatement 代理，避免依赖数据库连接或动态 attach
        PreparedStatement statementProxy = (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    // 识别当前被调用的 JDBC 设参方法名称
                    String methodName = method.getName();
                    // setNull 将目标位置记录为 null，其他 setXxx 将第 2 个参数记录为绑定值
                    if ("setNull".equals(methodName) && args != null && args.length >= 1) {
                        indexedValues.put((Integer) args[0], null);
                        return null;
                    }
                    if (methodName.startsWith("set") && args != null && args.length >= 2 && args[0] instanceof Integer index) {
                        indexedValues.put(index, args[1]);
                        return null;
                    }
                    throw new UnsupportedOperationException("测试代理未支持的 JDBC 调用：" + methodName);
                });
        // 交由 MyBatis 官方默认参数处理器执行参数解析与 TypeHandler 写入
        DefaultParameterHandler parameterHandler = new DefaultParameterHandler(
                mappedStatement, boundSql.getParameterObject(), boundSql);
        parameterHandler.setParameters(statementProxy);
        // 读取本次语句声明的占位符总数，用于控制结果收集边界
        int parameterCount = boundSql.getParameterMappings().size();
        // 按占位符出现顺序组装绑定值列表
        List<Object> orderedValues = new ArrayList<>(parameterCount);
        for (int index = 1; index <= parameterCount; index++) {
            orderedValues.add(indexedValues.get(index));
        }
        return orderedValues;
    }

    /**
     * 将原始列表中元素与新增元素合并为一个不可变新列表，用于在不同用例中隔离正负样本。
     *
     * 执行流程：步骤一 -> 复制基础列表元素 -> 步骤二 -> 追加新行并返回不可变快照。
     *
     * @param base 基础样本列表
     * @param extra 本次追加的待测样本行
     * @param <T> 样本行记录类型
     * @return 包含基础样本与新增样本的新列表
     */
    private static <T> List<T> append(List<T> base, T extra) {
        // 拷贝基础样本集合防止跨场景互相污染
        List<T> combined = new ArrayList<>(base);
        combined.add(extra);
        // 返回不可变副本供内存执行器只读求值
        return List.copyOf(combined);
    }

    /**
     * 将 SQL 中连续空白折叠为单个空格并去除首尾空白。
     *
     * 执行流程：步骤一 -> 替换全部连续空白符为单空格 -> 步骤二 -> 裁剪首尾空白返回。
     *
     * @param sql 原始渲染 SQL
     * @return 单行规范化 SQL
     */
    private static String normalize(String sql) {
        // 统一缩进与换行格式，便于逐字断言与谓词拆解
        return sql.replaceAll("\\s+", " ").trim();
    }

    /**
     * 内存合成的订单单头行，模拟 trade_order 表核心列。
     *
     * @param id 订单主键
     * @param kind 单据类型编码
     * @param deleted 逻辑删除标记（0 正常，1 已删除）
     * @param status 单据状态编码
     * @param departmentId 建档部门主键
     * @param createBy 创建人主键
     * @param periodName 周期方案快照名称
     * @param periodId 绑定的生产周期主键
     */
    private record OrderRow(long id, String kind, int deleted, String status,
                            long departmentId, long createBy, String periodName, Long periodId) {
    }

    /**
     * 内存合成的生产订单周期节点行，模拟 trade_order_milestone 表核心列。
     *
     * @param id 明细行主键
     * @param orderId 所属订单主键
     * @param deleted 逻辑删除标记（0 正常，1 已删除）
     * @param nodeName 节点快照名称
     * @param nodeId 绑定的生产节点主键
     * @param workflowRowId 自动排入的生产流程行主键
     * @param actualDate 实际完工日期
     */
    private record MilestoneRow(long id, long orderId, int deleted, String nodeName,
                                Long nodeId, Long workflowRowId, LocalDate actualDate) {
    }

    /**
     * 直接依据 MyBatis 渲染出的真实 EXISTS SQL 谓词对内存合成行求值的测试执行器。
     * 任何 XML 中缺失或错写的过滤条件都会直接改变实际求值行为并使测试失败。
     */
    private static final class MemoryReferenceExecutor extends BaseExecutor {

        /** EXISTS 子查询外层标准前缀。 */
        private static final String EXISTS_PREFIX = "SELECT EXISTS( SELECT 1 FROM ";

        /** EXISTS 子查询末尾共享锁后缀。 */
        private static final String EXISTS_SUFFIX = " FOR SHARE )";

        /** WHERE 子句分隔关键词。 */
        private static final String WHERE_KEYWORD = " WHERE ";

        /** 单表订单查询的源表定义。 */
        private static final String SINGLE_ORDER_SOURCE = "trade_order";

        /** 周期节点明细与订单单头内联查询的源表定义。 */
        private static final String JOINED_MILESTONE_SOURCE = "trade_order_milestone m JOIN trade_order h ON h.id = m.order_id";

        /** 当前测试场景的内存订单单头数据。 */
        private final List<OrderRow> orders;

        /** 当前测试场景的内存周期节点明细数据。 */
        private final List<MilestoneRow> milestones;

        /**
         * 构建绑定内存数据集的离线执行器。
         *
         * 执行流程：步骤一 -> 调用父类构造注册 MyBatis 配置 -> 步骤二 -> 保存订单与明细合成行引用。
         *
         * @param configuration 当前测试独占的 MyBatis 配置
         * @param orders 内存订单单头集合
         * @param milestones 内存周期节点明细集合
         */
        private MemoryReferenceExecutor(MybatisConfiguration configuration,
                                        List<OrderRow> orders, List<MilestoneRow> milestones) {
            // 传入空事务对象，离线求值不触碰真实数据库连接
            super(configuration, null);
            this.orders = orders;
            this.milestones = milestones;
        }

        /**
         * 解析真实 BoundSql 中的表来源与 WHERE 等值条件，在内存合成行上执行 EXISTS 求值。
         *
         * 执行流程：步骤一 -> 提取 MyBatis 参数处理器绑定的真实参数列表 ->
         * 步骤二 -> 解析规范化 SQL 的 FROM 来源与全部 AND 谓词；结构不符时直接断言失败 ->
         * 步骤三 -> 按单表或联表来源逐行检验谓词并按 SQL 三值逻辑返回单行布尔结果。
         *
         * @param ms 正在执行的 MappedStatement
         * @param parameter 方法调用入参
         * @param rowBounds 分页参数
         * @param resultHandler 结果处理器
         * @param boundSql MyBatis 渲染出的真实 BoundSql
         * @param <E> 返回元素类型
         * @return 单元素布尔列表，语义等价于 MySQL 的 SELECT EXISTS(...)
         * @throws SQLException 参数绑定提取失败时抛出
         */
        @Override
        @SuppressWarnings("unchecked")
        protected <E> List<E> doQuery(MappedStatement ms, Object parameter, RowBounds rowBounds,
                                      ResultHandler resultHandler, BoundSql boundSql) throws SQLException {
            // 通过真实参数处理器提取本次执行的所有占位符绑定值
            List<Object> boundValues = extractBoundParameters(ms, boundSql);
            // 规范化本次渲染的真实 SQL 文本
            String sql = normalize(boundSql.getSql());
            // 校验 SQL 遵循锁读 EXISTS 结构
            if (!sql.startsWith(EXISTS_PREFIX) || !sql.endsWith(EXISTS_SUFFIX)) {
                fail("非预期的反查 SQL 结构：" + sql);
            }
            // 剥离外层 EXISTS 前缀与 FOR SHARE 后缀，得到 FROM 与 WHERE 主体
            String body = sql.substring(EXISTS_PREFIX.length(), sql.length() - EXISTS_SUFFIX.length());
            // 定位 WHERE 关键词，确保反查语句带有过滤条件
            int whereIndex = body.indexOf(WHERE_KEYWORD);
            if (whereIndex < 0) {
                fail("反查 SQL 缺少 WHERE 子句：" + sql);
            }
            // 提取 FROM 源表表达，用于路由到单表或联表求值
            String fromClause = body.substring(0, whereIndex).trim();
            // 提取 WHERE 过滤子句原文
            String whereClause = body.substring(whereIndex + WHERE_KEYWORD.length()).trim();
            // 拆分以 AND 连接的原子等值谓词数组
            String[] predicates = whereClause.split(" AND ");
            // 记录本次 EXISTS 求值是否命中至少一条符合条件的合成记录
            boolean matched;
            if (SINGLE_ORDER_SOURCE.equals(fromClause)) {
                // 单表生产订单周期反查求值
                matched = evaluateSingleOrder(predicates, boundValues);
            } else if (JOINED_MILESTONE_SOURCE.equals(fromClause)) {
                // 周期节点明细联查生产订单单头求值
                matched = evaluateJoinedMilestone(predicates, boundValues);
            } else {
                // 未识别的源表定义直接失败，防止错误表名被忽略
                fail("未支持的反查源表定义：" + fromClause);
                matched = false;
            }
            return (List<E>) List.of(matched);
        }

        /**
         * 依据实际解析出的单表 WHERE 谓词检验内存订单行是否存在命中记录。
         *
         * 执行流程：步骤一 -> 逐行遍历内存订单单头 -> 步骤二 -> 对每行校验全部实际谓词，全部成立则立即返回 true ->
         * 步骤三 -> 遍历结束仍无命中时返回 false。
         *
         * @param predicates 从真实 SQL 拆出的 AND 谓词数组
         * @param boundValues 按占位符顺序提取的绑定参数值
         * @return 是否存在至少一行满足全部谓词
         */
        private boolean evaluateSingleOrder(String[] predicates, List<Object> boundValues) {
            // 逐行求值，任一订单满足全部 SQL 条件即短路返回命中
            for (OrderRow order : orders) {
                if (matchesPredicates(predicates, boundValues, column -> readOrderColumn(order, column))) {
                    return true;
                }
            }
            return false;
        }

        /**
         * 依据实际解析出的联表 WHERE 谓词检验内存明细与订单内联结果是否存在命中记录。
         *
         * 执行流程：步骤一 -> 建立订单主键索引模拟内联查找 ->
         * 步骤二 -> 遍历明细行并关联所属订单单头，无单头时跳过 ->
         * 步骤三 -> 对联接对校验全部实际谓词，命中即返回 true，否则返回 false。
         *
         * @param predicates 从真实 SQL 拆出的 AND 谓词数组
         * @param boundValues 按占位符顺序提取的绑定参数值
         * @return 是否存在至少一对联接记录满足全部谓词
         */
        private boolean evaluateJoinedMilestone(String[] predicates, List<Object> boundValues) {
            // 构建单头主键映射以模拟 JOIN trade_order h ON h.id = m.order_id
            Map<Long, OrderRow> orderById = new HashMap<>();
            for (OrderRow order : orders) {
                orderById.put(order.id(), order);
            }
            // 按内联语义遍历每条明细及其匹配的订单单头
            for (MilestoneRow milestone : milestones) {
                // 查找明细归属的订单单头记录
                OrderRow header = orderById.get(milestone.orderId());
                // 内联要求单头记录存在，孤儿明细直接跳过不参与后续 WHERE 求值
                if (header == null) {
                    continue;
                }
                if (matchesPredicates(predicates, boundValues, column -> readJoinedColumn(milestone, header, column))) {
                    return true;
                }
            }
            return false;
        }

        /**
         * 按真实 SQL 谓词列表校验单条候选记录或联接对是否满足全部等值条件。
         *
         * 执行流程：步骤一 -> 初始化占位符游标 ->
         * 步骤二 -> 逐条拆解等值谓词并读取左右操作数，任一条件按 SQL 三值逻辑不成立时立即返回 false ->
         * 步骤三 -> 全部谓词均成立时返回 true。
         *
         * @param predicates 真实 SQL 的 AND 谓词数组
         * @param boundValues 绑定的参数值列表
         * @param columnReader 根据 SQL 列名读取当前记录字段值的函数
         * @return 当前记录是否满足全部谓词
         */
        private boolean matchesPredicates(String[] predicates, List<Object> boundValues,
                                          Function<String, Object> columnReader) {
            // 顺序消费 ? 占位符对应的参数下标，确保多占位符时严格按位置取值
            int paramCursor = 0;
            for (String predicate : predicates) {
                // 拆出等值谓词的左列名与右操作数表达
                String[] parts = splitEquality(predicate);
                // 左侧数据库列名
                String column = parts[0];
                // 右侧期望值（来自绑定参数或 SQL 字面量）
                Object expected = resolveOperand(parts[1], boundValues, paramCursor);
                if ("?".equals(parts[1])) {
                    paramCursor++;
                }
                // 读取当前合成行在对应数据库列上的实际值
                Object actual = columnReader.apply(column);
                // 遵守 SQL 三值逻辑：等值比较中任一侧为 NULL 恒不成立
                if (!sqlEquals(actual, expected)) {
                    return false;
                }
            }
            return true;
        }

        /**
         * 将单个形如 {@code col = expr} 的等值谓词拆分为列名与右操作数。
         *
         * 执行流程：步骤一 -> 按等号拆分谓词 -> 步骤二 -> 校验恰好两段并返回裁剪后的列名与操作数。
         *
         * @param predicate 单个原子谓词文本
         * @return 长度为 2 的数组，索引 0 为列名，索引 1 为右操作数
         */
        private String[] splitEquality(String predicate) {
            // 仅接受精确等值过滤条件，防止非预期比较符被静默放过
            String[] parts = predicate.split(" = ");
            if (parts.length != 2) {
                fail("未支持的 WHERE 谓词形式：" + predicate);
            }
            return new String[]{parts[0].trim(), parts[1].trim()};
        }

        /**
         * 解析等值谓词右操作数，支持参数占位符、单引号字符串字面量与整数字面量。
         *
         * 执行流程：步骤一 -> 为 ? 时读取对应游标绑定值 ->
         * 步骤二 -> 为单引号字面量时去引号返回字符串；否则按整型字面量解析返回。
         *
         * @param token 谓词右操作数文本
         * @param boundValues 已提取的绑定参数值列表
         * @param paramCursor 当前占位符索引
         * @return 解析后的 Java 比较值
         */
        private Object resolveOperand(String token, List<Object> boundValues, int paramCursor) {
            // 占位符按真实绑定值取值，字面量按 SQL 类型解析
            if ("?".equals(token)) {
                return boundValues.get(paramCursor);
            }
            if (token.startsWith("'") && token.endsWith("'") && token.length() >= 2) {
                return token.substring(1, token.length() - 1);
            }
            return Integer.valueOf(token);
        }

        /**
         * 读取单表订单行中指定数据库列对应的字段值。
         *
         * 执行流程：步骤一 -> 按实际列名匹配 OrderRow 属性 -> 步骤二 -> 遇到未登记列直接断言失败。
         *
         * @param order 内存订单单头行
         * @param column SQL 中引用的列名
         * @return 该列在当前行中的值
         */
        private Object readOrderColumn(OrderRow order, String column) {
            // 仅映射预期业务列，任何未知过滤列均直接暴露为测试失败
            return switch (column) {
                case "kind" -> order.kind();
                case "deleted" -> order.deleted();
                case "period_id" -> order.periodId();
                case "period_name" -> order.periodName();
                case "status" -> order.status();
                case "department_id" -> order.departmentId();
                case "create_by" -> order.createBy();
                default -> {
                    fail("单表订单反查出现未识别列：" + column);
                    yield null;
                }
            };
        }

        /**
         * 读取联表明细与单头中指定带别名列对应的字段值。
         *
         * 执行流程：步骤一 -> 按别名与列名匹配 MilestoneRow 或 OrderRow 属性 -> 步骤二 -> 遇到未登记列直接断言失败。
         *
         * @param milestone 内存周期节点明细行
         * @param header 内存订单单头行
         * @param qualifiedColumn 带表别名的 SQL 列名
         * @return 该列在当前联接对中的值
         */
        private Object readJoinedColumn(MilestoneRow milestone, OrderRow header, String qualifiedColumn) {
            // 严格区分 m（明细表）与 h（单头表）两张表的列语义
            return switch (qualifiedColumn) {
                case "m.node_id" -> milestone.nodeId();
                case "m.workflow_row_id" -> milestone.workflowRowId();
                case "m.deleted" -> milestone.deleted();
                case "m.node_name" -> milestone.nodeName();
                case "m.actual_date" -> milestone.actualDate();
                case "h.kind" -> header.kind();
                case "h.deleted" -> header.deleted();
                case "h.status" -> header.status();
                case "h.department_id" -> header.departmentId();
                case "h.create_by" -> header.createBy();
                default -> {
                    fail("联表节点反查出现未识别列：" + qualifiedColumn);
                    yield null;
                }
            };
        }

        /**
         * 按 SQL 等值比较的三值语义判断两个操作数是否相等。
         *
         * 执行流程：步骤一 -> 任一侧为 null 时直接返回 false -> 步骤二 -> 两侧均非空时按值相等判断。
         *
         * @param left 左操作数值
         * @param right 右操作数值
         * @return 按 SQL 等号语义比较的结果
         */
        private boolean sqlEquals(Object left, Object right) {
            // SQL 中 NULL = NULL 与 x = NULL 均求值为 UNKNOWN（在 WHERE 中视为不命中）
            if (left == null || right == null) {
                return false;
            }
            return Objects.equals(left, right);
        }

        /**
         * 离线只读执行器不支持写入操作。
         *
         * 执行流程：步骤一 -> 直接抛出不支持操作异常阻断意外写调用。
         *
         * @param ms 语句定义
         * @param parameter 入参
         * @return 不会正常返回
         */
        @Override
        protected int doUpdate(MappedStatement ms, Object parameter) {
            throw new UnsupportedOperationException("离线反查执行器仅支持只读查询");
        }

        /**
         * 离线只读执行器无批量待刷语句。
         *
         * 执行流程：步骤一 -> 返回空批量结果列表。
         *
         * @param isRollback 是否回滚
         * @return 空结果列表
         */
        @Override
        protected List<BatchResult> doFlushStatements(boolean isRollback) {
            return List.of();
        }

        /**
         * 离线只读执行器不支持游标查询。
         *
         * 执行流程：步骤一 -> 直接抛出不支持操作异常阻断游标调用。
         *
         * @param ms 语句定义
         * @param parameter 入参
         * @param rowBounds 分页参数
         * @param boundSql 绑定 SQL
         * @param <E> 元素类型
         * @return 不会正常返回
         */
        @Override
        protected <E> Cursor<E> doQueryCursor(MappedStatement ms, Object parameter, RowBounds rowBounds, BoundSql boundSql) {
            throw new UnsupportedOperationException("离线反查执行器不支持游标查询");
        }
    }
}
