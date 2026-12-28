package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.finance.service.PurchasePrepayment;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.order.service.impl.PurchasePaymentPolicies.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 分期生成、公司参数及不触发场景。 */
class PurchasePaymentAutomationTest {
    private final TradeOrderEntity order = new TradeOrderEntity();

    @Test
    void defaultOffAndNoInteractionWithFinance() {
        for (var key : List.of(INSTALLMENTS, PREPAYMENT, APPROVE, POST)) assertFalse(key.parse(key.defaultValue()));
        var settings = mock(AutomationService.class);
        when(settings.get(INSTALLMENTS)).thenReturn(false);
        when(settings.get(PREPAYMENT)).thenReturn(false);
        var service = new PurchasePaymentAutomation(settings, null, null, null, null, null, null, null, null, null);
        service.generate(order, "approve", false);
        service.generate(order, "save", true);
        assertFalse(PurchasePaymentAutomation.matches(order, ""));
        order.setPayType("预付30%");
        assertFalse(PurchasePaymentAutomation.matches(order, "预付"));
        assertTrue(PurchasePaymentAutomation.matches(order, "预付30%"));
    }

    @Test
    void cannotGenerateAtWrongStageWithoutPermissionOrTwice() {
        var settings = mock(AutomationService.class);
        when(settings.get(INSTALLMENTS)).thenReturn(false);
        when(settings.get(PREPAYMENT)).thenReturn(true);
        when(settings.get(PREPAY_STAGE)).thenReturn("2");
        when(settings.get(PREPAY_TYPE)).thenReturn("预付款");
        order.setPayType("预付款");
        var payments = mock(PurchasePrepayment.class);
        var service = new PurchasePaymentAutomation(settings, null, null, null, null, null, null, null, payments, null);
        OrderKind.ACCESSORY_PURCHASE.withTarget(() -> {
            service.generate(order, "approve", false);
            assertThrows(BusinessException.class, () -> service.generate(order, "finance", false));
            order.setAutoPrepaymentId(12L);
            service.generate(order, "finance", false);
            return null;
        });
        verifyNoInteractions(payments);
    }

    @Test
    void companyCannotEnableEmptyOrExcessiveRates() {
        var policies = new PurchasePaymentPolicies();
        var config = mock(AutomationService.Values.class);
        when(config.get(INSTALLMENTS)).thenReturn(true);
        for (var key : RATES) when(config.get(key)).thenReturn(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> policies.validate(config));
        when(config.get(RATES.getFirst())).thenReturn(BigDecimal.valueOf(100));
        assertDoesNotThrow(() -> policies.validate(config));
        when(config.get(RATES.getLast())).thenReturn(new BigDecimal("0.00000001"));
        assertThrows(BusinessException.class, () -> policies.validate(config));
        when(config.get(INSTALLMENTS)).thenReturn(false);
        assertDoesNotThrow(() -> policies.validate(config));
    }

    @Test
    void skipDisabledPeriodsAndPreserveCumulativeRounding() {
        order.setId(100L);
        order.setOrderDate(LocalDate.of(2026, 12, 28));
        order.setTotalAmount(new BigDecimal("10.00000001"));
        var rates = List.of(BigDecimal.valueOf(50), BigDecimal.ZERO, BigDecimal.valueOf(50));
        var result = PurchasePaymentAutomation.plan(order, rates, false);
        assertEquals(2, result.size());
        assertEquals("第3期", result.getLast().getPeriod());
        assertEquals(order.getOrderDate(), result.getLast().getPayDate());
        assertEquals(order.getId(), result.getLast().getOrderId());
        assertEquals("APPROVE", result.getLast().getPaymentTrigger());
        assertEquals(order.getTotalAmount(), result.getFirst().getAmount().add(result.getLast().getAmount()));
        assertEquals("SAVE", PurchasePaymentAutomation.plan(order, rates, true).getFirst().getPaymentTrigger());
        order.setPaymentStages("单期");
        assertThrows(BusinessException.class, () -> PurchasePaymentAutomation.plan(order, rates, false));
    }

    @Test
    void protectHandEditedInstallmentsWhenPurchaseChanges() {
        order.setTotalAmount(BigDecimal.TEN);
        order.setOrderDate(LocalDate.now());
        var rates = List.of(BigDecimal.valueOf(50));
        var expected = PurchasePaymentAutomation.plan(order, rates, true);
        var rows = PurchasePaymentAutomation.plan(order, rates, true);
        rows.getFirst().setAmount(new BigDecimal("5.0"));
        assertTrue(PurchasePaymentAutomation.samePlan(rows, expected));
        rows.getFirst().setAmount(new BigDecimal("4.98"));
        assertFalse(PurchasePaymentAutomation.samePlan(rows, expected));
        rows.getFirst().setAmount(new BigDecimal("5.0"));
        rows.getFirst().setPaymentTrigger(null);
        assertFalse(PurchasePaymentAutomation.samePlan(rows, expected));
    }

    @Test
    void refusesOverAllocationAndEmptyPlan() {
        order.setOrderDate(LocalDate.now());
        order.setTotalAmount(BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> PurchasePaymentAutomation.plan(order, List.of(BigDecimal.ZERO), true));
        var excessive = List.of(BigDecimal.valueOf(75), BigDecimal.valueOf(26));
        assertThrows(BusinessException.class, () -> PurchasePaymentAutomation.plan(order, excessive, true));
    }
}
