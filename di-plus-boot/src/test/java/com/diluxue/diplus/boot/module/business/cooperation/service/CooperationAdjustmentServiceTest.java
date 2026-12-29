package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.basic.covenant.dao.BasicCovenantDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.*;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.*;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationAdjustmentDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.*;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAdjustmentService.*;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static java.math.BigDecimal.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 加工调整差量、工序和审批期间新增下游占用的回归测试。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class CooperationAdjustmentServiceTest {
    /** 模拟原单锁内的作用域读写。 */
    private final CooperationService orders = mock(CooperationService.class);
    /** 按单汇总实际转采购数量。 */
    private final CooperationDocumentDao documents = mock(CooperationDocumentDao.class);
    /** 观察审批是否真正更新原单行。 */
    private final CooperationLineDao lines = mock(CooperationLineDao.class);
    /** 申请状态和版本保护。 */
    private final CooperationAdjustmentDao adjustments = mock(CooperationAdjustmentDao.class);
    /** 已领、已收、通知等有效占用。 */
    private final CooperationAllocationDao allocations = mock(CooperationAllocationDao.class);
    /** 财务预付消耗。 */
    private final FinanceLineDao finance = mock(FinanceLineDao.class);
    /** 已经采购、领料及仓库范围逐项裁剪的可见进度。 */
    private final ProcessingService processing = mock(ProcessingService.class);
    /** 每次按列切换授权以覆盖无权分支。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 申请、审批提交共用同一实例。 */
    private final PageDesignService design = mock(PageDesignService.class);
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);
    private final FileService files = mock(FileService.class);
    private final BasicCurrencyService currencies = mock(BasicCurrencyService.class);
    private final CooperationAdjustmentService service = new CooperationAdjustmentService(orders, documents, lines,
            adjustments, allocations, finance, mock(BasicCovenantDao.class), mock(CooperationReferences.class),
            processing, mock(CooperationAudit.class), fields, ids, design, files, currencies);
    /** 已审原单的基准价格与版本。 */
    private final CooperationDocument doc = new CooperationDocument();

    /** 配置原单 -> 模拟每次重新从库中读行 -> 采用真实原单计价规则和乐观锁推进方式。 */
    @BeforeEach
    void setup() {
        // 为离线测试准备 MyBatis 字段目录。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), CooperationAdjustment.class);
        doc.id = 11L;
        doc.date = LocalDate.of(2026, 12, 28);
        doc.dueDate = doc.date.plusDays(2);
        doc.factoryId = 3L;
        doc.status = "APPROVED";
        doc.version = 4;
        doc.totalAmount = TEN;
        // 初始角色有完整原单授权，特定用例单独收回。
        when(orders.authorized(any(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(orders.read(any(), eq(11L), anyBoolean(), anyBoolean())).thenReturn(doc);
        when(orders.children(11L)).thenAnswer(invocation -> List.of(output()));
        // 首次审批前无已审记录，单据以当前版本为基准。
        when(adjustments.selectPage(any(Page.class), any())).thenReturn(new Page<>());
        when(adjustments.insert(any(CooperationAdjustment.class))).thenReturn(1);
        when(adjustments.updateById(any(CooperationAdjustment.class))).thenReturn(1);
        when(lines.updateById(any(CooperationLine.class))).thenReturn(1);
        // 整单复算由现有服务的真实方法完成。
        doAnswer(call -> {
            CooperationService.calculate(call.getArgument(0), call.getArgument(1), call.getArgument(2));
            return null;
        }).when(orders).verify(any(), any(), anyList(), eq("approve"));
        // 模拟乐观锁成功，版本必须同步到申请。
        doAnswer(call -> {
            doc.version++;
            return null;
        }).when(orders).persist(any(), same(doc), eq("APPROVED"));
    }

    /** 新建十件、单价一元的原单产出行 -> 每次重新读均独立于申请阶段的试算对象。 */
    private static CooperationLine output() {
        // 原单行主键供下游收货和状态校验复用。
        var row = new CooperationLine();
        row.id = 22L;
        row.lineType = "OUTPUT";
        row.styleId = 9L;
        row.quantity = TEN;
        row.price = ONE;
        // 原行有旧审计时间，不能带入本次更新。
        row.setUpdateTime(LocalDate.of(2026, 12, 28).atStartOfDay());
        return row;
    }

    /** 提供只调整数量的申请 -> 保留原行价与合同。 */
    private static CooperationAdjustmentDTO request(Long lineId, BigDecimal quantity) {
        return new CooperationAdjustmentDTO(11L, 4, "按实际排产", null, null, null,
                List.of(new CooperationAdjustmentDTO.Item(lineId, quantity, null, null)), null, null);
    }

    /** 提交差量 -> 取得真实持久化对象 -> 配置后续审批对同一申请的查询。 */
    private CooperationAdjustmentDTO.Decision submit() {
        // 原单不应在审批前被重计价。
        service.create(process, request(22L, ONE));
        assertEquals(TEN, doc.totalAmount);
        verifyNoInteractions(lines);
        // 申请主键由模拟生成器给出，原单版本应推进一次。
        var entry = ArgumentCaptor.forClass(CooperationAdjustment.class);
        verify(adjustments).insert(entry.capture());
        assertEquals(5, entry.getValue().documentVersion);
        when(adjustments.selectOne(any())).thenReturn(entry.getValue());
        return new CooperationAdjustmentDTO.Decision(doc.id, doc.version, entry.getValue().id);
    }

    /** 申请之后发生入库 -> 审批必须重读占用并失败 -> 仍可原样驳回。 */
    @Test
    void newReceiptBlocksApprovalButNotRejection() {
        // 先申请把十件缩减到一件，待审期间出现更高占用。
        var decision = submit();
        when(allocations.reserved(11L, null)).thenReturn(List.of(output()));
        try (var permission = mockStatic(CooperationService.class, CALLS_REAL_METHODS)) {
            // 独立审核授权不能越过占用校验。
            permission.when(() -> CooperationService.granted("cooperation:process:approveAdjustment")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.decide(process, decision, true));
        }
        // 驳回不必等待下游撤回，也不能写回原单价格或数量。
        service.decide(process, decision, false);
        verifyNoInteractions(lines);
        assertEquals(TEN, doc.totalAmount);
    }

    /** 申请后会话失效 -> 单头持久化拒绝 -> 不得提前发起明细或审批状态更新。 */
    @Test
    void verifySessionBeforeAnyApprovalWrite() {
        // 申请已提交，模拟审批等待锁期间授权过期。
        var decision = submit();
        doThrow(new IllegalStateException("会话已过期")).when(orders).persist(process, doc, "APPROVED");
        try (var permission = mockStatic(CooperationService.class, CALLS_REAL_METHODS)) {
            // 角色拥有审批动作不代表锁等待结束后会话仍然有效。
            permission.when(() -> CooperationService.granted("cooperation:process:approveAdjustment")).thenReturn(true);
            assertThrows(IllegalStateException.class, () -> service.decide(process, decision, true));
        }
        // 会话核对必须早于数据库明细和申请状态写入。
        verifyNoInteractions(lines);
        verify(adjustments, never()).updateById(any(CooperationAdjustment.class));
    }

    /** 提交后先验证审批人缺少原因查看权时拒绝 -> 恢复权限后应用并核验原行及金额。 */
    @Test
    void approvedDeltaRecalculatesOnlyTheOriginalLine() {
        // 数量和金额在申请阶段保持不变。
        var decision = submit();
        when(orders.authorized(process, "adjustmentReason")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.decide(process, decision, true));
        when(orders.authorized(process, "adjustmentReason")).thenReturn(true);
        try (var permission = mockStatic(CooperationService.class, CALLS_REAL_METHODS)) {
            // 通过后原行和单头金额一致，原单版本再次推进。
            permission.when(() -> CooperationService.granted("cooperation:process:approveAdjustment")).thenReturn(true);
            service.decide(process, decision, true);
        }
        verify(lines).updateById(argThat((CooperationLine changed) ->
                changed.id.equals(22L) && changed.quantity.compareTo(ONE) == 0 && changed.getUpdateTime() == null));
        assertEquals(0, doc.totalAmount.compareTo(ONE));
        assertEquals(6, doc.version);
        // 重复审批的请求携带旧版本，不能再次落账。
        assertThrows(BusinessException.class, () -> service.decide(process, decision, true));
    }

    /** 越权字段、跨单行、有效预付款及重复申请 -> 分别拒绝且不登记调整。 */
    @Test
    void fieldScopeAndFinancialLimitsAreIndependent() {
        // 模拟仅丢失修改权的操作员。
        when(fields.canEdit(process.resource, "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(process, request(22L, ONE)));
        when(fields.canEdit(process.resource, "quantity")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(process, request(99L, ONE)));
        // 预付占用十元，不能将应付总额缩减到一元。
        var paid = new FinanceLine();
        paid.amount = TEN;
        when(finance.allocations("PROCESS", List.of(11L), null)).thenReturn(List.of(paid));
        assertThrows(BusinessException.class, () -> service.create(process, request(22L, ONE)));
        when(adjustments.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(process, request(22L, new BigDecimal("20"))));
        verify(adjustments, never()).insert(any(CooperationAdjustment.class));
    }

    /** 加工用料占用 -> 分张采购与净领料共同扣减 -> 隐藏进度或存在额外草稿时不返回下游数量。 */
    @Test
    void purchasedMaterialsAreProtectedAndHiddenWithoutProgressAccess() {
        // 单行领料十米。
        var row = output();
        row.lineType = "BOM";
        when(orders.children(11L)).thenReturn(List.of(row));
        when(allocations.reserved(11L, null)).thenReturn(List.of(row));
        // 两张采购共十二米，与已领合计二十二米。
        var order = new OrderLineEntity();
        order.setProcessingLineId(22L);
        order.setQuantity(new BigDecimal("6"));
        when(documents.processingPurchases(List.of(22L), null)).thenReturn(List.of(order, order));
        // 进度缺权、只可见已过账领料时均不得从调整下限反推占用。
        assertTrue(service.history(material, 11L).limits().isEmpty());
        when(processing.visibleMinimum(11L)).thenReturn(Map.of(22L, TEN));
        assertTrue(service.history(material, 11L).limits().isEmpty());
        // 即使实际下限不可见，数量调整仍受完整的二十二米下限约束。
        assertThrows(BusinessException.class, () -> service.create(material, request(22L, new BigDecimal("21"))));
        when(processing.visibleMinimum(11L)).thenReturn(Map.of(22L, new BigDecimal("22.0000")));
        assertEquals(new BigDecimal("22"), service.history(material, 11L).limits().getFirst().minimum());
        when(orders.authorized(material, "available")).thenReturn(false);
        assertTrue(service.history(material, 11L).limits().isEmpty());
    }

    /** 外协收退和领退下限 -> 需要来源可见且完整覆盖所有部门的净占用。 */
    @Test
    void processLimitsRequireVisibleDownstreamSources() {
        // 即使拥有原单可用数查看权，缺失入库范围仍不能获知其他部门收货数。
        when(allocations.reserved(11L, null)).thenReturn(List.of(output()));
        assertTrue(service.history(process, 11L).limits().isEmpty());
        // 可见入库额与全部占用不符时不返回差额。
        when(processing.visibleProcessMinimum(anyList())).thenReturn(Map.of(22L, ONE));
        assertTrue(service.history(process, 11L).limits().isEmpty());
        // 只有覆盖全部有效占用才展示。
        when(processing.visibleProcessMinimum(anyList())).thenReturn(Map.of(22L, TEN));
        assertEquals(TEN, service.history(process, 11L).limits().getFirst().minimum());
    }

    /** 核对拆价合计和付款日期 -> 验证重复工序、金额不平、不同价改写已执行行均拒绝。 */
    @Test
    void accurateCraftPricesAndInstallmentSchedule() {
        // 八位小数精确相加。
        var crafts = List.of(new Craft("裁剪", new BigDecimal("0.12345678")),
                new Craft("缝制", new BigDecimal("0.87654322")));
        assertEquals(0, craftPrice(crafts, null).compareTo(ONE));
        assertThrows(BusinessException.class, () -> craftPrice(crafts, TEN));
        assertThrows(BusinessException.class, () -> craftPrice(List.of(new Craft("裁剪", ONE),
                new Craft(" 裁剪 ", ONE)), null));
        // 已执行量恰好等于目标时数量可调，价格和工序不得改变。
        validateLimit(new Line(1L, TEN, ONE, ONE, ONE, crafts), ONE, false);
        assertThrows(BusinessException.class, () -> validateLimit(new Line(1L, TEN, ONE, TEN, ONE, crafts), ONE, false));
        assertThrows(BusinessException.class, () -> validateLimit(new Line(1L, TEN, ONE, ONE, ONE, crafts), ONE, true));
        // 分期日必须真实、递增，合计不能少付。
        var first = new Installment("2027-01-01", ONE, "首款");
        var last = new Installment("2027-02-01", new BigDecimal("9"), "尾款");
        validatePayments(List.of(first, last), TEN);
        assertThrows(BusinessException.class, () -> validatePayments(List.of(last, first), TEN));
        assertThrows(BusinessException.class, () -> validatePayments(List.of(first), TEN));
        assertThrows(BusinessException.class, () -> validatePayments(List.of(new Installment("2027-02-29", TEN, null)), TEN));
    }

    /** 隐藏原单价格和金额 -> 真实历史序列化 -> 验证受限键及工序分期反推路径一并消失。 */
    @Test
    void restrictedPricesAndContractKeysAreNotSerialized() {
        // 预置审批通过的工序、分期和合同。
        var entry = new CooperationAdjustment();
        entry.status = "APPROVED";
        entry.reason = "改价";
        entry.adjustmentData = new CooperationAdjustmentBO("合同内容", List.of(new Installment("2027-01-01", TEN, "尾款")),
                List.of(new Line(22L, ONE, ONE, ONE, TEN, List.of(new Craft("缝制", TEN)))),
                ONE, ONE, ONE, TEN, Set.of("price"), List.of(), null, null);
        when(adjustments.selectList(any())).thenReturn(List.of(entry));
        // 保留工序名和日期，隐藏所有可用于推导原单价的金额列。
        for (var field : List.of("price", "totalAmount", "extraFee", "contractText", "adjustmentReason")) {
            when(orders.authorized(process, field)).thenReturn(false);
        }
        // 使用默认包含空键的序列化设置，受限字段必须由投影显式排除。
        var root = new ObjectMapper().valueToTree(service.history(process, doc.id));
        assertFalse(root.has("contractTemplate"));
        // 每个层级均应删除受限字段，同时保留其余可见字段。
        var history = root.path("history").get(0);
        assertFalse(history.has("contractText") || history.has("reason") || history.has("extraFee")
                || history.has("oldExtraFee") || history.has("oldTotalAmount") || history.has("totalAmount"));
        var line = history.path("lines").get(0);
        assertFalse(line.has("price") || line.has("oldPrice") || line.path("crafts").get(0).has("price"));
        assertEquals("缝制", line.path("crafts").get(0).path("name").asText());
        assertFalse(history.path("installments").get(0).has("amount"));
    }

    /**
     * 读取 Spring 事务属性 -> 模拟已审分期 -> 预览时复用关联锁定校验 -> 核对仅返回行键且不写申请。
     *
     * @throws NoSuchMethodException 工作簿入口签名发生变化
     */
    @Test
    void adjustmentPreviewAllowsLockingReadsWithoutPersistingChanges() throws NoSuchMethodException {
        // MySQL 拒绝在只读事务中执行加工厂关联校验所需的 SELECT FOR UPDATE。
        var method = CooperationAdjustmentService.class.getMethod("workbook",
                CooperationKind.class, Long.class, String.class, boolean.class);
        // 与业务代理使用同一事务属性解析器，防止只修改某个 DAO 而遗漏外围只读事务。
        var transaction = new AnnotationTransactionAttributeSource()
                .getTransactionAttribute(method, CooperationAdjustmentService.class);
        // 关联锁的生命周期必须由业务事务覆盖。
        assertNotNull(transaction);
        assertFalse(transaction.isReadOnly());

        // 采用与原单金额相等的已批准分期，提供真实的稳定行键。
        var previous = new CooperationAdjustment();
        previous.adjustmentData = new CooperationAdjustmentBO(null,
                List.of(new Installment("2027-01-01", TEN, "尾款", 71L, null)), List.of(),
                null, null, TEN, TEN, Set.of("installmentAmount"), List.of(), null, null);
        // 查询最新已批准申请时返回这一版分期。
        var page = new Page<CooperationAdjustment>();
        page.setRecords(List.of(previous));
        when(adjustments.selectPage(any(Page.class), any())).thenReturn(page);
        // 预览复用审批的整单试算和档案校验，工作簿只接收可定位的行键。
        var result = service.workbook(process, doc.id, "adjustmentTerms", true);
        verify(orders).verify(eq(process), same(doc), anyList(), eq("approve"));
        assertEquals(71L, result.adjustmentTerms.getFirst().id());
        assertNull(result.adjustmentTerms.getFirst().amount());
        // 预览不得推进原单版本、修改明细或发起新申请。
        assertEquals(4, doc.version);
        verify(orders, never()).persist(any(), any(), any());
        verifyNoInteractions(lines);
        verify(adjustments, never()).insert(any(CooperationAdjustment.class));
    }

    /** 动态工序按产出行核验身份，待审期间新增占用、失去列权时不允许批准，也不能提前发布。 */
    @Test
    void craftValuesAreIsolatedUntilFinalApproval() {
        var craft = new Craft("整烫", ONE, 9007199254740993L, null);
        var previous = new CooperationAdjustment();
        previous.adjustmentData = new CooperationAdjustmentBO(null, List.of(), List.of(), null, null, TEN, TEN,
                Set.of("price"), List.of(new Breakdown(22L, List.of(craft))), null, null);
        var page = new Page<CooperationAdjustment>();
        page.setRecords(List.of(previous));
        when(adjustments.selectPage(any(Page.class), any())).thenReturn(page);
        when(ids.nextLongId()).thenReturn(71L);
        var patch = Map.of("ext_112", List.of("按样衣复核"));
        var alien = new Craft("整烫", ONE, 88L, patch);
        assertThrows(BusinessException.class, () -> service.create(process, new CooperationAdjustmentDTO(
                11L, 4, "调整", null, null, null, List.of(new CooperationAdjustmentDTO.Item(22L, null, null, List.of(alien))), null, null)));
        // 仅回传已有动态值没有真实差量，不能产生待审申请。
        var same = new Craft("整烫", ONE, craft.id(), patch);
        assertThrows(BusinessException.class, () -> service.create(process, new CooperationAdjustmentDTO(
                11L, 4, "原值", null, null, null, List.of(new CooperationAdjustmentDTO.Item(22L, null, null, List.of(same))), null, null)));
        when(design.saveRowSnapshot(eq(process.resource), eq(11L), eq(71L), eq("adjustmentCrafts"), anyList(),
                eq(List.of(craft.id())), eq(List.of(craft.id())))).thenAnswer(call -> {
            List<Craft> rows = call.getArgument(4);
            assertEquals(patch, rows.getFirst().rowExtensions());
            return Set.of("ext_112");
        });
        var update = new Craft("整烫", ONE, craft.id(), patch);
        service.create(process, new CooperationAdjustmentDTO(11L, 4, "调整", null, null, null,
                List.of(new CooperationAdjustmentDTO.Item(22L, null, null, List.of(update))), null, null));
        var capture = ArgumentCaptor.forClass(CooperationAdjustment.class);
        verify(adjustments).insert(capture.capture());
        var entry = capture.getValue();
        var json = new JacksonTypeHandler(CooperationAdjustmentBO.class).toJson(entry.adjustmentData);
        assertFalse(json.contains("按样衣复核"));
        assertTrue(json.contains("\"9007199254740993\""));
        assertTrue(entry.adjustmentData.changedFields().contains("ext_112"));
        when(adjustments.selectOne(any())).thenReturn(entry);
        var decision = new CooperationAdjustmentDTO.Decision(11L, 5, 71L);
        try (var permission = mockStatic(CooperationService.class, CALLS_REAL_METHODS)) {
            permission.when(() -> CooperationService.granted("cooperation:process:approveAdjustment")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.decide(process, decision, true));
            when(design.snapshotVisible(process.resource, 71L, 11L, Set.of("ext_112"))).thenReturn(true);
            when(allocations.reserved(11L, null)).thenReturn(List.of(output()));
            assertThrows(BusinessException.class, () -> service.decide(process, decision, true));
            verify(design, never()).publishRowSnapshot(anyString(), anyLong(), anyLong(), anySet());
            when(allocations.reserved(11L, null)).thenReturn(List.of());
            service.decide(process, decision, true);
            verify(design).publishRowSnapshot(process.resource, 11L, 71L, Set.of("ext_112"));
        }
    }

    /** 按真实页面设计服务验证新增、修改、隐藏列继承与删除权限，申请不直接清空原单。 */
    @Test
    void pendingRowPatchesUseRealFieldPermissions() {
        var dao = mock(com.diluxue.diplus.boot.module.system.design.PageDesignDao.class);
        var designService = new PageDesignService(dao, fields, ids,
                mock(com.diluxue.diplus.boot.module.system.design.PageNotifications.class));
        var page = new com.diluxue.diplus.boot.module.system.design.PageDesignDao.Page(process.resource, 2, """
            {"fields":[{"code":"ext_1","name":"备注","kind":"TEXT","anchor":"rows.adjustmentTerms","active":true},
                       {"code":"ext_2","name":"历史","kind":"TEXT","anchor":"rows.adjustmentTerms","active":false}],"actions":[]}
            """);
        when(dao.current(process.resource)).thenReturn(page);
        when(fields.canView(eq(process.resource), anyString())).thenReturn(true);
        when(fields.canEdit(process.resource, "ext_1")).thenReturn(false);
        var term = new Installment("2027-02-01", TEN, null, 10L, Map.of("ext_1", List.of("第一期")));
        var saved = List.of(10L);
        var fresh = java.util.Collections.<Long>singletonList(null);
        assertThrows(BusinessException.class, () -> designService.saveRowSnapshot(process.resource, 11L, 71L,
                "adjustmentTerms", List.of(term), saved, saved));
        assertEquals(Set.of("ext_1"), designService.saveRowSnapshot(process.resource, 11L, 71L,
                "adjustmentTerms", List.of(term), fresh, saved));
        when(fields.canEdit(process.resource, "ext_1_new")).thenReturn(false);
        assertThrows(BusinessException.class, () -> designService.saveRowSnapshot(process.resource, 11L, 71L,
                "adjustmentTerms", List.of(term), fresh, saved));
        when(dao.detailCells(eq(process.resource), eq(11L), anyList())).thenReturn(List.of(
                new com.diluxue.diplus.boot.module.system.design.PageDesignDao.DetailCell(10L, "ext_2", 0, "未动")));
        assertThrows(BusinessException.class, () -> designService.saveRowSnapshot(process.resource, 11L, 71L,
                "adjustmentTerms", List.of(), List.of(), List.of()));
        term.rowExtensions().clear();
        assertTrue(designService.saveRowSnapshot(process.resource, 11L, 71L,
                "adjustmentTerms", List.of(term), saved, saved).isEmpty());
        verify(dao, never()).clearDetails(eq(process.resource), eq(11L), anyList());
        verify(dao).insertDetails(eq(process.resource), eq(71L), argThat(rows -> rows.getFirst().storedValue().equals("未动")), any());
    }

    /** 费用申请 -> 单头与明细不符、缺权及结算占用拒绝 -> 审批重新核对结算。 */
    @Test
    void feeApprovalRespectsBothLocksAndPermissions() {
        // 费用分拆后，原十元加工费加两笔附加费用。
        var fees = List.of(new Fee("包装", ONE, "纸箱", null, null), new Fee("运费", TEN, null, null, null));
        var input = new CooperationAdjustmentDTO(11L, 4, "拆费用", null, null, null, null, fees, null);
        when(ids.nextLongId()).thenReturn(71L, 72L, 73L, 74L, 75L, 76L, 77L, 78L, 79L, 80L);
        when(fields.canEdit(process.resource, "feeAmount")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(process, input));
        when(fields.canEdit(process.resource, "feeAmount")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(process,
                new CooperationAdjustmentDTO(11L, 4, "不符", null, TEN, null, null, fees, null)));
        when(adjustments.hasSettlement(11L)).thenReturn(true, false, true, false);
        assertThrows(BusinessException.class, () -> service.create(process, input));
        service.create(process, input);
        assertNull(doc.extraFee);
        var capture = ArgumentCaptor.forClass(CooperationAdjustment.class);
        verify(adjustments).insert(capture.capture());
        var entry = capture.getValue();
        assertEquals(new BigDecimal("11"), entry.adjustmentData.extraFee());
        assertEquals(2, entry.adjustmentData.fees().size());
        when(adjustments.selectOne(any())).thenReturn(entry);
        var decision = new CooperationAdjustmentDTO.Decision(11L, 5, entry.id);
        try (var permission = mockStatic(CooperationService.class, CALLS_REAL_METHODS)) {
            permission.when(() -> CooperationService.granted("cooperation:process:approveAdjustment")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.decide(process, decision, true));
            assertNull(doc.extraFee);
            service.decide(process, decision, true);
            assertEquals(0, doc.totalAmount.compareTo(new BigDecimal("21")));
        }
        verify(adjustments, times(4)).lockReceipts(11L);
    }

    /** 分期汇率由来源确定 -> 审批复算防止期间变化 -> 历史仅返回授权的换算列。 */
    @Test
    void foreignCurrencyIsFrozenAndRechecked() {
        // 本位币十元，档案汇率二，折合原币五。
        var currency = new BasicCurrencyEntity();
        currency.setId(5L);
        currency.setCode("USD");
        currency.setName("美元");
        currency.setExchangeRate(new BigDecimal("2.00"));
        when(currencies.listByIds(anyList())).thenReturn(List.of(currency));
        when(ids.nextLongId()).thenReturn(71L, 72L);
        var terms = List.of(new Installment("2027-01-01", TEN, null, null, null, 5L, null, null, null));
        var input = new CooperationAdjustmentDTO(11L, 4, "外币计划", null, null, terms, null, null, null);
        try (var permission = mockStatic(CooperationService.class, CALLS_REAL_METHODS)) {
            permission.when(() -> CooperationService.granted("cooperation:process:approveAdjustment")).thenReturn(true);
            permission.when(() -> CooperationService.granted("basic:currency:query")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.create(process, input));
            when(fields.canView(eq("basicCurrency"), anyString())).thenReturn(true);
            service.create(process, input);
            var capture = ArgumentCaptor.forClass(CooperationAdjustment.class);
            verify(adjustments).insert(capture.capture());
            var entry = capture.getValue();
            assertEquals(new BigDecimal("5.00000000"), entry.adjustmentData.installments().getFirst().foreignAmount());
            currency.setExchangeRate(TEN);
            when(adjustments.selectOne(any())).thenReturn(entry);
            var decision = new CooperationAdjustmentDTO.Decision(11L, 5, entry.id);
            assertThrows(BusinessException.class, () -> service.decide(process, decision, true));
            when(adjustments.selectList(any())).thenReturn(List.of(entry));
            when(fields.canView("basicCurrency", "exchangeRate")).thenReturn(false);
            var record = service.history(process, 11L).history().getFirst();
            assertFalse(record.canApprove());
            assertNull(record.installments().getFirst().foreignAmount());
            assertNull(record.installments().getFirst().rate());
        }
    }

    /** 跨单引用、重复主键及无上传人授权拒绝 -> 仅绑定本单授权附件 -> 隐藏时不返回。 */
    @Test
    void attachmentsCannotCrossDocumentScope() {
        var file = new FileVO();
        file.setId(801L);
        file.setBusinessId(999L);
        file.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        file.setFileKey("private/common/demo.pdf");
        file.setCreatorName("不可外发");
        when(files.getFileListByIds(anyList())).thenReturn(List.of(file));
        when(ids.nextLongId()).thenReturn(71L);
        var input = new CooperationAdjustmentDTO(11L, 4, "补合同", null, null, null, null, null, List.of(801L));
        try (var permission = mockStatic(CooperationService.class, CALLS_REAL_METHODS)) {
            permission.when(() -> CooperationService.granted("support:file:upload")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.create(process, input));
            permission.when(() -> CooperationService.granted("support:file:query")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.create(process, input));
            file.setBusinessId(11L);
            assertThrows(BusinessException.class, () -> service.create(process,
                    new CooperationAdjustmentDTO(11L, 4, "重复", null, null, null, null, null, List.of(801L, 801L))));
            service.create(process, input);
            var capture = ArgumentCaptor.forClass(CooperationAdjustment.class);
            verify(adjustments).insert(capture.capture());
            when(adjustments.selectList(any())).thenReturn(List.of(capture.getValue()));
            var result = service.history(process, 11L).history().getFirst().contractFiles();
            assertNull(result.getFirst().getCreatorName());
            assertEquals(801L, result.getFirst().getId());
            when(orders.authorized(process, "contractFiles")).thenReturn(false);
            assertNull(service.history(process, 11L).history().getFirst().contractFiles());
        }
    }

    /** 旧快照缺少新增键 -> 仍返回空集合并允许按原币种规则读取。 */
    @Test
    void legacyJsonRetainsBaseCurrency() {
        // 模拟早期没有币种与费用明细的申请。
        var handler = new JacksonTypeHandler(CooperationAdjustmentBO.class);
        var old = (CooperationAdjustmentBO) handler.parse("""
                {"installments":[{"date":"2027-01-01","amount":"10"}],"breakdowns":[],"changedFields":[],"lines":[]}
                """);
        assertTrue(old.contractFiles().isEmpty() && old.fees().isEmpty());
        assertNull(old.installments().getFirst().rate());
        assertEquals(TEN, old.installments().getFirst().amount());
    }

    /** 执行实际 JSON 类型处理器往返 -> 保留超出 JavaScript 安全范围的主键及十八位整数八位小数。 */
    @Test
    void storedAgreementKeepsExactDecimalAndKeys() {
        // 精度上界用于发现数据库 JSON 转浮点的隐患。
        var price = new BigDecimal("123456789012345678.12345678");
        // 完整合同包含分期、工序和调整行。
        var data = new CooperationAdjustmentBO("约定正文", List.of(new Installment("2027-01-01", price, "尾款")),
                List.of(new Line(Long.MAX_VALUE, ONE, ONE, TEN, price, List.of(new Craft("缝制", price)))),
                null, null, TEN, price, Set.of("price"), List.of(), null, null);
        // JSON 字段必须以定点字符串存储，且能无损还原具体类型。
        var handler = new JacksonTypeHandler(CooperationAdjustmentBO.class);
        var encoded = handler.toJson(data);
        assertTrue(encoded.contains("\"123456789012345678.12345678\""));
        assertEquals(data, handler.parse(encoded));
    }
}
