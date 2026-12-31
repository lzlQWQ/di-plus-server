package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.MaterialPlanActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeSourceDao;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicies;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.beans.factory.ObjectProvider;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 计划审核、撤审和订单 BOM 自动采购的边界。 */
class MaterialPlanApprovalTest {
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final ProductionBomDao bom = mock(ProductionBomDao.class);
    private final MaterialItemDao materials = mock(MaterialItemDao.class);
    private final DemandLedger ledger = mock(DemandLedger.class);
    private final NoticeSourceDao noticeSourceDao = mock(NoticeSourceDao.class);
    private final OrderReferences refs = mock(OrderReferences.class);
    private final AutomationService settings = mock(AutomationService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PurchaseAutomation purchases = mock(PurchaseAutomation.class);
    private final MaterialPlanService service = spy(new MaterialPlanService(orders, bom, null, ledger,
            mock(DataScopeOperations.class, call -> call.getArgument(0)), refs, fields, null, null));
    private final TradeOrderEntity row = new TradeOrderEntity();
    private final OrderActionDTO input = new OrderActionDTO();
    private final DemandLedger.Balances used = new DemandLedger.Balances();
    private final UserPermission permissions = new UserPermission();

    @BeforeEach
    void prepare() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "plan-approval"), TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "plan-material"), MaterialItemEntity.class);
        ReflectionTestUtils.setField(service, "automation", settings);
        ReflectionTestUtils.setField(service, "noticeSourceDao", noticeSourceDao);
        ReflectionTestUtils.setField(service, "materialItems", materials);
        ReflectionTestUtils.setField(service, "purchases", purchases);
        permissions.setPermissionList(List.of("order:productionorder:query", "order:productionorder:approve",
                "order:materialplan:autoHold", "order:materialplan:autoTransit", "order:materialplan:autoPurchase",
                "order:productionorder:transfer", "order:materialplan:query", "order:materialplan:approve",
                "order:materialplan:unapprove", "order:materialplan:transfer", "material:item:query", "material:accessory:query"));
        RequestUtil.setPermissionSource(() -> permissions);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(refs.productionSourceKeys(true)).thenReturn(Set.of("styleCode", "bom.specName", "bom.colorNumber", "bom.unitName"));
        row.setId(4L);
        row.setVersion(3);
        row.setOrderType("订单");
        row.setOrderNo("MO-4");
        row.setStatus("APPROVED");
        row.setMaterialPlanApproved(false);
        input.setId(4L);
        input.setVersion(3);
        when(orders.selectOne(any())).thenReturn(row);
        when(orders.materialProcessingClaim(anyLong(), any())).thenReturn(null);
        when(orders.update(eq(row), any())).thenAnswer(call -> {
            row.setVersion(row.getVersion() + 1);
            return 1;
        });
        when(ledger.balances(Set.of(4L), null, true)).thenReturn(used);
        when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(false);
        when(settings.get(OrderBomPolicies.CONFIRM_SCOPE)).thenReturn("2");
        when(settings.get(OrderBomPolicies.AUTO_APPROVE)).thenReturn(false);
        when(settings.get(OrderBomPolicies.HOLD)).thenReturn(false);
        when(settings.get(OrderBomPolicies.TRANSIT)).thenReturn(false);
        when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(false);
        when(settings.get(OrderBomPolicies.SCOPE)).thenReturn("0");
        when(settings.get(OrderBomPolicies.APPROVE_PURCHASE)).thenReturn(false);
    }

    @AfterEach
    void cleanup() {
        RequestUtil.remove();
    }

    @Test
    void disabledOrWaitingForSeparateReviewNeverCreatesPurchase() {
        PRODUCTION_ORDER.withTarget(() -> {
            service.onProductionApproved(row);
            when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(true);
            when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(true);
            service.onProductionApproved(row);
            return null;
        });
        verifyNoInteractions(bom, ledger, purchases);
    }

    @Test
    void unapprovedTypeAndMissingSourcePermissionCannotTriggerWrites() {
        when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(true);
        row.setOrderType("板单");
        PRODUCTION_ORDER.withTarget(() -> {
            service.onProductionApproved(row);
            when(settings.get(OrderBomPolicies.SCOPE)).thenReturn("1");
            permissions.setPermissionList(List.of("order:materialplan:query"));
            assertThrows(BusinessException.class, () -> service.onProductionApproved(row));
            return null;
        });
        verifyNoInteractions(bom, ledger, purchases);
    }

    @Test
    void staleVersionOrInvisibleStatusCannotApprove() {
        when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(true);
        input.setVersion(2);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.review(input, true)));
        input.setVersion(3);
        when(fields.canView("materialPlan", "approved")).thenReturn(false);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.review(input, true)));
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
        verifyNoInteractions(purchases);
    }

    @Test
    void manualTransferDoesNotConferAnyAutomaticAction() {
        permissions.setPermissionList(List.of("order:productionorder:query", "order:productionorder:approve",
                "order:productionorder:transfer", "order:materialplan:query", "order:materialplan:transfer"));
        when(bom.exists(any())).thenReturn(true);
        var plan = new MaterialPlanVO();
        plan.setLines(List.of(source(1L, true)));
        doReturn(Map.of(4L, plan)).when(service).completeDemand(Set.of(4L));
        for (var key : List.of(OrderBomPolicies.HOLD, OrderBomPolicies.TRANSIT, OrderBomPolicies.PURCHASE)) {
            when(settings.get(key)).thenReturn(true);
            var failure = assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> {
                service.onProductionApproved(row);
                return null;
            }));
            assertTrue(failure.getMessage().contains("缺少计划自动"));
            when(settings.get(key)).thenReturn(false);
        }
        verifyNoInteractions(ledger, purchases);
    }

    @Test
    void unapproveEvenWhenCompanySwitchIsOffRequiresReleasedClaims() {
        row.setMaterialPlanApproved(true);
        used.pending.put(new DemandLedger.Key(42L, "1"), BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.review(input, false)));
        used.pending.clear();
        used.purchased.put(new DemandLedger.Key(42L, "1"), BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.review(input, false)));
        used.purchased.clear();
        used.offsets.put(new DemandLedger.Key(42L, "1"), BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.review(input, false)));
        used.offsets.clear();
        assertEquals("4", PRODUCTION_ORDER.withTarget(() -> service.review(input, false)));
        assertFalse(row.getMaterialPlanApproved());
        assertEquals(4, row.getVersion());
    }

    /** 开启事后库存匹配 -> 仅读取已审核的选中配码和净额 -> 禁止重复及采购联动。 */
    @Test
    void selectedReservationUsesCurrentNetAndDoesNotPurchaseOrRepeat() {
        // 第一行已审，第二行保持未审。
        enableRows();
        row.setMaterialPlanRows(Set.of("42:1"));
        when(settings.get(OrderBomPolicies.HOLD)).thenReturn(true);
        when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(true);
        // 10 米需求已有 1 米申购，只有余下 9 米可匹配。
        used.pending.put(new DemandLedger.Key(42L, "1"), BigDecimal.ONE);
        var supply = mock(SupplyService.class);
        var provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(supply);
        ReflectionTestUtils.setField(service, "supply", provider);
        // 模拟匹配到 3 米，部分匹配仍保留剩余需求。
        doAnswer(call -> {
            List<MaterialPlanLineVO> selected = call.getArgument(1);
            assertEquals(1, selected.size());
            assertEquals(List.of("1"), selected.getFirst().getSourceLineIds());
            assertEquals(new BigDecimal("9"), selected.getFirst().getRemainingQty());
            selected.getFirst().setRemainingQty(new BigDecimal("6"));
            return null;
        }).when(supply).reservePlan(eq(row), anyList());
        var command = select(1);
        assertEquals("4", PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(command)));
        assertEquals(4, row.getVersion());
        assertEquals(Set.of("42:1"), row.getMaterialPlanRows());
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(command)));
        verify(supply, times(1)).reservePlan(eq(row), anyList());
        verifyNoInteractions(purchases);
    }

    /** 未勾选、跨单、未审、公司关闭、撤权、无余额或无可用批次时均不推进原单。 */
    @Test
    void matchingRejectsHiddenUnapprovedOrEmptyRows() {
        // 第一行已审但初始未启用库存或在途抵扣。
        enableRows();
        row.setMaterialPlanRows(Set.of("42:1"));
        var command = select(1);
        command.setRows(null);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(command)));
        for (long id : List.of(1L, 2L, 99L)) {
            assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(select(id))));
        }
        when(settings.get(OrderBomPolicies.HOLD)).thenReturn(true);
        var supply = mock(SupplyService.class);
        var provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(supply);
        ReflectionTestUtils.setField(service, "supply", provider);
        // 没有匹配结果时不能回报成功。
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(select(1))));
        used.offsets.put(new DemandLedger.Key(42L, "1"), BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(select(1))));
        used.offsets.clear();
        when(fields.canView("materialPlanLine", "remainingQty")).thenReturn(false);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(select(1))));
        verify(supply, times(1)).reservePlan(eq(row), anyList());
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
        verifyNoInteractions(purchases);
    }

    @Test
    void reviewSplitsByArchiveAndSupplierAndUsesUpdatedVersion() {
        when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(true);
        when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(true);
        var plan = new MaterialPlanVO();
        plan.setLines(List.of(source(1L, false), source(2L, false), source(3L, true)));
        doReturn(Map.of(4L, plan)).when(service).completeDemand(Set.of(4L));
        when(materials.selectList(any())).thenReturn(List.of(item(1L, 17L), item(2L, 19L))).thenReturn(List.of(item(3L, 17L)));
        assertEquals("4", PRODUCTION_ORDER.withTarget(() -> service.review(input, true)));
        assertTrue(row.getMaterialPlanApproved());
        var results = ArgumentCaptor.forClass(TradeOrderAddDTO.class);
        verify(purchases, times(2)).create(eq(FABRIC_PURCHASE), results.capture(), eq(false));
        verify(purchases).create(eq(ACCESSORY_PURCHASE), results.capture(), eq(false));
        assertEquals(List.of(17L, 19L, 17L), results.getAllValues().stream().map(TradeOrderAddDTO::getPartyId).toList());
        for (var draft : results.getAllValues()) assertEquals(4, draft.getLines().getFirst().getSourceOrderVersion());
        input.setVersion(4);
        assertThrows(BusinessException.class, () -> PRODUCTION_ORDER.withTarget(() -> service.review(input, true)));
        verifyNoMoreInteractions(purchases);
    }

    @Test
    void disabledPlanReviewCanStillCreateAndApproveFromMatchingSample() {
        row.setOrderType("板单");
        when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(true);
        when(settings.get(OrderBomPolicies.APPROVE_PURCHASE)).thenReturn(true);
        when(settings.get(OrderBomPolicies.SCOPE)).thenReturn("1");
        when(bom.exists(any())).thenReturn(true);
        var plan = new MaterialPlanVO();
        plan.setLines(List.of(source(1L, true)));
        doReturn(Map.of(4L, plan)).when(service).completeDemand(Set.of(4L));
        when(materials.selectList(any())).thenReturn(List.of(item(1L, 17L)));
        PRODUCTION_ORDER.withTarget(() -> {
            service.onProductionApproved(row);
            return null;
        });
        verify(purchases).create(eq(ACCESSORY_PURCHASE), any(), eq(true));
        verifyNoInteractions(orders);
    }

    @Test
    void exactLineSubtractsEachClaimOnceAndNeverReopensClosedRemainder() {
        var key = new DemandLedger.Key(42L, "1");
        used.pending.put(key, new BigDecimal("2.5"));
        used.purchased.put(key, BigDecimal.ONE);
        used.offsets.put(key, BigDecimal.ONE);
        used.issued.put(key, BigDecimal.ONE);
        used.purchased.put(new DemandLedger.Key(42L, "2"), BigDecimal.TEN);
        var source = source(1L, false);
        var item = MaterialPlanService.purchaseLine(row, source, used);
        assertEquals(new BigDecimal("5.5"), item.getQuantity());
        assertEquals(List.of("1"), item.getSourceLineIds());
        source.setPurchaseClosed(true);
        assertNull(MaterialPlanService.purchaseLine(row, source, used));
        source.setPurchaseClosed(false);
        used.offsets.put(key, BigDecimal.TEN);
        assertNull(MaterialPlanService.purchaseLine(row, source, used));
    }

    @Test
    void generatedOffsetsAreReadBackBeforePurchaseAndMissingSuppliersStayManual() {
        when(settings.get(OrderBomPolicies.TRANSIT)).thenReturn(true);
        when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(true);
        when(bom.exists(any())).thenReturn(true);
        var plan = new MaterialPlanVO();
        plan.setLines(List.of(source(1L, false), source(2L, false)));
        doReturn(Map.of(4L, plan)).when(service).completeDemand(Set.of(4L));
        when(materials.selectList(any())).thenReturn(List.of(item(1L, 17L), item(2L, null)));
        var supply = mock(SupplyService.class);
        var provider = mock(org.springframework.beans.factory.ObjectProvider.class);
        when(provider.getObject()).thenReturn(supply);
        ReflectionTestUtils.setField(service, "supply", provider);
        var key = new DemandLedger.Key(42L, "1");
        used.pending.put(key, BigDecimal.ONE);
        doAnswer(call -> {
            assertEquals(new BigDecimal("9"), plan.getLines().getFirst().getRemainingQty());
            used.offsets.put(key, new BigDecimal("5.0000000000"));
            return null;
        }).when(supply).reservePlan(row, plan.getLines());
        PRODUCTION_ORDER.withTarget(() -> {
            service.onProductionApproved(row);
            return null;
        });
        var draft = ArgumentCaptor.forClass(TradeOrderAddDTO.class);
        verify(purchases).create(eq(FABRIC_PURCHASE), draft.capture(), eq(false));
        assertEquals(1, draft.getValue().getLines().size());
        assertEquals(new BigDecimal("4"), draft.getValue().getLines().getFirst().getQuantity());
    }

    @Test
    void olderRequisitionDoesNotBypassEnabledReviewGate() {
        var guard = new DemandLedger(null, null, null, orders, null, null,
                mock(DataScopeOperations.class, call -> call.getArgument(0)), null, fields, refs, null);
        ReflectionTestUtils.setField(guard, "planSettings", settings);
        when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(true);
        when(refs.productionSourceKeys()).thenReturn(Set.of("orderQty", "sourceStyle", "productionBom", "bom.quantity",
                "bom.lossRate", "bom.materialId", "bom.unitName"));
        when(orders.selectList(any())).thenReturn(List.of(row));
        var item = new OrderLineEntity();
        item.setSourceOrderId(4L);
        item.setSourceBomId(42L);
        item.setRequisitionLineId(128L);
        var failure = assertThrows(BusinessException.class, () -> FABRIC_PURCHASE.withTarget(() -> {
            guard.reserve(new TradeOrderEntity(), List.of(item), List.of(), false);
            return null;
        }));
        assertTrue(failure.getMessage().contains("先审核订单物料计划"));
        // 已审的单一配码不能覆盖同一 BOM 尚未审核的其他配码。
        row.setMaterialPlanRows(Set.of("42:1"));
        item.setSourceLineIds(List.of("1", "2"));
        assertThrows(BusinessException.class, () -> FABRIC_PURCHASE.withTarget(() -> {
            guard.reserve(new TradeOrderEntity(), List.of(item), List.of(), false);
            return null;
        }));
    }

    @Test
    void explicitlyNullSelectionCannotBecomeWholeOrderApproval() throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var whole = mapper.readValue("{\"id\":\"4\",\"version\":3}", MaterialPlanActionDTO.class);
        assertNull(whole.getRows());
        assertThrows(com.fasterxml.jackson.databind.exc.InvalidNullException.class,
                () -> mapper.readValue("{\"id\":\"4\",\"version\":3,\"rows\":null}", MaterialPlanActionDTO.class));
    }

    private MaterialPlanActionDTO select(long lineId) {
        var action = new MaterialPlanActionDTO();
        action.setId(row.getId());
        action.setVersion(row.getVersion());
        var part = new MaterialPlanActionDTO.Row();
        part.setSourceBomId(42L);
        part.setSourceLineId(lineId);
        action.setRows(List.of(part));
        return action;
    }

    private void enableRows() {
        when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(true);
        when(settings.get(OrderBomPolicies.CONFIRM)).thenReturn(false);
        var plan = new MaterialPlanVO();
        plan.setLines(List.of(source(1L, false), source(2L, false)));
        doReturn(Map.of(4L, plan)).when(service).completeDemand(Set.of(4L));
    }

    @Test
    void processingRequiresEveryApplicableVariantButNotUnrelatedBillsOfMaterial() {
        enableRows();
        row.setMaterialPlanRows(Set.of("42:1"));
        assertThrows(BusinessException.class, () -> service.assertProcessingAllowed(4L, Set.of(42L)));
        row.setMaterialPlanRows(Set.of("42:1", "42:2"));
        assertEquals(2, service.assertProcessingAllowed(4L, Set.of(42L)).getLines().size());
        assertThrows(BusinessException.class, () -> service.assertProcessingAllowed(4L, Set.of(42L, 91L)));
        when(fields.canView("materialPlanLine", "approved")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.assertProcessingAllowed(4L, Set.of(42L)));
        when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(false);
        row.setMaterialPlanRows(Set.of());
        assertEquals(2, service.assertProcessingAllowed(4L, Set.of(42L)).getLines().size());
        when(orders.selectOne(any())).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.assertProcessingAllowed(4L, Set.of(42L)));
        permissions.setPermissionList(List.of("order:productionorder:query"));
        assertThrows(BusinessException.class, () -> service.assertProcessingAllowed(4L, Set.of(42L)));
    }

    @Test
    void processingOutputBlocksWholeAndSelectedRevocationUntilReleased() {
        enableRows();
        row.setMaterialPlanApproved(true);
        when(orders.materialProcessingClaim(4L, null)).thenReturn(1);
        when(orders.materialProcessingClaim(4L, Set.of(42L))).thenReturn(1, 1, null);
        PRODUCTION_ORDER.withTarget(() -> {
            assertThrows(BusinessException.class, () -> service.review(input, false));
            assertThrows(BusinessException.class, () -> service.review(select(1), false));
            assertThrows(BusinessException.class, () -> service.review(select(2), false));
            verify(orders, never()).update(any(TradeOrderEntity.class), any());
            assertTrue(row.getMaterialPlanApproved());
            service.review(select(2), false);
            assertEquals(Set.of("42:1"), row.getMaterialPlanRows());
            return null;
        });
    }

    @Test
    void processingMapperUsesOnlyLiveOutputAndFiltersBySelectedBom() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/business/order/TradeOrderDao.xml";
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream);
            new org.apache.ibatis.builder.xml.XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(TradeOrderDao.class.getName() + ".materialProcessingClaim");
        var args = new java.util.HashMap<String, Object>();
        args.put("orderId", 4L);
        args.put("bomIds", null);
        String whole = statement.getBoundSql(args).getSql();
        for (String clause : List.of("h.production_id=?", "h.kind='material'", "h.deleted=0", "h.status!='VOID'",
                "l.deleted=0", "l.line_type='OUTPUT'", "l.source_bom_id IS NOT NULL", "FOR SHARE")) {
            assertTrue(whole.contains(clause));
        }
        assertFalse(whole.contains("l.source_bom_id IN"));
        args.put("bomIds", Set.of(42L, 43L));
        var selected = statement.getBoundSql(args);
        assertTrue(selected.getSql().contains("l.source_bom_id IN"));
        assertEquals(3, selected.getParameterMappings().size());
    }

    @Test
    void inventoryAndTransitPoliciesRespectConfirmationStockAndSpareIndependently() {
        var one = source(1L, false);
        one.setMateSource("库存");
        var two = source(2L, false);
        two.setSpareFlag(true);
        var three = source(3L, false);
        var lines = List.of(one, two, three);
        row.setMaterialConfirmedRows(Set.of("42:1", "42:2"));
        when(settings.get(OrderBomPolicies.RESERVE_SCOPE)).thenReturn("1", "2", "3", "4", "4");
        assertSame(lines, service.reservationLines(row, lines));
        assertEquals(List.of(one, two), service.reservationLines(row, lines));
        assertEquals(List.of(two, three), service.reservationLines(row, lines));
        assertEquals(List.of(one), service.reservationLines(row, lines));
        when(fields.canView("productionOrderBom", "spareFlag")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.reservationLines(row, lines));
    }

    @Test
    void automaticConfirmationRunsBeforeReviewOnlyForAllowedOrderTypes() {
        enableRows();
        when(settings.get(OrderBomPolicies.CONFIRM)).thenReturn(true);
        when(settings.get(OrderBomPolicies.CONFIRM_SCOPE)).thenReturn("0");
        when(settings.get(ProductItemPolicies.CONFIRM)).thenReturn(true);
        when(settings.get(OrderBomPolicies.AUTO_APPROVE)).thenReturn(true);
        when(bom.exists(any())).thenReturn(true);
        when(orders.selectById(row.getId())).thenReturn(row);
        var provider = mock(org.springframework.beans.factory.ObjectProvider.class);
        when(provider.getObject()).thenReturn(service);
        ReflectionTestUtils.setField(service, "self", provider);
        PRODUCTION_ORDER.withTarget(() -> {
            var denied = assertThrows(BusinessException.class, () -> service.onProductionApproved(row));
            assertTrue(denied.getMessage().contains("自动确认备料权限"));
            var granted = new java.util.ArrayList<>(permissions.getPermissionList());
            granted.addAll(List.of("order:materialplan:confirm", "order:materialplan:autoConfirm"));
            permissions.setPermissionList(granted);
            service.onProductionApproved(row);
            assertEquals(5, row.getVersion());
            assertEquals(Set.of("42:1", "42:2"), row.getMaterialConfirmedRows());
            assertTrue(row.getMaterialPlanApproved());
            return null;
        });
        verifyNoInteractions(purchases);
    }

    @Test
    void orderTypeOutsideConfirmationScopeMayStillReview() {
        enableRows();
        when(settings.get(OrderBomPolicies.CONFIRM)).thenReturn(true);
        when(settings.get(OrderBomPolicies.CONFIRM_SCOPE)).thenReturn("1");
        PRODUCTION_ORDER.withTarget(() -> service.review(select(1), true));
        assertTrue(row.planApproved(42L, "1"));
        assertNull(row.getMaterialConfirmedRows());
    }

    @Test
    void confirmAndReviewRequireSeparatePermissionsAndExactKeys() {
        enableRows();
        when(settings.get(OrderBomPolicies.CONFIRM)).thenReturn(true);
        when(settings.get(OrderBomPolicies.AUTO_APPROVE)).thenReturn(true);
        PRODUCTION_ORDER.withTarget(() -> {
            service.onProductionApproved(row);
            assertThrows(BusinessException.class, () -> service.confirm(select(1), true));
            assertThrows(BusinessException.class, () -> service.review(select(1), true));
            var granted = new java.util.ArrayList<>(permissions.getPermissionList());
            granted.addAll(List.of("order:materialplan:confirm", "order:materialplan:unconfirm"));
            permissions.setPermissionList(granted);
            assertThrows(BusinessException.class, () -> service.confirm(select(3), true));
            var stale = select(1);
            service.confirm(select(1), true);
            assertTrue(row.planLocked());
            assertThrows(BusinessException.class, () -> service.review(stale, true));
            assertThrows(BusinessException.class, () -> service.review(select(2), true));
            service.review(select(1), true);
            assertThrows(BusinessException.class, () -> service.confirm(select(1), false));
            assertFalse(row.getMaterialPlanApproved());
            assertTrue(row.planApproved(42L, "1"));
            assertFalse(row.planApproved(42L, "2"));
            assertFalse(row.planApproved(43L, "1"));
            when(settings.get(OrderBomPolicies.CONFIRM)).thenReturn(false);
            when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(false);
            service.review(select(1), false);
            service.confirm(select(1), false);
            assertFalse(row.planLocked());
            return null;
        });
        verifyNoInteractions(purchases);
    }

    /** 只保护仍被通知或未过账领料引用的配码，全部退清后恢复原有净领退口径。 */
    @Test
    void pendingIssueProtectsWholePlanAndReferencedRowOnly() {
        enableRows();
        var grants = new java.util.ArrayList<>(permissions.getPermissionList());
        grants.add("order:materialplan:unconfirm");
        permissions.setPermissionList(grants);
        row.setMaterialPlanApproved(true);
        row.setMaterialConfirmedRows(Set.of("42:1", "42:2"));
        var claim = new NoticeLine();
        claim.bomId = 42L;
        claim.styleLineId = 1L;
        when(noticeSourceDao.pendingIssues(4L)).thenReturn(List.of(claim));
        PRODUCTION_ORDER.withTarget(() -> {
            assertThrows(BusinessException.class, () -> service.review(input, false));
            assertThrows(BusinessException.class, () -> service.review(select(1), false));
            verify(orders, never()).update(eq(row), any());
            service.review(select(2), false);
            assertEquals(Set.of("42:1"), row.getMaterialPlanRows());
            // 另一个配码可单独撤审，但相同 BOM 仍有尚未处理的领料时不能解除来源行。
            when(noticeSourceDao.pendingIssues(4L)).thenReturn(List.of());
            service.review(select(1), false);
            when(noticeSourceDao.pendingIssues(4L)).thenReturn(List.of(claim));
            assertThrows(BusinessException.class, () -> service.confirm(select(1), false));
            service.confirm(select(2), false);
            assertEquals(Set.of("42:1"), row.getMaterialConfirmedRows());
            when(noticeSourceDao.pendingIssues(4L)).thenReturn(List.of());
            used.issued.put(new DemandLedger.Key(42L, "1"), BigDecimal.ZERO);
            service.confirm(select(1), false);
            assertFalse(row.planLocked());
            return null;
        });
        verify(orders, times(4)).update(eq(row), any());
        verifyNoInteractions(purchases);
    }

    @Test
    void fullyTransferredReservationStillProtectsItsOwnRowUntilReleased() {
        enableRows();
        var granted = new java.util.ArrayList<>(permissions.getPermissionList());
        granted.add("order:materialplan:unconfirm");
        permissions.setPermissionList(granted);
        row.setMaterialPlanApproved(true);
        row.setMaterialConfirmedRows(Set.of("42:1", "42:2"));
        var key = new DemandLedger.Key(42L, "1");
        // 在途或现货全部转拨后，原键保留，抵扣净量为零。已退清的领料不应另外阻止撤审。
        used.offsets.put(key, BigDecimal.ZERO);
        used.issued.put(key, BigDecimal.ZERO);
        PRODUCTION_ORDER.withTarget(() -> {
            assertThrows(BusinessException.class, () -> service.review(input, false));
            var selection = select(2);
            selection.setRows(List.of(selection.getRows().getFirst(), select(1).getRows().getFirst()));
            assertThrows(BusinessException.class, () -> service.review(selection, false));
            assertTrue(row.getMaterialPlanApproved());
            verify(orders, never()).update(eq(row), any());
            service.review(select(2), false);
            assertEquals(Set.of("42:1"), row.getMaterialPlanRows());
            used.offsets.clear();
            service.review(select(1), false);
            // 免审公司也可办理历史取消确认，仍须核对这段时间内形成的新占用。
            when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(false);
            used.offsets.put(key, BigDecimal.ZERO);
            assertThrows(BusinessException.class, () -> service.confirm(select(1), false));
            service.confirm(select(2), false);
            assertEquals(Set.of("42:1"), row.getMaterialConfirmedRows());
            used.offsets.clear();
            service.confirm(select(1), false);
            assertFalse(row.planLocked());
            return null;
        });
        verify(orders, times(4)).update(eq(row), any());
        verifyNoInteractions(purchases);
    }

    @Test
    void rejectInvalidOrDuplicateKeysAndRevokeOnlyUnoccupiedLines() {
        enableRows();
        row.setMaterialPlanApproved(true);
        used.offsets.put(new DemandLedger.Key(42L, "1"), BigDecimal.ONE);
        PRODUCTION_ORDER.withTarget(() -> {
            var action = select(2);
            var part = action.getRows().getFirst();
            action.setRows(List.of(part, part));
            assertThrows(BusinessException.class, () -> service.review(action, false));
            assertThrows(BusinessException.class, () -> service.review(select(1), false));
            service.review(select(2), false);
            assertFalse(row.getMaterialPlanApproved());
            assertEquals(Set.of("42:1"), row.getMaterialPlanRows());
            when(fields.canView("materialPlanLine", "approved")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.review(select(2), true));
            return null;
        });
        verify(orders, times(1)).update(eq(row), any());
    }

    @Test
    void completingPartialApprovalNeverPurchasesThePreviouslyApprovedLineAgain() {
        enableRows();
        when(settings.get(OrderBomPolicies.PURCHASE)).thenReturn(true);
        when(materials.selectList(any())).thenReturn(List.of(item(1L, 17L))).thenReturn(List.of(item(2L, 17L)));
        PRODUCTION_ORDER.withTarget(() -> {
            service.review(select(1), true);
            var all = select(1);
            all.setRows(null);
            service.review(all, true);
            return null;
        });
        assertTrue(row.getMaterialPlanApproved());
        assertTrue(row.getMaterialPlanRows().isEmpty());
        var drafts = ArgumentCaptor.forClass(TradeOrderAddDTO.class);
        verify(purchases, times(2)).create(eq(FABRIC_PURCHASE), drafts.capture(), eq(false));
        assertEquals(List.of("1", "2"), drafts.getAllValues().stream().flatMap(draft -> draft.getLines().stream())
                .flatMap(line -> line.getSourceLineIds().stream()).toList());
    }

    private MaterialPlanLineVO source(Long id, boolean accessory) {
        var source = new MaterialPlanLineVO();
        source.setItemId(id);
        source.setAccessoryFlag(accessory);
        source.setSourceBomId(42L);
        source.setSourceLineIds(List.of(id.toString()));
        source.setPlannedQty(BigDecimal.TEN);
        return source;
    }

    private MaterialItemEntity item(Long id, Long supplier) {
        var item = new MaterialItemEntity();
        item.setId(id);
        item.setSupplierId(supplier);
        return item;
    }
}
