package com.diluxue.diplus.boot.module.business.sales.service;

import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesCostDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesCost;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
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
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesProductionDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import jakarta.validation.Validator;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 自动化默认值、按款分单和确定性配货。 */
class SalesAutomationTest {
    /** 已授权销售转单 -> 在生产范围内查锁 -> 目标不可见时禁止触发作废。 */
    @Test
    void reverseLocksOnlyVisibleProduction() {
        // 绑定真实 MP 列和生产订单本人范围。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales-revoke"), TradeOrderEntity.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(OrderKind.PRODUCTION_ORDER.scope))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of()));
        var fields = mock(FieldAccess.class);
        when(fields.canView("productionOrder", "status")).thenReturn(true);
        var sales = mock(SalesService.class);
        when(sales.granted(anyString())).thenReturn(true);
        // 已有明确关联，但目标订单因授权范围不可见。
        var relation = new SalesProduction();
        relation.setProductionId(88L);
        var links = mock(SalesProductionDao.class);
        when(links.selectList(any())).thenReturn(List.of(relation));
        var orders = mock(TradeOrderDao.class);
        var trade = mock(TradeOrderService.class);
        var service = new SalesAutomation(null, sales, trade, orders, null, links, null, null, null, fields,
                new DataScopeOperations(resolver), null, null);
        assertThrows(BusinessException.class, () -> service.reverseSelected(9L, List.of(88L)));
        // 查询必须已带锁和本人条件，禁止在范围校验之前误拒或直接作废。
        verify(orders).selectOne(argThat(q -> q.getCustomSqlSegment().contains("create_by")
                && q.getCustomSqlSegment().endsWith("FOR UPDATE")));
        verifyNoInteractions(trade);
    }

    /** 仅授权面料 -> 选项限量，校验已存用料持共享锁 -> 缺原料整单拒绝。 */
    @Test
    void costMaterialsUseScopedLimitAndSharedLock() {
        // 选择和保存都必须复用面料档案范围。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales-cost"), MaterialItemEntity.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(MaterialArchive.FABRIC.scope))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of()));
        var sales = mock(SalesService.class);
        when(sales.canReadMaterial(MaterialArchive.FABRIC)).thenReturn(true);
        when(sales.authorized(anyString())).thenReturn(true);
        var materials = mock(MaterialItemDao.class);
        var costs = mock(SalesCostDao.class);
        var service = new SalesCosts(costs, materials, new DataScopeOperations(resolver), null, null);
        assertTrue(service.options(sales, "布", null).isEmpty());
        verify(materials).selectList(argThat(q -> q.getCustomSqlSegment().contains("create_by")
                && q.getCustomSqlSegment().endsWith("LIMIT 100")));
        // 既有成本行不能借由修改绕过原料范围。
        var cost = new SalesCost();
        cost.costMaterialId = 9L;
        when(costs.selectList(any())).thenReturn(List.of(cost));
        var order = new SalesOrder();
        order.id = 2L;
        assertThrows(BusinessException.class, () -> service.save(sales, order, List.of(), false));
        verify(materials).selectList(argThat(q -> q.getCustomSqlSegment().contains("create_by")
                && q.getCustomSqlSegment().endsWith("FOR SHARE")));
    }

