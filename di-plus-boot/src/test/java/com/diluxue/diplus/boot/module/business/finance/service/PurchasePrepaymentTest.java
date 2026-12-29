package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO.Transition;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceVO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.prepayment;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 预付只能用原采购额度，反向操作只处理本次未被手工更改的自动单。 */
class PurchasePrepaymentTest {
    private final TradeOrderEntity order = new TradeOrderEntity();
    private final FinanceDocument payment = new FinanceDocument();
    private final FinanceService finance = mock(FinanceService.class);
    private final PurchasePrepayment service = new PurchasePrepayment(finance);

    @BeforeEach
    void prepare() {
        order.setId(23L);
        order.setKind("FABRIC_PURCHASE");
        order.setPartyId(11L);
        order.setCurrencyId(12L);
        order.setBankAccountId(13L);
        order.setVersion(5);
        order.setExchangeRate(BigDecimal.ONE);
        order.setTotalAmount(new BigDecimal("199.99999999"));
        order.setAutoPrepaymentId(50L);
        order.setAutoPrepaymentVersion(1);
        payment.id = 50L;
        payment.status = "APPROVED";
        payment.version = 1;
        when(finance.read(prepayment, 50L, true, false)).thenReturn(payment);
        when(finance.authorized(prepayment, "status")).thenReturn(true);
    }

    @Test
    void draftHasOnlyPrepaymentSourceAndTruncatesToAvailableCents() {
        var draft = PurchasePrepayment.draft(order, "100");
        var line = draft.getLines().getFirst();
        assertEquals("SUPPLIER", draft.getValues().get("partnerType"));
        assertEquals("13", draft.getValues().get("accountId"));
        assertEquals("199.99", line.getValues().get("amount"));
        assertEquals("FABRIC_PURCHASE", line.getValues().get("sourceType"));
        assertEquals("23", line.getValues().get("sourceId"));
        assertEquals(5, line.getSourceVersion());
        order.setBankAccountId(null);
        assertThrows(BusinessException.class, () -> PurchasePrepayment.draft(order, "100"));
    }

    @Test
    void auditAndPostingUseSeparateActions() {
        assertThrows(BusinessException.class, () -> service.create(order, false, true));
        when(finance.partnerSubject(prepayment, 11L, "SUPPLIER")).thenReturn(new FinanceVO.Subject("100", "预付"));
        when(finance.savePurchaseDraft(any(FinanceUpdateDTO.class), eq(true))).thenReturn("50");
        payment.version = 2;
        try (var gateway = mockStatic(RequestUtil.class)) {
            assertEquals(new Transition(50L, 2), service.create(order, true, true));
            gateway.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment"));
            gateway.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/finance/prepayment/partners/{id}/subject"));
            gateway.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment/transitions/approve"));
            gateway.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment/transitions/post"));
        }
        var sequence = inOrder(finance);
        sequence.verify(finance).savePurchaseDraft(any(FinanceUpdateDTO.class), eq(true));
        sequence.verify(finance).transition(prepayment, "approve", new Transition(50L, 0));
        sequence.verify(finance).transition(prepayment, "post", new Transition(50L, 1));
    }

    @Test
    void noSubjectOrPrivilegeFailsClosed() {
        assertThrows(BusinessException.class, () -> service.create(order, true, false));
        verify(finance, never()).savePurchaseDraft(any(), anyBoolean());
        when(finance.authorized(prepayment, "status")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.cancel(order));
        verify(finance, never()).transition(any(), any(), any());
    }

    @Test
    void rejectedDownstreamRouteStopsBeforeFinancialWrite() {
        try (var gateway = mockStatic(RequestUtil.class)) {
            gateway.when(() -> RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment"))
                    .thenThrow(new BusinessException("无预付款生成权限"));
            assertThrows(BusinessException.class, () -> service.create(order, true, false));
            verify(finance, never()).savePurchaseDraft(any(), anyBoolean());
        }
    }

    @Test
    void cancelUnchangedAutomaticApprovalThenVoid() {
        try (var gateway = mockStatic(RequestUtil.class)) {
            service.cancel(order);
            gateway.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment/transitions/unapprove"));
            gateway.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment/transitions/void"));
        }
        var sequence = inOrder(finance);
        sequence.verify(finance).transition(prepayment, "unapprove", new Transition(50L, 1));
        sequence.verify(finance).transition(prepayment, "void", new Transition(50L, 2));
    }

    @Test
    void neverAutoReverseOrVoidChangedDraft() {
        payment.status = "POSTED";
        assertThrows(BusinessException.class, () -> service.cancel(order));
        payment.status = "DRAFT";
        payment.version = 2;
        assertThrows(BusinessException.class, () -> service.cancel(order));
        payment.status = "REVERSED";
        assertDoesNotThrow(() -> service.cancel(order));
        verify(finance, never()).transition(any(), any(), any());
    }
}
