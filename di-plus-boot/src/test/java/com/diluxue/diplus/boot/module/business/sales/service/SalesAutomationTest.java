package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionBomVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesProductionDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import jakarta.validation.Validator;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 自动化默认值、按款分单和确定性配货。 */
class SalesAutomationTest {
    @BeforeAll
    static void initializeMaterialColumns() {
        if (TableInfoHelper.getTableInfo(ProductItemMaterialEntity.class) == null) {
            var helper = new MapperBuilderAssistant(new MybatisConfiguration(), "sales-production-bom");
            helper.setCurrentNamespace(ProductItemMaterialDao.class.getName());
            TableInfoHelper.initTableInfo(helper, ProductItemMaterialEntity.class);
        }
    }

    private SalesLine line(long id, long sku, String po, String quantity) {
        var line = new SalesLine();
        line.id = id;
        line.skuId = sku;
        line.po = po;
        line.quantity = new BigDecimal(quantity);
        return line;
    }

    @Test
    void disabledDoesNotInspectDownstreamPermissionsOrRows() {
        var settings = mock(AutomationService.class);
        var sales = mock(SalesService.class);
        var stock = mock(StockService.class);
        when(settings.get(SalesPolicies.PRODUCTION)).thenReturn(false);
        when(settings.get(SalesPolicies.ALLOCATE)).thenReturn(false);
        var automation = new SalesAutomation(settings, sales, null, null, null, null, null, stock, null, null, null, null, null);
        automation.approved(new SalesOrder(), List.of());
        verifyNoInteractions(sales, stock);
    }

    @Test
    void missingTargetPermissionStopsBeforeCreatingProductionAndRestoresContext() {
        var settings = mock(AutomationService.class);
        var sales = mock(SalesService.class);
        var trade = mock(TradeOrderService.class);
        var product = new ProductCustomerPriceVO();
        product.setSkuId(11L);
        product.setItemId(90L);
        when(settings.get(SalesPolicies.PRODUCTION)).thenReturn(true);
        when(sales.authorized(anyString())).thenReturn(true);
        when(sales.products(List.of(11L), null, true, true, false)).thenReturn(List.of(product));
        var automation = new SalesAutomation(settings, sales, trade, null, null, null, null, null, null, null, null, null, null);
        var before = OrderKind.current();
        assertThrows(BusinessException.class, () -> automation.approved(new SalesOrder(), List.of(line(8, 11, "P1", "5"))));
        assertSame(before, OrderKind.current());
        verifyNoInteractions(trade);
    }

