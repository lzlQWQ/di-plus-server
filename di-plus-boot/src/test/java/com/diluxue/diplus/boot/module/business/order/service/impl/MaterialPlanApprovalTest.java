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
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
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

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 计划审核、撤审和订单 BOM 自动采购的边界。 */
class MaterialPlanApprovalTest {
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final ProductionBomDao bom = mock(ProductionBomDao.class);
    private final MaterialItemDao materials = mock(MaterialItemDao.class);
    private final DemandLedger ledger = mock(DemandLedger.class);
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
        when(orders.update(eq(row), any())).thenAnswer(call -> {
            row.setVersion(row.getVersion() + 1);
            return 1;
        });
        when(ledger.balances(Set.of(4L), null, true)).thenReturn(used);
        when(settings.get(OrderBomPolicies.APPROVAL)).thenReturn(false);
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
