package com.diluxue.diplus.base.module.support.datachangelog;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.module.support.datachangelog.aop.ProductItemAuditAccess;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.impl.DataChangeLogServiceImpl;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证业务单据、月结和工作日历不能通过通用日志权限绕过原业务授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class DataChangeLogIsolationTest {
    /** 使用生产 Mapper 离线生成绑定后的 SQL，不创建数据源。 */
    private static final Configuration MAPPER = new Configuration();

    /**
     * 打开生产日志映射 -> 解析分页、导出和按目标查询语句。
     *
     * @throws IOException 无法读取生产映射时中止测试
     */
    @BeforeAll
    static void loadMapper() throws IOException {
        // 所有测试使用同一个生产资源，避免断言命中测试专用 SQL。
        String path = "mapper/support/DataChangeLogDao.xml";
        // 加载 XML 片段和映射，保留真实动态条件与参数绑定。
        try (var stream = Resources.getResourceAsStream(path)) {
            // 仅解析映射，不创建数据库连接。
            new XMLMapperBuilder(stream, MAPPER, path, MAPPER.getSqlFragments()).parse();
        }
    }

    /**
     * 不指定或显式指定业务类型 -> 分别生成分页和导出 SQL -> 核实对应占位符确实用于排除该类型。
     *
     * @param type 持久化的业务类型编码
     * @param binding 业务类型对应的服务端绑定名
     */
    @ParameterizedTest
    @CsvSource({"716,stockType", "717,financeType", "718,stockMonthType", "719,salesOrderType",
            "720,mpsOrderType", "721,noticeType", "722,stockMaterialMonthType",
            "724,orderTaskType", "725,finishedInspectionType", "728,materialPricingType", "730,qualityPlanType",
            "733,sampleType", "734,customerPriceType"})
    void genericQueriesExcludeDocumentLogs(int type, String binding) {
        // 使用相同的类型分别覆盖全量查询和定向筛选，确保排除条件不依赖用户输入。
        var query = new DataChangeLogQueryDTO();
        for (boolean filtered : List.of(false, true)) {
            // 显式查询不能抵消服务端排除条件。
            query.setBusinessType(filtered ? type : null);
            for (String method : List.of("queryPage", "queryExport")) {
                // 检查分页计数、取数与导出共用的实际绑定参数。
                var sql = MAPPER.getMappedStatement(DataChangeLogDao.class.getName() + "." + method)
                        .getBoundSql(Map.of("query", query, "scopes", Map.of(), "canQueryLocation", false));
                // 既验证参数值，也核对其在 SQL 条件中的位置，避免其他类型的排除条件造成误判。
                assertEquals(type, sql.getAdditionalParameter(binding));
                // 按参数顺序定位当前类型的问号占位符。
                int index = sql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList().indexOf(binding);
                // 绑定值必须实际参与 SQL，不能只声明未使用。
                assertTrue(index >= 0);
                // 检查该类型用于排除而非包含。
                assertTrue(sql.getSql().split("\\?")[index].stripTrailing().endsWith("AND business_type !="));
            }
        }
    }

    /** 验证所有新增独立业务均不进入通用分页及导出，原单投影不带快照。 */
    @Test
    void registeredDocumentHistoriesStayPrivate() {
        // 检查本轮不同来源的代表类型，避免误删目录造成空集通过。
        var codes=DataChangeLogBusinessTypeEnum.DOCUMENT_HISTORY_TYPES;
        assertTrue(codes.contains(DataChangeLogBusinessTypeEnum.QUALITY_PHYSICAL_VALUE));
        assertTrue(codes.contains(DataChangeLogBusinessTypeEnum.MATERIAL_CATEGORY_VALUE));
        assertTrue(DataChangeLogQueryDTO.excludedBasicTypes().containsAll(codes));
        // 各单据只能按类型和已授权的原单主键读取操作、时间。
        for (var type:DataChangeLogBusinessTypeEnum.values()) {
            if (codes.contains(type.getValue())) historyProjectsOnlyActionAndTime(type);
        }
    }

    /** 依次只授予一项或同时授予两项权限 -> 验证工作日历日志仅在两项俱全时可见。 */
    @Test
    void calendarHistoryNeedsBothGrants() {
        // 工作日历共享数据，不代表所有用户都有权看变更。
        var required = List.of("basic:workday:query", "basic:workday:changeLog");
        try {
            // 覆盖只有日历查看权、只有历史权及双权限三种身份。
            for (var grants : List.of(List.of(required.get(0)), List.of(required.get(1)), required)) {
                // 模拟独立登录账号，替换当前线程缓存的权限。
                var permission = new UserPermission();
                // 仅开放当前测试组合的菜单项。
                permission.setPermissionList(grants);
                // 复用实际日志查询的权限入口。
                RequestUtil.setPermissionSource(() -> permission);
                // 任意一项缺失，日志分页与详情均应排除工作日历。
                assertEquals(!grants.containsAll(required),
                        DataChangeLogQueryDTO.excludedBasicTypes().contains(DataChangeLogBusinessTypeEnum.WORKDAY_VALUE));
            }
        } finally {
            // 清除线程绑定的账号，避免影响后续测试。
            RequestUtil.remove();
        }
    }

    /** 当前款类、原归属和历史阶段同时参与分页、导出、详情及敏感表头检索。 */
    @Test
    void productScopeRestrictsHistoryBeforeCountingFilteringAndSorting() {
        // 同时覆盖摘要、人员、排序及按款号过滤。
        var query = new DataChangeLogQueryDTO();
        query.setTargetDataId(11L);
        query.setKeywords("正式款");
        query.setOperatorUserName("历史人员");
        var header = new PageParam.HeaderFilter();
        header.setField("requestId");
        header.setValue("记录");
        query.setHeaderFilters(List.of(header));
        var order = new PageParam.HeaderSort();
        order.setField("changeSummary");
        order.setAsc(true);
        query.setHeaderSort(order);
        // 全公司范围也必须有独立款类权限。
        int type = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE;
        for (var stage : ResolvedDataScope.ProductStage.values()) {
            var scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()).withProductStage(stage);
            String condition = switch (stage) {
                case FORMAL -> "p.design_flag = 0";
                case DESIGN -> "p.design_flag = 1";
                case BOTH -> "p.design_flag IN (0, 1)";
                default -> "AND 1 = 0";
            };
            for (String method : List.of("queryPage", "queryExport", "itemAccess")) {
                // 使用真实映射，保留每个入口的参数形态。
                var args = Map.of("query", query, "scopes", Map.of(type, scope), "scope", scope,
                        "id", 7L, "canQueryLocation", false);
                String sql = MAPPER.getMappedStatement(DataChangeLogDao.class.getName() + "." + method)
                        .getBoundSql(args).getSql().replaceAll("\\s+", " ");
                assertTrue(sql.contains("p.owner_set_id IS NULL") && sql.contains("p.deleted = 0"), sql);
                assertTrue(sql.contains(condition), sql);
                if (stage == ResolvedDataScope.ProductStage.DESIGN || stage == ResolvedDataScope.ProductStage.FORMAL) {
                    assertTrue(sql.contains("JSON_VALID(before_data)") && sql.contains("JSON_VALID(after_data)"), sql);
                    assertTrue(sql.contains(stage == ResolvedDataScope.ProductStage.DESIGN ? "'true'" : "'false'"), sql);
                    if (!"itemAccess".equals(method)) {
                        assertTrue(sql.contains("THEN change_summary END ASC"), sql);
                        assertTrue(sql.indexOf("JSON_VALID(before_data)", sql.indexOf("target_data_id = ?"))
                                < sql.indexOf("INSTR(change_summary"), sql);
                        assertTrue(sql.indexOf("JSON_VALID(before_data)", sql.indexOf("INSTR(change_summary")) > 0, sql);
                    }
                }
            }
        }
        // 按原单读取的 DAO 没有款号范围，不能作为通用日志的旁路。
        query.setBusinessType(type);
        var history = MAPPER.getMappedStatement(DataChangeLogDao.class.getName() + ".queryByTarget")
                .getBoundSql(Map.of("query", query));
        assertEquals(type, history.getAdditionalParameter("itemType"));
        assertTrue(history.getSql().contains("business_type NOT IN (?, ?, ?)"));
    }

    /** 撤权后整条日志不可见，历史无法证实同阶段时，普通详情、原文和下载均只保留通用操作和时间。 */
    @Test
    void productRawDetailAndExportCannotRevealPreviousStage() {
        // 同一条历史记录含足以识别上一阶段的各类信息。
        var original = new DataChangeLogEntity();
        original.setId(7L);
        original.setBusinessType(DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE);
        original.setTargetDataId(11L);
        original.setTargetDataName("另一阶段的编码");
        original.setBeforeData("旧资料");
        original.setAfterData("新资料");
        original.setOperation("转款");
        original.setChangeSummary("变更字段 9 个");
        original.setOperatorUserName("历史操作人");
        original.setRequestId("old-request");
        original.setUrl("/old-route");
        original.setOccurTime(java.time.LocalDateTime.of(2026, 12, 20, 10, 30));
        // 生产服务复用相同的当前范围，分别模拟不可见和仅保留时间的结果。
        var logs = mock(DataChangeLogDao.class);
        var audit = mock(ProductItemAuditAccess.class);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.FORMAL);
        when(audit.readScope()).thenReturn(scope);
        when(logs.selectById(7L)).thenReturn(original);
        var service = new DataChangeLogServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", logs);
        ReflectionTestUtils.setField(service, "productItemAudit", audit);
        assertEquals(UserErrorCode.DATA_NOT_EXIST, assertThrows(BusinessException.class,
                () -> service.queryDetail(7L, true)).getErrorCode());
        when(logs.itemAccess(7L, scope)).thenReturn(1);
        for (boolean raw : List.of(false, true)) {
            var result = service.queryDetail(7L, raw);
            assertEquals(original.getOccurTime(), result.getOccurTime());
            assertEquals("款号资料变更", result.getOperation());
            assertEquals("款号资料变更", result.getChangeSummary());
            assertNull(result.getBeforeData());
            assertNull(result.getAfterData());
            assertNull(result.getTargetDataName());
            assertNull(result.getOperatorUserName());
            assertNull(result.getRequestId());
            assertNull(result.getUrl());
        }
        // 列表和导出同用清洗，投影标记缺失也不能回退为全量查看。
        var full = new DataChangeLogVO();
        full.setBusinessType(original.getBusinessType());
        full.setOperation("转款");
        full.setChangeSummary("旧摘要");
        full.setOperatorUserName("历史操作人");
        List<DataChangeLogVO> safe = ReflectionTestUtils.invokeMethod(service, "sanitizeList", List.of(full));
        assertEquals("款号资料变更", safe.getFirst().getChangeSummary());
        assertNull(safe.getFirst().getOperatorUserName());
        org.mockito.Mockito.verify(audit, org.mockito.Mockito.never()).filter(org.mockito.Mockito.any());
        when(logs.itemAccess(7L, scope)).thenReturn(2);
        service.queryDetail(7L, true);
        org.mockito.Mockito.verify(audit).filter(org.mockito.Mockito.any());
    }

    /**
     * 模拟存在的隔离日志 -> 分别请求普通详情和原始快照 -> 一律与不存在返回相同错误。
     *
     * @param type 只能通过原业务入口查看的类型
     */
    @ParameterizedTest
    @EnumSource(value = DataChangeLogBusinessTypeEnum.class, names = {"STOCK", "FINANCE", "STOCK_MONTH",
            "SALES_ORDER", "MPS_ORDER", "NOTICE", "STOCK_MATERIAL_MONTH",
            "ORDER_TASK", "FINISHED_INSPECTION", "MATERIAL_PRICING", "QUALITY_PLAN", "SAMPLE", "PRODUCT_CUSTOMER_PRICE"})
    void genericDetailsHideDocumentLogs(DataChangeLogBusinessTypeEnum type) {
        // 模拟真实记录，避免将查询不到数据误当作业务隔离成功。
        var row = new DataChangeLogEntity();
        // 类型来自持久化日志而非用户筛选条件。
        row.setBusinessType(type.getValue());
        // 按主键直接读取该记录以覆盖猜测日志 ID 的场景。
        var logs = mock(DataChangeLogDao.class);
        // 普通请求和快照请求都命中同一行。
        when(logs.selectById(7L)).thenReturn(row);
        // 使用实际详情权限判断，仅替换持久层。
        var service = new DataChangeLogServiceImpl();
        // 模拟 MyBatis-Plus 的 Mapper 注入。
        ReflectionTestUtils.setField(service, "baseMapper", logs);
        for (boolean raw : List.of(false, true)) {
            // 具备原始快照查看权也不能绕过原单权限。
            var error = assertThrows(BusinessException.class, () -> service.queryDetail(7L, raw));
            // 不暴露该日志是否存在。
            assertEquals(UserErrorCode.DATA_NOT_EXIST, error.getErrorCode());
        }
    }

    /**
     * 指定已授权业务类型和目标 -> 核实摘要只取操作及时间，并同时限定类型和记录主键。
     *
     * @param type 已由对应业务服务复核来源与字段权限的类型
     */
    @ParameterizedTest
    @EnumSource(value = DataChangeLogBusinessTypeEnum.class, names = {"STOCK", "FINANCE", "STOCK_MONTH",
            "SALES_ORDER", "MPS_ORDER", "NOTICE", "STOCK_MATERIAL_MONTH",
            "ORDER_TASK", "FINISHED_INSPECTION", "MATERIAL_PRICING", "QUALITY_PLAN", "SAMPLE", "PRODUCT_CUSTOMER_PRICE"})
    void historyProjectsOnlyActionAndTime(DataChangeLogBusinessTypeEnum type) {
        // 同一个目标键在不同业务中可能重复，必须同时匹配类型。
        var query = new DataChangeLogQueryDTO();
        // 模拟业务层按已授权记录设置两个可信条件。
        query.setBusinessType(type.getValue());
        query.setTargetDataId(11L);
        // 仅允许两列，禁止读取人员、摘要原文、快照或字段差异。
        var sql = MAPPER.getMappedStatement(DataChangeLogDao.class.getName() + ".queryByTarget")
                .getBoundSql(Map.of("query", query));
        // 归一化换行和缩进，保留 SQL 实际列及筛选顺序。
        String statement = sql.getSql().replaceAll("\\s+", " ").trim();
        // 仅允许当前历史视图的列。
        assertTrue(statement.startsWith("SELECT occur_time, operation FROM data_change_log WHERE deleted = 0"));
        // 主键和业务类型条件不能二选一。
        assertTrue(statement.contains("AND business_type = ? AND target_data_id = ?"));
        // 校验两个参数分别取自服务端传入的业务类型和目标键。
        assertEquals(List.of("query.businessType", "query.targetDataId"),
                sql.getParameterMappings().stream().map(ParameterMapping::getProperty)
                        .filter(key -> key.startsWith("query.")).toList());
    }
}
