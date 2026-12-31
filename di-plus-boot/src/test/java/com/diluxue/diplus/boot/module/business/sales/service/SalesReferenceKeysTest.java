package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.order.custom.dao.SalesSubItemDao;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.SalesSubItem;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 销售管理端引用只取原可见规格键，开放响应保持原字段。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
class SalesReferenceKeysTest {
    /** 使用真实 Jackson 注解检查未授权键是否省略。 */
    private final ObjectMapper mapper = new ObjectMapper();

    /** 清理入口与代办身份，避免影响其他权限用例。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 构造同名的不同规格，防止按名称或行序猜键。 */
    private static ProductCustomerPriceVO sku(Long id) {
        var value = new ProductCustomerPriceVO();
        value.setSkuId(id);
        value.setItemCode("DEMO");
        return value;
    }

    /** 参考价须逐一校验客户、原行、规格与操作范围，不能从同名行或本人只读资料取价。 */
    @Test
    void referencePricesOnlyUseVisibleOrderLinesInOperationScope() {
        var customer = new CustomerArchiveEntity();
        customer.setId(21L);
        var doc = new SalesOrder();
        doc.id = 9L;
        doc.customerId = customer.getId();
        doc.status = "APPROVED";
        doc.number = "DEMO-9";
        var row = new SalesLine();
        row.id = 9007199254740993L;
        row.orderId = doc.id;
        row.skuId = 41L;
        row.po = "PO-A";
        row.seq = 1;
        row.price = new BigDecimal("19.0000000001");
        var rows = mock(SalesLineDao.class);
        var docs = mock(SalesOrderDao.class);
        var source = mock(SalesService.class);
        when(source.granted("sales:order:query")).thenReturn(true);
        when(source.authorized(anyString())).thenReturn(true);
        when(rows.selectList(any())).thenReturn(List.of(row));
        when(source.query(false)).thenAnswer(call -> Wrappers.lambdaQuery(SalesOrder.class));
        when(docs.selectList(any())).thenReturn(List.of(doc));
        when(source.clients(List.of(customer.getId()), null, false, false, false)).thenReturn(List.of(customer));
        var sku = sku(row.skuId);
        when(source.products(List.of(row.skuId), null, false, false, false)).thenReturn(List.of(sku));
        when(source.identity(sku)).thenReturn(Map.of("skuLabel", "DEMO"));
        var bridge = new SalesBridge(source, rows, docs);
        var ids = List.of(row.id);
        var expected = new SalesBridge.ReferencePrice(row.skuId, row.po, row.price);
        assertEquals(Map.of(row.id, expected), bridge.referencePrices(21L, ids));
        verify(source).query(false);
        verify(source, never()).query(true);
        assertTrue(bridge.referencePrices(22L, ids).isEmpty());
        doc.status = "DRAFT";
        assertTrue(bridge.referencePrices(21L, ids).isEmpty());
        doc.status = "CLOSED";
        row.price = BigDecimal.ZERO;
        assertEquals(BigDecimal.ZERO, bridge.referencePrices(21L, ids).get(row.id).price());
        row.price = null;
        assertTrue(bridge.referencePrices(21L, ids).isEmpty());
        row.price = BigDecimal.TEN;
        for (String key : List.of("price", "po", "status", "customerId", "skuId", "number")) {
            when(source.authorized(key)).thenReturn(false);
            assertTrue(bridge.referencePrices(21L, ids).isEmpty());
            when(source.authorized(key)).thenReturn(true);
        }
        when(source.products(List.of(row.skuId), null, false, false, false)).thenReturn(List.of());
        assertTrue(bridge.referencePrices(21L, ids).isEmpty());
        when(source.granted("sales:order:query")).thenReturn(false);
        assertTrue(bridge.referencePrices(21L, ids).isEmpty());
    }

