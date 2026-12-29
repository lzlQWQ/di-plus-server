package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 采购审批状态和配置变更的组合回归。 */
class PurchaseStageTest {
    /** 隔离公司参数，不修改线上设置。 */
    private final AutomationService settings = mock(AutomationService.class);
    /** 操作者字段范围。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 仅审查签批规则，不连接数据库。 */
    private final PurchaseReview review = new PurchaseReview(settings, fields, null, null, null, null,
            null, null, null, null, null, null, null);

    /** 正向和撤销均在读取可选限价策略前复查供应商与真实来源，配置关闭不能跳过鉴权。 */
    @Test
    void sourceAccessPrecedesOptionalPolicies() {
        var refs = mock(OrderReferences.class);
        var ledger = mock(DemandLedger.class);
        var guard = new PurchaseReview(settings, fields, refs, ledger, null, null,
                null, null, null, null, null, null, null);
        var row = new TradeOrderEntity();
        row.setPartyId(12L);
        doThrow(new BusinessException("来源不可见")).when(ledger).checkPurchaseSources(anyList());
        assertThrows(BusinessException.class, () -> guard.validate(row, List.of(), true, false));
        assertThrows(BusinessException.class, () -> guard.validate(row, List.of(), false, false));
        verify(refs, times(2)).requireParty(12L);
        verify(ledger, times(2)).checkPurchaseSources(anyList());
        verifyNoInteractions(settings);
    }

    /** 撤销生产单查询、状态、单号或数据范围后，旧采购行不得借无 BOM 键跳过审批与调价预检。 */
    @Test
    void legacyLinkCannotBypassAccessChecks() {
        var refs = mock(OrderReferences.class);
        var ledger = mock(DemandLedger.class);
        var guard = new PurchaseReview(settings, fields, refs, ledger, null, null,
                null, null, null, null, null, null, null);
        var order = new TradeOrderEntity();
        var line = new OrderLineEntity();
        line.setSourceOrderId(87L);
        var rows = List.of(line);
        try (var grants = mockStatic(DemandLedger.class)) {
            assertThrows(BusinessException.class, () -> guard.validate(order, rows, true, false));
            grants.when(() -> DemandLedger.allowed("order:productionorder:query")).thenReturn(true);
            assertThrows(BusinessException.class, () -> guard.validate(order, rows, true, false));
            when(fields.canView("productionOrder", "status")).thenReturn(true);
            assertThrows(BusinessException.class, () -> guard.validate(order, rows, true, false));
            when(refs.productionSourceKeys()).thenReturn(Set.of("productionNo"));
            when(ledger.lockHeaders(Set.of(87L), OrderKind.PRODUCTION_ORDER)).thenThrow(new BusinessException("范围已撤销"));
            assertThrows(BusinessException.class, () -> guard.validate(order, rows, true, false));
            assertThrows(BusinessException.class, () -> guard.validate(order, rows, false, false));
            verify(ledger, times(2)).lockHeaders(Set.of(87L), OrderKind.PRODUCTION_ORDER);
            verifyNoInteractions(settings);
        }
    }

    /** 原号文字不查生产单，旧关联仅按单头复核，混合来源同一生产单只锁一次。 */
    @Test
    void legacyLinkUsesOnlyPersistedHeader() {
        var refs = mock(OrderReferences.class);
        var ledger = mock(DemandLedger.class);
        var guard = new PurchaseReview(settings, fields, refs, ledger, null, null,
                null, null, null, null, null, null, null);
        var manual = new OrderLineEntity();
        manual.setProductionNo("历史单号");
        guard.lockProductionSources(List.of(manual), true);
        verifyNoInteractions(refs, ledger, fields);
        var legacy = new OrderLineEntity();
        legacy.setSourceOrderId(87L);
        var linked = new OrderLineEntity();
        linked.setSourceOrderId(87L);
        linked.setSourceBomId(90L);
        var source = new TradeOrderEntity();
        source.setStatus("APPROVED");
        when(fields.canView("productionOrder", "status")).thenReturn(true);
        when(refs.productionSourceKeys()).thenReturn(Set.of("productionNo"));
        when(ledger.lockHeaders(Set.of(87L), OrderKind.PRODUCTION_ORDER)).thenReturn(List.of(source));
        try (var grants = mockStatic(DemandLedger.class)) {
            grants.when(() -> DemandLedger.allowed("order:productionorder:query")).thenReturn(true);
            guard.lockProductionSources(List.of(manual, legacy, linked), true);
            verify(ledger).lockHeaders(Set.of(87L), OrderKind.PRODUCTION_ORDER);
            source.setStatus("DRAFT");
            assertThrows(BusinessException.class, () -> guard.lockProductionSources(List.of(legacy), true));
            guard.lockProductionSources(List.of(legacy), false);
        }
    }

