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
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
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
    void claimedOrClosedSalesOrderCannotBeClaimedAgain() {
        var dao = mock(com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao.class);
        var scopes = mock(com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver.class);
        var service = new ReceivableService(null, dao, null, null, scopes, null);
        var doc = new FinanceDocument();
        doc.id = 903L;
        doc.advanceSalesId = 107L;
        when(dao.poolStates(List.of(107L))).thenReturn(List.of(
                new com.diluxue.diplus.boot.module.business.finance.domain.vo.ReceivableVO.PoolState(107L, true, 2)));
        assertThrows(BusinessException.class, () -> service.claim(doc, false));
        verify(dao, never()).insertClaim(any(), any(), any(), any());
        when(dao.updateClaim(107L, 903L, true, null, null)).thenReturn(1);
        service.claim(doc, true);
        verify(dao).updateClaim(107L, 903L, true, null, null);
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