    /** 核对件码原权限、长主键精度、缺失来源及开放平台响应。 */
    @Test
    void previewReturnsOnlyTheVisibleSkuForAnAdminRequest() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = spy(new SalesService(null, null, null, null, null, null, fields, null,
                null, null, null, null, null, null));
        doReturn(true).when(service).granted(anyString());

        // 两个待领用标签均应指向原行的同一规格。
        var doc = new SalesOrder();
        doc.id = 9L;
        doc.status = "APPROVED";
        var row = new SalesLine();
        row.id = 42L;
        row.skuId = 9223372036854775806L;
        row.seq = 1;
        row.pendingPieceCodes = List.of("DEMO-1", "DEMO-2");
        var rows = List.of(row);
        doReturn(doc).when(service).get(9L, false);
        doReturn(rows).when(service).children(9L);
        doNothing().when(service).verifySources(doc, rows, false, false);
        doReturn(List.of(sku(row.skuId))).when(service).products(List.of(row.skuId), null, false, false, false);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        var labels = service.pieceCodes(9L);
        assertEquals(2, labels.size());
        for (var label : labels) {
            assertEquals("9223372036854775806", mapper.valueToTree(label).path("skuId").textValue());
            assertFalse(mapper.valueToTree(label).has("salesLineId"));
        }

