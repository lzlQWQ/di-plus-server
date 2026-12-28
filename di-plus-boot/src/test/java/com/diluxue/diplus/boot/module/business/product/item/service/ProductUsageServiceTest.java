package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductUsageQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 反查不能脱离来源类别、授权字段和原仓库条件。 */
class ProductUsageServiceTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final OrderReferences references = mock(OrderReferences.class);
    private final ProductSkuService sku = mock(ProductSkuService.class);
    private final StockService stock = mock(StockService.class);
    private final SupplyService supply = mock(SupplyService.class);
    private final StockReportService reports = mock(StockReportService.class);
    private final SalesService sales = mock(SalesService.class);
    private final ProductUsageService service = new ProductUsageService(fields, null, references, null, null,
            null, null, sku, supply, null, stock, reports, sales);

    @AfterEach
    void clearPermissions() {
        RequestUtil.remove();
    }

    private void allow(String... permissions) {
        var grants = new UserPermission();
        grants.setPermissionList(List.of(permissions));
        RequestUtil.setPermissionSource(() -> grants);
    }

    private void style() {
        when(references.items(Set.of(51L), false, OrderKind.PRODUCTION_ORDER))
                .thenReturn(Map.of(51L, new OrderLineEntity()));
    }

    @Test
    void inaccessibleSourceCannotUseAnyTarget() {
        allow("product:price:query");
        var q = new ProductUsageQueryDTO("productPrice", 1, 20);
        assertThrows(BusinessException.class, () -> service.queryStyle(51L, q));
        verifyNoInteractions(sku, stock, supply);
    }

    @Test
    void rejectsCrossArchiveTargetsEvenWhenUserHasBothGrants() {
        allow("supply:fabricquality:query", "supply:accessoryquality:query");
        when(references.items(Set.of(51L), false, OrderKind.ACCESSORY_PURCHASE))
                .thenReturn(Map.of(51L, new OrderLineEntity()));
        var q = new ProductUsageQueryDTO("supplyFabricQuality", 1, 20);
        assertThrows(BusinessException.class, () -> service.queryMaterial(MaterialArchive.ACCESSORY, 51L, q));
        verifyNoInteractions(supply);
    }

    @Test
    void warehousePermissionMissingHidesTotalsBeforeLoadingAnyDocument() {
        style();
        allow("stock:sale:query");
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var page = service.queryStyle(51L, new ProductUsageQueryDTO("stockSale", 1, 20));
        assertTrue(page.getColumns().isEmpty());
        assertEquals(0L, page.getTotal());
        verifyNoInteractions(stock);
    }

    @Test
    void orderLineAccessCannotReplaceDocumentAccess() {
        style();
        allow("basic:warehouse:query");
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(stock.authorized(eq(StockKind.allocate), anyString())).thenReturn(true);
        var page = service.queryStyle(51L, new ProductUsageQueryDTO("stockAllocate", 1, 20));
        assertEquals(0L, page.getTotal());
        verify(stock, never()).styleUsage(any(), anyLong(), anyInt(), anyInt());
    }

    @Test
    void salesQueryRequiresBothDocumentAndSkuAccessBeforeCounting() {
        style();
        var query = new ProductUsageQueryDTO("salesOrder", 1, 20);
        allow("stock:sale:query");
        assertEquals(0L, service.queryStyle(51L, query).getTotal());
        verifyNoInteractions(sales);
        allow("sales:order:query");
        when(sales.authorized("number")).thenReturn(true);
        assertEquals(0L, service.queryStyle(51L, query).getTotal());
        verify(sales, never()).styleUsage(anyLong(), anyInt(), anyInt());
    }

    @Test
    void salesUsageHonorsOrderPaginationAndHidesUnapprovedTotals() {
        style();
        allow("sales:order:query");
        when(sales.authorized(anyString())).thenReturn(true);
        when(sales.authorized("totalAmount")).thenReturn(false);
        var order = new SalesVO(Map.of("id", "99999", "number", "SO012", "status", "APPROVED",
                "totalQuantity", "27", "totalAmount", "200"));
        when(sales.styleUsage(51L, 2, 20)).thenReturn(new SalesVO.Listing(21, List.of(order)));
        var page = service.queryStyle(51L, new ProductUsageQueryDTO("salesOrder", 2, 20));
        assertEquals(List.of("code", "date", "status", "quantity"), page.getColumns());
        assertEquals(21L, page.getTotal());
        var row = page.getList().getFirst();
        assertEquals("99999", row.id());
        assertEquals("SO012", row.code());
        assertEquals("已审核", row.status());
        assertEquals("27", row.quantity());
        assertNull(row.amount());
    }

    @Test
    void stockBrandAndSubItemNeedLedgerAndSourcePermissionsEvenOnEmptyPage() {
        style();
        allow("stock:finished:query", "basic:warehouse:query");
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("stockFinished", "subItemName")).thenReturn(false);
        when(reports.styleUsageColumns()).thenReturn(Set.of("subItemCode", "subItemName"));
        var lot = new StockReportVO();
        lot.id = "99";
        lot.brandName = "来源品牌不可见";
        lot.subItemName = "台账子款名不可见";
        lot.subItemCode = "001";
        when(reports.styleUsage(51L, 1, 20)).thenReturn(new StockReportVO.Page(List.of(lot), 1));
        when(reports.styleUsage(51L, 2, 20)).thenReturn(new StockReportVO.Page(List.of(), 1));
        var page = service.queryStyle(51L, new ProductUsageQueryDTO("stockFinished", 1, 20));
        assertEquals(List.of("code","name","quantity","color","size","subItemCode"), page.getColumns());
        var result = page.getList().getFirst();
        assertEquals("001", result.subItemCode());
        assertNull(result.subItemName());
        assertNull(result.brandName());
        assertEquals(page.getColumns(), service.queryStyle(51L, new ProductUsageQueryDTO("stockFinished", 2, 20)).getColumns());
    }

    @Test
    void skuPricesDoNotLeakHiddenBarcodeBrandOrApprovalState() {
        style();
        allow("product:price:query");
        when(fields.canView("productItem", "skus")).thenReturn(true);
        when(fields.canView("productPrice", "itemId")).thenReturn(true);
        when(fields.canView("productPrice", "outPrice")).thenReturn(true);
        var row = new ProductPriceVO();
        row.setId(9007199254740993L);
        row.setBarcode("000012");
        row.setOutPrice(new BigDecimal("0.0000001100"));
        row.setPriceApprovedFlag(true);
        row.setBrandName("隐藏品牌");
        var original = new PageResult<ProductPriceVO>();
        original.setList(List.of(row));
        original.setTotal(21L);
        when(sku.queryPrices(any(ProductSkuQueryDTO.Price.class), eq(false))).thenReturn(original);
        var page = service.queryStyle(51L, new ProductUsageQueryDTO("productPrice", 2, 20));
        verify(sku).queryPrices(argThat(v -> v.getItemId() == 51L && v.getPageNum() == 2L && v.getPageSize() == 20L), eq(false));
        assertEquals(2L, page.getPages());
        assertEquals(List.of("amount"), page.getColumns());
        var result = page.getList().getFirst();
        assertEquals("9007199254740993", result.id());
        assertEquals("0.00000011", result.amount());
        assertNull(result.code());
        assertNull(result.status());
        assertNull(result.name());
    }

    @Test
    void unauthorizedValuesAndMissingTotalsStayNull() {
        var result = ProductUsageService.row(List.of("code", "amount", "quantity"), 1L, "00012", "无权",
                "2026-12-28", "已过账", new BigDecimal("0.00000"), null, "无权", "无权");
        assertEquals("00012", result.code());
        assertEquals("0", result.quantity());
        assertNull(result.amount());
        assertNull(result.status());
        assertNull(result.name());
        assertNull(result.date());
        assertNull(result.size());
        assertNull(result.color());
    }
}
