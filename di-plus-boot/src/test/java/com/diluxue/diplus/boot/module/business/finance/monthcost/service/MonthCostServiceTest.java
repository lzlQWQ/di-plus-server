package com.diluxue.diplus.boot.module.business.finance.monthcost.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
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
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockMonthService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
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
        body.setPrices(List.of(new Price(11L, new BigDecimal("3.1525"))));
    }

    @AfterEach
    void release() {
        RequestUtil.remove();
        TransactionSynchronizationManager.clearSynchronization();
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
            if (action == Action.ADJUST) body.setPrices(List.of(new Price(11L, new BigDecimal("7.01"))));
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
        body.setPrices(List.of(first, new Price(12L, BigDecimal.ZERO)));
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
                new BigDecimal("2.5000"), cost, true);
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
    }
}