        // 开放入口以及具有业务授权的开放代办均不能获得管理端附加键。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        var open = mapper.valueToTree(service.pieceCodes(9L).getFirst());
        assertEquals("DEMO-1", open.path("pieceCode").asText());
        assertFalse(open.has("skuId"));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setOpenAccount(100L);
        assertFalse(mapper.valueToTree(service.pieceCodes(9L).getFirst()).has("skuId"));
        RequestUtil.setOpenAccount(null);
        // 规格字段和预览操作分别撤权，任意一项失权都不能继续预览。
        when(fields.canView("salesOrder", "skuId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.pieceCodes(9L));
        when(fields.canView("salesOrder", "skuId")).thenReturn(true);
        doReturn(List.of()).when(service).products(List.of(row.skuId), null, false, false, false);
        assertFalse(mapper.valueToTree(service.pieceCodes(9L).getFirst()).has("skuId"));
        doReturn(false).when(service).granted("sales:order:previewCodes");
        assertThrows(BusinessException.class, () -> service.pieceCodes(9L));
    }

    /** 同单多行读取 -> 仅允许授权规格进入查询子款时使用的父行集合。 */
    @Test
    @SuppressWarnings("unchecked")
    void detailPairsOnlyProjectedSalesLinesWithTheirOwnSku() {
        // 初始化隔离运行时的行序元数据，不依赖其他测试加载映射器。
        if (TableInfoHelper.getTableInfo(SalesLine.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),
                    "sales-reference-lines"), SalesLine.class);
        }
        // 两行货品，仅首行规格位于当前用户的可见范围内。
        var lines = mock(SalesLineDao.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("salesOrder", "costs")).thenReturn(false);
        when(fields.canView("salesOrder", "customerId")).thenReturn(false);
        // 直接检查传给套装服务的行键，避免仅验证孤立的键转换。
        var custom = mock(CustomOrderService.class);
        ObjectProvider<CustomOrderService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(custom);
        var service = spy(new SalesService(null, null, lines, null, null, null, fields, null,
                null, mock(PageDesignService.class), null, null, null, provider));
        doReturn(true).when(service).granted(anyString());
        // 采用实际投影链路，模拟一张同名规格的草稿。
        var doc = new SalesOrder();
        doc.id = 9L;
        doc.status = "DRAFT";
        var actual = new SalesLine();
        actual.id = 9223372036854775806L;
        actual.orderId = doc.id;
        actual.skuId = 101L;
        var hidden = new SalesLine();
        hidden.id = 99L;
        hidden.orderId = doc.id;
        hidden.skuId = 102L;
        doReturn(doc).when(service).get(9L, false);
        when(lines.selectList(any())).thenReturn(List.of(actual, hidden));
        doReturn(List.of(sku(101L))).when(service).products(List.of(101L, 102L), null, false, false, false);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        var detail = service.detail(9L);
        // 同一调用中只出现一条授权明细，未获准的另一货品不进入父行映射。
        assertEquals(1, ((List<?>) detail.get("lines")).size());
        verify(custom).parts(9L, Map.of("9223372036854775806", "101"));
        // 撤销套装组成查看权后，原销售行仍可读，组成服务不再被调用。
        when(fields.canView("salesOrder", "subItems")).thenReturn(false);
        assertFalse(service.detail(9L).containsKey("subItems"));
        verifyNoMoreInteractions(custom);
    }

    /** 仅本次已授权父行、套装规格和子款映射三者一致才附一对键。 */
    @Test
    void partsRequireTheVisibleParentLineAndBothProducts() {
        if (TableInfoHelper.getTableInfo(SalesSubItem.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),
                    "sales-reference"), SalesSubItem.class);
        }
        var fields = mock(FieldAccess.class);
        var sales = mock(SalesService.class);
        var lines = mock(SalesLineDao.class);
        var parts = mock(SalesSubItemDao.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(sales.authorized(anyString())).thenReturn(true);
        var service = new CustomOrderService(null, null, parts, sales, null, lines, null, null,
                null, null, null, null, null, null, null, null, fields, null,
                mock(DataScopeResolver.class), null, null, null, null, null);

        // 父与子同名，只有不同的规格键可定位各自档案。
        var part = new SalesSubItem();
        part.id = 55L;
        part.salesId = 9L;
        part.salesLineId = 42L;
        part.parentSkuId = 101L;
        part.skuId = 202L;
        part.quantity = BigDecimal.ONE;
        when(parts.selectList(any())).thenReturn(List.of(part));
        when(lines.skus(any(), any(), eq(List.of(101L)), isNull(), eq(false), eq(false),
                eq(false), eq(false), eq(false))).thenReturn(List.of(sku(101L)));
        when(parts.children(any(), any(), eq(List.of(202L)), eq(false))).thenReturn(List.of(sku(202L)));
        var parent = Map.of("42", "101");
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        var visible = service.parts(9L, parent).getFirst();
        assertEquals("101", visible.parentSkuId());
        assertEquals("202", visible.childSkuId());

        // 保留历史可见文本，父行错配及开放调用均不增加任何键。
        var stale = mapper.valueToTree(service.parts(9L, Map.of("42", "999", "77", "101")).getFirst());
        assertEquals("DEMO", stale.path("child").asText());
        assertFalse(stale.has("parentSkuId") || stale.has("childSkuId"));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        var open = mapper.valueToTree(service.parts(9L, parent).getFirst());
        assertFalse(open.has("parentSkuId") || open.has("childSkuId"));

        // 配置收权或组成规格出范围后，原有子款行也不可见。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setOpenAccount(100L);
        assertNull(service.parts(9L, parent).getFirst().childSkuId());
        RequestUtil.setOpenAccount(null);
        when(sales.authorized("quantity")).thenReturn(false);
        assertTrue(service.parts(9L, parent).isEmpty());
        when(sales.authorized("quantity")).thenReturn(true);
        when(fields.canView("productItem", "mappings")).thenReturn(false);
        assertTrue(service.parts(9L, parent).isEmpty());
        when(fields.canView("productItem", "mappings")).thenReturn(true);
        // 只有来源键、无可见标签的异常旧数据不应附加可下钻的键。
        var unnamed = sku(202L);
        unnamed.setItemCode("  ");
        when(parts.children(any(), any(), anyCollection(), eq(false))).thenReturn(List.of(unnamed));
        assertNull(service.parts(9L, parent).getFirst().parentSkuId());
        when(parts.children(any(), any(), anyCollection(), eq(false))).thenReturn(List.of());
        assertTrue(service.parts(9L, parent).isEmpty());
    }
}
