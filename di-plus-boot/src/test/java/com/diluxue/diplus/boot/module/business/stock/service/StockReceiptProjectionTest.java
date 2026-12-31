package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.sales.service.SalesBridge;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.allocate;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.sale;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.selfin;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 成品入库历史展示按本次投影去重，后续请求和实时操作不得共用。 */
class StockReceiptProjectionTest {
    /** 构造已授权的同仓成品批次 -> 查直接来源、销售订单和制单 -> 核对只有管理端回显单头。 */
    @Test
    void stockHeadsFollowVisibleRowsAndStayOutOfOpenApi() {
        // 建立真实查询投影所需的表元数据，无数据库连接。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "stock-reference-keys");
        for (var entity : List.of(StockLine.class, StockDocument.class, CustomerArchiveEntity.class,
                ProductItemEntity.class, BasicWarehouseEntity.class)) TableInfoHelper.initTableInfo(assistant, entity);
        // 各业务字段默认可见，后续单独撤销以检查实际入口。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 人员范围由服务原有查询负责，测试不另加限制。
        var scopes = mock(DataScopeOperations.class, org.mockito.AdditionalAnswers.returnsFirstArg());
        // 仓库查看与操作均允许，以便在相同数据上核对开放入口。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        // 成品仓和客户同时用于核对配货单头。
        var warehouse = new BasicWarehouseEntity();
        warehouse.setId(2L);
        warehouse.setCode("C");
        warehouse.setName("成品仓");
        warehouse.setType(WarehouseTypeEnum.FINISHED.getValue());
        var warehouses = mock(BasicWarehouseDao.class);
        when(warehouses.selectList(any())).thenReturn(List.of(warehouse));
        when(warehouses.selectOne(any())).thenReturn(warehouse);
        var customer = new CustomerArchiveEntity();
        customer.setId(3L);
        customer.setName("客户");
        var customers = mock(CustomerArchiveDao.class);
        when(customers.selectList(any())).thenReturn(List.of(customer));
        // 款号及规格均由同一笔库存批次引用。
        var style = new ProductItemEntity();
        style.setId(4L);
        style.setCode("款号");
        style.setName("成品");
        var styles = mock(ProductItemDao.class);
        when(styles.selectList(any())).thenReturn(List.of(style));
        var skus = mock(StockSkuCatalog.class);
        when(skus.allowed()).thenReturn(true);
        when(skus.labels(Set.of(5L))).thenReturn(Map.of(5L, new StockSkuCatalog.Entry(5L, 4L, null, null, null, "红", "M")));
        // 制单主键刻意超出浏览器安全整数范围，不能与配码行键混用。
        var mps = mock(MpsService.class);
        when(mps.authorized(anyString())).thenReturn(true);
        when(mps.historyLines(Set.of(6L))).thenReturn(Map.of(6L, new MpsService.Source(9007199254740993L, "ZD", 7L, List.of())));
        var lot = new StockLots.Lot();
        lot.id = 8L;
        lot.batch = "批次";
        lot.warehouseId = 2L;
        lot.styleId = 4L;
        lot.skuId = 5L;
        lot.mpsLineId = 6L;
        var lots = mock(StockLots.class);
        when(lots.byIds(Set.of(8L), false)).thenReturn(List.of(lot));
        when(lots.byIds(Set.of(8L), true)).thenReturn(List.of(lot));
        // 原始配货行与其单头、销售单行使用互不重合的主键。
        var origin = new StockLine();
        origin.id = 9L;
        origin.documentId = 10L;
        origin.sequence = 1;
        origin.quantity = BigDecimal.ONE;
        origin.lotId = lot.id;
        origin.mpsLineId = lot.mpsLineId;
        var sourceLines = mock(StockLineDao.class);
        when(sourceLines.selectList(any())).thenReturn(List.of(origin));
        var allocation = new StockDocument();
        allocation.id = origin.documentId;
        allocation.warehouseId = 2L;
        allocation.customerId = 3L;
        allocation.number = "PH";
        var documents = mock(StockDocumentDao.class);
        when(documents.selectList(any())).thenReturn(List.of(allocation));
        var page = new Page<StockDocument>();
        page.setRecords(List.of(allocation));
        doReturn(page).when(documents).selectPage(any(), any());
        var sales = mock(SalesBridge.class);
        var options = List.of(new SalesBridge.Option(11L, "销售单", 5L, 12L));
        when(sales.options(3L, 5L, null, null)).thenReturn(options);
        when(sales.historyOptions(Set.of(11L))).thenReturn(options);
        // 配货单与直销单使用不同的销售行，同一 SKU 的参考价不可串用。
        origin.salesLineId = 16L;
        when(sales.operationLabels(Set.of(16L))).thenReturn(Map.of(16L, "原配货订单"));
        var price = new SalesBridge.ReferencePrice(5L, null, new BigDecimal("19.0000000001"));
        var free = new SalesBridge.ReferencePrice(5L, "PO-A", BigDecimal.ZERO);
        lot.po = "PO-A";
        when(sales.referencePrices(3L, Set.of(16L))).thenReturn(Map.of(16L, price));
        when(sales.referencePrices(3L, List.of(11L))).thenReturn(Map.of(11L, free));
        when(sales.referencePrices(3L, Set.of(11L, 16L))).thenReturn(Map.of(11L, free, 16L, price));
        // 使用实际库存引用服务组合授权，替换持久化和跨领域读取。
        var refs = new StockReferences(fields, scopes, resolver, styles, null, null, null, warehouses, null, null,
                customers, lots, null, null, null, null, sourceLines, documents, null, null, null, null, null, null);
        ReflectionTestUtils.setField(refs, "mps", mps);
        ReflectionTestUtils.setField(refs, "skus", skus);
        ReflectionTestUtils.setField(refs, "sales", sales);
        // 使用管理端请求内索引，避免跨测试共享身份。
        var previous = RequestContextHolder.getRequestAttributes();
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            // 已核准配货转销售候选必须区分行、单头和配码。
            var lookup = new Lookup(null, 3L, 2L, null, null, null);
            var selected = refs.sourceOptions(sale, lookup).getFirst();
            assertEquals("9", selected.get("value"));
            assertEquals("10", selected.get("sourceDocumentId"));
            assertEquals("6", selected.get("mpsLineId"));
            assertEquals("9007199254740993", selected.get("mpsId"));
            assertEquals("19.0000000001", selected.get("salesOrderPrice"));
            assertFalse(selected.containsKey("price"));
            assertFalse(selected.containsKey("salesLineId"));
            var salesOption = refs.salesOptions(sale, 3L, 5L, null).getFirst();
            assertEquals("12", salesOption.get("salesOrderId"));
            assertEquals("0", salesOption.get("salesOrderPrice"));
            assertEquals("PO-A", salesOption.get("salesOrderPo"));
            when(fields.canView(sale.resource, "price")).thenReturn(false);
            assertFalse(refs.salesOptions(sale, 3L, 5L, null).getFirst().containsKey("salesOrderPrice"));
            when(fields.canView(sale.resource, "price")).thenReturn(true);
            // 同单两行分别来自配货和独立直销，禁止串用对方的单头。
            var doc = new StockDocument();
            doc.id = 13L;
            doc.customerId = 3L;
            when(documents.selectOne(any())).thenReturn(doc);
            var first = new StockLine();
            first.id = 14L;
            first.sourceLineId = origin.id;
            var second = new StockLine();
            second.id = 15L;
            second.salesLineId = 11L;
            for (var row : List.of(first, second)) {
                row.documentId = doc.id;
                row.styleId = lot.styleId;
                row.skuId = lot.skuId;
                row.po = lot.po;
                row.lotId = lot.id;
                row.mpsLineId = lot.mpsLineId;
            }
            var lines = mock(StockLineDao.class);
            when(lines.selectList(any())).thenReturn(List.of(first, second));
            var service = new StockService(documents, lines, fields, mock(PageDesignService.class), scopes, resolver,
                    null, refs, null, null, null, null);
            var rows = (List<?>) service.detail(sale, doc.id).get("lines");
            assertEquals(2, rows.size());
            var linked = (Map<?, ?>) rows.getFirst();
            assertEquals("10", linked.get("sourceDocumentId"));
            assertFalse(linked.containsKey("salesOrderId"));
            var direct = (Map<?, ?>) rows.getLast();
            assertEquals("12", direct.get("salesOrderId"));
            assertFalse(direct.containsKey("sourceDocumentId"));
            assertEquals("9007199254740993", direct.get("mpsId"));
            assertEquals("19.0000000001", linked.get("salesOrderPrice"));
            assertEquals("0", direct.get("salesOrderPrice"));
            verify(sales).referencePrices(3L, Set.of(11L, 16L));
            // 候选及详情各一批，不能按库存行数增加制单查询。
            verify(mps, times(2)).historyLines(anySet());
            verify(sales).historyOptions(Set.of(11L));
            // 装箱仅能复用当前业务已读取的真实规格归属，不能跨类型或按相似款名猜测。
            assertTrue(refs.packingItemVisible(sale, 5L, 4L));
            assertFalse(refs.packingItemVisible(sale, 5L, 40L));
            assertFalse(refs.packingItemVisible(allocate, 5L, 4L));
            // 预约历史批次复用同仓授权标识，跨仓和重复批次均不能返回。
            assertEquals(Map.of(8L, Map.of("itemId", "4", "skuId", "5")), refs.transportLotReferences(2L, Set.of(8L)));
            assertEquals("批次", refs.label(allocate, "lotId", 8L));
            verify(lots, times(2)).byIds(Set.of(8L), true);
            assertTrue(refs.transportLotReferences(20L, Set.of(8L)).isEmpty());
            when(lots.byIds(Set.of(8L), true)).thenReturn(List.of(lot, lot));
            assertTrue(refs.transportLotReferences(2L, Set.of(8L)).isEmpty());
            assertEquals(Map.of(2L, "C · 成品仓"), refs.transportWarehouseLabels(allocate, Set.of(2L)));
            assertTrue(refs.transportWarehouseLabels(sale, Set.of(2L)).isEmpty());
            // 只有成品入库允许批量取号，撤销其编号权后立即失效。
            var receipt = new StockDocument();
            receipt.id = 18L;
            receipt.number = "RK";
            when(documents.selectList(any())).thenReturn(List.of(receipt));
            assertEquals(Map.of(18L, "RK"), service.transportReceiptNumbers(Set.of(18L)));
            when(fields.canView(selfin.resource, "number")).thenReturn(false);
            assertTrue(service.transportReceiptNumbers(Set.of(18L)).isEmpty());
            // 变更接口入口及应用身份时，不能沿用本次管理端已有的结果。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            assertFalse(refs.packingItemVisible(sale, 5L, 4L));
            var external = refs.sourceOptions(sale, lookup).getFirst();
            assertFalse(external.containsKey("sourceDocumentId"));
            assertFalse(external.containsKey("salesOrderPrice"));
            assertFalse(refs.salesOptions(sale, 3L, 5L, null).getFirst().containsKey("salesOrderPrice"));
            assertFalse(external.containsKey("mpsId"));
            assertFalse(refs.salesOptions(sale, 3L, 5L, null).getFirst().containsKey("salesOrderId"));
            assertTrue(refs.transportLotReferences(2L, Set.of(8L)).isEmpty());
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            RequestUtil.setOpenAccount(1L);
            assertTrue(refs.transportWarehouseLabels(allocate, Set.of(2L)).isEmpty());
            assertFalse(refs.salesOptions(sale, 3L, 5L, null).getFirst().containsKey("salesOrderId"));
            // 收回源单号查看权后，不能通过来源候选回显其单头。
            RequestUtil.setOpenAccount(null);
            when(fields.canView(allocate.resource, "number")).thenReturn(false);
            assertThrows(BusinessException.class, () -> refs.sourceOptions(sale, lookup));
        } finally {
            // 所有分支清理当前请求的授权信息。
            RequestUtil.remove();
            RequestContextHolder.setRequestAttributes(previous);
        }
    }

    /** 两行引用同一交接单。查看、汇总合计和标签共一次查询，撤权后整组隐藏。 */
    @Test
    void projectionChecksDispatchOnceAndLoadsAgainAfterRevocation() {
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var refs = mock(StockReferences.class);
        when(refs.visible(eq(selfin), anyString())).thenReturn(true);
        when(refs.canSeeDimension(eq(selfin), any(), anyString())).thenReturn(true);
        when(refs.label(eq(selfin), anyString(), anyLong())).thenReturn("可见");
        var lines = mock(StockLineDao.class);
        var service = new StockService(null, lines, access, mock(PageDesignService.class),
                null, null, null, refs, null, null, null, null);
        var dispatch = mock(DispatchService.class);
        var beans = new StaticListableBeanFactory();
        beans.addBean("dispatch", dispatch);
        ReflectionTestUtils.setField(service, "dispatchJobs", beans.getBeanProvider(DispatchService.class));
        when(dispatch.receiptLabel(9L)).thenReturn("JJ-9").thenReturn(null);
        var doc = new StockDocument();
        doc.id = 8L;
        var one = new StockLine();
        var two = new StockLine();
        one.id = 1L;
        two.id = 2L;
        for (var line : List.of(one, two)) {
            line.documentId = doc.id;
            line.dispatchId = 9L;
            line.progressId = 10L;
            line.styleId = 11L;
            line.unit = "件";
        }
        when(lines.selectList(any())).thenReturn(List.of(one,two));
        List<StockVO> shown = ReflectionTestUtils.invokeMethod(service, "project", selfin, List.of(doc), true, false);
        var data = (List<?>) shown.getFirst().fields().get("lines");
        assertEquals(2, data.size());
        assertEquals("JJ-9", ((Map<?,?>) data.getFirst()).get("dispatchName"));
        verify(dispatch).receiptLabel(9L);
        List<StockVO> hidden = ReflectionTestUtils.invokeMethod(service, "project", selfin, List.of(doc), true, false);
        assertEquals(List.of(), hidden.getFirst().fields().get("lines"));
        verify(dispatch, times(2)).receiptLabel(9L);
    }

    /** 報工引用和原始行键合并去重，只有历史授权成功的原行才有标签。 */
    @Test
    void historyLoadsUnionOnceAndKeepsMissingRowsHidden() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "receipt-history"), SupplyRecord.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var supply = mock(SupplyDao.class);
        var scopes = mock(DataScopeOperations.class, org.mockito.AdditionalAnswers.returnsFirstArg());
        var refs = new StockReferences(fields, scopes, null, null, null, null, null, null, null, null, null, null,
                null, null, supply, null, null, null, null, null, null, null, null, null);
        var mps = mock(MpsService.class);
        ReflectionTestUtils.setField(refs, "mps", mps);
        when(mps.authorized(anyString())).thenReturn(true);
        var report = new SupplyRecord();
        report.id = 2L;
        report.mpsLineId = 5L;
        when(supply.selectList(any())).thenReturn(List.of(report));
        when(mps.historyLines(Set.of(5L,6L))).thenReturn(Map.of(5L, new MpsService.Source(3L, "ZD-3", 4L, List.of())));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var previous = RequestContextHolder.getRequestAttributes();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        RequestUtil.setRequestUser(user);
        try {
            var first = new StockLine();
            first.progressId = 2L;
            first.mpsLineId = 5L;
            var second = new StockLine();
            second.mpsLineId = 6L;
            refs.preload(selfin, List.of(), List.of(first,second));
            assertEquals("ZD-3", refs.label(selfin, "mpsLineId", 5L));
            assertNull(refs.label(selfin, "mpsLineId", 6L));
            assertNull(refs.label(selfin, "progressId", 2L));
            // 缺失入口时即使本次已读取制单标签也不得补充主档。
            var hidden = new LinkedHashMap<String, Object>(Map.of("mpsLineId", "5", "mpsLineName", "ZD-3"));
            StockReferences.displayHeads(selfin, hidden);
            assertFalse(hidden.containsKey("mpsId"));
            verify(mps).historyLines(Set.of(5L,6L));
            verify(mps, times(1)).historyLines(anySet());
        } finally {
            RequestUtil.remove();
            RequestContextHolder.setRequestAttributes(previous);
        }
    }
}