    /** 交付跟踪映射仅使用已授权的行，排除同单其他来源及失权仓库。 */
    @Test
    void traceFollowsAllocationAndDirectSalesWithoutUnrelatedRows() {
        var stock = mock(StockService.class);
        var sources = mock(SalesLineDao.class);
        var sales = mock(SalesService.class);
        var service = new SalesAutomation(null, sales, null, null, null, null, sources, stock, null, null, null, null, null);
        var doc = new SalesOrder();
        doc.id = 9L;
        when(sales.get(9L, false)).thenReturn(doc);
        when(sales.authorized(anyString())).thenReturn(true);
        when(sales.granted(anyString())).thenReturn(true);
        when(sales.children(9L)).thenReturn(List.of(line(41L, 1L, null, "6"), line(42L, 2L, null, "9")));
        when(stock.authorized(any(), anyString())).thenReturn(true);
        when(sources.deliveryDocuments(anyString(), anyCollection(), anyCollection())).thenReturn(List.of(11L));
        when(stock.salesTrace(eq(StockKind.allocate), anyCollection())).thenReturn(List.of(
                new StockVO(Map.of("id", "11", "number", "A", "status", "POSTED",
                        "warehouseId", "9223372036854775806", "warehouseName", "一仓", "lines",
                        List.of(Map.of("id", "51", "salesLineId", "41", "quantity", "5")))),
                new StockVO(Map.of("id", "12", "number", "B", "status", "POSTED", "warehouseId", "92", "lines",
                        List.of(Map.of("id", "52", "salesLineId", "41", "quantity", "1"))))));
        when(stock.salesTrace(eq(StockKind.sale), anyCollection())).thenReturn(List.of(
                new StockVO(Map.of("id", "13", "number", "C", "status", "POSTED", "warehouseName", "一仓", "lines",
                        List.of(Map.of("id", "61", "sourceLineId", "51", "quantity", "4"),
                                Map.of("id", "62", "sourceLineId", "52", "quantity", "1"),
                                Map.of("id", "63", "salesLineId", "42", "quantity", "2"),
                                Map.of("id", "64", "salesLineId", "43", "quantity", "1"))))));
        when(stock.salesTrace(eq(StockKind.salereturn), anyCollection())).thenReturn(List.of(
                new StockVO(Map.of("id", "14", "number", "D", "status", "POSTED", "warehouseName", "二仓", "lines",
                        List.of(Map.of("id", "71", "sourceLineId", "61", "quantity", "1"))))));
        try (var requests = mockStatic(RequestUtil.class)) {
            // 真实的管理端未绑定开放账号。静态桩默认给 Long 返回 0，会被视作代办。
            requests.when(RequestUtil::getOpenAccount).thenReturn(null);
            var rows = service.delivery(9L);
            assertEquals(List.of("51", "61", "63", "71"), rows.stream().map(row -> row.get("id")).toList());
            assertEquals(List.of("41", "41", "42", "41"), rows.stream().map(row -> row.get("salesLineId")).toList());
            requests.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/stock/sale/{id}"));
            // 未绑定入口、开放代办或只剩仓库名称时均不得补键。
            assertTrue(rows.stream().noneMatch(row -> row.containsKey("warehouseId")));
            requests.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.ADMIN);
            var admin = service.delivery(9L);
            assertEquals(List.of("51", "61", "63", "71"), admin.stream().map(row -> row.get("id")).toList());
            assertEquals("9223372036854775806", admin.getFirst().get("warehouseId"));
            assertTrue(admin.stream().skip(1).noneMatch(row -> row.containsKey("warehouseId")));
            requests.when(RequestUtil::getOpenAccount).thenReturn(99L);
            assertTrue(service.delivery(9L).stream().noneMatch(row -> row.containsKey("warehouseId")));

            // 撤销仓库字段权后整个交付阶段均不可见。
            requests.when(RequestUtil::getOpenAccount).thenReturn(null);
            when(stock.authorized(any(), eq("warehouseId"))).thenReturn(false);
            assertTrue(service.delivery(9L).isEmpty());
        }
    }

    /** 生产通知及手工转生产共享下达校验，关闭行、历史有效来源均拒绝。 */
    @Test
    void manualProductionRefusesDuplicateOrClosedLines() {
        var sales = mock(SalesService.class);
        var sources = mock(SalesLineDao.class);
        var service = new SalesAutomation(null, sales, null, null, null, null, sources, null, null, null, null, null, null);
        var doc = new SalesOrder();
        doc.id = 9L;
        doc.lines = List.of(line(41L, 1L, null, "6"));
        when(sales.lockApproved(9L, 2)).thenReturn(doc);
        when(sales.authorized("lineClosed")).thenReturn(true);
        when(sources.hasProduction(9L, List.of(41L))).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.produceSelected(9L, 2, List.of(41L)));
        doc.lines.getFirst().lineClosed = true;
        assertThrows(BusinessException.class, () -> service.produceSelected(9L, 2, List.of(41L)));
        verify(sources, times(1)).hasProduction(9L, List.of(41L));
        verify(sales, never()).recordProduction(any(), anyBoolean());
    }

    @BeforeAll
    static void initializeMaterialColumns() {
        if (TableInfoHelper.getTableInfo(ProductItemMaterialEntity.class) == null) {
            var helper = new MapperBuilderAssistant(new MybatisConfiguration(), "sales-production-bom");
            helper.setCurrentNamespace(ProductItemMaterialDao.class.getName());
            TableInfoHelper.initTableInfo(helper, ProductItemMaterialEntity.class);
        }
    }

    /** 关闭数量同步不读取下游，已审生产另验开关和审批授权，再按实际关联行转交生产服务。 */
    @Test
    void approvedSalesQuantityUsesBothSwitchesAndBoundProductionRow() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales-quantity"), TradeOrderEntity.class);
        var settings = mock(AutomationService.class);
        var sales = mock(SalesService.class);
        var trade = mock(TradeOrderService.class);
        var orders = mock(TradeOrderDao.class);
        var sources = mock(SalesLineDao.class);
        var fields = mock(FieldAccess.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(OrderKind.PRODUCTION_ORDER.scope))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of()));
        var automation = new SalesAutomation(settings, sales, trade, orders, null, null, sources, null, null,
                fields, new DataScopeOperations(resolver), null, null);
        var doc = new SalesOrder();
        doc.id = 7L;
        var selected = line(11L, 31L, "P1", "13");
        var link = new SalesProduction();
        link.setId(56L);
        link.setProductionId(28L);
        var target = new TradeOrderEntity();
        target.setVersion(3);
        target.setId(28L);
        target.setStatus("APPROVED");
        when(settings.get(SalesPolicies.SYNC_PRICE)).thenReturn(false);
        when(settings.get(SalesPolicies.SYNC_QTY)).thenReturn(false, true);
        when(settings.get(SalesPolicies.SYNC_APPROVED)).thenReturn(false, true);
        when(sources.activeProduction(7L, 11L)).thenReturn(link);
        when(sales.granted(anyString())).thenReturn(true);
        when(orders.selectOne(any())).thenReturn(target);
        when(fields.canView("productionOrder", "status")).thenReturn(true);
        try (var request = mockStatic(RequestUtil.class)) {
            automation.synchronize(doc, selected, true);
            automation.synchronize(doc, selected, false);
            verifyNoInteractions(sources, trade, orders);
            assertThrows(BusinessException.class, () -> automation.synchronize(doc, selected, true));
            when(sales.granted("order:productionorder:acceptadjustment")).thenReturn(false, true);
            assertThrows(BusinessException.class, () -> automation.synchronize(doc, selected, true));
            verifyNoInteractions(trade);
            automation.synchronize(doc, selected, true);
            verify(trade).synchronizeSale(argThat((OrderActionDTO input) -> input.getId().equals(28L)
                    && input.getVersion().equals(3)), eq(56L), eq(selected.quantity), eq(true));
            request.verify(() -> RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/adjustments"));
            request.verify(() -> RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/adjustments/accept"));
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

    /** 两张配货同属销售明细 -> 保存两个调拨来源 -> 开关停用后仍按原关系恢复。 */
    @Test
    void closeSalesLinesTracksOriginalTransfersEvenWhenAutomationIsDisabledLater() {
        // 模拟授权销售订单存在两张配货，第二张同时包含另一条销售明细。
        var settings = mock(AutomationService.class);
        var sales = mock(SalesService.class);
        var links = mock(SalesLineDao.class);
        var stock = mock(StockService.class);
        var automation = new SalesAutomation(settings, sales, null, null, null, null, links, stock, null, null, null, null, null);
        var first = new SalesLine();
        first.id = 5L;
        var second = new SalesLine();
        second.id = 8L;
        var rows = List.of(first, second);
        var keys = Set.of(5L, 8L);
        // 缺 PO 权限或没有目标仓时不得提前导出明细或生成下游。
        when(settings.get(SalesPolicies.CLOSE_TRANSFER)).thenReturn(true);
        assertThrows(BusinessException.class, () -> automation.closeAllocations(rows));
        when(sales.authorized("po")).thenReturn(true);
        assertThrows(BusinessException.class, () -> automation.closeAllocations(rows));
        verifyNoInteractions(links, stock);
        // 验证调拨键按销售行保存，无关手工调拨不在本次恢复范围内。
        when(settings.get(SalesPolicies.CLOSE_WAREHOUSE)).thenReturn(30L);
        when(links.deliveryDocuments("allocate", keys, List.of())).thenReturn(List.of(91L, 92L));
        when(stock.closeSalesAllocations(keys, List.of(), List.of(91L, 92L), 30L))
                .thenReturn(Map.of(5L, List.of(501L, 502L), 8L, List.of(502L)));
        automation.closeAllocations(rows);
        assertEquals(List.of(501L, 502L), first.closeTransferIds);
        assertEquals(List.of(502L), second.closeTransferIds);
        // 关闭后停用配置，恢复必须仍核对操作权并调用库存。
        when(settings.get(SalesPolicies.CLOSE_TRANSFER)).thenReturn(false);
        var restoring = Map.of(501L, Set.of(5L), 502L, keys);
        automation.restoreAllocations(restoring);
        verify(stock).restoreSalesAllocations(restoring);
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
        when(settings.get(SalesPolicies.CLOSE_TRANSFER)).thenReturn(false);
        automation.closeAllocations(List.of(new SalesLine()));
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
        var automation = new SalesAutomation(settings, sales, trade, null, null, null, mock(SalesLineDao.class), null, null, null, null, null, null);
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
        target.setOrderId(91L);
        target.setPositionNo(1);
        target.setItemId(90L);
        target.setQuantity(new BigDecimal("5.00"));
        target.setPo("P1");
        target.setDueDate(java.time.LocalDate.of(2027, 1, 21));
        target.setColorCode("00-B");
        product.setSourceColorCode("00-B");
        when(fields.canEdit("productionOrderLineCreate", "dueDate")).thenReturn(true);
        when(fields.canEdit("productionOrderLineCreate", "colorCode")).thenReturn(true);
        when(settings.get(SalesPolicies.PRODUCTION)).thenReturn(true);
        when(settings.get(SalesPolicies.APPROVE_PRODUCTION)).thenReturn(false);
        when(settings.get(SalesPolicies.ALLOCATE)).thenReturn(false);
        when(sales.authorized(anyString())).thenReturn(true);
        when(sales.granted(anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(sales.products(List.of(11L), null, true, true, false)).thenReturn(List.of(product));
        when(trade.create(any())).thenAnswer(invocation -> {
            assertSame(OrderKind.PRODUCTION_ORDER, OrderKind.current());
            TradeOrderAddDTO input = invocation.getArgument(0);
            var actual = input.getLines().getFirst();
            assertEquals(input.getDeliveryDate(), actual.getDueDate());
            assertEquals("00-B", actual.getColorCode());
            assertEquals("P1", actual.getPo());
            assertNull(actual.getSkuId());
            assertNull(actual.getSkuVersion());
            return "91";
        });
        when(saved.selectList(any())).thenReturn(List.of(target));
        when(links.insert(any(SalesProduction.class))).thenReturn(1);
        var sources = mock(SalesLineDao.class);
        when(sources.activeProductionLines(21L)).thenReturn(List.of(6L, 7L));
        var automation = new SalesAutomation(settings, sales, trade, null, saved, links, sources, null, null,
                fields, null, mock(Validator.class), mock(ProductItemMaterialDao.class));
        var doc = new SalesOrder();
        doc.id = 21L;
        doc.version = 3;
        doc.dueDate = target.getDueDate();
        // 两款已经手工下达，末款审核只生成第三款，不重复下达前两款或改变其生产状态。
        var remaining = line(8, 11, "P1", "5");
        automation.approved(doc, List.of(line(6, 9, "P2", "3"), line(7, 10, "P3", "4"), remaining));
        verify(sources).activeProductionLines(21L);
        verify(sales).products(List.of(11L), null, true, true, false);
        verify(trade).create(any());
        verify(links).insert(argThat((SalesProduction link) -> link.getId().equals(100L)
                && link.getSalesLineId().equals(8L) && link.getSalesId().equals(21L)
                && link.getProductionId().equals(91L) && link.getSalesVersion().equals(3)));
        verify(trade, never()).transition(any(), anyString());

        // 终态解除后重新手工下达必须记入推进后的销售版本，即使开启自动审单也不能自动审核手工草稿。
        when(settings.get(SalesPolicies.APPROVE_PRODUCTION)).thenReturn(true);
        when(sources.hasProduction(21L, List.of(8L))).thenReturn(true, false);
        doAnswer(call -> {
            doc.version++;
            return null;
        }).when(sales).recordProduction(doc, false);
        assertThrows(BusinessException.class, () -> automation.produceLocked(doc, List.of(remaining), null, null));
        assertEquals(3, doc.version);
        assertEquals(List.of(91L), automation.produceLocked(doc, List.of(remaining), null, null));
        assertEquals(4, doc.version);
        verify(links).insert(argThat((SalesProduction link) -> link.getSalesLineId().equals(8L) && link.getSalesVersion().equals(4)));
        verify(trade, never()).transition(any(), anyString());
    }

    /** 全部销售行已转时，即使公司要求自动审核也不能动先前的手工草稿。 */
    @Test
    void lastApprovalDoesNotRecreateOrApproveExistingStyleDrafts() {
        var settings = mock(AutomationService.class);
        var sales = mock(SalesService.class);
        var trade = mock(TradeOrderService.class);
        var sources = mock(SalesLineDao.class);
        when(settings.get(SalesPolicies.PRODUCTION)).thenReturn(true);
        when(settings.get(SalesPolicies.APPROVE_PRODUCTION)).thenReturn(true);
        when(settings.get(SalesPolicies.ALLOCATE)).thenReturn(false);
        when(sources.activeProductionLines(21L)).thenReturn(List.of(8L, 9L, 10L));
        var automation = new SalesAutomation(settings, sales, trade, null, null, null, sources, null, null, null, null, null, null);
        var doc = new SalesOrder();
        doc.id = 21L;
        automation.approved(doc, List.of(line(8, 11, "A", "3"), line(9, 12, "B", "2"), line(10, 13, "C", "4")));
        verify(sources).activeProductionLines(21L);
        verify(sales).require("production");
        verifyNoInteractions(trade);
    }

    /** 同码同量也必须核对目标主键、行序、PO 及交期。 */
    @Test
    void mappedSalesLineRejectsSwappedOrdersAndDates() {
        var source = new OrderLineAddDTO();
        source.setItemId(9L);
        source.setQuantity(BigDecimal.ONE);
        source.setPo("P1");
        source.setDueDate(java.time.LocalDate.of(2027, 1, 2));
        var line = new OrderLineEntity();
        line.setId(11L);
        line.setOrderId(7L);
        line.setItemId(9L);
        line.setPositionNo(1);
        line.setQuantity(new BigDecimal("1.00"));
        line.setPo("P1");
        line.setDueDate(source.getDueDate());
        SalesAutomation.verifyProductionLine(7L, 1, source, line);
        assertThrows(BusinessException.class, () -> SalesAutomation.verifyProductionLine(17L, 1, source, line));
        assertThrows(BusinessException.class, () -> SalesAutomation.verifyProductionLine(7L, 2, source, line));
        line.setPo("P2");
        assertThrows(BusinessException.class, () -> SalesAutomation.verifyProductionLine(7L, 1, source, line));
        line.setPo("P1");
        line.setDueDate(null);
        assertThrows(BusinessException.class, () -> SalesAutomation.verifyProductionLine(7L, 1, source, line));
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
