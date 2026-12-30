package com.diluxue.diplus.boot.module.business.finance.monthcost.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.finance.monthcost.controller.admin.MonthCostController.*;
import com.diluxue.diplus.boot.module.business.finance.monthcost.dao.MonthCostDao;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.entity.MonthCostEntity;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.entity.MonthCostEntity.*;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostVO;
import com.diluxue.diplus.boot.module.business.finance.monthcost.service.MonthCostService.Action;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockMonthService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 仅使用模拟仓库、数量账簿、审计与持久化，不连接数据库。
 * @author DiPlus
 * @since 2026/12/29
 */
class MonthCostServiceTest {
    private final StockMonthService stock = mock(StockMonthService.class);
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final MonthCostDao dao = mock(MonthCostDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final ReportNotes notes = mock(ReportNotes.class);
    private final AuditEventPublisher publisher = mock(AuditEventPublisher.class);
    private final MonthCostService service = new MonthCostService(dao, stock, warehouses, mock(DataScopeOperations.class),
            resolver, fields, notes, mock(DataChangeLogDao.class), publisher);
    private final Adjustment body = new Adjustment();
    private final StockMonthVO.Page source = new StockMonthVO.Page();

    @BeforeEach
    void prepare() {
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(actor.getDepartmentId()).thenReturn(8L);
        when(resolver.resolve(DataScopeTypeEnum.FINANCE_MONTH_COST))
                .thenReturn(new ResolvedDataScope(Kind.ALL, 7L, List.of()));
        RequestUtil.setRequestUser(actor);
        TransactionSynchronizationManager.initSynchronization();
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(warehouses.lockByIds(List.of(1L))).thenReturn(List.of(new BasicWarehouseEntity()));
        when(dao.insert(any(MonthCostEntity.class))).thenReturn(1);
        var row = new StockMonthVO();
        row.id = "11";
        row.itemCode = "A";
        row.batch = "001";
        row.opening = BigDecimal.ZERO;
        row.inbound = new BigDecimal("2");
        row.outbound = BigDecimal.ZERO;
        row.closing = row.inbound;
        source.list = List.of(row);
        source.closed = true;
        source.canOperate = true;
        source.version = 3;
        when(stock.finishedForCost(1L, "2026-10")).thenReturn(source);
        body.setWarehouseId(1L);
        body.setBook("finished");
        body.setMonth("2026-10");
        body.setVersion(0);
        body.setStockVersion(3);
        body.setPrices(List.of(new Price(11L, new BigDecimal("3.1525"), null)));
    }

    @AfterEach
    void release() {
        RequestUtil.remove();
        TransactionSynchronizationManager.clearSynchronization();
    }

    /**
     * 执行流程：复用同仓同月条件 -> 切换数量账簿 -> 按管理端入口查询。
     * @param book 数量账簿
     * @return 成本盘点首屏条件
     */
    private Query referenceQuery(String book) {
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        // 不向财务查询传入任何货品键。
        var query = new Query();
        query.setWarehouseId(body.getWarehouseId());
        query.setMonth(body.getMonth());
        query.setBook(book);
        query.setPageNum(1L);
        query.setPageSize(20L);
        return query;
    }

    /** 同码批次核对实际款号和规格 -> 缺键不猜 -> 撤权时按来源与目标分别裁剪。 */
    @Test
    void finishedReferencesUseOnlyVerifiedKeysAndRespectBothFieldGrants() {
        // 真实款号与规格均超过前端安全整数，批次键和内部计价分组都不能替代它们。
        var query = referenceQuery("finished");
        var lot = source.list.getFirst();
        source.warehouseName = "成品仓";
        lot.costGroup = "99:件";
        lot.styleId = 9007199254740993123L;
        lot.skuId = "9007199254740993124";
        // 第二条同码批次缺少已核准款号，不应沿用第一行的关联。
        var other = new StockMonthVO();
        other.id = "12";
        other.itemCode = lot.itemCode;
        other.costGroup = lot.costGroup;
        other.skuId = lot.skuId;
        other.batch = "002";
        other.opening = lot.opening;
        other.inbound = lot.inbound;
        other.outbound = lot.outbound;
        other.closing = lot.closing;
        source.list = List.of(lot, other);
        // 整仓只调用一次数量账簿，原备注和计价继续用批次号。
        var rows = service.page(query).list;
        verify(stock).finishedForCost(1L, "2026-10");
        assertEquals("11", rows.getFirst().id);
        assertEquals("9007199254740993123", rows.getFirst().styleId);
        assertEquals("9007199254740993124", rows.getFirst().skuId);
        assertNull(rows.getFirst().materialId);
        assertNull(rows.getFirst().accessoryFlag);
        assertEquals("12", rows.getLast().id);
        assertNull(rows.getLast().styleId);
        assertNull(rows.getLast().skuId);
        when(fields.canView("stockMonth", "skuId")).thenReturn(false);
        var partial = service.page(query).list.getFirst();
        assertEquals("9007199254740993123", partial.styleId);
        assertNull(partial.skuId);
        when(fields.canView("financeMonthCost", "itemCode")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.page(query));
    }

    /** 核验管理端入口 -> 排除开放应用与不可见仓库 -> 导出和反序列化均不接受关联键。 */
    @Test
    void referencesAreReadOnlyAndExcludedFromNonAdminQueriesAndExports() throws Exception {
        // 让模拟库存始终返回键，单独验明财务端的限制。
        var query = referenceQuery("finished");
        var lot = source.list.getFirst();
        source.warehouseName = "成品仓";
        lot.styleId = 21L;
        lot.skuId = "22";
        RequestUtil.setOpenAccount(43L);
        var delegated = service.page(query).list.getFirst();
        assertNull(delegated.styleId);
        assertNull(delegated.skuId);
        RequestUtil.setOpenAccount(null);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertNull(service.page(query).list.getFirst().styleId);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        assertEquals(13, service.export(query).columns().size());
        source.warehouseName = " ";
        assertNull(service.page(query).list.getFirst().styleId);
        source.warehouseName = "成品仓";
        lot.itemCode = "";
        assertNull(service.page(query).list.getFirst().styleId);
        // 输出模型被用于回读时同样禁止写入四个只读键。
        var input = new ObjectMapper().readValue("""
                {"styleId":"21","skuId":"22","materialId":"23","accessoryFlag":true}
                """, MonthCostVO.class);
        assertNull(input.styleId);
        assertNull(input.skuId);
        assertNull(input.materialId);
        assertNull(input.accessoryFlag);
    }

    /** 面辅料类别和主键成对出现 -> 无分类、无类型或无授权均不得由批次补键。 */
    @Test
    void materialReferencesRequireVisibleCategoryAndExplicitTypeIncludingFabric() {
        // 同一物料键可能属于两种独立档案，面料的 false 值必须保留。
        var query = referenceQuery("material");
        var data = new StockMaterialMonthVO.Page();
        data.closed = true;
        data.warehouseName = "面辅料仓";
        var item = new StockMaterialMonthVO();
        item.id = "11";
        item.batch = "001";
        item.itemCode = "A";
        item.category = "面料";
        item.accessoryFlag = false;
        item.materialId = 9007199254740993123L;
        item.opening = item.outbound = BigDecimal.ZERO;
        item.inbound = item.closing = BigDecimal.ONE;
        data.list = List.of(item);
        when(stock.materialForCost(1L, "2026-10")).thenReturn(data);
        // 验证实际 JSON 的长主键、布尔值与空字段裁剪。
        var fabric = new ObjectMapper().valueToTree(service.page(query).list.getFirst());
        assertEquals("9007199254740993123", fabric.path("materialId").textValue());
        assertTrue(fabric.path("accessoryFlag").isBoolean());
        assertFalse(fabric.get("accessoryFlag").booleanValue());
        assertFalse(fabric.has("styleId"));
        assertFalse(fabric.has("skuId"));
        item.category = "辅料";
        item.accessoryFlag = true;
        assertEquals(Boolean.TRUE, service.page(query).list.getFirst().accessoryFlag);
        item.accessoryFlag = null;
        assertNull(service.page(query).list.getFirst().materialId);
        item.accessoryFlag = true;
        item.materialId = null;
        assertNull(service.page(query).list.getFirst().accessoryFlag);
        item.materialId = 23L;
        item.category = "";
        assertNull(service.page(query).list.getFirst().materialId);
        item.category = "辅料";
        when(fields.canView("stockMaterialMonth", "category")).thenReturn(false);
        var hidden = service.page(query).list.getFirst();
        assertNull(hidden.materialId);
        assertNull(hidden.accessoryFlag);
    }

    @Test
    void warehousePermissionDoesNotGrantTheRightToCreateAFinancialPeriod() {
        for (var scope : List.of(new ResolvedDataScope(Kind.NONE, 7L, List.of()),
                new ResolvedDataScope(Kind.DEPARTMENTS, 7L, List.of(9L)),
                new ResolvedDataScope(Kind.SELF, 7L, List.of(), 9L))) {
            when(resolver.resolve(DataScopeTypeEnum.FINANCE_MONTH_COST)).thenReturn(scope);
            assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
            var note = new Note();
            note.setBook(body.getBook());
            note.setMonth(body.getMonth());
            note.setWarehouseId(body.getWarehouseId());
            note.setStockVersion(body.getStockVersion());
            note.setVersion(0);
            note.setLotId(11L);
            note.setNoteVersion(0);
            assertThrows(BusinessException.class, () -> service.note(note));
        }
        verify(dao, never()).insert(any(MonthCostEntity.class));
        verifyNoInteractions(notes, publisher);
        assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());
    }

