package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Filter;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.scripting.defaults.DefaultParameterHandler;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 多人人员筛选 XML 的离线解析与参数绑定校验。只构建 BoundSql 并驱动真实 DefaultParameterHandler，不连接数据库。
 *
 * @author Codex
 * @since 2026/12/31
 */
class PageUsersFilterSqlTest {
    /** 人员整格可见性反连接子查询的固定起始片段，用于逐个提取完整子查询核对关联别名与括号边界。 */
    private static final String PEER_MARKER = "NOT EXISTS (SELECT 1 FROM support_page_value peer";
    /** 共享 MyBatis 配置，装载 PageRecordDao 以及引用其片段的物料、款号和仓库映射。 */
    private Configuration configuration;

    /**
     * 装载共享筛选片段及本次核对的生产 Mapper XML。
     *
     * 执行流程：步骤一 -> 注册 ExtensionSqlFixture 共享片段（含 PageRecordDao.xml） -> 步骤二 -> 逐个解析仓库、物料、款号生产 XML，
     * 若跨命名空间 include、XML 语法或语句定义有误则直接抛出使测试失败。
     *
     * @throws IOException 类路径 XML 读取失败时抛出
     */
    @BeforeEach
    void loadMappers() throws IOException {
        // 创建独立 MyBatis Configuration，不初始化任何 DataSource 或 SqlSession
        configuration = new Configuration();
        // 复用项目既有共享 XML 装载夹具，确保 PageRecordDao.xml 先于跨命名空间引用方注册
        ExtensionSqlFixture.register(configuration);
        // 沿用 WarehouseReferenceTest 已验证无未完成片段依赖的 Mapper 组合，覆盖 03 修改的两份业务 XML 与引用方 BasicWarehouseDao.xml
        for (String mapper : List.of("business/basic/BasicWarehouseDao", "business/order/WarningPurchaseDao",
                "business/sample/SampleStockDao", "business/basic/BasicLocationDao",
                "business/basic/BasicBankAccountDao", "business/basic/BasicCurrencyDao", "system/user/UserDao",
                "business/material/MaterialItemDao", "business/product/item/ProductItemDao", "business/stock/StockDocumentDao",
                "business/basic/BasicCompanyDao", "system/department/DepartmentDao", "support/DataChangeLogDao")) {
            parseMapper("mapper/" + mapper + ".xml");
        }
        assertTrue(configuration.isResourceLoaded("mapper/system/design/PageRecordDao.xml"));
    }

