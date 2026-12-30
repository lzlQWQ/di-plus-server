package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.OutsideController.Query;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.OutsideDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.OutsideDao.Pick;
import com.diluxue.diplus.boot.module.business.cooperation.dao.OutsideDao.Totals;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.OutsideEventEntity;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideExcelVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static java.math.BigDecimal.ZERO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 在外台账的来源范围、列授权、精确数量和不可变过账历史。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class OutsideServiceTest {
    /** 审核动作或来源越权时禁止进入流水写入与聚合。 */
    private final OutsideDao ledger = mock(OutsideDao.class);
    /** 逐项模拟查看权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 领料原仓范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 已核验的来源单及明细。 */
    private final CooperationDocumentDao documents = mock(CooperationDocumentDao.class);
    /** 关联字段和来源身份。 */
    private final CooperationReferences references = mock(CooperationReferences.class);
    private final CooperationAllocation allocation = mock(CooperationAllocation.class);
    /** 模拟领料单头的可读字段。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 生产用 Service，仅模拟本次用例应触达的边界。 */
    private final ReportNotes notes = mock(ReportNotes.class);
    /** 库存可见性独立于领料和加工单。 */
    private final CooperationStock stock = mock(CooperationStock.class);
    /** 模拟原仓、原物料对应的批次来源。 */
    private final SupplyDao supply = mock(SupplyDao.class);
    /** 使用正式的数据范围包装器，覆盖台账列表与流水下钻。 */
    private final OutsideService service = new OutsideService(ledger, documents, supply, references,
            allocation, stock, resolver, new DataScopeOperations(resolver), fields, design, notes);

    /** 开通查询入口 -> 每个负例单独撤销其来源权限。 */
    @BeforeEach
    void login() {
        // 操作权限对照实际系统管理员，字段由用例自行裁剪。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
    }

    /** 用例结束 -> 清除当前线程的请求身份。 */
    @AfterEach
    void logout() {
        // 下一个测试不能借用本测试的权限。
        RequestUtil.remove();
    }

    /** 固定领出一百米 -> 退五米、耗七十五米、损耗五米 -> 仅扣减待办量中的可用部分。 */
    @Test
    void postedAndPendingRemainSeparate() {
        // 在外十五米，另有六米待办，不会再次扣减实存。
        var totals = new Totals(1L, new BigDecimal("100.00000000"), BigDecimal.valueOf(5),
                BigDecimal.valueOf(75), BigDecimal.valueOf(5), BigDecimal.valueOf(6));
        var row = new OutsideVO();
        assertTrue(service.quantities(row, totals, true));
        assertEquals("100", row.quantity);
        assertEquals("15", row.balance);
        assertEquals("6", row.reserved);
        assertEquals("9", row.available);
        // 损耗查看权撤销后，导出也不再含本列内容。
        when(fields.canView("cooperationOutside", "lossQuantity")).thenReturn(false);
        var limited = new OutsideVO();
        assertTrue(service.quantities(limited, totals, false));
        assertNull(new OutsideExcelVO(limited).lossQuantity);
    }

    /** 零余额可查看冲销历史 -> 隐藏零时排除 -> 极小正数仍参与分页。 */
    @Test
    void zeroAndTinyQuantitiesStayDistinct() {
        // 无净额记录按开关显示，正数保留小数。
        var empty = new Totals(1L, ZERO, ZERO, ZERO, ZERO, ZERO);
        assertFalse(service.quantities(new OutsideVO(), empty, true));
        assertTrue(service.quantities(new OutsideVO(), empty, false));
        var row = new OutsideVO();
        assertTrue(service.quantities(row, new Totals(1L, new BigDecimal("0.00000011"), ZERO, ZERO, ZERO, ZERO), true));
        assertEquals("0.00000011", row.available);
    }

    /** 保存实际过账数 -> 冲销留存原量 -> 修改后重过账使用新版本的数量。 */
    @Test
    void eachTransitionCapturesItsOwnQuantityAndLoss() {
        // 模拟同一行反复过账，后续修改不能污染早先的记录。
        when(ledger.insert(any(OutsideEventEntity.class))).thenReturn(1);
        var doc = new CooperationDocument();
        doc.id = 40L;
        doc.kind = consume.name();
        doc.version = 3;
        var row = new CooperationLine();
        row.id = 41L;
        row.documentId = 40L;
        row.sourceLineId = 30L;
        row.quantity = BigDecimal.TEN;
        row.lossQuantity = BigDecimal.ONE;
        service.record(consume, doc, List.of(row), "post");
        doc.version = 4;
        service.record(consume, doc, List.of(row), "reverse");
        doc.version = 7;
        row.quantity = BigDecimal.ONE;
        row.lossQuantity = null;
        service.record(consume, doc, List.of(row), "post");
        // 每次记录以原始业务版本组成独立防重键。
        var capture = ArgumentCaptor.forClass(OutsideEventEntity.class);
        verify(ledger, times(3)).insert(capture.capture());
        var history = capture.getAllValues();
        assertEquals(List.of(3, 4, 7), history.stream().map(OutsideEventEntity::getVersion).toList());
        assertEquals(List.of("post", "reverse", "post"), history.stream().map(OutsideEventEntity::getAction).toList());
        assertEquals(30L, history.getFirst().pickLineId);
        assertEquals(BigDecimal.TEN, history.getFirst().quantity);
        assertEquals(BigDecimal.ONE, history.get(1).lossQuantity);
        assertEquals(ZERO, history.getLast().lossQuantity);
    }

    /** 非过账、错行或重复入账 -> 不允许单据和台账部分成功。 */
    @Test
    void invalidActionsAndMissingWritesRaiseErrors() {
        // 错误阶段或来源越界不能产生流水。
        var doc = new CooperationDocument();
        doc.id = 1L;
        doc.kind = refund.name();
        var line = new CooperationLine();
        line.documentId = 2L;
        line.sourceLineId = 7L;
        assertThrows(BusinessException.class, () -> service.record(refund, doc, List.of(line), "approve"));
        assertThrows(BusinessException.class, () -> service.record(refund, doc, List.of(line), "post"));
        verifyNoInteractions(ledger);
        // 插入影响行数为零必须触发原流程事务回滚。
        line.documentId = doc.id;
        assertThrows(BusinessException.class, () -> service.record(refund, doc, List.of(line), "post"));
    }

    /** 有权看报表但原仓撤权 -> 列表、导出、流水均不取数。 */
    @Test
    void warehouseRemovalAlsoClosesEventDrilldown() {
        // 其他条件全部满足，唯独用户没有任何可见仓库。
        when(references.visible(any(), anyString())).thenReturn(true);
        when(allocation.visible(any(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
        var query = new Query(1, 20, null, null, null, null, false, null, null, null);
        assertEquals(0, service.page(query).total());
        assertTrue(service.export(query).rows().isEmpty());
        assertThrows(BusinessException.class, () -> service.events(7L, 1, 20));
        verifyNoInteractions(ledger, documents);
    }

    /** 越权静态条件及未指定资源的动态条件 -> 在访问业务表前拒绝。 */
    @Test
    void hiddenFiltersCannotProbeRecords() {
        // 无可见余额时禁止依据零值筛选探测。
        when(fields.canView("cooperationOutside", "balance")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.page(
                new Query(1, 20, null, null, null, null, true, null, null, null)));
        // 不得使用非领料资源或在混合台账执行动态过滤。
        assertThrows(BusinessException.class, () -> service.page(
                new Query(1, 20, null, null, null, "consume", false, null, null, null)));
        assertThrows(BusinessException.class, () -> service.page(
                new Query(1, 20, null, null, null, null, false, null, null, "{}")));
        assertThrows(BusinessException.class, () -> service.page(
                new Query(1, 20, null, null, null, null, false, null, null, null, null, null, "ext_7", true)));
        assertThrows(BusinessException.class, () -> service.export(
                new Query(1, 20, null, null, null, "fabricpick", false, null, null, null, null, null, "ext_7", null)));
        verifyNoInteractions(ledger, documents);
    }

    /** 同秒 501 行仅两行可读。第一页最后一条不可见时仍按原始末行前进，导出与分页保持一致。 */
    @Test
    void paginatesWithinEachScopeAndAdvancesByLastRawRow() throws Exception {
        // 注册真实实体映射，使用正式的部门、原仓及人员权限包装器生成 SQL。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "outside-scope-test");
        TableInfoHelper.initTableInfo(assistant, CooperationDocument.class);
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        when(resolver.resolve(any())).thenReturn(all);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(7L)));
        when(resolver.read(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 1L, List.of(8L)));
        when(resolver.resolve(fabricpick.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 1L, List.of(8L)));
        when(references.visible(any(), anyString())).thenReturn(true);
        when(allocation.visible(any(), anyString())).thenReturn(true);
        when(references.label(any(), anyString(), anyLong())).thenReturn("授权档案");
        when(allocation.label(any(), eq("sourceLineId"), eq(22L))).thenReturn("授权行");
        var parent = new CooperationDocument();
        parent.id = 5L;
        parent.factoryId = 11L;
        when(documents.selectList(any())).thenReturn(List.of(parent));
        var date = LocalDate.of(2026, 12, 28);
        var data = LongStream.range(0, 501).mapToObj(i -> new Pick(501 - i, i + 1, i == 0 || i == 500 ? 22L : 23L,
                4L, 6L, null, date.atStartOfDay(), fabricpick.name(), "张" + i, 5L, 7L, date)).toList();
        // 分段 SQL 不能包含全量头主键或偏移量，且必须在数据库同时限定领料类别和部门。
        var stmt = statement("picks");
        when(ledger.picks(any(), isNull(), isNull(), eq(500))).thenReturn(data.subList(0, 500));
        when(ledger.picks(any(), isNull(), eq(data.get(499)), eq(500))).thenAnswer(invocation -> {
            LambdaQueryWrapper<CooperationDocument> wrapper = invocation.getArgument(0);
            var sql = stmt.getBoundSql(Map.of("ew", wrapper, "cursor", data.get(499), "limit", 500)).getSql();
            assertTrue(sql.contains("warehouse_id IN") && sql.contains("kind =") && sql.contains("department_id IN"), sql);
            assertTrue(sql.contains("l.create_time < ?") && sql.contains("l.id < ?") && !sql.contains("OFFSET"), sql);
            return data.subList(500, 501);
        });
        when(ledger.totals(any())).thenAnswer(invocation -> {
            java.util.Collection<Long> ids = invocation.getArgument(0);
            assertEquals(1, ids.size());
            Long id = ids.iterator().next();
            return List.of(new Totals(id, id == 1L ? BigDecimal.valueOf(2) : BigDecimal.TEN, ZERO, ZERO, ZERO, ZERO));
        });
        var query = new Query(2, 1, null, null, null, null, false, null, null, null);
        var result = service.page(query);
        assertEquals(2, result.total());
        assertEquals("1", result.list().getFirst().id);
        assertEquals(List.of("张0", "张500"), service.export(query).rows().stream().map(row -> row.number).toList());
        verify(ledger, times(2)).picks(any(), isNull(), eq(data.get(499)), eq(500));
        // 第 501 条按数值应排在 10 之前，导出保留全量。单号列筛选仅最后一个分段命中。
        var sort = new PageParam.HeaderSort();
        sort.setField("available");
        sort.setAsc(true);
        var sorted = new Query(1, 1, null, null, null, null, false, null, null, null, null, sort, null, null);
        assertEquals("张500", service.page(sorted).list().getFirst().number);
        assertEquals(List.of("2", "10"), service.export(sorted).rows().stream().map(row -> row.available).toList());
        var term = new PageParam.HeaderFilter();
        term.setField("number");
        term.setValue("张500");
        var filtered = new Query(1, 1, null, null, null, null, false, null, null, null, List.of(term), sort, null, null);
        assertEquals(1, service.page(filtered).total());
        assertEquals("张500", service.export(filtered).rows().getFirst().number);
        // 动态值挂在单头，行号顺序和单号顺序相反，跨批全量排序后再分页。
        var field = new PageDesignService.Field("ext_7", "等级", PageDesignService.Kind.NUMBER, null,
                null, true, true, true, false, true);
        var column = new PageDesignService.Visible(field, false, false, List.of());
        when(design.schema(fabricpick.resource)).thenReturn(new PageDesignService.Schema(1, List.of(column), List.of(), null));
        doAnswer(call -> {
            List<CooperationDocument> heads = call.getArgument(1);
            heads.forEach(head -> head.extensions = Map.of("ext_7", List.of(head.id == 1L ? "10" : "2")));
            return null;
        }).when(design).fill(eq(fabricpick.resource), anyList());
        var dynamic = new Query(1, 1, null, null, null, fabricpick.name(), false, null, null, null, null, null, "ext_7", true);
        assertEquals("张500", service.page(dynamic).list().getFirst().number);
        assertEquals(List.of("张500", "张0"), service.export(dynamic).rows().stream().map(row -> row.number).toList());
        when(design.schema(fabricpick.resource)).thenReturn(new PageDesignService.Schema(2, List.of(), List.of(), null));
        assertThrows(BusinessException.class, () -> service.export(dynamic));
        when(fields.canView("cooperationOutside", "available")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.page(sorted));
        assertThrows(BusinessException.class, () -> service.export(filtered));
        // 无领料类型与单号授权时流水仍展示基本动作，不通过标题或技术键透露原单身份。
        when(fields.canView("cooperationOutside", "kind")).thenReturn(false);
        when(fields.canView("cooperationOutside", "number")).thenReturn(false);
        when(ledger.picks(any(), eq(501L), isNull(), eq(500))).thenReturn(data.subList(0, 1));
        when(ledger.history(501L)).thenReturn(List.of(new OutsideDao.Movement(55L, 1L, fabricpick.name(),
                "post", LocalDateTime.now(), BigDecimal.TEN, null, BigDecimal.TEN)));
        var event = service.events(501L, 1, 20).list().getFirst();
        assertEquals("领料过账", event.actionName);
        assertNull(event.number);
    }

    /** 准备唯一真实关联链。各主键取不同值，避免误用领料行、工单或流水号。 */
    private SupplyRecord referenceFixture() {
        // 装载生产环境相同的实体字段映射，用于工单和批次授权查询。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "outside-reference-test");
        TableInfoHelper.initTableInfo(assistant, CooperationDocument.class);
        TableInfoHelper.initTableInfo(assistant, SupplyRecord.class);
        // 此用例只改变字段授权和请求入口，数据范围统一可读。
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        when(resolver.resolve(any())).thenReturn(all);
        when(resolver.read(any())).thenReturn(all);
        when(references.visible(any(), anyString())).thenReturn(true);
        when(references.canSeeWarehouse(7L)).thenReturn(true);
        when(allocation.visible(any(), anyString())).thenReturn(true);
        when(references.label(any(), anyString(), anyLong())).thenReturn("档案原名");
        when(allocation.label(fabricpick, "sourceLineId", 22L)).thenReturn("工单明细");
        // 领料行、加工单和退料流水单分别授权。
        var origin = new CooperationDocument();
        origin.id = 5L;
        origin.kind = process.name();
        origin.number = "XP5";
        origin.factoryId = 11L;
        // 退料源单从同仓复核，不能使用领料行号或流水号。
        var movement = new CooperationDocument();
        movement.id = 31L;
        movement.kind = refund.name();
        movement.number = "RF31";
        movement.warehouseId = 7L;
        when(documents.selectList(any())).thenReturn(List.of(origin, movement));
        // 采购入库批次可在负例中切换为内部批次或错仓。
        var lot = new SupplyRecord();
        lot.id = lot.lotId = 4L;
        lot.warehouseId = 7L;
        lot.materialId = 6L;
        lot.kind = SupplyKind.Inbound.name();
        lot.batch = "批次原名";
        when(stock.visible(fabricpick)).thenReturn(true);
        when(supply.selectList(any())).thenReturn(List.of(lot));
        // 列表和流水共用同一领料行，退料事件来自独立的业务单。
        var date = LocalDate.of(2026, 12, 30);
        // 领料行号为 501，领料单号为 1。
        var row = new Pick(501L, 1L, 22L, 4L, 6L, null, date.atStartOfDay(), fabricpick.name(), "领料1", 5L, 7L, date);
        when(ledger.picks(any(), any(), isNull(), eq(500))).thenReturn(List.of(row));
        when(ledger.totals(any())).thenReturn(List.of(new Totals(501L, BigDecimal.TEN, ZERO, ZERO, ZERO, ZERO)));
        when(ledger.history(501L)).thenReturn(List.of(new OutsideDao.Movement(55L, 31L, refund.name(),
                "post", date.atStartOfDay(), BigDecimal.ONE.negate(), null, BigDecimal.TEN)));
        // 按管理端身份开始测试，各场景再分别切换。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        return lot;
    }

    /** 核对原单及档案键，内部批次、错仓和失去原字段权限时不得暴露引用。 */
    @Test
    void referencesRequireVisibleIdentityAndInboundLot() {
        // 读取单行台账，核对快照显示和专用主键各自保持原义。
        var lot = referenceFixture();
        // 使用无业务筛选的管理端第一页。
        var query = new Query(1, 20, null, null, null, null, false, null, null, null);
        var row = service.page(query).list().getFirst();
        assertEquals("501", row.id);
        assertEquals("1", row.documentId);
        assertEquals("5", row.sourceId);
        assertEquals("11", row.factoryId);
        assertEquals("7", row.warehouseId);
        assertEquals("6", row.materialId);
        assertEquals("4", row.inboundId);
        assertEquals("批次原名", row.batch);
        // 内部加工批次不冒充采购入库；换仓后批次也不再属于当行。
        lot.kind = SupplyRecord.PROCESSED_LOT;
        assertNull(service.page(query).list().getFirst().inboundId);
        lot.kind = SupplyKind.Inbound.name();
        lot.warehouseId = 8L;
        assertNull(service.page(query).list().getFirst().inboundId);
        lot.warehouseId = 7L;
        // 隐藏工单号、加工厂和物料后只保留独立获准的仓库。
        when(fields.canView("cooperationOutside", "sourceNumber")).thenReturn(false);
        when(fields.canView("cooperationOutside", "materialName")).thenReturn(false);
        when(fields.canView("cooperationOutside", "factoryName")).thenReturn(false);
        var limited = service.page(query).list().getFirst();
        assertNull(limited.sourceId);
        assertNull(limited.materialId);
        assertNull(limited.factoryId);
        assertNull(limited.inboundId);
        assertEquals("7", limited.warehouseId);
        // 类型隐藏后不附带任何新键。
        when(fields.canView("cooperationOutside", "kind")).thenReturn(false);
        assertNull(service.page(query).list().getFirst().warehouseId);
    }

    /** 流水原单要求动作和类型可见。外部调用及开放平台代办仅保留原有返回。 */
    @Test
    void movementKeysRequireAdminContextAndVisibleAction() {
        // 真实流水行和对应退料单主键不能混用。
        referenceFixture();
        var event = service.events(501L, 1, 20).list().getFirst();
        assertEquals("55", event.id);
        assertEquals("31", event.documentId);
        assertEquals(refund.name(), event.documentKind);
        // 动作不可见时，单号仍可独立显示。
        when(fields.canView("cooperationOutside", "actionName")).thenReturn(false);
        var hidden = service.events(501L, 1, 20).list().getFirst();
        assertEquals("RF31", hidden.number);
        assertNull(hidden.documentId);
        assertNull(hidden.documentKind);
        // 还原动作，仅改变调用方，确认对外响应不追加资料关联键。
        when(fields.canView("cooperationOutside", "actionName")).thenReturn(true);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        var query = new Query(1, 20, null, null, null, null, false, null, null, null);
        var open = service.page(query).list().getFirst();
        assertNull(open.sourceId);
        assertNull(open.factoryId);
        assertNull(open.materialId);
        assertNull(open.warehouseId);
        assertNull(open.inboundId);
        // 开放契约中不能出现空键占位，同时保留既有的领料单定位键和历史单号。
        var json = new ObjectMapper();
        var publicRow = json.valueToTree(open);
        assertEquals("1", publicRow.path("documentId").asText());
        assertFalse(publicRow.has("sourceId") || publicRow.has("factoryId") || publicRow.has("warehouseId")
                || publicRow.has("materialId") || publicRow.has("inboundId"));
        // 流水对外仍展示原来有权的单号，未追加技术引用及业务类别。
        var publicEvent = json.valueToTree(service.events(501L, 1, 20).list().getFirst());
        assertEquals("RF31", publicEvent.path("number").asText());
        assertFalse(publicEvent.has("documentId") || publicEvent.has("documentKind"));
        // 即便来自后台转发且管理员拥有权限，应用身份同样不提供新键。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setOpenAccount(88L);
        assertNull(service.page(query).list().getFirst().factoryId);
        assertNull(service.events(501L, 1, 20).list().getFirst().documentKind);
    }

    /** 登记输出及导出模型 -> 检查全部授权只读且不重复注册事件单号。 */
    @Test
    void ledgerCatalogIsReadOnly() {
        // 注册时会核验同一授权键映射的合法性。
        var access = new FieldAccess(List.of(), OutsideVO.class, OutsideVO.Event.class, OutsideExcelVO.class);
        assertEquals(21, access.catalog().size());
        assertTrue(access.catalog().stream().noneMatch(FieldAccess.Definition::editable));
    }

    /** 读取正式 XML -> 供空范围及 MySQL 只读验证复用。 */
    static MappedStatement statement(String name) throws Exception {
        // 直接执行项目映射，不复制业务聚合 SQL。
        var config = new Configuration();
        String file = "mapper/business/cooperation/OutsideDao.xml";
        try (var input = Resources.getResourceAsStream(file)) {
            new XMLMapperBuilder(input, config, file, config.getSqlFragments()).parse();
        }
        return config.getMappedStatement(OutsideDao.class.getName() + "." + name);
    }

    /** 空集合拒绝所有行 -> 单行查询使用绑定参数，不接受用户自定义列。 */
    @Test
    void emptySelectionNeverExpandsTheScope() throws Exception {
        // 候选主键为空时不能退化成全表。
        var query = statement("totals");
        assertTrue(query.getBoundSql(Map.of("ids", List.of())).getSql().contains("1 = 0"));
        assertEquals(2, query.getBoundSql(Map.of("ids", List.of(2L, 3L))).getParameterMappings().size());
    }
}