    @Test
    void approvedDepartmentAndOwnScopeCanCreateWithoutBorrowingAnotherDepartment() {
        for (var scope : List.of(new ResolvedDataScope(Kind.DEPARTMENTS, 7L, List.of(8L, 9L)),
                new ResolvedDataScope(Kind.SELF, 7L, List.of(), 8L),
                new ResolvedDataScope(Kind.SELF_OR_DEPARTMENTS, 7L, List.of(9L)))) {
            when(resolver.resolve(DataScopeTypeEnum.FINANCE_MONTH_COST)).thenReturn(scope);
            service.change(body, Action.ADJUST);
        }
        var entity = ArgumentCaptor.forClass(MonthCostEntity.class);
        verify(dao, times(3)).insert(entity.capture());
        assertTrue(entity.getAllValues().stream().allMatch(record -> record.departmentId.equals(8L)));
    }

    @Test
    void priceRoundsOnlyAfterMultiplicationAndAuditWaitsForCommit() {
        service.change(body, Action.ADJUST);
        var entity = ArgumentCaptor.forClass(MonthCostEntity.class);
        verify(dao).insert(entity.capture());
        var line = entity.getValue().valuation.current().getFirst();
        assertEquals(new BigDecimal("6.31"), line.amount());
        assertTrue(line.adjusted());
        verifyNoInteractions(publisher);
        assertEquals(1, TransactionSynchronizationManager.getSynchronizations().size());
    }

