package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import com.diluxue.diplus.boot.module.business.order.domain.dto.RequisitionPurchaseDTO.Selection;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class PurchaseAutomationTest {
    /** 审核自动拆单优先行供应商，仅单头同供应商可沿用原价，行字段不可见时整批失败。 */
    @Test
    void automaticTransferUsesSuggestedSupplierAndRequiresReadAccess() {
        var settings = mock(AutomationService.class);
        when(settings.get(PurchasePolicies.GENERATE)).thenReturn(true);
        when(settings.get(PurchasePolicies.APPROVE)).thenReturn(true);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        var request = new TradeOrderEntity();
        request.setKind(FABRIC_REQUISITION.name());
        request.setStatus("APPROVED");
        request.setId(8L);
        request.setPartyId(5L);
        var lines = List.of(requestLine(), requestLine(), requestLine());
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            line.setId((long) i + 1);
            line.setPrice(BigDecimal.TEN);
            if (i != 1) line.setSuggestedSupplierId(9L);
        }
        var drafts = new ArrayList<TradeOrderAddDTO>();
        var service = new PurchaseAutomation(settings, fields, null, mock(DemandLedger.class), null, null, null, mock(SrmSelectionService.class)) {
            @Override
            public String create(OrderKind target, TradeOrderAddDTO input, boolean approve) {
                assertEquals(FABRIC_PURCHASE, target);
                assertTrue(approve);
                drafts.add(input);
                return Integer.toString(drafts.size());
            }
        };
        var permission = new UserPermission();
        String prefix = "order:fabricrequisition:";
        permission.setPermissionList(List.of(prefix + "query", prefix + "transfer", prefix + "approve", prefix + "autoPurchase"));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            FABRIC_REQUISITION.withTarget(() -> {
                service.requisition(request, lines);
                assertEquals(2, drafts.size());
                assertEquals(9L, drafts.getFirst().getPartyId());
                assertEquals(2, drafts.getFirst().getLines().size());
                assertNull(drafts.getFirst().getLines().getFirst().getPrice());
                assertEquals(5L, drafts.getLast().getPartyId());
                assertEquals(BigDecimal.TEN, drafts.getLast().getLines().getFirst().getPrice());
                when(fields.canView("fabricRequisitionLine", "suggestedSupplierId")).thenReturn(false);
                assertThrows(BusinessException.class, () -> service.requisition(request, lines));
                assertEquals(2, drafts.size());
                return null;
            });
        } finally {
            RequestUtil.remove();
        }
    }

    /** 已确认的超裁 2 件 × 单耗 3 × 1.05，按原配码与用料扣除 4 米已有补料。 */
    @Test
    void cutExcessRequiresExactSourceAndSubtractsPreviousClaims() {
        var cut = new CuttingService.Excess(12L, "CUT", 7L, 9L, new BigDecimal("2"), 1, 31L, 45L);
        var bom = new ProductionBomEntity();
        bom.setOrderId(31L);
        bom.setMaterialId(33L);
        bom.setUnitName("米");
        bom.setQuantity(new BigDecimal("3"));
        bom.setLossRate(new BigDecimal("5"));
        var line = requestLine();
        line.setItemId(33L);
        line.setUnitName("米");
        line.setSourceOrderId(31L);
        line.setSourceLineIds(List.of("45"));
        line.setCuttingPlanId(12L);
        line.setCuttingPlanVersion(1);
        line.setQuantity(new BigDecimal("2.30"));
        var prior = new BigDecimal("4");
        assertDoesNotThrow(() -> DemandLedger.validateExcess(line, cut, bom, prior));
        line.setQuantity(new BigDecimal("2.30000001"));
        assertThrows(BusinessException.class, () -> DemandLedger.validateExcess(line, cut, bom, prior));
        line.setQuantity(BigDecimal.ONE);
        line.setSourceLineIds(List.of("46"));
        assertThrows(BusinessException.class, () -> DemandLedger.validateExcess(line, cut, bom, prior));
        line.setSourceLineIds(List.of("45"));
        line.setCuttingPlanVersion(0);
        assertThrows(BusinessException.class, () -> DemandLedger.validateExcess(line, cut, bom, prior));
        line.setCuttingPlanVersion(1);
        bom.setSpecName("18支");
        assertThrows(BusinessException.class, () -> DemandLedger.validateExcess(line, cut, bom, prior));
        line.setSpec("18支");
        bom.setColorNumber("蓝（B2）");
        assertThrows(BusinessException.class, () -> DemandLedger.validateExcess(line, cut, bom, prior));
        line.setColorCode("B2");
        assertDoesNotThrow(() -> DemandLedger.validateExcess(line, cut, bom, prior));
    }

    /** 转换使用已锁来源行、已占用量和目标字段权限，换供应商不沿用原价。 */
    @Test
    void buildsDraftsFromLockedSourcesAndFiltersUnauthorizedDescriptions() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("fabricPurchaseLineCreate", "purpose")).thenReturn(false);
        var row = new TradeOrderEntity();
        row.setId(8L);
        row.setPartyId(5L);
        var first = requestLine();
        first.setId(1L);
        first.setPrice(BigDecimal.TEN);
        first.setPurpose("样衣");
        first.setSpec("A");
        first.setItemId(12L);
        var second = requestLine();
        second.setId(2L);
        second.setItemId(16L);
        var occupied = new OrderLineEntity();
        occupied.setRequisitionLineId(1L);
        occupied.setQuantity(BigDecimal.ONE);
        var ledger = mock(DemandLedger.class);
        when(ledger.transfers(Set.of(1L, 2L), null, true)).thenReturn(List.of(occupied));
        var drafts = new ArrayList<TradeOrderAddDTO>();
        var service = new PurchaseAutomation(null, fields, null, ledger, null, null, null, mock(SrmSelectionService.class)) {
            @Override
            public String create(OrderKind target, TradeOrderAddDTO input, boolean approve) {
                assertEquals(ACCESSORY_PURCHASE, target);
                assertFalse(approve);
                drafts.add(input);
                return Integer.toString(drafts.size());
            }
        };
        var input = List.of(select(1L, 24L, "2.5", "1.00"), select(2L, 6L, "10", "0"));
        // 拆分时逐行保留选商确认，不把第一行的限制理由带到其余行。
        input.getFirst().setSelectionConfirmed(true);
        input.getFirst().setSelectionReason("限量补单");
        input.getFirst().setSelectionStamp("line-1");
        assertEquals(List.of("1", "2"), ACCESSORY_REQUISITION.withTarget(() ->
                service.purchaseBySupplier(row, List.of(first, second), input)));
        assertEquals(24L, drafts.getFirst().getPartyId());
        assertEquals(6L, drafts.getLast().getPartyId());
        var line = drafts.getFirst().getLines().getFirst();
        assertTrue(line.getSelectionConfirmed());
        assertEquals("限量补单", line.getSelectionReason());
        assertEquals("line-1", line.getSelectionStamp());
        assertNull(drafts.getLast().getLines().getFirst().getSelectionConfirmed());
        assertNull(drafts.getLast().getLines().getFirst().getSelectionReason());
        assertNull(drafts.getLast().getLines().getFirst().getSelectionStamp());
        assertEquals(1L, line.getRequisitionLineId());
        assertEquals(12L, line.getItemId());
        assertEquals("A", line.getSpec());
        assertEquals(new BigDecimal("2.5"), line.getQuantity());
        assertNull(line.getPurpose());
        assertNull(line.getPrice());
        assertEquals(BigDecimal.TEN, first.getPrice());
        assertEquals(5L, row.getPartyId());
    }

    /** 相同供应商合并，保留首次出现顺序和每行本次数量。 */
    @Test
    void groupsFollowSupplierOrderAndRespectPartialAmounts() {
        var lines = Map.of(1L, requestLine(), 2L, requestLine(), 3L, requestLine());
        var first = select(1L, 24L, "0.00000001", "9.99999999");
        var next = select(2L, 6L, "2.6", "0.00");
        var last = select(3L, 24L, "7.1", "0");
        var groups = PurchaseAutomation.groupSelections(8L, lines, Map.of(1L, new BigDecimal("9.99999999")),
                List.of(first, next, last));
        assertEquals(List.of(24L, 6L), List.copyOf(groups.keySet()));
        assertEquals(List.of(first, last), groups.get(24L));
        assertEquals(List.of(next), groups.get(6L));
    }

    /** 占用增加或释放、重复行、越量、跨单、余料结案均不能只保存前面有效行。 */
    @Test
    void rejectsConflictsBeforeWritingAnyDraft() {
        var line = requestLine();
        var rows = Map.of(1L, requestLine(), 2L, line);
        var used = Map.of(2L, new BigDecimal("3"));
        var first = select(1L, 24L, "5", "0");
        var second = select(2L, 6L, "7", "3");
        for (var invalid : List.of(select(2L, 6L, "1", "2"), select(2L, 6L, "1", "4"),
                select(2L, 6L, "7.00000001", "3"), select(2L, 6L, "0", "3"),
                select(1L, 6L, "1", "0"), select(3L, 6L, "1", "0"))) {
            assertThrows(BusinessException.class,
                    () -> PurchaseAutomation.groupSelections(8L, rows, used, List.of(first, invalid)));
        }
        line.setOrderId(9L);
        assertThrows(BusinessException.class, () -> PurchaseAutomation.groupSelections(8L, rows, used, List.of(first, second)));
        line.setOrderId(8L);
        line.setClosedByPurchaseId(5L);
        assertThrows(BusinessException.class, () -> PurchaseAutomation.groupSelections(8L, rows, used, List.of(first, second)));
    }

    private static OrderLineEntity requestLine() {
        var line = new OrderLineEntity();
        line.setOrderId(8L);
        line.setQuantity(BigDecimal.TEN);
        return line;
    }

    private static Selection select(Long id, Long partyId, String quantity, String purchased) {
        var row = new Selection();
        row.setId(id);
        row.setPartyId(partyId);
        row.setQuantity(new BigDecimal(quantity));
        row.setPurchasedQuantity(new BigDecimal(purchased));
        return row;
    }

    /** 先模拟两个不同物料的唯一候选 -> 缺少一个时拒绝整批 -> 补齐后验证分单，仍无自动低等级确认。 */
    @Test
    void noSuggestionRequiresUniqueEligibleSupplierForEachItem() {
        // 仅开自动采购，后续不启用自动审核。
        var settings = mock(AutomationService.class);
        when(settings.get(PurchasePolicies.GENERATE)).thenReturn(true);
        when(settings.get(PurchasePolicies.APPROVE)).thenReturn(false);
        // 允许本次测试读取来源明细和写入采购单。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        // 第二行初次查询无唯一候选，不能复用第一行的唯一供方。
        var srm = mock(SrmSelectionService.class);
        when(srm.enabled("PURCHASE")).thenReturn(true);
        when(srm.uniqueSuppliers(Set.of(101L, 102L))).thenReturn(Map.of(101L, 7L))
                .thenReturn(Map.of(101L, 7L, 102L, 8L));
        // 避免实际写库，仅接收经自动转单选择后的采购草稿。
        var drafts = new ArrayList<TradeOrderAddDTO>();
        var service = new PurchaseAutomation(settings, fields, null, mock(DemandLedger.class), null, null, null, srm) {
            /** 核对入口 -> 留存实际草稿 -> 模拟返回主键。 */
            @Override
            public String create(OrderKind target, TradeOrderAddDTO input, boolean approve) {
                assertEquals(FABRIC_PURCHASE, target);
                assertFalse(approve);
                drafts.add(input);
                return Integer.toString(drafts.size());
            }
        };
        // 没有单头建议和行建议，两个不同物料均有采购余量。
        var request = new TradeOrderEntity();
        request.setKind(FABRIC_REQUISITION.name());
        request.setStatus("APPROVED");
        request.setId(8L);
        var rows = List.of(requestLine(), requestLine());
        for (int index = 0; index < rows.size(); index++) {
            rows.get(index).setId(index + 1L);
            rows.get(index).setItemId(index + 101L);
            rows.get(index).setPositionNo(index + 1);
        }
        // 授予原申购权限，通过真实入口切换核对上下文。
        var permission = new UserPermission();
        String prefix = PurchaseAutomation.prefix(FABRIC_REQUISITION);
        permission.setPermissionList(List.of(prefix + "query", prefix + "transfer", prefix + "approve", prefix + "autoPurchase"));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            FABRIC_REQUISITION.withTarget(() -> {
                // 缺少第二个唯一候选时，第一行也不能建单。
                assertThrows(BusinessException.class, () -> service.requisition(request, rows));
                assertTrue(drafts.isEmpty());
                // 再次转单以本次可见候选分别拆出两家供方。
                service.requisition(request, rows);
                assertEquals(List.of(7L, 8L), drafts.stream().map(TradeOrderAddDTO::getPartyId).toList());
                drafts.forEach(draft -> {
                    assertNull(draft.getSelectionConfirmed());
                    assertNull(draft.getLines().getFirst().getSelectionConfirmed());
                });
                return null;
            });
        } finally {
            // 不把测试权限带到其他用例。
            RequestUtil.remove();
        }
    }

    /** 验证采购提交 -> 生效 -> 撤审 -> 重新生效 -> 审后退回；履约及未生效拒绝不重复记账。 */
    @Test
    void selectionEventsFollowEffectivePurchaseRatherThanCompletionOrFinance() {
        // 只运行状态机最终分发，不依赖数据库。
        var srm = mock(SrmSelectionService.class);
        var service = new TradeOrderServiceImpl(null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "selection", srm);
        // 已过状态机的原单和逐行明细。
        var header = new TradeOrderEntity();
        var rows = List.of(requestLine());
        // 未审批的撤回、作废或退回以及履约动作都不改变有效次数。
        Map.of("withdraw", "SUBMITTED", "reject", "SUBMITTED", "finance", "APPROVED", "recheck", "APPROVED",
                "reopen", "CLOSED", "close", "FINANCED").forEach((action, previous) ->
                ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, previous, action));
        verifyNoInteractions(srm);
        // 作废按原行检查可冲销事实；恢复草稿只查询资格，重新审批要使用同一行。
        ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, "DRAFT", "cancel");
        ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, "CANCELLED", "restore");
        verify(srm).suggest(header, rows);
        ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, "DRAFT", "submit");
        ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, "SUBMITTED", "approve");
        ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, "APPROVED", "unapprove");
        ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, "DRAFT", "approve");
        ReflectionTestUtils.invokeMethod(service, "recordPurchaseSelection", header, rows, "APPROVED", "reject");
        // 同一个引用按时间先后交给选商服务。
        var ordered = inOrder(srm);
        for (var event : List.of("REVERSE", "SUBMIT", "EFFECTIVE", "REVERSE", "EFFECTIVE", "REVERSE")) {
            ordered.verify(srm).purchase(header, rows, event, null, null);
        }
        verifyNoMoreInteractions(srm);
    }

    /** 手工转单不自动取得自动执行权，面辅两类也不能互用。 */
    @Test
    void automaticTransferRequiresSeparateGrant() {
        for (var kind : List.of(FABRIC_REQUISITION, ACCESSORY_REQUISITION)) {
            var prefix = PurchaseAutomation.prefix(kind);
            var grants = new java.util.HashSet<>(List.of(prefix + "query", prefix + "approve", prefix + "transfer"));
            assertFalse(PurchaseAutomation.canGenerate(kind, grants::contains));
            grants.add(prefix + "autoPurchase");
            assertTrue(PurchaseAutomation.canGenerate(kind, grants::contains));
            assertFalse(PurchaseAutomation.canGenerate(kind.accessory() ? FABRIC_REQUISITION : ACCESSORY_REQUISITION, grants::contains));
            grants.remove(prefix + "transfer");
            assertFalse(PurchaseAutomation.canGenerate(kind, grants::contains));
        }
    }

    /** 角色只能看到高价报价时拒绝审核，不能让收缩数据范围提高允许单价。 */
    @Test
    void partialRoleCannotDiscardLowerQuote() {
        assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,
                () -> PurchaseReview.requireCompleteQuotes(1, 2));
        assertDoesNotThrow(() -> PurchaseReview.requireCompleteQuotes(2, 2));
        assertDoesNotThrow(() -> PurchaseReview.requireCompleteQuotes(0, 0));
    }
    /** 采购草稿创建后再走审核异常，必须把生产来源、申购及线程入口上下文原样恢复。 */
    @Test
    void nestedPurchaseFailureRestoresContext() {
        var original = OrderKind.current();
        PRODUCTION_ORDER.withTarget(() -> {
            assertThrows(IllegalStateException.class, () -> ACCESSORY_REQUISITION.withTarget(() -> {
                assertEquals(ACCESSORY_REQUISITION, OrderKind.current());
                return ACCESSORY_PURCHASE.withTarget(() -> {
                    assertEquals(ACCESSORY_PURCHASE, OrderKind.current());
                    throw new IllegalStateException("审批失败");
                });
            }));
            assertEquals(PRODUCTION_ORDER, OrderKind.current());
            return null;
        });
        assertSame(original, OrderKind.current());
    }

    /** 小数余量正边界以及单据单独勾选的优先级。 */
    @Test
    void strictRemainderAndDisabledCompanyThreshold() {
        var threshold = new BigDecimal("1.0000");
        assertFalse(PurchaseReview.closeable(BigDecimal.ONE, threshold, false));
        assertFalse(PurchaseReview.closeable(BigDecimal.TEN, threshold, false));
        assertFalse(PurchaseReview.closeable(BigDecimal.ZERO, threshold, true));
        assertFalse(PurchaseReview.closeable(BigDecimal.ONE, BigDecimal.ZERO, false));
        assertTrue(PurchaseReview.closeable(new BigDecimal("0.99999999"), threshold, false));
        assertTrue(PurchaseReview.closeable(BigDecimal.TEN, BigDecimal.ZERO, true));
    }

    /** 只有正数用料价或成本价生效。禁止以浮点误差放行超价。 */
    @Test
    void positiveLimitAndExactDecimals() {
        var price = new BigDecimal("1.00000001");
        assertTrue(PurchaseReview.exceeds(price, BigDecimal.ONE));
        assertFalse(PurchaseReview.exceeds(price, new BigDecimal("1.000000010")));
        assertFalse(PurchaseReview.exceeds(price, null));
        assertFalse(PurchaseReview.exceeds(price, BigDecimal.ZERO));
        assertFalse(PurchaseReview.exceeds(null, BigDecimal.ONE));
    }

    /** 同款不同订单或规格不串价。订单报价优先，其次款号。缺少报价的款号按零控制。 */
    @Test
    void productionQuoteBeforeStyleWithExactSpec() {
        var key = new PurchaseReview.QuoteKey(1L, "A");
        var other = new PurchaseReview.QuoteKey(1L, "B");
        var docs = List.of(quote(1L, 8L, 15L), quote(2L, 8L, 15L), quote(3L, 8L, null));
        var values = Map.of(1L, Map.of(key, BigDecimal.TEN), 2L, Map.of(key, BigDecimal.valueOf(8)),
                3L, Map.of(key, BigDecimal.ONE, other, BigDecimal.ONE));
        assertEquals(BigDecimal.valueOf(8), PurchaseReview.quoteLimit(15L,8L,key,docs,values));
        assertNull(PurchaseReview.quoteLimit(15L,8L,other,docs,values));
        assertEquals(BigDecimal.ONE, PurchaseReview.quoteLimit(20L,8L,key,docs,values));
        assertEquals(BigDecimal.ZERO, PurchaseReview.quoteLimit(20L,8L,other,docs,values));
        assertEquals(BigDecimal.ZERO, PurchaseReview.quoteLimit(20L,9L,key,docs,values));
    }

    private static SampleDocument quote(Long id, Long style, Long production) {
        var doc = new SampleDocument();
        doc.id = id;
        doc.styleId = style;
        doc.productionOrderId = production;
        return doc;
    }
}
