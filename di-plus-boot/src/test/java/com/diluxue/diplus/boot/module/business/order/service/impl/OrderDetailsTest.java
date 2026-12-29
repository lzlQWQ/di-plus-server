package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.order.dao.OrderExpenseDao;
import com.diluxue.diplus.boot.module.business.order.dao.OrderInstallmentDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 扩展单据的权限、历史数据和付款边界。 */
class OrderDetailsTest {
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    @Test
    void registersSeparatePurchaseResourcesAndReadOnlyAmounts() {
        var fields = MvcConfig.fieldAccess();
        for (var kind : List.of("fabricPurchase", "accessoryPurchase")) {
            for (var suffix : List.of("", "Create")) {
                for (var key : List.of("installments", "expenses", "notice", "cutDate", "actualTaxRate", "payPeriod"))
                    assertTrue(fields.definition(kind + suffix, key).editable(), key);
                for (var key : List.of("period", "percentage", "payDate", "amount", "remark"))
                    assertTrue(fields.definition(kind + "Installment" + suffix, key).editable(), key);
                for (var key : List.of("name", "quantity", "price", "remark"))
                    assertTrue(fields.definition(kind + "Expense" + suffix, key).editable(), key);
                assertTrue(fields.definition(kind + "Line" + suffix, "supplierColorCode").editable());
            }
            assertFalse(fields.definition(kind + "Expense", "amount").editable());
            assertNull(fields.definition(kind + "ExpenseCreate", "amount"));
            assertFalse(fields.definition(kind, "itemSummary").editable());
        }
        assertTrue(fields.definition("productionOrderLineCreate", "po").editable());
        // 分别登记英文颜色查看与修改权，以及新增明细的填写权。
        assertTrue(fields.definition("productionOrderLineCreate", "colorNameEn").editable());
        assertTrue(fields.definition("productionOrderLine", "colorNameEn").editable());
        assertTrue(fields.definition("productionOrderLine", "po").editable());
        assertFalse(fields.definition("productionOrder", "poSummary").editable());
    }

