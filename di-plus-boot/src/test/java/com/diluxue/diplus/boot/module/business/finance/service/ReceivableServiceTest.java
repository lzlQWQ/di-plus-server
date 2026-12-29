package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.finance.controller.admin.ReceivableController;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.ReceivableUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.ReceivableVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import java.math.BigDecimal;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 财审、发票、待收和异常费用的业务边界。 */
class ReceivableServiceTest {
    /** 使用正式字段目录和数据范围包装器，确保候选条数限制不再触发 30005，且部门范围仍有效。 */
    @Test
    void advancePoolAppliesScopeBeforeCandidateLimit() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "pool"), SalesOrder.class);
        var fields = MvcConfig.fieldAccess();
        var resolver = mock(DataScopeResolver.class);
        var orders = mock(SalesOrderDao.class);
        var sales = new SalesService(null, orders, null, null, new DataScopeOperations(resolver), resolver,
                fields, null, null, null, null, null, null, null);
        var finance = new FinanceService(null, null, null, null, fields,
                null, null, null, null, null, null, null, null, null);
        var controller = new ReceivableController(new ReceivableService(finance, null, sales, fields, resolver, null),
                finance, null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(resolver.resolve(DataScopeTypeEnum.SALES_ORDER)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 12L, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 12L, List.of(4L)));
        var queries = new java.util.ArrayList<String>();
        when(orders.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<SalesOrder> order = call.getArgument(0);
            queries.add(order.getSqlSegment());
            return List.of();
        });
        try {
            RequestUtil.setRequestUser(user);
            assertTrue(controller.queryPool(null).getData().isEmpty());
            assertTrue(controller.queryPool("SO").getData().isEmpty());
            assertEquals(2, queries.size());
            assertTrue(queries.get(0).contains("finance_advance_pool"));
            assertTrue(queries.get(0).endsWith("LIMIT 100"));
            assertTrue(queries.get(1).contains("department_id"));
            assertTrue(queries.get(1).contains("LIKE"));
            assertTrue(queries.get(1).endsWith("LIMIT 100"));
        } finally {
            RequestUtil.remove();
        }
    }

    @Test
    void invoiceRequiresFinanceAndMustUnwindInOrder() {
        var doc = new FinanceDocument();
        doc.status = "APPROVED";
        assertThrows(BusinessException.class, () -> ReceivableService.apply(doc, "invoice", "001"));
        ReceivableService.apply(doc, "financeApprove", null);
        assertThrows(BusinessException.class, () -> ReceivableService.apply(doc, "financeApprove", null));
        ReceivableService.apply(doc, "invoice", " 001 ");
        assertEquals("001", doc.invoiceNo);
        ReceivableService.apply(doc, "invoiceApprove", null);
        assertThrows(BusinessException.class, () -> ReceivableService.apply(doc, "invoiceClear", null));
        assertThrows(BusinessException.class, () -> ReceivableService.apply(doc, "financeRevoke", null));
        ReceivableService.apply(doc, "invoiceRevoke", null);
        ReceivableService.apply(doc, "invoiceClear", null);
        ReceivableService.apply(doc, "financeRevoke", null);
        ReceivableService.apply(doc, "reject", null);
        assertEquals("DRAFT", doc.status);
        assertNull(doc.approveTime);
        assertNull(doc.invoiceNo);
        assertNull(doc.financeApproveTime);
        assertNull(doc.invoiceApproveTime);
    }

    @Test
    void noRejectAfterPostingOrApprovalOnVoidedDocument() {
        var doc = new FinanceDocument();
        doc.status = "POSTED";
        assertThrows(BusinessException.class, () -> ReceivableService.apply(doc, "reject", null));
        doc.status = "VOID";
        assertThrows(BusinessException.class, () -> ReceivableService.apply(doc, "financeApprove", null));
        assertTrue(FinanceKind.receipt.sourceTypes().contains("receivableexpense"));
        assertTrue(FinanceKind.advance.counterparts().contains(FinanceKind.receivableexpense));
        assertFalse(FinanceKind.payout.sourceTypes().contains("receivableexpense"));
    }

    @Test
    void duplicateOrStaleBatchDoesNotPersist() {
        var finance = mock(FinanceService.class);
        var service = new ReceivableService(finance, null, null, null, null, null);
        var kind = FinanceKind.receipt;
        var row = new FinanceUpdateDTO.Transition(9L, 2);
        var single = new ReceivableUpdateDTO(List.of(row), null);
        assertThrows(BusinessException.class, () -> service.review(kind, "financeApprove", single));
        when(finance.authorized(eq(kind), anyString())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.review(kind, "financeApprove", new ReceivableUpdateDTO(List.of(row, row), null)));
        verify(finance, never()).read(any(), anyLong(), anyBoolean(), anyBoolean());
        var doc = new FinanceDocument();
        doc.version = 3;
        when(finance.read(kind, 9L, true, false)).thenReturn(doc);
        assertThrows(BusinessException.class, () -> service.review(kind, "financeApprove", single));
        verify(finance, never()).persist(any(), any(), any());
    }

    @Test
    void advanceRequiresFreshQuotaAndKeepsOtherInstallmentsOnRelease() {
        var dao = mock(com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao.class);
        var scopes = mock(com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver.class);
        var sales = mock(SalesService.class);
        var service = new ReceivableService(null, dao, sales, null, scopes, null);
        var doc = new FinanceDocument();
        doc.id = 903L;
        doc.advanceSalesId = 107L;
        var state = new ReceivableVO.PoolState(107L, false, 2, 901L, 1, new BigDecimal("30.05"), "001");
        when(dao.poolStates(List.of(107L), null, null)).thenReturn(List.of(state));
        // 条件更新未命中时拒绝并发抢占，禁止改走首次插入。
        assertThrows(BusinessException.class, () -> service.claim(doc, false));
        verify(dao, never()).insertClaim(any(), any(), any(), any());
        when(dao.updateClaim(107L, 901L, 2, true, null, null)).thenReturn(1);
        service.claim(doc, true);
        verify(sales).lockAdvanceRelease(107L);
        verify(dao).updateClaim(107L, 901L, 2, true, null, null);
        when(dao.poolStates(List.of(107L), null, null)).thenReturn(List.of(
                new ReceivableVO.PoolState(107L, false, 3, null, 0, BigDecimal.ZERO, null)));
        when(dao.updateClaim(107L, null, 3, true, null, null)).thenReturn(1);
        service.claim(doc, true);
        verify(dao).updateClaim(107L, null, 3, true, null, null);
    }

    /** 结案后可释放任一期，不能再生成或编辑预收。最后一期才清除占用标记。 */
    @Test
    void closedSalesOrderAllowsReleaseOnly() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "release"), SalesOrder.class);
        var resolver = mock(DataScopeResolver.class);
        var orders = mock(SalesOrderDao.class);
        var sales = new SalesService(null, orders, null, null, new DataScopeOperations(resolver), resolver,
                MvcConfig.fieldAccess(), null, null, null, null, null, null, null);
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(12L);
        when(user.getAdministratorFlag()).thenReturn(true);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 12L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.SALES_ORDER)).thenReturn(scope);
        var order = new SalesOrder();
        order.status = "CLOSED";
        when(orders.selectOne(any())).thenAnswer(call -> {
            LambdaQueryWrapper<SalesOrder> query = call.getArgument(0);
            assertTrue(query.getSqlSegment().contains("create_by"));
            assertTrue(query.getSqlSegment().endsWith("FOR UPDATE"));
            return order;
        });
        var dao = mock(com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao.class);
        var service = new ReceivableService(null, dao, sales, null, resolver, null);
        var doc = new FinanceDocument();
        doc.id = 903L;
        doc.advanceSalesId = 107L;
        when(dao.poolStates(List.of(107L), null, null)).thenReturn(
                List.of(new ReceivableVO.PoolState(107L, false, 2, 901L, 1, BigDecimal.TEN, "001")),
                List.of(new ReceivableVO.PoolState(107L, false, 3, null, 0, BigDecimal.ZERO, null)));
        when(dao.updateClaim(107L, 901L, 2, true, 12L, scope)).thenReturn(1);
        when(dao.updateClaim(107L, null, 3, true, 12L, scope)).thenReturn(1);
        try {
            RequestUtil.setRequestUser(user);
            assertThrows(BusinessException.class, () -> sales.lockApproved(107L, null));
            service.claim(doc, true);
            verify(dao).updateClaim(107L, 901L, 2, true, 12L, scope);
            doc.id = 901L;
            service.claim(doc, true);
            verify(dao).updateClaim(107L, null, 3, true, 12L, scope);
            order.status = "DRAFT";
            assertThrows(BusinessException.class, () -> service.claim(doc, true));
            verify(dao, times(2)).poolStates(List.of(107L), null, null);
        } finally {
            RequestUtil.remove();
        }
    }

    @Test
    void updateClaimLimitsClosedOrdersToAuthorizedVersionedRelease() throws Exception {
        var config = new MybatisConfiguration();
        String path = "mapper/business/finance/FinanceDocumentDao.xml";
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream);
            new org.apache.ibatis.builder.xml.XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 12L, List.of());
        var statement = config.getMappedStatement("com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao.updateClaim");
        for (boolean release : List.of(false, true)) {
            var sql = statement.getBoundSql(java.util.Map.of("release", release, "dataScope", scope)).getSql();
            assertEquals(release, sql.contains("'CLOSED'"));
            assertTrue(sql.contains("'APPROVED'") && sql.contains("p.version=?") && sql.contains("p.closed=0"));
            assertTrue(sql.contains("d.create_by") && sql.contains("d.deleted=0"));
        }
    }

    @Test
    void advancePoolOnlyShowsCompleteAuthorizedInstallmentsAndRoundsDown() {
        var dao = mock(com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao.class);
        var sales = mock(SalesService.class);
        var finance = mock(FinanceService.class);
        var service = new ReceivableService(finance, dao, sales, null, mock(DataScopeResolver.class), null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(sales.authorized(anyString())).thenReturn(true);
        when(finance.authorized(eq(FinanceKind.advance), anyString())).thenReturn(true);
        when(sales.advanceSources(null, "XS")).thenReturn(List.of(
                java.util.Map.of("id", "101", "version", 1, "number", "XS01", "totalAmount", "209.999"),
                java.util.Map.of("id", "102", "version", 1, "number", "XS02", "totalAmount", "209.999"),
                java.util.Map.of("id", "103", "version", 1, "number", "XS03", "totalAmount", "100.000")));
        when(dao.poolStates(List.of(101L, 102L, 103L), null, null)).thenReturn(List.of(
                new ReceivableVO.PoolState(101L, false, 4, 99L, 2, new BigDecimal("10.02"), "00045"),
                new ReceivableVO.PoolState(102L, false, 2, 78L, 1, null, null),
                new ReceivableVO.PoolState(103L, false, 3, 80L, 1, new BigDecimal("100"), "00023")));
        try {
            RequestUtil.setRequestUser(user);
            var rows = service.pool("XS");
            assertEquals(1, rows.size());
            assertEquals("101", rows.getFirst().id());
            assertEquals("199.97", rows.getFirst().remainingAmount());
            assertEquals("10.02", rows.getFirst().reservedAmount());
            assertEquals("00045", rows.getFirst().contractNo());
            assertEquals(2, rows.getFirst().installmentCount());
            assertEquals(4, rows.getFirst().poolVersion());
            when(finance.authorized(FinanceKind.advance, "contractNo")).thenReturn(false);
            assertTrue(service.pool("XS").isEmpty());
        } finally {
            RequestUtil.remove();
        }
    }

    @Test
    void advanceRejectsStaleQuotaDuplicateSubmitAndOverage() {
        var state = new ReceivableVO.PoolState(107L, false, 2, 901L, 1, new BigDecimal("30.05"), "001");
        ReceivableService.checkPoolVersion(null, null);
        ReceivableService.checkPoolVersion(0, null);
        ReceivableService.checkPoolVersion(2, state);
        assertThrows(BusinessException.class, () -> ReceivableService.checkPoolVersion(1, state));
        assertThrows(BusinessException.class, () -> ReceivableService.checkPoolVersion(null, state));
        var doc = new FinanceDocument();
        doc.contractNo = "001";
        doc.totalAmount = new BigDecimal("69.95");
        ReceivableService.checkInstallment(doc, new BigDecimal("100"), state);
        assertThrows(BusinessException.class, () -> ReceivableService.checkInstallment(doc, new BigDecimal("99.999"), state));
        doc.contractNo = "1";
        assertThrows(BusinessException.class, () -> ReceivableService.checkInstallment(doc, new BigDecimal("100"), state));
        var closed = new ReceivableVO.PoolState(107L, true, 1, null, 0, BigDecimal.ZERO, null);
        assertThrows(BusinessException.class, () -> ReceivableService.checkInstallment(doc, new BigDecimal("100"), closed));
        var hidden = new ReceivableVO.PoolState(107L, false, 2, 901L, 1, null, null);
        assertThrows(BusinessException.class, () -> ReceivableService.checkPoolVersion(2, hidden));
        assertThrows(BusinessException.class, () -> ReceivableService.checkInstallment(doc, new BigDecimal("100"), hidden));
    }

    @Test
    void invoiceRejectsDifferentCustomersInOneTransaction() {
        var finance = mock(FinanceService.class);
        var fields = mock(com.diluxue.diplus.base.common.permission.FieldAccess.class);
        var service = new ReceivableService(finance, null, null, fields, null, null);
        var kind = FinanceKind.receivablestatement;
        when(finance.authorized(eq(kind), anyString())).thenReturn(true);
        when(fields.canEdit(kind.resource, "invoiceNo")).thenReturn(true);
        for (long id : List.of(8L, 9L)) {
            var doc = new FinanceDocument();
            doc.id = id;
            doc.partnerId = id;
            doc.currencyId = 1L;
            doc.status = "APPROVED";
            doc.version = 3;
            doc.financeApproveTime = java.time.LocalDateTime.of(2026, 12, 29, 12, 30);
            when(finance.read(kind, id, true, false)).thenReturn(doc);
        }
        var input = new ReceivableUpdateDTO(List.of(new FinanceUpdateDTO.Transition(9L, 3),
                new FinanceUpdateDTO.Transition(8L, 3)), "INV-01");
        assertThrows(BusinessException.class, () -> service.review(kind, "invoice", input));
        var order = inOrder(finance);
        order.verify(finance).read(kind, 8L, true, false);
        order.verify(finance).read(kind, 9L, true, false);
    }
}