    @Test
    void approveCloseLockForceAndReclosePreserveTheFirstSnapshot() {
        var persisted = new AtomicReference<MonthCostEntity>();
        when(dao.insert(any(MonthCostEntity.class))).thenAnswer(call -> {
            MonthCostEntity row = call.getArgument(0);
            row.id = 42L;
            persisted.set(row);
            return 1;
        });
        when(dao.update(any(MonthCostEntity.class), any())).thenAnswer(call -> {
            MonthCostEntity row = call.getArgument(0);
            row.version++;
            persisted.set(row);
            return 1;
        });
        when(dao.selectOne(any())).thenAnswer(call -> persisted.get());
        service.change(body, Action.ADJUST);
        for (var action : List.of(Action.APPROVE, Action.CLOSE, Action.LOCK, Action.FORCE,
                Action.ADJUST, Action.APPROVE, Action.CLOSE)) {
            when(dao.exists(any())).thenReturn(true, false, false);
            body.setVersion(persisted.get().version);
            if (action == Action.ADJUST) body.setPrices(List.of(new Price(11L, new BigDecimal("7.01"), null)));
            service.change(body, action);
        }
        var state = persisted.get();
        assertEquals(Status.CLOSED, state.status);
        assertEquals(2, state.valuation.history().size());
        assertEquals(new BigDecimal("6.31"), state.valuation.history().getFirst().lines().getFirst().amount());
        assertEquals(new BigDecimal("14.02"), state.valuation.history().getLast().lines().getFirst().amount());
        assertEquals(8, TransactionSynchronizationManager.getSynchronizations().size());
    }