    @Test
    void omittedGroupsRemainUntouchedAndSubmittedRowsPreserveProtectedFields() throws Exception {
        var permissions = new UserPermission();
        permissions.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("fabricPurchase", "expenses", true, true),
                new UserPermission.FieldGrant("fabricPurchaseExpense", "remark", true, true),
                new UserPermission.FieldGrant("fabricPurchaseExpense", "quantity", true, true),
                new UserPermission.FieldGrant("fabricPurchaseExpense", "price", true, false)));
        RequestUtil.setPermissionSource(() -> permissions);
        var expense = new OrderExpenseEntity();
        expense.setId(42L);
        expense.setOrderId(1L);
        expense.setName("运费");
        expense.setQuantity(BigDecimal.TEN);
        expense.setPrice(BigDecimal.ONE);
        expense.setRemark("历史值");
        var expenses = mock(OrderExpenseDao.class);
        when(expenses.selectList(any())).thenReturn(List.of(expense));
        var installments = mock(OrderInstallmentDao.class);
        var old = new TradeOrderEntity();
        old.setId(1L);
        var row = new TradeOrderEntity();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var fields = MvcConfig.fieldAccess();
            fields.setValidator(factory.getValidator());
            var service = new PurchaseSettlement(installments, expenses, fields);
            var input = new ObjectMapper().readValue("""
                    {"expenses":[{"id":42,"price":999,"remark":null}]}
                    """, TradeOrderUpdateDTO.class);
            service.update(row, old, input, false);
            assertNull(row.getExpenses());
            verifyNoInteractions(expenses, installments);
            RequestUtil.recordSubmittedProperties(input, Set.of("expenses"));
            service.update(row, old, input, false);
            var edited = row.getExpenses().getFirst();
            assertEquals(BigDecimal.ONE, edited.getPrice());
            assertEquals(BigDecimal.TEN, edited.getQuantity());
            assertNull(edited.getRemark());
            assertEquals("历史值", expense.getRemark());
            var entry = input.getExpenses().getFirst();
            input.setExpenses(List.of(entry, entry));
            assertThrows(BusinessException.class, () -> service.update(row, old, input, false));
            input.setExpenses(List.of(entry));
            entry.setId(99L);
            assertThrows(BusinessException.class, () -> service.update(row, old, input, false));
            entry.setId(null);
            assertThrows(BusinessException.class, () -> service.update(row, old, input, false));
            input.setExpenses(List.of());
            service.update(row, old, input, false);
            assertTrue(row.getExpenses().isEmpty());
            verifyNoInteractions(installments);
        }
    }

    @Test
    void groupEditWithoutRowPermissionsCannotDeleteSettlement() {
        var permission = new UserPermission();
        permission.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("fabricPurchase", "expenses", true, true),
                new UserPermission.FieldGrant("fabricPurchase", "installments", true, true)));
        RequestUtil.setPermissionSource(() -> permission);
        var expense = new OrderExpenseEntity();
        expense.setId(11L);
        var installment = new OrderInstallmentEntity();
        installment.setId(12L);
        var expenses = mock(OrderExpenseDao.class);
        when(expenses.selectList(any())).thenReturn(List.of(expense));
        var installments = mock(OrderInstallmentDao.class);
        when(installments.selectList(any())).thenReturn(List.of(installment));
        var service = new PurchaseSettlement(installments, expenses, MvcConfig.fieldAccess());
        var old = new TradeOrderEntity();
        old.setId(1L);
        for (String group : List.of("expenses", "installments")) {
            var input = new TradeOrderUpdateDTO();
            input.setExpenses(List.of());
            input.setInstallments(List.of());
            RequestUtil.recordSubmittedProperties(input, Set.of(group));
            assertThrows(BusinessException.class, () -> service.update(new TradeOrderEntity(), old, input, false));
        }
    }

    @Test
    void protectedSnapshotCannotFollowAnotherItemOrColor() {
        var permissions = new UserPermission();
        permissions.setFieldPermissions(List.of(new UserPermission.FieldGrant("fabricPurchaseLine", "itemId", true, true)));
        RequestUtil.setPermissionSource(() -> permissions);
        var fields = MvcConfig.fieldAccess();
        var old = new OrderLineEntity();
        old.setItemId(1L);
        old.setPrice(BigDecimal.TEN);
        var changed = new OrderLineEntity();
        changed.setItemId(2L);
        assertThrows(BusinessException.class, () -> TradeOrderServiceImpl.checkVariantChange(fields, old, changed));
        changed.setItemId(1L);
        changed.setColor("蓝");
        TradeOrderServiceImpl.checkVariantChange(fields, old, changed);
        old.setColorCode("历史色号");
        assertThrows(BusinessException.class, () -> TradeOrderServiceImpl.checkVariantChange(fields, old, changed));
    }

    @Test
    void derivedInstallmentsAvoidRoundingOverflowAndRespectBothCaps() {
        var a = new OrderInstallmentEntity();
        var b = new OrderInstallmentEntity();
        var rows = List.of(a, b);
        assertThrows(BusinessException.class, () -> OrderRules.checkInstallments(rows, BigDecimal.ONE));
        a.setPercentage(new BigDecimal("50"));
        b.setPercentage(new BigDecimal("50"));
        var total = new BigDecimal("0.00000011");
        OrderRules.checkInstallments(rows, total);
        assertEquals(total, a.getAmount().add(b.getAmount()));
        assertEquals(2, b.getPositionNo());
        b.setPercentage(new BigDecimal("50.00000001"));
        assertThrows(BusinessException.class, () -> OrderRules.checkInstallments(rows, total));
        b.setPercentage(null);
        b.setAmount(total);
        assertThrows(BusinessException.class, () -> OrderRules.checkInstallments(rows, total));
    }

    @Test
    void expenseAmountAlwaysComesFromQuantityAndPrice() {
        var row = new OrderExpenseEntity();
        row.setName("包装费");
        row.setQuantity(new BigDecimal("2.5"));
        row.setPrice(new BigDecimal("0.00000011"));
        row.setAmount(BigDecimal.TEN);
        OrderRules.checkExpenses(List.of(row));
        assertEquals(new BigDecimal("0.00000028"), row.getAmount());
        row.setQuantity(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> OrderRules.checkExpenses(List.of(row)));
    }

    @Test
    void productionSupportsLegacyLinesAndSeparatePoRowsButRejectsPurchaseFields() {
        var row = new TradeOrderEntity();
        var lines = List.of(new OrderLineEntity(), new OrderLineEntity(), new OrderLineEntity());
        lines.forEach(line -> {
            line.setQuantity(BigDecimal.ONE);
            line.setItemId(11L);
        });
        lines.get(1).setPo("A");
        lines.get(2).setPo("B");
        OrderRules.checkColumns(row, lines, true);
        OrderRules.calculate(row, lines, true);
        assertEquals(new BigDecimal("3"), row.getTotalQty());
        assertNull(lines.getFirst().getPo());
        assertEquals("A", lines.get(1).getPo());
        assertEquals("B", lines.get(2).getPo());
        OrderRules.checkColumns(row, lines, false);
        lines.getFirst().setPo("P".repeat(500));
        OrderRules.checkColumns(row, lines, false);
        assertThrows(BusinessException.class, () -> OrderRules.checkColumns(row, lines, true));
        lines.getFirst().setPo("P".repeat(501));
        assertThrows(BusinessException.class, () -> OrderRules.checkColumns(row, lines, false));
        lines.getFirst().setPo(null);
        row.setNotice("采购专用");
        assertThrows(BusinessException.class, () -> OrderRules.checkColumns(row, lines, true));
    }

    @Test
    void selectedPurchaseColumnsAreIndependentAndPlanCannotBeSubmitted() {
        var fields = MvcConfig.fieldAccess();
        for (String suffix : List.of("", "Create")) {
            for (String key : List.of("orderClass", "plannedOfflineDate", "sizeUnit", "periodName"))
                assertTrue(fields.definition("productionOrder" + suffix, key).editable());
            for (String kind : List.of("fabricPurchase", "accessoryPurchase")) {
                assertTrue(fields.definition(kind + suffix, "paymentStages").editable());
                for (String key : List.of("productionNo", "po", "orderColorCode", "orderColor", "orderSize", "orderQty",
                        "singleQty", "usageUnit", "lineSeason", "lineWave", "supplierColor", "purpose", "minQty", "priceType", "mateSource"))
                    assertTrue(fields.definition(kind + "Line" + suffix, key).editable(), key);
                assertNull(fields.definition(kind + "Line" + suffix, "sourceOrderId"));
                assertNull(fields.definition(kind + "LineCreate", "plannedQty"));
                assertFalse(fields.definition(kind + "Line", "plannedQty").editable());
            }
        }
        assertThrows(NoSuchFieldException.class, () -> OrderLineAddDTO.class.getDeclaredField("plannedQty"));
        assertThrows(NoSuchFieldException.class, () -> OrderLineUpdateDTO.class.getDeclaredField("plannedQty"));
    }

    @Test
    void productionNumberAndItsInternalKeyShareOneWriteGrant() {
        var permissions = new UserPermission();
        permissions.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("fabricPurchaseLine", "productionNo", true, false),
                new UserPermission.FieldGrant("fabricPurchaseLine", "purpose", true, true)));
        RequestUtil.setPermissionSource(() -> permissions);
        var before = new OrderLineUpdateDTO();
        before.setSourceOrderId(8L);
        before.setProductionNo("A");
        before.setOrderQty(BigDecimal.TEN);
        var input = new OrderLineUpdateDTO();
        input.setSourceOrderId(9L);
        input.setProductionNo("B");
        input.setPurpose("大货");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var fields = MvcConfig.fieldAccess();
            fields.setValidator(factory.getValidator());
            var merged = fields.merge(before, input);
            assertEquals(8L, merged.getSourceOrderId());
            assertEquals("A", merged.getProductionNo());
            assertEquals(BigDecimal.TEN, merged.getOrderQty());
            assertEquals("大货", merged.getPurpose());
        }
    }

    @Test
    void purchasePlanUsesLossAndPreservesActualQuantity() {
        var row = new TradeOrderEntity();
        var line = new OrderLineEntity();
        line.setQuantity(BigDecimal.ONE);
        line.setOrderQty(BigDecimal.TEN);
        line.setSingleQty(new BigDecimal("0.12345678"));
        line.setLossRate(new BigDecimal("3"));
        row.setPaymentStages("多期");
        OrderRules.checkColumns(row, List.of(line), false);
        OrderRules.calculate(row, List.of(line), false);
        assertEquals(new BigDecimal("1.27160483"), line.getPlannedQty());
        assertEquals(BigDecimal.ONE, row.getTotalQty());
        assertThrows(BusinessException.class, () -> OrderRules.checkColumns(row, List.of(line), true));
        line.setSingleQty(null);
        OrderRules.calculate(row, List.of(line), false);
        assertNull(line.getPlannedQty());
        row.setPaymentStages("3");
        assertThrows(BusinessException.class, () -> OrderRules.checkColumns(row, List.of(line), false));
        row.setPaymentStages(null);
        assertThrows(BusinessException.class, () -> OrderRules.checkColumns(row, List.of(line), true));
    }

    @Test
    void sourcePermissionLossMasksLinkedSnapshotsAndDerivedQuantity() {
        var line = new OrderLineVO();
        line.setSourceOrderId(5L);
        line.setProductionNo("SC");
        line.setPo("123");
        line.setOrderColor("蓝");
        line.setOrderQty(BigDecimal.ONE);
        line.setPlannedQty(BigDecimal.TEN);
        TradeOrderServiceImpl.protectSource(line, Set.of("productionNo", "po"));
        assertEquals("123", line.getPo());
        assertNull(line.getOrderColor());
        assertNull(line.getOrderQty());
        assertNull(line.getPlannedQty());
        TradeOrderServiceImpl.protectSource(line, Set.of());
        assertNull(line.getPo());
        assertNull(line.getProductionNo());
        assertNull(line.getSourceOrderId());
    }
}