    /** 执行流程：提交草稿 -> 拒绝越序动作 -> 审核后复审和工厂财审相互独立。 */
    @ParameterizedTest
    @EnumSource(value = OrderKind.class, names = {"FABRIC_PURCHASE", "ACCESSORY_PURCHASE"})
    void submitDoesNotAuthorizeExecution(OrderKind kind) {
        assertEquals("SUBMITTED", OrderRules.next(kind, "DRAFT", "submit"));
        assertEquals("DRAFT", OrderRules.next(kind, "SUBMITTED", "withdraw"));
        assertEquals("DRAFT", OrderRules.next(kind, "SUBMITTED", "reject"));
        assertEquals("APPROVED", OrderRules.next(kind, "SUBMITTED", "approve"));
        assertThrows(BusinessException.class, () -> OrderRules.next(kind, "SUBMITTED", "finance"));
        assertThrows(BusinessException.class, () -> OrderRules.next(kind, "DRAFT", "recheck"));
        assertThrows(BusinessException.class, () -> OrderRules.next(kind, "FINANCED", "unfactoryFinance"));
        assertEquals("APPROVED", OrderRules.next(kind, "APPROVED", "recheck"));
        assertEquals("APPROVED", OrderRules.next(kind, "APPROVED", "factoryFinance"));
    }

    /** 执行流程：模拟启用提交 -> 拒绝草稿直审 -> 关闭开关后仍允许撤回。 */
    @Test
    void submissionGate() {
        var row = new TradeOrderEntity();
        row.setStatus("DRAFT");
        when(settings.get(PurchasePolicies.SUBMIT)).thenReturn(false);
        assertThrows(BusinessException.class, () -> review.stage(row, "submit"));
        review.stage(row, "approve");
        when(settings.get(PurchasePolicies.SUBMIT)).thenReturn(true);
        review.stage(row, "submit");
        assertThrows(BusinessException.class, () -> review.stage(row, "approve"));
        row.setStatus("SUBMITTED");
        review.stage(row, "approve");
        when(settings.get(PurchasePolicies.SUBMIT)).thenReturn(false);
        review.stage(row, "withdraw");
    }

    /** 执行流程：双签前置 -> 授权复审 -> 工厂财审 -> 公司停用仍保持保护 -> 撤销后恢复调价。 */
    @Test
    void independentGatesAndReversals() {
        var row = new TradeOrderEntity();
        row.setStatus("APPROVED");
        when(settings.get(PurchasePolicies.RECHECK)).thenReturn(true);
        when(settings.get(PurchasePolicies.FACTORY)).thenReturn(true);
        assertThrows(BusinessException.class, () -> review.stage(row, "finance"));
        assertThrows(BusinessException.class, () -> review.stage(row, "recheck"));
        when(fields.canView("fabricPurchase", "recheckedAt")).thenReturn(true);
        review.stage(row, "recheck");
        assertNotNull(row.getRecheckedAt());
        assertThrows(BusinessException.class, () -> review.stage(row, "recheck"));
        assertThrows(BusinessException.class, () -> review.stage(row, "finance"));
        assertThrows(BusinessException.class, () -> review.stage(row, "factoryFinance"));
        when(fields.canView("fabricPurchase", "factoryFinancedAt")).thenReturn(true);
        review.stage(row, "factoryFinance");
        review.stage(row, "finance");
        when(settings.get(PurchasePolicies.RECHECK)).thenReturn(false);
        when(settings.get(PurchasePolicies.FACTORY)).thenReturn(false);
        assertThrows(BusinessException.class, () -> review.stage(row, "reject"));
        assertThrows(BusinessException.class, () -> review.stage(row, "unapprove"));
        review.stage(row, "unfactoryFinance");
        assertThrows(BusinessException.class, () -> review.stage(row, "reprice"));
        review.stage(row, "unrecheck");
        review.stage(row, "reprice");
        assertNull(row.getFactoryFinancedAt());
        assertNull(row.getRecheckedAt());
    }
}
