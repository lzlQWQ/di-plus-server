package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.typehandler.BigDecimalJsonListTypeHandler;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.ReceivableUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 分票登记和单票兼容，使用原单的锁、版本和字段授权。 */
class FinanceInvoicePartsTest {
    private final FinanceService finance = mock(FinanceService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PayableService payable = new PayableService(finance, fields, null);
    private final ReceivableService receivable = new ReceivableService(finance, null, null, fields, null, null);
    private final List<FinanceUpdateDTO.InvoicePart> parts = List.of(
            new FinanceUpdateDTO.InvoicePart("001", new BigDecimal("0.01")),
            new FinanceUpdateDTO.InvoicePart("002", new BigDecimal("100.02")));
    private final List<FinanceUpdateDTO.Transition> rows = List.of(new FinanceUpdateDTO.Transition(18L, 3));

    private FinanceDocument approved(FinanceKind kind) {
        var doc = new FinanceDocument();
        doc.id = 18L;
        doc.status = "APPROVED";
        doc.version = 3;
        doc.totalAmount = new BigDecimal("-100.03");
        when(finance.authorized(eq(kind), anyString())).thenReturn(true);
        when(finance.read(kind, 18L, true, false)).thenReturn(doc);
        when(fields.canEdit(kind.resource, "invoiceNo")).thenReturn(true);
        when(fields.canEdit(kind.resource, "invoiceAmount")).thenReturn(true);
        return doc;
    }

    @Test
    void splitValidatesRowsBeforeServiceAndPreservesLeadingZeros() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(new ReceivableUpdateDTO(rows, null, parts)).isEmpty());
            for (var bad : List.of(
                    new FinanceUpdateDTO.InvoicePart("A、B", BigDecimal.ONE),
                    new FinanceUpdateDTO.InvoicePart("  ", BigDecimal.ONE),
                    new FinanceUpdateDTO.InvoicePart("C", new BigDecimal("0.001")),
                    new FinanceUpdateDTO.InvoicePart("D", BigDecimal.ZERO))) {
                assertFalse(validator.validate(new ReceivableUpdateDTO(rows, null, List.of(parts.getFirst(), bad))).isEmpty());
            }
            assertFalse(validator.validate(new FinanceUpdateDTO.Invoice(18L, 3, null, null, List.of(parts.getFirst()))).isEmpty());
        }
    }

    @Test
    void payableValidatesEachPartAndApprovalFreezesDistribution() {
        var doc = approved(payablestatement);
        var request = new FinanceUpdateDTO.Invoice(18L, 3, null, null, parts);
        assertEquals(List.of("18"), payable.invoice(payablestatement, request));
        assertEquals("001、002", doc.invoiceNo);
        assertEquals(new BigDecimal("100.03"), doc.invoiceAmount);
        var handler = new BigDecimalJsonListTypeHandler();
        assertEquals(doc.invoiceAmounts, handler.parse(handler.toJson(doc.invoiceAmounts)));
        assertEquals(parts, FinanceService.invoiceParts(doc));
        PayableService.apply(payablestatement, PayableService.Action.invoiceCheck, doc, null);
        assertThrows(BusinessException.class, () -> payable.invoice(payablestatement, request));
        PayableService.apply(payablestatement, PayableService.Action.invoiceUndo, doc, null);
        doc.invoiceAmounts = List.of(BigDecimal.ONE, BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> PayableService.apply(payablestatement, PayableService.Action.invoiceCheck, doc, null));
        payable.invoice(payablestatement, new FinanceUpdateDTO.Invoice(18L, 3, "", null));
        assertNull(doc.invoiceAmounts);
        assertNull(doc.invoiceNo);
        assertNull(doc.invoiceAmount);
    }

    @Test
    void ticketChecksRejectEitherMissingFieldBeforeLockingSingleOrSplitInvoices() {
        var review = new FinanceUpdateDTO.Review(rows, null);
        for (var kind : List.of(payablestatement, prepayment, payout)) {
            var doc = approved(kind);
            doc.invoiceNo = "历史、票号";
            doc.invoiceAmount = doc.totalAmount.abs();
            for (boolean split : List.of(false, true)) {
                if (split) FinanceService.splitInvoice(doc, parts);
                for (var action : List.of(PayableService.Action.invoiceCheck, PayableService.Action.invoiceUndo)) {
                    doc.invoiceApproveTime = action == PayableService.Action.invoiceCheck ? null : LocalDateTime.of(2026, 12, 29, 9, 30);
                    for (var key : List.of("invoiceNo", "invoiceAmount")) {
                        when(finance.authorized(kind, key)).thenReturn(false);
                        assertThrows(BusinessException.class, () -> payable.review(kind, action, review));
                        when(finance.authorized(kind, key)).thenReturn(true);
                    }
                }
            }
        }
        verify(finance, never()).read(any(), any(), anyBoolean(), anyBoolean());
        verify(finance, never()).persist(any(), any(), any());
    }

    @Test
    void ticketChecksAcceptAuthorizedSingleAndSplitInvoicesWithoutRegistrationRights() {
        var doc = approved(prepayment);
        var review = new FinanceUpdateDTO.Review(rows, null);
        when(fields.canEdit(prepayment.resource, "invoiceNo")).thenReturn(false);
        when(fields.canEdit(prepayment.resource, "invoiceAmount")).thenReturn(false);
        doc.invoiceNo = "原、单票";
        doc.invoiceAmount = doc.totalAmount.abs();
        for (boolean split : List.of(false, true)) {
            if (split) FinanceService.splitInvoice(doc, parts);
            payable.review(prepayment, PayableService.Action.invoiceCheck, review);
            assertNotNull(doc.invoiceApproveTime);
            payable.review(prepayment, PayableService.Action.invoiceUndo, review);
            assertNull(doc.invoiceApproveTime);
        }
        verify(finance, times(4)).persist(prepayment, doc, "APPROVED");
    }

    @Test
    void rejectsMixedDuplicateUnbalancedAndStaleInputs() {
        var doc = approved(payout);
        assertThrows(BusinessException.class, () -> payable.invoice(payout, new FinanceUpdateDTO.Invoice(18L, 3, "001", null, parts)));
        assertThrows(BusinessException.class, () -> payable.invoice(payout, new FinanceUpdateDTO.Invoice(18L, 2, null, null, parts)));
        var duplicate = List.of(parts.getFirst(), new FinanceUpdateDTO.InvoicePart(" 001 ", new BigDecimal("100.02")));
        assertThrows(BusinessException.class, () -> payable.invoice(payout, new FinanceUpdateDTO.Invoice(18L, 3, null, null, duplicate)));
        doc.totalAmount = new BigDecimal("100.04");
        assertThrows(BusinessException.class, () -> payable.invoice(payout, new FinanceUpdateDTO.Invoice(18L, 3, null, null, parts)));
        verify(finance, never()).persist(any(), any(), any());
    }

    @Test
    void receivableGuardsAmountPermissionsAndRequiresSingleTarget() {
        var doc = approved(receivablestatement);
        doc.financeApproveTime = LocalDateTime.of(2026, 12, 29, 9, 30);
        var split = new ReceivableUpdateDTO(rows, null, parts);
        var review = new ReceivableUpdateDTO(rows, null);
        var batch = new ReceivableUpdateDTO(List.of(rows.getFirst(), new FinanceUpdateDTO.Transition(19L, 1)), null, parts);
        assertThrows(BusinessException.class, () -> receivable.review(receivablestatement, "invoice", batch));
        assertThrows(BusinessException.class, () -> receivable.review(receivablestatement, "financeApprove", split));
        when(fields.canEdit(receivablestatement.resource, "invoiceAmount")).thenReturn(false);
        assertThrows(BusinessException.class, () -> receivable.review(receivablestatement, "invoice", split));
        when(fields.canEdit(receivablestatement.resource, "invoiceAmount")).thenReturn(true);
        receivable.review(receivablestatement, "invoice", split);
        assertEquals(parts, FinanceService.invoiceParts(doc));
        when(finance.authorized(receivablestatement, "invoiceAmount")).thenReturn(false);
        assertThrows(BusinessException.class, () -> receivable.review(receivablestatement, "invoiceApprove", review));
        when(finance.authorized(receivablestatement, "invoiceAmount")).thenReturn(true);
        receivable.review(receivablestatement, "invoiceApprove", review);
        assertThrows(BusinessException.class, () -> receivable.review(receivablestatement, "invoiceClear", review));
        receivable.review(receivablestatement, "invoiceRevoke", review);
        receivable.review(receivablestatement, "invoiceClear", review);
        assertNull(doc.invoiceAmounts);
        assertNull(doc.invoiceAmount);
        // 历史单票本身含顿号也不能误认成分票。
        when(fields.canEdit(receivablestatement.resource, "invoiceAmount")).thenReturn(false);
        receivable.review(receivablestatement, "invoice", new ReceivableUpdateDTO(rows, "老、票"));
        assertEquals("老、票", doc.invoiceNo);
        assertTrue(FinanceService.invoiceParts(doc).isEmpty());
    }
}