    /**
     * 工作台 count、rows 与 referenceIds 共享同一 FROM/WHERE，多人条件每个成员均可见且占位符与绑定值一一对应。
     *
     * 执行流程：步骤一 -> 组合 SELF 主多人条件（内嵌 DEPARTMENTS 同行多人条件）、SELF_OR_DEPARTMENTS 多人条件与普通文本条件
     * -> 步骤二 -> 分别渲染 count、rows、referenceIds 的 BoundSql 并核对参数顺序、占位符数量、反连接关联别名与 JSqlParser 解析
     * -> 步骤三 -> 断言 count 与 rows 的 FROM/WHERE 文本完全一致、referenceIds 绑定参数列表与 count 完全相同。
     *
     * @throws Exception SQL 参数绑定或解析异常时向上抛出
     */
    @Test
    void workspaceCountRowsAndReferenceIdsSharePeopleVisibilityAndBindings() throws Exception {
        // 仅本人员工范围，主多人条件只允许格内全部成员对本人可见时命中
        var selfScope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of());
        // 指定部门员工范围，同行第二个多人条件只允许格内成员均属于部门 31、37 时命中
        var departmentScope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 17L, List.of(31L, 37L));
        // 本人与部门并存范围，第二个外层多人条件允许成员属于本人或部门 41、43
        var teamScope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 17L, List.of(41L, 43L));
        // 第一条同行追加多人条件，验证 rv 子查询内 peer 关联的是 rv 而非外层 ev
        var sameRowUsers = new Filter("ext_901", List.of("19", "23"), false, List.of(), null, departmentScope);
        // 第一条主多人条件，携带自身 SELF 范围
        var firstPeople = new Filter("ext_902", List.of("17"), false, List.of(sameRowUsers), null, selfScope);
        // 第二条主多人条件，无同行追加条件，携带 SELF_OR_DEPARTMENTS 范围
        var secondPeople = new Filter("ext_903", List.of("17", "41"), false, List.of(), null, teamScope);
        // 普通文本筛选条件，peopleScope 为空，不应产生任何 peer 子查询或员工范围参数
        var plainText = new Filter("ext_904", List.of("样品"), true, List.of(), null, null);
        // 合并后的筛选列表，预期产生 3 个 peer 反连接子查询（firstPeople 主条件、sameRowUsers、secondPeople）
        List<Filter> filters = List.of(firstPeople, secondPeople, plainText);
        // 工作台查询参数：范围使用 ALL 且不附带 links，ids 限定 77L 以精简首尾无关绑定值
        var query = new PageRecords.Query("productionOrder", "productionOrder", "trade_order", "PRODUCTION_ORDER",
                false, false, true, false, true, new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 17L, List.of()),
                List.of(), List.of(77L), null, filters, 0, 20, null, false, false, null);
        // 除 filters 外 from 片段按文本顺序先绑定 kind、再绑定 ids，然后逐项绑定各外层筛选（含 ev.resource_code=#{source}）
        List<Object> fromExpected = new ArrayList<>(List.of("PRODUCTION_ORDER", 77L));
        fromExpected.addAll(expectedWorkspaceFilters(filters, "productionOrder"));

        // 取分页总数 MappedStatement
        MappedStatement countStatement = statement(PageRecordDao.class, "count");
        BoundSql countBound = assertBoundSqlMatches(countStatement, query, filters, fromExpected);

        // 取分页明细 MappedStatement，末尾额外绑定 limit、offset 两个参数
        MappedStatement rowsStatement = statement(PageRecordDao.class, "rows");
        List<Object> rowsExpected = new ArrayList<>(fromExpected);
        rowsExpected.add(20);
        rowsExpected.add(0);
        assertBoundSqlMatches(rowsStatement, query, filters, rowsExpected);

        // 取引用主键 MappedStatement，ids 非空且不超过 100 时不追加额外参数，参数列表应与 count 完全相同
        MappedStatement referenceStatement = statement(PageRecordDao.class, "referenceIds");
        assertBoundSqlMatches(referenceStatement, query, filters, fromExpected);

        // 精确比对 count 与 rows 的 FROM 与 WHERE 子句文本，证明分页总数与明细过滤口径没有分支漂移
        String countSql = normalize(countBound.getSql());
        String rowsSql = normalize(rowsStatement.getBoundSql(query).getSql());
        String countFromWhere = countSql.substring(countSql.indexOf("FROM trade_order t"));
        String rowsFromWhere = rowsSql.substring(rowsSql.indexOf("FROM trade_order t"), rowsSql.lastIndexOf(" ORDER BY"));
        assertEquals(countFromWhere, rowsFromWhere);
        // 文本包含的子查询条件与原值参数不得内联到 SQL 字符串字面量中
        assertFalse(countSql.contains("ext_901") || countSql.contains("样品"));
        assertTrue(countSql.contains("t.deleted=0"));
    }

    /**
     * 本人关联查看额外可读记录与编辑资格 SQL 不被人员整格子查询改写，多人筛选仍作为并列 AND 条件生效。
     *
     * 执行流程：步骤一 -> 构造带 ReadLinks（salesmanId 与动态人员 ext_999）的 SELF 记录范围并附多人筛选 -> 步骤二 -> 渲染 rows 与 count，
     * 验证 links 的 pv 子查询不含 peer、editable 片段不含 peer、范围括号将 OR 分支包在整体括号内 -> 步骤三 -> 核对参数数量与 JSqlParser 解析通过。
     *
     * @throws Exception SQL 参数绑定或解析异常时向上抛出
     */
    @Test
    void workspaceLinkedReadAndEditScopeStayIntactWithPeopleFilter() throws Exception {
        // 本人关联查看配置：来源资源 productionOrder，内置人员列 salesmanId，动态人员列 ext_999
        var links = new ResolvedDataScope.ReadLinks("productionOrder", List.of("salesmanId"), List.of("ext_999"));
        // 记录范围 SELF（userId 99L），附带 links 后 from 渲染 AND (baseRange OR salesman OR links.dynamic) 整体括号
        var linkedScope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 99L, List.of(), null, List.of(), links);
        // 同时传入的多人筛选条件，其 peopleScope 为 ALL，只产生不带 userId/dept 参数的 peer 反连接
        var peopleFilter = new Filter("ext_902", List.of("17"), false, List.of(), null,
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 99L, List.of()));
        List<Filter> filters = List.of(peopleFilter);
        // 带本人关联链接的工作台查询参数
        var query = new PageRecords.Query("productionOrder", "productionOrder", "trade_order", "PRODUCTION_ORDER",
                false, false, true, false, true, linkedScope, List.of(), null, null, filters, 0, 20, null, false, false, null);

        // 分别核对 rows 与 count 中链接查看和人员筛选互不串扰
        for (String id : List.of("count", "rows")) {
            // 当前语句渲染的 BoundSql
            BoundSql bound = statement(PageRecordDao.class, id).getBoundSql(query);
            // 折叠空白后的 SQL 文本
            String sql = normalize(bound.getSql());
            assertTrue(sql.replace(" ", "").contains(
                    "AND(t.create_by=?ORt.salesman_id=?OREXISTS(SELECT1FROMsupport_page_valuepv"), sql);
            // 提取 links.dynamic 对应的 pv EXISTS 子查询，确认其中没有追加 peer 或 staff.id IS NULL
            List<String> pvQueries = extractBlocks(sql, "EXISTS (SELECT 1 FROM support_page_value pv");
            // 查找链接动态列对应的 pv 子查询块
            List<String> linkBlocks = pvQueries.stream().filter(block -> block.contains("pv.stored_value=CAST(? AS CHAR) COLLATE utf8mb4_0900_as_cs")).toList();
            assertEquals(1, linkBlocks.size(), sql);
            assertFalse(linkBlocks.getFirst().contains("peer") || linkBlocks.getFirst().contains("staff.id IS NULL"));
            // 核对整个 SELECT 投影列表（含 editable 编辑资格列）未混入人员反连接子查询
            if ("rows".equals(id)) {
                String selectList = sql.substring(0, sql.indexOf(" FROM trade_order t"));
                assertFalse(selectList.contains("peer") || selectList.contains("staff.id IS NULL"), selectList);
            }
            // 通用占位符数量、参数处理器可绑定性和 JSqlParser 语法检查（不锁行，避免 FOR UPDATE 语法差异）
            assertNoDanglingParameter(sql, bound, statement(PageRecordDao.class, id));
            // 多人筛选参数序列在完整绑定列表中连续出现且顺序不变
            List<Object> boundValues = extractBoundParameters(statement(PageRecordDao.class, id), bound);
            List<Object> expectedFilterValues = new ArrayList<>();
            for (Filter f : filters) {
                expectedFilterValues.add(f.code());
                expectedFilterValues.addAll(f.values());
            }
            assertTrue(containsSubsequence(boundValues, expectedFilterValues), boundValues.toString());
        }
    }

    /**
     * 物料 selectExtended 与款号 queryPage 的多人筛选（含同行 other 人员范围、NONE 范围和固定人员 person_ 分支）真实绑定正确。
     *
     * 执行流程：步骤一 -> 构造物料 selectExtended 参数（含 customerId 前置参数与 ew.sqlSegment）并核对完整绑定值顺序
     * -> 步骤二 -> 构造款号 queryPage 参数（含 person_technologistId 固定人员分支）并核对固定列分支不受 peer 影响、其他分支参数精确绑定。
     *
     * @throws Exception SQL 参数绑定或解析异常时向上抛出
     */
    @Test
    void materialAndProductXmlBindPeopleFiltersAndKeepFixedBranches() throws Exception {
        // 物料外层多人条件使用 DEPARTMENTS 部门范围，同行多人条件使用 SELF_OR_DEPARTMENTS 范围
        var materialOuter = new Filter("ext_911", List.of("17"), false,
                List.of(new Filter("ext_912", List.of("18", "31"), false, List.of(), null,
                        new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 17L, List.of(31L, 41L)))),
                null, new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 17L, List.of(31L, 37L)));
        // 员工范围 NONE 的多人条件：反连接内追加 AND 1=0，使外层格反连接判定不成立（零命中），且不绑定任何部门或本人参数
        var nonePeople = new Filter("ext_913", List.of("17"), false, List.of(), null,
                new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 17L, List.of()));
        List<Filter> materialFilters = List.of(materialOuter, nonePeople);

        // 物料查询 DTO 默认字段均为 null，保证 filters 前只有 customerId 参数
        var materialQuery = new MaterialItemQueryDTO();
        // 物料 selectExtended 参数集合，customerId 位于 filters 之前用于检验前后参数顺序
        Map<String, Object> materialParams = new HashMap<>();
        materialParams.put("query", materialQuery);
        materialParams.put("resource", "materialItem");
        materialParams.put("filters", materialFilters);
        materialParams.put("customerId", 88L);
        materialParams.put("ew", Map.of("sqlSegment", "material_item.accessory_flag = 1"));
        // 物料期望参数：首项为 customerId，随后每个外层筛选先绑定 ev.resource_code=#{resource}，再绑定字段、人员范围和值
        List<Object> materialExpected = new ArrayList<>(List.of(88L));
        materialExpected.addAll(expectedWorkspaceFilters(materialFilters, "materialItem"));
        MappedStatement materialStatement = statement(MaterialItemDao.class, "selectExtended");
        BoundSql materialBound = assertBoundSqlMatches(materialStatement, materialParams, materialFilters, materialExpected);
        // NONE 范围生成的 peer 子查询必须带 AND 1=0 拒绝分支，且物料主键与逻辑删除列未受影响
        assertTrue(materialBound.getSql().contains("staff.deleted=0") && materialBound.getSql().contains("AND 1=0"));
        assertTrue(materialBound.getSql().contains("ev.record_id=material_item.id"));

        // 款号外层多人条件（含 SELF 同行多人条件）与固定工艺师筛选 person_technologistId 并存
        var productOuter = new Filter("ext_921", List.of("17", "19"), false,
                List.of(new Filter("ext_922", List.of("17"), false, List.of(), null,
                        new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of()))),
                null, new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 17L, List.of(31L, 43L)));
        // 固定内置人员字段条件，code 为 person_technologistId，peopleScope 为 null，应走 p.technologist_id IN 分支
        var fixedPerson = new Filter("person_technologistId", List.of("55"), false);
        List<Filter> productFilters = List.of(productOuter, fixedPerson);
        // 款号 queryPage 参数集合，q 传空 Map 使所有 q.xxx 可空分支跳过、scope 传 ALL 使 scope 片段输出空
        Map<String, Object> productParams = new HashMap<>();
        productParams.put("q", new HashMap<String, Object>());
        productParams.put("scope", new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 17L, List.of()));
        productParams.put("filters", productFilters);
        // 款号期望参数：动态分支 ev.resource_code='productItem' 为字面量不绑参，person_technologistId 分支只绑 values
        List<Object> productExpected = new ArrayList<>();
        for (Filter f : productFilters) {
            if (f.code().startsWith("person_")) {
                productExpected.addAll(f.values());
            } else {
                productExpected.add(f.code());
                productExpected.addAll(scopeParams(f.peopleScope()));
                productExpected.addAll(f.values());
                for (Filter other : f.sameRow()) {
                    productExpected.add(other.code());
                    productExpected.addAll(scopeParams(other.peopleScope()));
                    productExpected.addAll(other.values());
                }
            }
        }
        MappedStatement productStatement = statement(ProductItemDao.class, "queryPage");
        BoundSql productBound = assertBoundSqlMatches(productStatement, productParams, productFilters, productExpected);
        // 固定工艺师条件仍作用于 p.technologist_id 而非动态值表，多人 peer 子查询关联到 ev 和 rv
        assertTrue(productBound.getSql().contains("p.technologist_id IN"), productBound.getSql());
        assertTrue(productBound.getSql().contains("p.deleted = 0"), productBound.getSql());
    }

    /**
     * 跨命名空间 businessFilters 引用方（BasicWarehouseDao）正确替换 resource/pk 常量并保留后续仓库范围参数绑定。
     *
     * 执行流程：步骤一 -> 通过 ExtensionQuery.resolved 准备多人筛选并构造 WAREHOUSES 仓库范围 -> 步骤二 -> 渲染 selectHeaderTree 的
     * CASE WHEN 条件片段 -> 步骤三 -> 核对 ev.resource_code 与 ev.record_id 常量替换、peer 关联仍为 ev、仓库范围参数在筛选参数之后按序绑定。
     *
     * @throws Exception SQL 参数绑定或解析异常时向上抛出
     */
    @Test
    void businessFiltersIncluderKeepsConstantsAndTrailingScopeParameters() throws Exception {
        // 外层多人条件（SELF）与普通字典条件混合，验证 businessFilters 中 f.peopleScope 非空与空两种分支
        var peopleFilter = new Filter("ext_931", List.of("17"), false, List.of(), null,
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of()));
        var plainFilter = new Filter("ext_932", List.of("7"), false);
        List<Filter> filters = List.of(peopleFilter, plainFilter);
        // 继承 ExtensionQuery 的仓库查询 DTO，resolved 私有字段通过测试反射写入，由 dynamicConditions() 真实读取
        var query = new BasicWarehouseQueryDTO();
        ReflectionTestUtils.setField(query, "resolved", filters);
        // 指定仓库范围（仓库 20、21），其 WHERE id IN (?, ?) 参数位于 SQL 文本尾部（在 SELECT 列表的 filters 参数之后）
        var warehouseScope = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 17L, List.of(), null, List.of(20L, 21L));
        // selectHeaderTree 参数集合
        Map<String, Object> params = new HashMap<>();
        params.put("query", query);
        params.put("scope", warehouseScope);
        params.put("compact", false);
        params.put("showName", true);
        params.put("showCode", true);
        // businessFilters 中 ev.resource_code='basicWarehouse' 为 ${resource} 内联字面量，故外层不预加资源参数
        List<Object> expected = expectedBusinessFilterParams(filters);
        expected.add(20L);
        expected.add(21L);
        MappedStatement statement = statement(BasicWarehouseDao.class, "selectHeaderTree");
        BoundSql bound = assertBoundSqlMatches(statement, params, filters, expected);
        // 校验 includer 的 ${resource} 与 ${pk} 属性已正确替换且本片段不再残留未解析占位符
        String sql = normalize(bound.getSql());
        assertTrue(sql.contains("ev.resource_code='basicWarehouse'") && sql.contains("ev.record_id=basic_warehouse.id"), sql);
        assertFalse(sql.contains("${") || sql.contains("#{"), sql);
    }

    /**
     * Filter 序列化不暴露内部员工范围，反序列化时外部 JSON 携带的 peopleScope 也被忽略，只能由服务端写入。
     *
     * 执行流程：步骤一 -> 构造带 SELF_OR_DEPARTMENTS 范围的 Filter 并用 Jackson 序列化，断言输出无 peopleScope
     * -> 步骤二 -> 反序列化夹带 peopleScope=ALL 的 JSON 文本，断言解析成功且 peopleScope 为 null（未被外部值覆盖）。
     *
     * @throws Exception Jackson 序列化或反序列化异常时向上抛出
     */
    @Test
    void filterJsonNeverExposesOrAcceptsClientPeopleScope() throws Exception {
        // 服务端已解析的员工范围，包含敏感部门标识与本人标识，不应出现在 JSON 输出中
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 17L, List.of(31L, 37L));
        var filter = new Filter("ext_951", List.of("17"), false, List.of(), null, scope);
        // 默认 ObjectMapper 开启未知属性检查，可严格验证 @JsonIgnore 同时作用于输出与输入方向
        ObjectMapper mapper = new ObjectMapper();
        // 序列化结果文本，用于确认不泄露员工范围内部结构
        String json = mapper.writeValueAsString(filter);
        assertFalse(json.contains("peopleScope") || json.contains("departmentIds"), json);
        // 模拟客户端夹带 peopleScope=ALL 的伪造筛选 JSON，验证无法借反序列化提权
        String forged = "{\"code\":\"ext_951\",\"values\":[\"17\"],\"partial\":false,\"sameRow\":[],"
                + "\"setSection\":null,\"peopleScope\":{\"kind\":\"ALL\",\"userId\":1,\"departmentIds\":[]}}";
        Filter restored = mapper.readValue(forged, Filter.class);
        assertNull(restored.peopleScope());
        assertEquals(List.of("17"), restored.values());
        assertEquals("ext_951", restored.code());
    }

    /**
     * 解析类路径下真实 Mapper XML 到共享测试配置。
     *
     * 执行流程：步骤一 -> 打开类路径资源输入流并断言非空 -> 步骤二 -> 调用 XMLMapperBuilder.parse 完成片段替换与语句注册。
     *
     * @param resource 类路径下的 Mapper XML 相对路径
     * @throws IOException 资源流读取失败时抛出
     */
    private void parseMapper(String resource) throws IOException {
        // 打开生产 XML 类路径输入流
        try (var input = Resources.getResourceAsStream(resource)) {
            assertNotNull(input, resource);
            // 解析并注册该 Mapper 的 sql 片段、resultMap 与 MappedStatement
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
    }

    /**
     * 按接口全限定名与方法名取得 MappedStatement。
     *
     * 执行流程：步骤一 -> 拼接 DAO 全限定类名与方法名 -> 步骤二 -> 从测试 Configuration 获取已注册语句。
     *
     * @param mapperType DAO 接口类型
     * @param methodName XML 语句 id
     * @return 对应的 MappedStatement
     */
    private MappedStatement statement(Class<?> mapperType, String methodName) {
        // 从共享配置读取指定语句，未注册时由 MyBatis 抛出异常暴露装载遗漏
        return configuration.getMappedStatement(mapperType.getName() + "." + methodName);
    }

    /**
     * 对工作台 from 或物料扩展筛选片段计算精确期望绑定值（外层多绑一次资源参数 #{source}/#{resource}，同行 rv 不重复绑资源）。
     *
     * 执行流程：步骤一 -> 遍历外层 Filter -> 步骤二 -> 每项先收集资源参数值、字段编码、员工范围参数和筛选值，再按顺序追加各 sameRow 参数 -> 步骤三 -> 汇总返回。
     *
     * @param filters 外层筛选列表
     * @param resourceParamValue 外层 ev.resource_code=#{...} 绑定的资源编码参数值
     * @return 按 SQL 占位符从左到右排列的期望参数值列表
     */
    private static List<Object> expectedWorkspaceFilters(List<Filter> filters, String resourceParamValue) {
        // 累积全部外层及同行筛选的期望参数值
        List<Object> expected = new ArrayList<>();
        // 遍历每个外层动态条件，其 EXISTS 内首行绑定资源编码参数
        for (Filter f : filters) {
            expected.add(resourceParamValue);
            expected.add(f.code());
            expected.addAll(scopeParams(f.peopleScope()));
            expected.addAll(f.values());
            // 遍历同一明细行的 rv 条件，参数顺序与 XML 中 other.code、visiblePeopleCell、other.values 一致
            for (Filter other : f.sameRow()) {
                expected.add(other.code());
                expected.addAll(scopeParams(other.peopleScope()));
                expected.addAll(other.values());
            }
        }
        return expected;
    }

    /**
     * 计算 businessFilters 片段的期望绑定参数（外层 ev.resource_code 为内联字面量，不占用参数位）。
     *
     * 执行流程：步骤一 -> 遍历外层条件收集字段编码、员工范围参数与筛选值 -> 步骤二 -> 追加各自同行 other 参数 -> 步骤三 -> 返回有序列表。
     *
     * @param filters query.dynamicConditions() 返回的筛选列表
     * @return 与 businessFilters 占位符顺序一致的参数值列表
     */
    private static List<Object> expectedBusinessFilterParams(List<Filter> filters) {
        // 累积 businessFilters 展开后的全部占位符参数
        List<Object> expected = new ArrayList<>();
        // 逐项收集外层条件的参数（首项为 #{f.code}）
        for (Filter f : filters) {
            expected.add(f.code());
            expected.addAll(scopeParams(f.peopleScope()));
            expected.addAll(f.values());
            // 逐项收集同行 other 条件的参数（首项为 #{other.code}）
            for (Filter other : f.sameRow()) {
                expected.add(other.code());
                expected.addAll(scopeParams(other.peopleScope()));
                expected.addAll(other.values());
            }
        }
        return expected;
    }

    /**
     * 按员工姓名范围类型计算 XML choose 分支会绑定的参数值序列。
     *
     * 执行流程：步骤一 -> 判空与非正数分支（null 或 ALL 返回空列表） -> 步骤二 -> SELF 返回本人标识、DEPARTMENTS 返回部门集合、
     * SELF_OR_DEPARTMENTS 返回本人标识加部门集合、其余范围（NONE/WAREHOUSES 走 otherwise AND 1=0）返回空列表。
     *
     * @param scope 多人筛选携带的员工姓名范围
     * @return 该范围分支绑定的参数值有序列表
     */
    private static List<Object> scopeParams(ResolvedDataScope scope) {
        // 无人员范围或全量人员范围不绑定任何范围参数
        if (scope == null || scope.kind() == ResolvedDataScope.Kind.ALL) {
            return List.of();
        }
        // 仅本人范围只绑定本人用户标识
        if (scope.kind() == ResolvedDataScope.Kind.SELF) {
            return List.of(scope.userId());
        }
        // 仅部门范围只绑定部门标识集合（ResolvedDataScope 契约保证非空、去重）
        if (scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS) {
            return new ArrayList<>(scope.departmentIds());
        }
        // 本人与部门并存范围先绑定本人标识，再依次绑定部门标识集合
        if (scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
            List<Object> values = new ArrayList<>();
            values.add(scope.userId());
            values.addAll(scope.departmentIds());
            return values;
        }
        // NONE 或 WAREHOUSES 落入 otherwise AND 1=0 分支，无参数绑定
        return List.of();
    }

    /**
     * 深度优先按 SQL 出现顺序列出非空的员工姓名范围，用于逐个核对 peer 子查询的参数数量。
     *
     * 执行流程：步骤一 -> 遍历外层 Filter，非空 peopleScope 先加入结果 -> 步骤二 -> 递归访问其 sameRow 中携带的人员范围 -> 步骤三 -> 返回列表。
     *
     * @param filters 当前层级筛选列表
     * @return 按子查询出现顺序排列的非空员工范围列表
     */
    private static List<ResolvedDataScope> orderedPeopleScopes(List<Filter> filters) {
        // 累积非空员工范围，顺序与 XML 外层在前、sameRow 在后的渲染顺序一致
        List<ResolvedDataScope> scopes = new ArrayList<>();
        // 遍历当前层级各条件，先收本条件范围再收同行子条件范围
        for (Filter f : filters) {
            if (f.peopleScope() != null) {
                scopes.add(f.peopleScope());
            }
            scopes.addAll(orderedPeopleScopes(f.sameRow()));
        }
        return scopes;
    }

    /**
     * 统一校验 BoundSql 的 JSqlParser 可解析性、? 数量与参数映射数、DefaultParameterHandler 实际绑定值列表和每个 peer 子查询关联别名。
     *
     * 执行流程：步骤一 -> 渲染 BoundSql 并用 JSqlParser 解析原 SQL 与包裹后的 COUNT 派生表 SQL -> 步骤二 -> 核对 ? 数、ParameterMapping 数、
     * 代理 PreparedStatement 实际捕获设参次数与完整值列表均相等 -> 步骤三 -> 逐个提取 peer 反连接子查询，核对数量、ON 子句逻辑删除/启停/姓名条件、
     * WHERE 四元组关联别名（ev 或 rv）以及各子查询内部参数个数与对应人员范围参数数一致。
     *
     * @param statement 当前 MappedStatement
     * @param params 传入 getBoundSql 的参数对象
     * @param filters 本次参与渲染的筛选列表（用于确定非空 peopleScope 子查询数量和位置）
     * @param expectedValues 期望按占位符顺序绑定的完整参数值列表
     * @return 已校验的 BoundSql，供调用方追加特定断言
     * @throws SQLException 代理参数绑定失败时抛出
     */
    private static BoundSql assertBoundSqlMatches(MappedStatement statement, Object params, List<Filter> filters,
                                                  List<Object> expectedValues) throws SQLException {
        // 渲染真实 XML 动态 SQL 与参数映射
        BoundSql bound = statement.getBoundSql(params);
        // 折叠所有连续空白为单个空格，消除 XML 换行缩进差异
        String sql = normalize(bound.getSql());
        // 确保没有未替换的 ${} 或 #{} 原始标记残留在最终 SQL 中
        assertFalse(sql.contains("${") || sql.contains("#{"), sql);
        // 用 MyBatis-Plus 分页插件同源 JSqlParser 解析器验证整条 SQL 及派生表包裹 COUNT 均可语法解析
        assertDoesNotThrow(() -> CCJSqlParserUtil.parse(bound.getSql()), statement.getId());
        assertDoesNotThrow(() -> CCJSqlParserUtil.parse("SELECT COUNT(*) FROM (" + bound.getSql() + ") page_count"),
                statement.getId());
        // 统计 SQL 问号占位符总数（本组 XML 字符串字面量内不含 ?）
        long questionMarks = sql.chars().filter(ch -> ch == '?').count();
        assertEquals(questionMarks, bound.getParameterMappings().size(), statement.getId());
        assertNoDanglingParameter(sql, bound, statement);
        // 通过真实 DefaultParameterHandler 捕获每个 JDBC 位置的设参值
        List<Object> boundValues = extractBoundParameters(statement, bound);
        assertEquals(expectedValues, boundValues, statement.getId());

        // 提取全部 peer 反连接子查询块并核对数量与非空 peopleScope 条件数一致
        List<String> peerBlocks = extractBlocks(sql, PEER_MARKER);
        List<ResolvedDataScope> scopes = orderedPeopleScopes(filters);
        assertEquals(scopes.size(), peerBlocks.size(), sql);
        // 单调向前推进的块定位游标，确保相同内容的两个块各自匹配到自身的真实位置
        int blockCursor = 0;
        for (int index = 0; index < peerBlocks.size(); index++) {
            // 当前待核对的人员反连接子查询文本
            String block = peerBlocks.get(index);
            // 在完整 SQL 中定位该块起始位置，判断它归属于最近的 rv EXISTS 还是外层 ev EXISTS
            int blockPos = sql.indexOf(block, blockCursor);
            blockCursor = blockPos + block.length();
            int rvPos = sql.lastIndexOf("rv.field_code=?", blockPos);
            int evPos = sql.lastIndexOf("ev.field_code=?", blockPos);
            String cellAlias = rvPos > evPos ? "rv" : "ev";
            assertTrue(rvPos >= 0 || evPos >= 0, sql);
            // 核对 WHERE 尾部严格四元组关联到预期别名，防止关联到外层别名导致跨明细行或跨格串配
            String expectedTail = " WHERE peer.resource_code=" + cellAlias + ".resource_code"
                    + " AND peer.record_id=" + cellAlias + ".record_id"
                    + " AND peer.row_id=" + cellAlias + ".row_id"
                    + " AND peer.field_code=" + cellAlias + ".field_code AND staff.id IS NULL)";
            assertTrue(block.endsWith(expectedTail), block);
            // 核对 deleted=0、disabled_flag=0、姓名非空白与非开放服务账号条件均位于 LEFT JOIN 的 ON 子句（WHERE peer 之前）
            int whereIndex = block.indexOf(" WHERE peer.");
            String onClause = block.substring(0, whereIndex);
            assertTrue(onClause.contains("staff.deleted=0") && onClause.contains("staff.disabled_flag=0")
                    && onClause.contains("TRIM(staff.real_name)!=''") && onClause.contains("staff.user_uid NOT LIKE 'open:%'")
                    && onClause.contains("CAST(staff.id AS CHAR) COLLATE utf8mb4_0900_as_cs=peer.stored_value"), block);
            // 核对本块内部问号数量与对应员工范围参数个数完全一致，且所有范围参数不泄露出 peer 子查询
            assertEquals(scopeParams(scopes.get(index)).size(), block.chars().filter(ch -> ch == '?').count(), block);
        }
        return bound;
    }

    /**
     * 核对 BoundSql 无悬置参数（占位符总数、ParameterMapping 数和 DefaultParameterHandler 捕获位置集合一致）且 JSqlParser 可解析。
     *
     * 执行流程：步骤一 -> 统计 SQL 问号数并与参数映射数比较 -> 步骤二 -> 通过 DefaultParameterHandler 捕获全部设参索引并断言覆盖 1..N 且无重复 -> 步骤三 -> JSqlParser 解析。
     *
     * @param sql 已规范化空白的 SQL 文本
     * @param bound 对应的 BoundSql
     * @param statement 当前 MappedStatement
     * @throws SQLException 参数处理器设参失败时抛出
     */
    private static void assertNoDanglingParameter(String sql, BoundSql bound, MappedStatement statement)
            throws SQLException {
        // 统计问号占位符个数，确保与 MyBatis 生成的参数映射数量一致
        long questionMarks = sql.chars().filter(ch -> ch == '?').count();
        assertEquals(questionMarks, bound.getParameterMappings().size(), statement.getId());
        // 捕获实际写入代理 PreparedStatement 的位置映射并验证 1..N 每个位置恰好被写入一次
        Map<Integer, Object> captured = new HashMap<>();
        PreparedStatement proxy = capturingStatement(captured);
        new DefaultParameterHandler(statement, bound.getParameterObject(), bound).setParameters(proxy);
        assertEquals(bound.getParameterMappings().size(), captured.size(), statement.getId());
        for (int index = 1; index <= bound.getParameterMappings().size(); index++) {
            assertTrue(captured.containsKey(index), "缺少 JDBC 参数位置 " + index);
        }
        // 验证当前 SQL 可被 JSqlParser 解析（工作台分页插件构造 count SQL 的前提）
        assertDoesNotThrow(() -> CCJSqlParserUtil.parse(bound.getSql()), statement.getId());
    }

    /**
     * 使用 MyBatis DefaultParameterHandler 提取 BoundSql 按 JDBC 1-based 位置排列的实际绑定值。
     *
     * 执行流程：步骤一 -> 创建位置到值的有序捕获表并包装代理 PreparedStatement -> 步骤二 -> 执行 DefaultParameterHandler.setParameters
     * -> 步骤三 -> 按 1 到参数映射数顺序读取捕获值并组装有序列表返回。
     *
     * @param statement 当前 MappedStatement
     * @param boundSql 已渲染的 BoundSql
     * @return 按占位符从左到右排列的绑定值列表
     * @throws SQLException 参数设值过程抛出 SQL 异常时向上传播
     */
    private static List<Object> extractBoundParameters(MappedStatement statement, BoundSql boundSql)
            throws SQLException {
        // 位置到捕获值的映射，由代理 PreparedStatement 写入
        Map<Integer, Object> indexedValues = new HashMap<>();
        // 构建只拦截 setXxx 方法的 PreparedStatement 动态代理，完全脱离数据库连接
        PreparedStatement statementProxy = capturingStatement(indexedValues);
        // 调用 MyBatis 官方参数处理器执行真实 TypeHandler 与 additionalParameters（含 __frch_）解析
        DefaultParameterHandler parameterHandler = new DefaultParameterHandler(
                statement, boundSql.getParameterObject(), boundSql);
        parameterHandler.setParameters(statementProxy);
        // 参数映射总数作为结果列表长度上界
        int parameterCount = boundSql.getParameterMappings().size();
        assertEquals(parameterCount, indexedValues.size(), statement.getId());
        // 按 1..N 顺序收集绑定值，任何位置未写入都会在此处抛错暴露
        List<Object> orderedValues = new ArrayList<>(parameterCount);
        for (int index = 1; index <= parameterCount; index++) {
            assertTrue(indexedValues.containsKey(index), "未绑定参数位置 " + index);
            orderedValues.add(indexedValues.get(index));
        }
        return orderedValues;
    }

    /**
     * 创建捕获 JDBC 设参调用的 PreparedStatement 代理。
     *
     * 执行流程：步骤一 -> 使用 JDK 动态代理实现 PreparedStatement 接口 -> 步骤二 -> setNull 记录 null，其余 setXxx(int, value) 记录位置与值并返回 null。
     *
     * @param sink 接收位置与值的共享 Map
     * @return 可供 DefaultParameterHandler 写入的代理对象
     */
    private static PreparedStatement capturingStatement(Map<Integer, Object> sink) {
        // 通过 JDK Proxy 拦截 PreparedStatement 的 setXxx 调用，避免 mock 框架 attach 开销
        return (PreparedStatement) Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class}, (proxy, method, args) -> {
                    // 当前调用的方法名，用于区分 setNull 与普通 setXxx
                    String methodName = method.getName();
                    // setNull 位置记为 null，不把 JDBC 类型码误当作业务值
                    if ("setNull".equals(methodName) && args != null && args.length >= 1) {
                        sink.put((Integer) args[0], null);
                        return null;
                    }
                    // 其他 set 方法按首参数位置记录第二参数值
                    if (methodName.startsWith("set") && args != null && args.length >= 2
                            && args[0] instanceof Integer position) {
                        sink.put(position, args[1]);
                        return null;
                    }
                    throw new UnsupportedOperationException("测试代理未支持的 JDBC 调用：" + methodName);
                });
    }

    /**
     * 从归一化 SQL 中按起始标记提取括号配对的完整表达式块（忽略单引号字符串字面量内的括号）。
     *
     * 执行流程：步骤一 -> 循环查找 marker 位置并定位其后首个左括号 -> 步骤二 -> 扫描字符维护单引号状态与圆括号深度，深度归零处作为块结尾
     * -> 步骤三 -> 截取子串加入结果并从块尾之后继续查找下一处。
     *
     * @param sql 已规范空白的 SQL 文本
     * @param marker 目标块起始文本（包含其外部前缀，如 NOT EXISTS 或 EXISTS）
     * @return 按出现顺序排列的完整子串块列表
     */
    private static List<String> extractBlocks(String sql, String marker) {
        // 存储所有匹配到的完整块文本
        List<String> blocks = new ArrayList<>();
        // 下一轮查找的起始偏移量，随每块提取后向前推进
        int cursor = 0;
        while (true) {
            // 查找下一处标记出现位置，找不到则退出循环
            int start = sql.indexOf(marker, cursor);
            if (start < 0) {
                break;
            }
            // 标记之后的首个左圆括号位置
            int openParen = sql.indexOf('(', start);
            assertTrue(openParen > start, marker);
            // 圆括号嵌套深度计数
            int depth = 0;
            // 是否处于单引号字符串字面量内部的状态标记
            boolean inQuote = false;
            // 当前块的结束下标（右括号后一位），未找到时保持 -1
            int end = -1;
            for (int index = openParen; index < sql.length(); index++) {
                // 当前读取的单个字符
                char ch = sql.charAt(index);
                if (ch == '\'') {
                    inQuote = !inQuote;
                }
                if (inQuote) {
                    continue;
                }
                if (ch == '(') {
                    depth++;
                } else if (ch == ')') {
                    depth--;
                    if (depth == 0) {
                        end = index + 1;
                        break;
                    }
                }
            }
            assertTrue(end > openParen, "子查询括号未闭合：" + marker);
            blocks.add(sql.substring(start, end));
            cursor = end;
        }
        return blocks;
    }

    /**
     * 判断期望列表是否作为连续子序列出现在实际绑定值列表中。
     *
     * 执行流程：步骤一 -> 遍历实际列表起点窗口 -> 步骤二 -> 窗口内逐项与期望列表相等时立即返回 true -> 全部窗口不匹配时返回 false。
     *
     * @param actual 实际绑定值列表
     * @param expected 期望连续出现的子序列
     * @return 存在连续匹配窗口时为 true
     */
    private static boolean containsSubsequence(List<Object> actual, List<Object> expected) {
        // 遍历可能的连续窗口起点
        for (int start = 0; start <= actual.size() - expected.size(); start++) {
            // 标记当前起点是否全部元素匹配
            boolean matched = true;
            for (int offset = 0; offset < expected.size(); offset++) {
                if (!expected.get(offset).equals(actual.get(start + offset))) {
                    matched = false;
                    break;
                }
            }
            if (matched) {
                return true;
            }
        }
        return false;
    }

    /**
     * 将 SQL 连续空白折叠为单个空格并去除首尾空白。
     *
     * 执行流程：步骤一 -> 正则替换连续空白为单空格 -> 步骤二 -> trim 首尾空白后返回。
     *
     * @param sql 原始 SQL 文本
     * @return 归一化后的单行 SQL
     */
    private static String normalize(String sql) {
        // 统一换行与缩进，避免 XML 缩进差异影响子串断言
        return sql.replaceAll("\\s+", " ").trim();
    }

    /**
     * 核对 Java 与 XML 的人员筛选、本人动态关联及客户链接 CAST 字符串比较均显式指定表列排序规则。
     *
     * 执行流程：步骤一 -> 生成 Java Filter 的同行条件 SQL 核对显式 COLLATE 片段与参数数 -> 步骤二 -> 读取三份生产 Mapper XML 原文
     * 确认新写法齐备且旧的无排序规则写法不存在，防止 JDBC 会话默认排序规则与列不同触发 1267 冲突。
     *
     * @throws IOException 类路径 XML 读取失败时抛出
     */
    @Test
    void peopleAndLinkCastsPinUtf8mb4AsCsCollation() throws Exception {
        // Java Filter.visiblePeopleCell 通过 correlatedConditions 暴露，SELF 范围仅绑定一个本人标识参数
        Filter javaPeople = new Filter("ext_901", List.of("17"), false, List.of(), null,
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of()));
        List<Object> javaArgs = new ArrayList<>();
        String javaSql = javaPeople.correlatedConditions(javaArgs);
        assertTrue(javaSql.contains("CAST(staff.id AS CHAR) COLLATE utf8mb4_0900_as_cs=peer.stored_value"), javaSql);
        assertFalse(javaSql.contains("CAST(staff.id AS CHAR)="), javaSql);
        assertEquals(1, javaArgs.size());

        // XML 原文契约检查：直接核对打包资源内容，不连接数据库
        String recordXml = resourceText("mapper/system/design/PageRecordDao.xml");
        assertTrue(recordXml.contains("pv.stored_value=CAST(#{scope.userId} AS CHAR) COLLATE utf8mb4_0900_as_cs"));
        assertTrue(recordXml.contains("CAST(staff.id AS CHAR) COLLATE utf8mb4_0900_as_cs=peer.stored_value"));
        assertFalse(recordXml.contains("CAST(staff.id AS CHAR)="));

        String itemXml = resourceText("mapper/business/product/item/ProductItemDao.xml");
        assertTrue(itemXml.contains("pv.stored_value=CAST(#{scope.userId} AS CHAR) COLLATE utf8mb4_0900_as_cs"));

        String customerXml = resourceText("mapper/business/customer/CustomerArchiveDao.xml");
        assertTrue(customerXml.contains("local_key = CAST(#{id} AS CHAR) COLLATE utf8mb4_0900_as_cs"));
    }

    /**
     * 读取测试类路径中的 UTF-8 资源全文，供 XML 静态契约断言使用。
     *
     * 执行流程：步骤一 -> 按类路径打开输入流 -> 步骤二 -> 按 UTF-8 解码全部字节并在 try-with-resources 中关闭流。
     *
     * @param name 类路径资源名
     * @return 解码后的 UTF-8 文本
     * @throws IOException 资源缺失或读取失败时抛出
     */
    private static String resourceText(String name) throws IOException {
        // 打开打包或测试输出目录中的资源流，try-with-resources 确保读取结束自动关闭
        try (var input = Resources.getResourceAsStream(name)) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
