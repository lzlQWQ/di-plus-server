package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceVO;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.dao.OrderInstallmentDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderInstallmentEntity;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.*;
import static com.diluxue.diplus.boot.module.business.finance.service.PayableService.Action.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 应付复核与调价中的反向保护。 */
class PayableServiceTest {
    /** 分期日期随主表与明细任一权限撤销隐藏，非采购来源不查询。 */
    @Test void paymentPlanUsesOnlyAuthorizedDates() {
        var fields = mock(FieldAccess.class);
        var dao = mock(OrderInstallmentDao.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "plans"), OrderInstallmentEntity.class);
        var service = new FinanceService(null, null, null, null, fields, null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "installmentDao", dao);
        var source = List.of(new FinanceVO.Origin("FABRIC_PURCHASE", "8", "F-08", 1, "103", "50"));
        when(fields.canView(prepayment.resource, "dueDate")).thenReturn(true);
        when(fields.canView("fabricPurchase", "installments")).thenReturn(true);
        assertSame(source, service.installmentDates("FABRIC_PURCHASE", source));
        when(fields.canView("fabricPurchaseInstallment", "payDate")).thenReturn(true);
        assertSame(source, service.installmentDates("PROCESS", source));
        verifyNoInteractions(dao);
        var date = new OrderInstallmentEntity();
        date.setOrderId(8L);
        date.setPayDate(LocalDate.of(2020, 1, 1));
        when(dao.selectList(any())).thenReturn(List.of(date, date));
        var result = service.installmentDates("FABRIC_PURCHASE", source).getFirst();
        assertEquals("2020-01-01（已到期）", result.installmentDates());
        assertEquals("50", result.sourceRemaining());
        when(fields.canView(prepayment.resource, "dueDate")).thenReturn(false);
        assertSame(source, service.installmentDates("FABRIC_PURCHASE", source));
        verify(dao).selectList(any());
    }

    /** 新手工单不能绕过提交或审批，历史单不补造时间。 */
    @Test void manualReviewCannotBypassSubmissionOrCashier() {
        var doc = new FinanceDocument();
        doc.reviewRequired = false;
        FinanceService.checkPayableReview(prepayment, doc, Status.APPROVED);
        FinanceService.checkPayableReview(prepayment, doc, Status.POSTED);
        doc.reviewRequired = true;
        assertThrows(BusinessException.class, () -> FinanceService.checkPayableReview(prepayment, doc, Status.APPROVED));
        assertThrows(BusinessException.class, () -> FinanceService.checkPayableReview(prepayment, doc, Status.POSTED));
        doc.status = "DRAFT";
        PayableService.apply(prepayment, submit, doc, null);
        FinanceService.checkPayableReview(prepayment, doc, Status.APPROVED);
        doc.status = "APPROVED";
        PayableService.apply(prepayment, financeCheck, doc, null);
        PayableService.apply(prepayment, managerCheck, doc, null);
        assertThrows(BusinessException.class, () -> FinanceService.checkPayableReview(prepayment, doc, Status.POSTED));
        PayableService.apply(prepayment, cashierCheck, doc, null);
        FinanceService.checkPayableReview(prepayment, doc, Status.POSTED);
    }

    /** 采购申请后须逆序撤回，出纳复核不写入资金状态。 */
    @Test void approvalsCannotSkipSteps() {
        var doc = new FinanceDocument();
        doc.status = "DRAFT";
        var date = LocalDate.of(2027, 1, 1);
        PayableService.apply(prepayment, purchaseRequest, doc, date);
        assertEquals(date, doc.dueDate);
        assertThrows(BusinessException.class, () -> PayableService.apply(prepayment, submit, doc, null));
        assertThrows(BusinessException.class, () -> PayableService.apply(prepayment, close, doc, null));
        doc.status = "APPROVED";
        assertThrows(BusinessException.class, () -> PayableService.apply(prepayment, managerCheck, doc, null));
        PayableService.apply(prepayment, financeCheck, doc, null);
        assertThrows(BusinessException.class, () -> PayableService.apply(prepayment, cashierCheck, doc, null));
        PayableService.apply(prepayment, managerCheck, doc, null);
        PayableService.apply(prepayment, cashierCheck, doc, null);
        assertEquals("APPROVED", doc.status);
        assertNull(doc.postTime);
        assertThrows(BusinessException.class, () -> PayableService.apply(prepayment, financeUndo, doc, null));
        assertThrows(BusinessException.class, () -> PayableService.apply(prepayment, managerUndo, doc, null));
        PayableService.apply(prepayment, cashierUndo, doc, null);
        PayableService.apply(prepayment, managerUndo, doc, null);
        PayableService.apply(prepayment, financeUndo, doc, null);
        assertNull(doc.financeApproveTime);
        doc.status = "DRAFT";
        PayableService.apply(prepayment, withdraw, doc, null);
        PayableService.apply(prepayment, close, doc, null);
        assertEquals("VOID", doc.status);
    }

    /** 发票按绝对原币金额比较，票审必须先于财审。 */
    @Test void invoiceCheckRequiresExactGrossValue() {
        var doc = new FinanceDocument();
        doc.status = "APPROVED";
        doc.totalAmount = new BigDecimal("-100.02");
        doc.invoiceAmount = new BigDecimal("100.01");
        doc.invoiceNo = "001";
        assertThrows(BusinessException.class, () -> PayableService.apply(payablestatement, invoiceCheck, doc, null));
        assertThrows(BusinessException.class, () -> PayableService.apply(payablestatement, financeCheck, doc, null));
        doc.invoiceAmount = new BigDecimal("100.02");
        PayableService.apply(payablestatement, invoiceCheck, doc, null);
        PayableService.apply(payablestatement, financeCheck, doc, null);
        assertThrows(BusinessException.class, () -> PayableService.apply(payablestatement, invoiceUndo, doc, null));
        PayableService.apply(payablestatement, financeUndo, doc, null);
        PayableService.apply(payablestatement, invoiceUndo, doc, null);
        assertNull(doc.invoiceApproveTime);
    }

    /** 调价可重复但不更改原始占额，已确认的行先撤销确认。 */
    @Test void priceLocksEntireOriginalAndRestores() {
        var row = new FinanceLine();
        row.amount = new BigDecimal("103.00");
        var origin = new FinanceVO.Origin("COOP", "1", "C-01", 1, "103", "103");
        PayableService.change(row, price, new BigDecimal("98.50"));
        PayableService.change(row, price, new BigDecimal("101.50"));
        assertEquals(new BigDecimal("103.00"), row.originalAmount);
        FinanceService.validateAllocation(payablestatement, row, origin);
        assertThrows(BusinessException.class, () -> PayableService.change(row, price, new BigDecimal("-1.00")));
        PayableService.change(row, confirmLines, null);
        assertThrows(BusinessException.class, () -> PayableService.change(row, price, new BigDecimal("105")));
        PayableService.change(row, resetLines, null);
        PayableService.change(row, price, new BigDecimal("103.00"));
        assertNull(row.originalAmount);
    }

    /** 重复批次先于任何占用，未授权记录不得触发原单锁。 */
    @Test void refuseDuplicateOrUnauthorizedBatch() {
        var finance = mock(FinanceService.class);
        var service = new PayableService(finance, null, null);
        var target = new FinanceUpdateDTO.Transition(1L, 0);
        assertThrows(BusinessException.class, () -> service.review(payableadjust, submit,
                new FinanceUpdateDTO.Review(List.of(target, target), null)));
        verifyNoInteractions(finance);
        assertThrows(BusinessException.class, () -> service.review(payableadjust, submit,
                new FinanceUpdateDTO.Review(List.of(target), null)));
        verify(finance, never()).read(any(), any(), anyBoolean(), anyBoolean());
    }
}
