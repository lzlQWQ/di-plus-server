package com.diluxue.diplus.boot.module.business.stock.transport.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.stock.transport.dao.TransportDao;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.dto.TransportUpdateDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.Transport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.stock.transport.controller.admin.TransportController;
import com.diluxue.diplus.boot.module.business.stock.transport.dao.TransportLineDao;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.TransportLine;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService.Kind;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService.State;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import cn.dev33.satoken.annotation.SaCheckPermission;
import java.math.BigDecimal;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 装运业务不调用仓库及外部设备的定向回归。
 * @author DiPlus
 * @since 2026/12/29
 */
class TransportServiceTest {
    /**
     * 组装已绑定的表头字段和值 -> 供分页请求验证显示值与权限。
     * @param field 单头页面列
     * @param text 显示文本
     * @return 与管理端查询参数相同的表头条件
     */
    private PageParam.HeaderFilter filter(String field, String text) {
        // 业务列标识和输入值分别绑定，用户文本不能成为 SQL 列。
        var filter = new PageParam.HeaderFilter();
        // 按管理端字段和文本原样构造条件。
        filter.setField(field);
        filter.setValue(text);
        return filter;
    }

    /** 组合查询区、动态条件和表头 -> 在 DAO 执行前核对真实 MP 片段及绑定值 -> 验证返回总数和字段裁剪。 */
    @Test
    void transportHeadersApplyBeforeCountAndPaging() {
        // 在内存中初始化列映射，保留真实的 Lambda、授权分组和查询顺序。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-page"), Transport.class);
        // 使用真实数据范围包装器，仓库和本人、部门范围分别收敛。
        var resolver = mock(DataScopeResolver.class);
        // 用户可见本人或部门 23 的任务，其中带仓库的任务只能来自仓库 41。
        when(resolver.resolve(DataScopeTypeEnum.STOCK_TRANSPORT)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(23L)));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(41L)));
        // 动态字段解析结果代表当前用户可检索的文本列，后续条件构造使用正式实现。
        var design = mock(PageDesignService.class);
        // 保留原筛选协议，不将扩展条件改成表头条件。
        var extension = "{\"ext_10003\":[\"冬装\"]}";
        // 验证动态条件在组合查排后仍使用绑定参数且进入分页查询。
        when(design.filters("stockTransport", extension)).thenReturn(List.of(new PageDesignService.Filter("ext_10003", List.of("冬装"), true)));
        when(design.<Transport>restrict(any(), eq("stockTransport"), eq(extension))).thenCallRealMethod();
        // 授予可见表头查询权，保留对备注的裁剪。
        var fields = mock(FieldAccess.class);
        // 既有单头投影与表头校验使用同一授权对象。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("stockTransport", "remark")).thenReturn(false);
        // 只替代数据库执行，捕获分页对象和最终 SQL 条件。
        var documents = mock(TransportDao.class);
        // 检查服务调用的正是当前页，并模拟全量查询命中 11 条、第二页 1 条。
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 分页信息直接来自请求，不允许先查第一页再过滤。
            Page<Transport> page = call.getArgument(0);
            // 取最后送入 DAO 的业务及权限条件，不能用筛选前的局部片段代替。
            LambdaQueryWrapper<Transport> wrapper = call.getArgument(1);
            // 标准化空格以核对 SQL 的条件和排序优先级。
            var sql = wrapper.getSqlSegment().replaceAll("\\s+", " ");
            // 核对页码、条数和原编号、类型、状态过滤。
            assertEquals(2L, page.getCurrent());
            assertEquals(10L, page.getSize());
            assertTrue(sql.contains("number LIKE") && sql.contains("kind =") && sql.contains("status ="), sql);
            // 查询按中文显示内容处理两个枚举，柜号仍使用静态属性映射。
            assertTrue(sql.contains("CASE kind") && sql.contains("THEN '预装柜'") && sql.contains("reference LIKE"), sql);
            assertTrue(sql.contains("support_page_value") && sql.contains("warehouse_id IS NULL OR warehouse_id IN"), sql);
            assertTrue(sql.contains("create_by =") && sql.contains("OR department_id IN"), sql);
            // 首选中文状态顺序，其次是原创建时间和稳定主键。
            assertTrue(sql.contains("ORDER BY CASE status") && sql.contains("THEN '已派工'"), sql);
            assertTrue(sql.replace(" ", "").endsWith("ENDASC,create_timeDESC,idDESC"), sql);
            // 用户输入只在绑定值中出现，通配符按字面匹配，部门和仓库条件不得丢失。
            var values = wrapper.getParamNameValuePairs().values();
            // 核对所有层次的同时命中条件。
            assertTrue(values.containsAll(List.of("%TY%", "CABINET", "DRAFT", "%装柜%", "%A\\%\\_B%", "冬装", 7L, 23L, 41L)), sql);
            assertFalse(sql.contains("A%_B") || sql.contains("冬装"));
            // 使用超出前端安全整数的主键，确认保留分页返回契约。
            var row = new Transport();
            // 模拟数据库行同时含可见编号和受限备注。
            row.setId(9007199254740993L);
            row.setNumber("TY002");
            row.setRemark("不可见");
            // 一页只返回当前页记录，total 独立保留全量命中数。
            page.setTotal(11);
            page.setRecords(List.of(row));
            return page;
        });
        // 从同一服务入口应用固定字段、仓库范围和动态筛选。
        var service = new TransportService(documents, null, fields, new DataScopeOperations(resolver), resolver, design,
                null, null, null, null, null, null, null, null, null);
        // 查询区使用原业务代码，中文表头和字面特殊字符另行提交。
        var input = new TransportUpdateDTO.Query();
        // 保留第二页和原生业务条件。
        input.setPageNum(2L);
        input.setPageSize(10L);
        input.setNumber("TY");
        input.setKind("CABINET");
        input.setStatus("DRAFT");
        input.setExtensionFilter(extension);
        input.setHeaderFilters(List.of(filter("kind", "装柜"), filter("reference", "A%_B")));
        // 使用另一枚举列排序，验证查询和排序可分别选择字段。
        var sort = new PageParam.HeaderSort();
        // 排序依据为中文状态名。
        sort.setField("status");
        sort.setAsc(true);
        input.setHeaderSort(sort);
        // 只替代身份提供者，保持 PageUtil 和数据范围实际执行。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(FieldAccess.class)) {
            // 字段、菜单及仓库授权在当前线程生效。
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            current.when(FieldAccess::current).thenReturn(fields);
            // 调用真实分页服务并检查总数和逐行字段裁剪。
            var result = service.page(input);
            // 受限备注不在返回键中，主键仍按字符串输出。
            assertEquals(11L, result.total());
            assertEquals(1, result.list().size());
            assertEquals("9007199254740993", result.list().getFirst().fields().get("id"));
            assertFalse(result.list().getFirst().fields().containsKey("remark"));
        }
    }

    /** 仅传原查询区参数 -> 保留默认排序 -> 失去仓库查看权时仍按创建人和空仓库共同收窄结果。 */
    @Test
    void legacyTransportQueryKeepsOrderAndWarehouseRestrictions() {
        // 旧应用不传表头参数，查询区仍使用任务代码。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-legacy"), Transport.class);
        // 范围本身允许全部仓库，但基础资料菜单不可查，不能扩大到有仓库的记录。
        var resolver = mock(DataScopeResolver.class);
        // 仅本人范围与仓库基础资料查看权分别处理。
        when(resolver.resolve(DataScopeTypeEnum.STOCK_TRANSPORT))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
        // 用户保留原任务类型查询权。
        var fields = mock(FieldAccess.class);
        // 原类型代码的授权与字段显示相同。
        when(fields.canView("stockTransport", "kind")).thenReturn(true);
        // 核验无表头调用最终发送的 SQL 和范围。
        var documents = mock(TransportDao.class);
        // 模拟没有命中记录的页，不执行外部查询。
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 真实生成的条件同时覆盖查询区、授权和稳定排序。
            LambdaQueryWrapper<Transport> wrapper = call.getArgument(1);
            // 忽略 SQL 空白，不依赖参数序号。
            var sql = wrapper.getSqlSegment().replaceAll("\\s+", "");
            // 全部仓库范围不能代替缺失的菜单查看权。
            assertTrue(sql.contains("kind=") && sql.contains("warehouse_idISNULL") && sql.contains("create_by="), sql);
            assertTrue(sql.endsWith("ORDERBYcreate_timeDESC,idDESC") && !sql.contains("CASE"), sql);
            assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of("DISPATCH", 7L)));
            return call.getArgument(0);
        });
        // 原应用沿用分页服务，未传扩展条件。
        var service = new TransportService(documents, null, fields, new DataScopeOperations(resolver), resolver,
                mock(PageDesignService.class), null, null, null, null, null, null, null, null, null);
        // 保留旧请求的三个参数。
        var input = new TransportUpdateDTO.Query();
        // 派工申请不要求仓库。
        input.setPageNum(1L);
        input.setPageSize(10L);
        input.setKind("DISPATCH");
        // 授予装运查询，不授予基础仓库查看。
        try (var auth = mockStatic(StpAdminUtil.class)) {
            // 验证空集合不改变列表总数的返回格式。
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            assertEquals(0L, service.page(input).total());
            verify(documents).selectPage(any(Page.class), any());
        }
    }

    /** 分别提交无权字段、非单头字段、重复列和越权排序 -> 拒绝执行任何分页或总数查询。 */
    @Test
    void rejectsHiddenUnknownAndRepeatedTransportHeaders() {
        // 提供合法分页数据，使失败原因仅来自表头校验。
        var input = new TransportUpdateDTO.Query();
        // 分页与普通查询保持一致。
        input.setPageNum(1L);
        input.setPageSize(10L);
        // 仅有编号查看权，未知列与隐藏列均不可用。
        var fields = mock(FieldAccess.class);
        // 编号合法，但相同编号条件不可重复提交。
        when(fields.canView("stockTransport", "number")).thenReturn(true);
        // 数据访问替身用于断言拒绝时没有越权计数。
        var documents = mock(TransportDao.class);
        // 表头应在读取仓库及实际计数之前被拦截。
        var service = new TransportService(documents, null, fields, null, null, mock(PageDesignService.class),
                null, null, null, null, null, null, null, null, null);
        // 对授权操作和字段权限分别取值。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(FieldAccess.class)) {
            // 授予页面查询权，不能由此推导全部字段可见。
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            current.when(FieldAccess::current).thenReturn(fields);
            // 依次核对不可见备注、非表头仓库、扩展字段和重复编号。
            for (var filters : List.of(List.of(filter("remark", "A")), List.of(filter("warehouseId", "41")),
                    List.of(filter("ext_10003", "A")), List.of(filter("number", "A"), filter("number", "B")))) {
                // 每次只测试一组非法条件，不能降级成无条件查询。
                input.setHeaderFilters(filters);
                assertThrows(BusinessException.class, () -> service.page(input));
            }
            // 只传排序也必须通过同样的字段授权检查。
            var sort = new PageParam.HeaderSort();
            // 清空前次条件以免掩盖排序权限错误。
            input.setHeaderFilters(null);
            sort.setField("remark");
            sort.setAsc(false);
            input.setHeaderSort(sort);
            assertThrows(BusinessException.class, () -> service.page(input));
            // 越权查询不允许读取记录或总数。
            verifyNoInteractions(documents);
        }
    }

    /** 原单逆向后仅允许已作废单据读取原有行，其他状态和写入仍须通过有效来源校验。 */
    @Test
    void voidHistoryUsesOnlyItsOwnStoredSources() {
        var packing = mock(PackingService.class);
        var stock = mock(StockService.class);
        var service = new TransportService(null, null, null, null, null, null, stock, null, null,
                null, packing, null, null, null, null);
        var doc = new Transport();
        doc.setId(7L);
        doc.setStatus("VOID");
        doc.setKind("PLAN");
        var row = source("ALLOCATE", 9L);
        row.setTransportId(doc.getId());
        when(stock.transportHistoryLabel(StockKind.allocate, 9L)).thenReturn("PH1");
        when(stock.transportHistoryLabel(StockKind.sale, 9L)).thenReturn("XS1");
        when(packing.transportHistoryLabel(9L)).thenReturn("ZX1");
        assertEquals("PH1", ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        row.setSourceType("SALE");
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        doc.setKind("CABINET");
        assertEquals("XS1", ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        row.setSourceType("PACKING");
        assertEquals("ZX1", ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        row.setTransportId(6L);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        verify(packing).transportHistoryLabel(9L);
        row.setTransportId(doc.getId());
        row.setSourceType("SALE");
        ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, true);
        verify(stock).transportSources(StockKind.sale, null, 9L, true);
        doc.setStatus("DRAFT");
        ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false);
        verify(stock).transportSources(StockKind.sale, null, 9L, false);
        verify(stock).transportHistoryLabel(StockKind.sale, 9L);
    }

    /** 柜单占量复核只需要计划与来源两条读路径。 */
    private TransportService cabinet(TransportLineDao lines, PackingService packing) {
        return new TransportService(null, lines, null, null, null, null, null, null, null, null,
                packing, null, null, null, null);
    }

    /** 组装一条实际装柜量，两个来源的单据键不相同。 */
    private TransportLine source(String type, long id) {
        var row = new TransportLine();
        row.setSourceType(type);
        row.setSourceId(id);
        row.setQuantity(BigDecimal.ONE);
        return row;
    }

    /** 同柜同时提交原销售和装箱两种来源，应在读取其他柜单前拒绝。 */
    @Test
    void duplicateSalesAndPackingWithinOneCabinet() {
        var lines = mock(TransportLineDao.class);
        var packing = mock(PackingService.class);
        when(packing.transportLinks(Set.of(20L), Set.of(10L))).thenReturn(Map.of(10L, 20L));
        var service = cabinet(lines, packing);
        var rows = List.of(source("SALE", 10), source("PACKING", 20));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyBundles", rows));
        verifyNoInteractions(lines);
    }

    /** 两柜分别取另一种来源应互斥，原柜作废或草稿移除旧行后才能换来源。 */
    @Test
    void alternateCabinetSourceRequiresReleasedReservation() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "cabinet"), TransportLine.class);
        var packing = mock(PackingService.class);
        when(packing.transportLinks(Set.of(20L), Set.of())).thenReturn(Map.of(10L, 20L));
        when(packing.transportLinks(Set.of(), Set.of(10L))).thenReturn(Map.of(10L, 20L));
        for (boolean sale : List.of(true, false)) {
            var lines = mock(TransportLineDao.class);
            var service = cabinet(lines, packing);
            var rows = List.of(sale ? source("SALE", 10) : source("PACKING", 20));
            when(lines.exists(any())).thenAnswer(call -> {
                LambdaQueryWrapper<TransportLine> query = call.getArgument(0);
                var sql = query.getSqlSegment();
                assertTrue(sql.contains("deleted = 0 AND status <> 'VOID'"));
                assertTrue(sql.contains("source_type") && sql.contains("source_id"));
                var values = query.getParamNameValuePairs().values();
                assertTrue(values.contains(sale ? "PACKING" : "SALE"));
                assertTrue(values.contains(sale ? 20L : 10L));
                return true;
            }).thenReturn(false);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyBundles", rows));
            ReflectionTestUtils.invokeMethod(service, "verifyBundles", rows);
            verify(lines, times(2)).exists(any());
        }
    }

    /** 逻辑删除后重加必须按同单、同源、同版本恢复，禁止覆盖历史创建信息。 */
    @Test
    void restoreDeletedSourceOnly() throws Exception {
        var config = new Configuration();
        var path = "/mapper/business/stock/transport/TransportLineDao.xml";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement(TransportLineDao.class.getName() + ".restore");
        var sql = statement.getBoundSql(java.util.Map.of("row", new TransportLine())).getSql();
        for (var key : java.util.List.of("transport_id", "source_type", "source_id", "version")) {
            assertTrue(sql.contains("AND " + key + " = ?"));
        }
        assertTrue(sql.contains("AND deleted = 1"));
        assertTrue(sql.contains("version = version + 1"));
        assertFalse(sql.contains("create_by"));
        assertFalse(sql.contains("create_time"));
    }

    /** 同一行逐箱取整 -> 检查尾箱、非法容量、分数和超限。 */
    @Test
    void wholePiecesOnly() {
        assertEquals(3, TransportService.boxes(new BigDecimal("21.000000"), 10));
        assertEquals(2, TransportService.boxes(BigDecimal.TEN, 5));
        assertNull(TransportService.boxes(new BigDecimal("0.5"), null));
        assertThrows(BusinessException.class, () -> TransportService.boxes(BigDecimal.ONE, 0));
        assertThrows(BusinessException.class, () -> TransportService.boxes(new BigDecimal("1.00001"), 10));
        assertThrows(BusinessException.class, () -> TransportService.boxes(new BigDecimal("3000000000"), 1));
    }

    /** 任务来源互斥 -> 提交、派工、完结及逆向只能逐级进行。 */
    @Test
    void dispatchRequiresApprovalAndAssignment() {
        assertEquals(State.SUBMITTED, TransportService.next(Kind.DISPATCH, State.DRAFT, "submit"));
        assertEquals(State.APPROVED, TransportService.next(Kind.DISPATCH, State.SUBMITTED, "approve"));
        assertEquals(State.ASSIGNED, TransportService.next(Kind.DISPATCH, State.APPROVED, "dispatch"));
        assertEquals(State.FINISHED, TransportService.next(Kind.DISPATCH, State.ASSIGNED, "finish"));
        assertEquals(State.ASSIGNED, TransportService.next(Kind.DISPATCH, State.FINISHED, "reopen"));
        assertEquals(State.APPROVED, TransportService.next(Kind.DISPATCH, State.ASSIGNED, "recall"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.DISPATCH, State.APPROVED, "finish"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.CABINET, State.APPROVED, "dispatch"));
    }

    /** 转单后不能重复转或直接撤审 -> 先撤转再撤审。 */
    @Test
    void receiptConversionCannotReplay() {
        assertEquals(State.CONVERTED, TransportService.next(Kind.INBOUND, State.APPROVED, "convert"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.INBOUND, State.CONVERTED, "convert"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.INBOUND, State.CONVERTED, "unapprove"));
        assertEquals(State.APPROVED, TransportService.next(Kind.INBOUND, State.CONVERTED, "cancelConversion"));
        assertEquals(State.SUBMITTED, TransportService.next(Kind.INBOUND, State.APPROVED, "unapprove"));
        assertEquals(State.DRAFT, TransportService.next(Kind.INBOUND, State.SUBMITTED, "withdraw"));
        assertEquals(State.VOID, TransportService.next(Kind.INBOUND, State.DRAFT, "void"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.AIR, State.VOID, "submit"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.BOOKING, State.APPROVED, "convert"));
    }

    /** 数量精度及标识长度在绑定前保持文本 -> 按白名单转换。 */
    @Test
    void numbersRemainExact() {
        assertEquals(9007199254740993L, TransportService.parse("sourceId", "9007199254740993"));
        assertEquals(new BigDecimal("123456789123.000001"), TransportService.parse("quantity", "123456789123.000001"));
        assertThrows(BusinessException.class, () -> TransportService.parse("quantity", "1.1234567"));
        assertThrows(BusinessException.class, () -> TransportService.parse("sourceId", "0"));
        assertThrows(BusinessException.class, () -> TransportService.parse("kind", "PURCHASE"));
        assertThrows(BusinessException.class, () -> TransportService.parse("date", "2026-02-29"));
    }

    /** 反射核查所有入口受查询授权保护 -> 任何写入必须具有独立权限及防重复提交。 */
    @Test
    void controllerDoesNotInheritWriteFromQuery() {
        for (var method : TransportController.class.getDeclaredMethods()) {
            var permissions = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permissions, method.getName());
            assertTrue(Arrays.asList(permissions.value()).contains("stock:transport:query"));
            if (method.isAnnotationPresent(GetMapping.class)) continue;
            assertTrue(permissions.value().length >= 2);
            assertTrue(method.isAnnotationPresent(RepeatSubmit.class));
        }
    }
}