    @Test
    void missingPriceIsNotFreeAndDuplicateOrUnknownLotsAbortWholeBatch() {
        assertThrows(BusinessException.class, () -> service.change(body, Action.APPROVE));
        var first = body.getPrices().getFirst();
        body.setPrices(List.of(first, first));
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        body.setPrices(List.of(first, new Price(12L, BigDecimal.ZERO, null)));
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        verify(dao, never()).insert(any(MonthCostEntity.class));
        assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());
    }

    @Test
    void staleStockRevokedFieldsAndPartialWarehouseCannotWrite() {
        body.setStockVersion(1);
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        body.setStockVersion(3);
        source.canOperate = false;
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        source.canOperate = true;
        when(fields.canEdit("financeMonthCostCreate", "price")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        verify(dao, never()).insert(any(MonthCostEntity.class));
    }

    @Test
    void quantityReversalBlockedWhenAnyFinancialPeriodIsApproved() {
        when(dao.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requireOpen("material", 1L, "2026-10"));
        when(dao.exists(any())).thenReturn(false);
        service.requireOpen("material", 1L, "2026-10");
    }

    @Test
    void hiddenPriceRemovesDerivedAmountsFromPageAndExport() {
        when(fields.canView("financeMonthCost", "price")).thenReturn(false);
        var query = new Query();
        query.setWarehouseId(1L);
        query.setBook("finished");
        query.setMonth("2026-10");
        query.setPageNum(1L);
        query.setPageSize(20L);
        var page = service.page(query);
        assertNull(page.totalAmount);
        assertNull(page.list.getFirst().openingAmount);
        assertEquals(6, service.export(query).columns().size());
    }

    @Test
    void previousClosingIsCarriedAndFrozenPeriodRejectsChangedSource() {
        var prior = new MonthCostEntity();
        prior.status = Status.CLOSED;
        prior.version = 5;
        var quantity = BigDecimal.TEN;
        var cost = new BigDecimal("25.00");
        var line = new Line("11", BigDecimal.ZERO, quantity, BigDecimal.ZERO, quantity, BigDecimal.ZERO,
                new BigDecimal("2.5000"), cost, true, null);
        prior.valuation = new Valuation(List.of(line), List.of(new Snapshot(3, List.of(line))));
        var page = new MonthCostVO.Period();
        var row = new MonthCostVO();
        row.id = "11";
        row.opening = quantity;
        row.closing = new BigDecimal("3");
        page.list = List.of(row);
        MonthCostService.calculate(page, null, prior);
        assertEquals(cost, row.openingAmount);
        assertEquals(new BigDecimal("7.50"), row.amount);
        assertEquals(5, page.version);
        assertThrows(BusinessException.class, () -> MonthCostService.calculate(page, prior, null));
        assertEquals(cost, prior.valuation.history().getFirst().lines().getFirst().amount());
        // 上期封存后期初数量不一致时，不能将历史金额用作本期加权金额。
        row.opening = BigDecimal.ONE;
        MonthCostService.calculate(page, null, prior);
        assertNull(row.openingAmount);
        assertNull(row.price);
    }

    /** 单项补录只保存本期入库额 -> 验证不会视为手工单价或改写库存。 */
    @Test
    void receiptsAreIndependentOfTheEndingPrice() {
        // 明确零金额与未核定不同，不引用采购或销售单价。
        body.setPrices(List.of(new Price(11L, null, BigDecimal.ZERO)));
        when(fields.canEdit("financeMonthCostCreate", "price")).thenReturn(false);
        service.change(body, Action.ADJUST);
        // 抓取提交的财务期间，确认只写入核定值。
        var entity = ArgumentCaptor.forClass(MonthCostEntity.class);
        verify(dao).insert(entity.capture());
        var line = entity.getValue().valuation.current().getFirst();
        assertEquals(BigDecimal.ZERO, line.inboundAmount());
        assertNull(line.price());
        assertNull(line.amount());
        assertFalse(line.adjusted());
    }

    /** 复核空提交、无入库与权限 -> 无效金额不能落账。 */
    @Test
    void receiptRequiresPositiveMovementAndExplicitFieldPermission() {
        // 两项均空不是调价操作。
        body.setPrices(List.of(new Price(11L, null, null)));
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        // 缺少新增核定权时不能借单价权限写入。
        body.setPrices(List.of(new Price(11L, null, BigDecimal.TEN)));
        when(fields.canEdit("financeMonthCostCreate", "inboundAmount")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        // 零入库时即使有权也禁止保存。
        when(fields.canEdit("financeMonthCostCreate", "inboundAmount")).thenReturn(true);
        source.list.getFirst().inbound = BigDecimal.ZERO;
        assertThrows(BusinessException.class, () -> service.change(body, Action.ADJUST));
        verify(dao, never()).insert(any(MonthCostEntity.class));
    }

    /** 按实际批次构造封存记录 -> 通过完整页面服务验证同组加权、跨单位、分页和授权。 */
    @Test
    void historicalWeightUsesSealedAmountsAcrossPagesAndNeverCurrentPrice() {
        // 同货两批分别贡献封存期初 2 件 10 元、入库 1 件 13 元。另一单位不进入分母。
        var first = new Line("11", new BigDecimal("2"), BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.TEN, new BigDecimal("99.00"), new BigDecimal("99.00"), true, null);
        var second = new Line("12", BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE,
                BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE, true, new BigDecimal("13.00"));
        var anotherUnit = new Line("13", BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE,
                BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE, true, null);
        var lines = List.of(first, second, anotherUnit);
        // 数量账簿只投影已授权批次，展示编码相同不能跨单位。
        source.list = lines.stream().map(line -> {
            var row = new StockMonthVO();
            row.id = line.lotId();
            row.costGroup = line == anotherUnit ? "9:箱" : "9:件";
            row.itemCode = "A";
            row.batch = "001";
            row.opening = line.opening();
            row.inbound = line.inbound();
            row.outbound = line.outbound();
            row.closing = line.closing();
            return row;
        }).toList();
        // 模拟当月已结账，读取的金额来自封存 JSON。
        var state = new MonthCostEntity();
        state.status = Status.CLOSED;
        state.version = 1;
        state.valuation = new Valuation(lines, List.of(new Snapshot(3, lines)));
        when(dao.exists(any())).thenReturn(true, false, true, false, true, false, true, false, true, false);
        when(dao.selectOne(any())).thenReturn(state);
        // 首页面只展示一行，仍应使用第二页的入库成本。
        var query = new Query();
        query.setWarehouseId(1L);
        query.setBook("finished");
        query.setMonth("2026-10");
        query.setPageNum(1L);
        query.setPageSize(1L);
        var row = service.page(query).list.getFirst();
        assertEquals(new BigDecimal("7.6667"), row.weightedPrice);
        assertEquals(new BigDecimal("7.67"), row.weightedOutboundAmount);
        assertEquals(first.price(), row.price);
        // 新单位无历史核定金额，不能用月末价格补齐。
        query.setPageNum(3L);
        assertNull(service.page(query).list.getFirst().weightedPrice);
        query.setPageNum(1L);
        // 同组明细撤权后不能给出残缺均价。
        source.list = List.of(source.list.getFirst());
        assertNull(service.page(query).list.getFirst().weightedPrice);
        // 不授予入库金额时必须连同衍生字段和导出一起裁剪。
        when(fields.canView("financeMonthCost", "inboundAmount")).thenReturn(false);
        assertNull(service.page(query).list.getFirst().weightedPrice);
        assertEquals(10, service.export(query).columns().size());
    }

    /** 读取旧封存 JSON -> 核对金额缺失 -> 排除技术分组键的对外序列化。 */
    @Test
    void legacyCostsStayUnpricedAndGroupKeysNeverLeaveTheService() throws Exception {
        // 旧版本没有入库成本字段，不能将历史期末单价当入库金额。
        var mapper = new ObjectMapper();
        // 对外举例和回读均使用无损的字符串批次键。
        assertEquals("9007199254740993703", mapper.valueToTree(new Price(9007199254740993703L, null, BigDecimal.ZERO))
                .path("lotId").textValue());
        var legacy = mapper.readValue("""
                {"lotId":"11","opening":0,"inbound":2,"outbound":0,"closing":2,
                 "openingAmount":0,"price":3.1250,"amount":6.25,"adjusted":true}
                """, Line.class);
        assertNull(legacy.inboundAmount());
        // 受控的库存和财务模型都禁止透出用于分组的货品键。
        var row = new MonthCostVO();
        row.costGroup = "99:件";
        source.list.getFirst().costGroup = row.costGroup;
        assertFalse(mapper.valueToTree(row).has("costGroup"));
        assertFalse(mapper.valueToTree(source.list.getFirst()).has("costGroup"));
    }
}
