package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 公司、仓库、单据真实来源及权限边界。 */
class WarehouseMaterialPoliciesTest {
    private final AutomationService automation = mock(AutomationService.class);
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final OrderLineDao lines = mock(OrderLineDao.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final BasicWarehouseEntity warehouse = new BasicWarehouseEntity();
    private final TradeOrderEntity source = new TradeOrderEntity();
    private final TradeOrderEntity purchase = new TradeOrderEntity();
    private WarehouseMaterialPolicies policies;

    @BeforeAll
    static void prepareMappings() {
        var helper = new MapperBuilderAssistant(new MybatisConfiguration(), "warehouse-material-policies");
        TableInfoHelper.initTableInfo(helper, OrderLineEntity.class);
        TableInfoHelper.initTableInfo(helper, TradeOrderEntity.class);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        policies = new WarehouseMaterialPolicies(automation, warehouses, orders, lines, scopes, resolver, fields);
        when(automation.get(WarehouseMaterialPolicies.RESTRICT)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(scopes.query(any(LambdaQueryWrapper.class), eq(OrderKind.PRODUCTION_ORDER.scope), any()))
                .thenAnswer(call -> call.getArgument(0));
        warehouse.setId(10L);
        warehouse.setParentId(1L);
        warehouse.setEnabled(true);
        warehouse.setOrderMateClose(true);
        when(warehouses.shareByIds(List.of(10L))).thenReturn(List.of(warehouse));
        source.setId(11L);
        source.setStatus("CLOSED");
        when(orders.selectList(any())).thenReturn(List.of(source));
        purchase.setId(12L);
        purchase.setKind(OrderKind.FABRIC_PURCHASE.name());
        var line = new OrderLineEntity();
        line.setSourceOrderId(source.getId());
        when(lines.selectList(any())).thenReturn(List.of(line, line));
    }

    @AfterEach
    void clearUser() {
        RequestUtil.remove();
    }

    @Test
    void companyOffDoesNotLoadWarehouseOrOrders() {
        when(automation.get(WarehouseMaterialPolicies.RESTRICT)).thenReturn(false);
        policies.guardPurchase(purchase);
        policies.guardTransfer(10L, 11L);
        verifyNoInteractions(warehouses, orders, lines);
    }

    @Test
    void onlyControlledWarehouseBlocksClosedOrder() {
        warehouse.setOrderMateClose(false);
        policies.guardTransfer(10L, 11L);
        verifyNoInteractions(orders);
        warehouse.setOrderMateClose(true);
        var failure = assertThrows(BusinessException.class, () -> policies.guardTransfer(10L, 11L));
        assertTrue(failure.getMessage().contains("已结案"));
        source.setStatus("APPROVED");
        policies.guardTransfer(10L, 11L);
    }

    @Test
    void missingOrUnknownPurchaseWarehouseStillChecksDistinctOrders() {
        assertThrows(BusinessException.class, () -> policies.guardPurchase(purchase));
        purchase.setWarehouse("历史仓");
        assertThrows(BusinessException.class, () -> policies.guardPurchase(purchase));
        source.setStatus("FINANCED");
        policies.guardPurchase(purchase);
        verify(orders, times(3)).selectList(any());
    }

    @Test
    void unlinkedPurchasesDoNotGuessProductionFromTextAndAmbiguityFailsClosed() {
        purchase.setWarehouse("同名仓");
        when(warehouses.sharePurchaseMatches("同名仓")).thenReturn(List.of(warehouse, warehouse));
        assertThrows(BusinessException.class, () -> policies.guardPurchase(purchase));
        when(lines.selectList(any())).thenReturn(List.of());
        policies.guardPurchase(purchase);
        verify(warehouses).sharePurchaseMatches("同名仓");
        verifyNoInteractions(orders);
    }

    @Test
    void denyMissingOperationAndStatusRightsBeforeReadingOrder() {
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(21L)));
        assertThrows(BusinessException.class, () -> policies.guardTransfer(10L, 11L));
        when(fields.canView("productionOrder", "status")).thenReturn(false);
        assertThrows(BusinessException.class, () -> policies.guardPurchase(purchase));
        verifyNoInteractions(orders);
    }

    @Test
    void inboundUsesActualAccessoryPurchaseFieldAndCannotExposeHiddenSource() {
        var line = new OrderLineEntity();
        line.setOrderId(purchase.getId());
        policies.guardInbound(10L, line);
        verifyNoInteractions(warehouses, orders);
        line.setSourceOrderId(11L);
        purchase.setKind(OrderKind.ACCESSORY_PURCHASE.name());
        when(orders.selectById(purchase.getId())).thenReturn(purchase);
        when(fields.canView("accessoryPurchaseLine", "productionNo")).thenReturn(false);
        assertThrows(BusinessException.class, () -> policies.guardInbound(10L, line));
        verify(orders, never()).selectList(any());
        when(fields.canView("accessoryPurchaseLine", "productionNo")).thenReturn(true);
        assertThrows(BusinessException.class, () -> policies.guardInbound(10L, line));
        source.setStatus("APPROVED");
        policies.guardInbound(10L, line);
    }

    @Test
    void missingScopedOrderIsNotReportedAsClosed() {
        when(orders.selectList(any())).thenReturn(List.of());
        var failure = assertThrows(BusinessException.class, () -> policies.guardPurchase(purchase));
        assertFalse(failure.getMessage().contains("已结案"));
    }
}