    @Test
    void generatedDraftBindsActualTargetLineAndDoesNotApproveWithoutSwitch() {
        var settings = mock(AutomationService.class);
        var sales = mock(SalesService.class);
        var trade = mock(TradeOrderService.class);
        var saved = mock(OrderLineDao.class);
        var links = mock(SalesProductionDao.class);
        var fields = mock(FieldAccess.class);
        var product = new ProductCustomerPriceVO();
        product.setSkuId(11L);
        product.setItemId(90L);
        var target = new OrderLineEntity();
        target.setId(100L);
        when(settings.get(SalesPolicies.PRODUCTION)).thenReturn(true);
        when(settings.get(SalesPolicies.APPROVE_PRODUCTION)).thenReturn(false);
        when(settings.get(SalesPolicies.ALLOCATE)).thenReturn(false);
        when(sales.authorized(anyString())).thenReturn(true);
        when(sales.granted(anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(sales.products(List.of(11L), null, true, true, false)).thenReturn(List.of(product));
        when(trade.create(any())).thenAnswer(invocation -> {
            assertSame(OrderKind.PRODUCTION_ORDER, OrderKind.current());
            return "91";
        });
        when(saved.selectList(any())).thenReturn(List.of(target));
        when(links.insert(any(SalesProduction.class))).thenReturn(1);
        var automation = new SalesAutomation(settings, sales, trade, null, saved, links, null, null, null,
                fields, null, mock(Validator.class), mock(ProductItemMaterialDao.class));
        var doc = new SalesOrder();
        doc.id = 21L;
        doc.version = 3;
        automation.approved(doc, List.of(line(8, 11, "P1", "5")));
        verify(links).insert(argThat((SalesProduction link) -> link.getId().equals(100L)
                && link.getSalesLineId().equals(8L) && link.getSalesId().equals(21L)
                && link.getProductionId().equals(91L) && link.getSalesVersion().equals(3)));
        verify(trade, never()).transition(any(), anyString());
    }

    @Test
    void productionCopiesFabricAndAccessoryAndRejectsPartialOrUnwritableBom() {
        var sales = mock(SalesService.class);
        var trade = mock(TradeOrderService.class);
        var fields = mock(FieldAccess.class);
        var source = mock(ProductItemMaterialDao.class);
        var automation = new SalesAutomation(null, sales, trade, null, null, null, null, null, null, fields,
                null, null, source);
        when(sales.granted(anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var fabric = new ProductItemMaterialEntity();
        fabric.setMaterialId(70L);
        fabric.setQuantity(new BigDecimal("1.25"));
        var accessory = new ProductItemMaterialEntity();
        accessory.setMaterialId(75L);
        accessory.setQuantity(new BigDecimal("2"));
        when(source.selectList(any())).thenReturn(List.of(fabric, accessory));
        var preview = new TradeOrderVO();
        var cloth = new ProductionBomVO();
        cloth.setItemId(90L);
        cloth.setMaterialId(70L);
        cloth.setAccessoryFlag(false);
        cloth.setQuantity(fabric.getQuantity());
        cloth.setPrice(new BigDecimal("13.75"));
        cloth.setStyleColor("NAVY");
        cloth.setUnitName("米");
        var button = new ProductionBomVO();
        button.setItemId(90L);
        button.setAccessoryFlag(true);
        button.setMaterialId(75L);
        button.setQuantity(accessory.getQuantity());
        button.setUnitName("粒");
        preview.setProductionBom(List.of(cloth));
        when(trade.productionSnapshots(90L)).thenReturn(preview);
        // 停用或不可见时，手工预填会缺行，自动流程应当拒绝。
        assertThrows(BusinessException.class, () -> automation.productionBom(90L));
        preview.setProductionBom(List.of(cloth, button));
        var result = automation.productionBom(90L);
        assertEquals(2, result.size());
        assertEquals(cloth.getPrice(), result.getFirst().getPrice());
        assertEquals("NAVY", result.getFirst().getStyleColor());
        assertEquals("粒", result.getLast().getUnitName());
        verify(fields, times(2)).requireEdit("productionOrderBomCreate", "quantity");
        when(fields.canView("materialAccessory", "purchasePrice")).thenReturn(false);
        assertThrows(BusinessException.class, () -> automation.productionBom(90L));
        when(fields.canView("materialAccessory", "purchasePrice")).thenReturn(true);
        button.setQuantity(null);
        assertThrows(BusinessException.class, () -> automation.productionBom(90L));
        button.setQuantity(accessory.getQuantity());
        doThrow(BusinessException.class).when(fields).requireEdit("productionOrderBomCreate", "price");
        assertThrows(BusinessException.class, () -> automation.productionBom(90L));
    }

    @Test
    void autoAllocateNeverReliesOnManualTransferPermissionAlone() {
        var settings = mock(AutomationService.class);
        var sales = mock(SalesService.class);
        var stock = mock(StockService.class);
        when(settings.get(SalesPolicies.PRODUCTION)).thenReturn(false);
        when(settings.get(SalesPolicies.ALLOCATE)).thenReturn(true);
        doThrow(BusinessException.class).when(sales).require("autoAllocate");
        var automation = new SalesAutomation(settings, sales, null, null, null, null, null, stock, null, null, null, null, null);
        assertThrows(BusinessException.class, () -> automation.approved(new SalesOrder(), List.of()));
        verifyNoInteractions(stock);
    }

    @Test
    void groupByActualItemKeepsDuplicateSkuInSalesOrder() {
        var a = new ProductCustomerPriceVO();
        a.setItemId(77L);
        var b = new ProductCustomerPriceVO();
        b.setItemId(33L);
        var rows = List.of(line(1, 12, "PO-A", "22"), line(2, 15, null, "10"), line(3, 12, "PO-A", "10"));
        var grouped = SalesAutomation.byStyle(rows, Map.of(12L, a, 15L, b));
        assertEquals(List.of(33L, 77L), grouped.keySet().stream().toList());
        assertEquals(List.of(rows.getFirst(), rows.getLast()), grouped.get(77L));
    }

    @Test
    void consumesEachLotOnceWithExactPoBeforeUnrestrictedLines() {
        var rows = List.of(line(1, 22, null, "9"), line(2, 22, "A", "3"), line(3, 22, "missing", "5"));
        List<Map<String,Object>> lots = List.of(
                Map.of("value", "9007199254740993123", "skuId", "22", "available", "4", "po", "A"),
                Map.of("value", "90", "skuId", "22", "available", "2", "po", "B"),
                Map.of("value", "91", "skuId", "22", "available", "0", "po", "A"),
                Map.of("value", "92", "skuId", "22", "po", "A"),
                Map.of("value", "93", "skuId", "44", "available", "100", "po", "A"));
        var result = SalesAutomation.distribute(rows, lots);
        assertEquals(3, result.size());
        assertEquals(Map.of("lotId", "9007199254740993123", "salesLineId", "2", "quantity", "3"), result.getFirst().getValues());
        assertEquals(Map.of("lotId", "90", "salesLineId", "1", "quantity", "2"), result.get(1).getValues());
        assertEquals(Map.of("lotId", "9007199254740993123", "salesLineId", "1", "quantity", "1"), result.getLast().getValues());
    }

    @Test
    void noMatchingStockLeavesDemandUnallocated() {
        var rows = List.of(line(8, 11, "P1", "5"));
        assertTrue(SalesAutomation.distribute(rows, List.of(
                Map.of("value", "12", "skuId", "11", "available", "50", "po", "P2"))).isEmpty());
    }
}
