package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQuoteDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.QuoteProductionVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.mockito.ArgumentCaptor;

import static com.diluxue.diplus.boot.module.business.sample.service.QuoteProductionService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 全部来源、会话、数据范围及锁均为单测替身，不访问业务库。 */
class QuoteProductionServiceTest {
    private static ProductionBomEntity bom(long id) {
        var row = new ProductionBomEntity();
        row.setId(id);
        row.setOrderId(7L);
        row.setItemId(12L);
        row.setMaterialId(21L);
        row.setVersion(4);
        row.setSourceVersion(8);
        row.setAccessoryFlag(false);
        row.setSpecName("120g");
        row.setUnitName("米");
        row.setQuantity(new BigDecimal("1.2500"));
        row.setLossRate(new BigDecimal("2.00"));
        row.setPrice(new BigDecimal("12.800"));
        return row;
    }

    private static MaterialItemEntity fabric() {
        var value = new MaterialItemEntity();
        value.setId(21L);
        value.setCode("DEMO");
        value.setName("测试用料");
        value.setAccessoryFlag(false);
        value.setDisabledFlag(false);
        value.setVersion(8);
        value.setProcessUnitId(3L);
        value.setPurchaseUnitId(3L);
        return value;
    }

    private static SampleLine line(long id) {
        var row = new SampleLine();
        row.id = id;
        row.version = 2;
        row.materialId = 21L;
        row.spec = "120g";
        row.quantity = BigDecimal.ONE;
        row.price = new BigDecimal("13");
        row.lineRemark = "手工行备注";
        row.rowExtensions = Map.of("tag", List.of("手工内容"));
        return row;
    }

    private static SampleQuoteDTO.ProductionRefresh request(SampleQuoteDTO.ProductionRow... rows) {
        return new SampleQuoteDTO.ProductionRefresh(2L, 1, 7L, 8, List.of(rows));
    }

    private static SampleQuoteDTO.ProductionRow replace(long bom, long target) {
        return new SampleQuoteDTO.ProductionRow(bom, 4, target, 2, true);
    }

    @Test
    void onlyOriginalMaterialCategoryVersionAndIdenticalLiveUnitAreUsable() {
        var source = bom(11L);
        var material = fabric();
        var units = Map.of(3L, "米");
        assertTrue(validSnapshot(source, material, units));
        assertFalse(validSnapshot(source, material, Map.of()));
        assertFalse(validSnapshot(source, material, Map.of(3L, "码")));
        material.setPurchaseUnitId(4L);
        assertFalse(validSnapshot(source, material, units));
        material.setPurchaseUnitId(3L);
        material.setVersion(9);
        assertFalse(validSnapshot(source, material, units));
        material.setVersion(8);
        material.setAccessoryFlag(true);
        assertFalse(validSnapshot(source, material, units));
        material.setAccessoryFlag(false);
        material.setDisabledFlag(true);
        assertFalse(validSnapshot(source, material, units));
        source.setPrice(null);
        assertFalse(validSnapshot(source, fabric(), units));
        source.setPrice(BigDecimal.ZERO);
        assertTrue(validSnapshot(source, fabric(), units));
        source.setLossRate(new BigDecimal("100.0001"));
        assertFalse(validSnapshot(source, fabric(), units));
        source.setLossRate(null);
        source.setQuantity(BigDecimal.ZERO);
        assertFalse(validSnapshot(source, fabric(), units));
    }

    @Test
    void colorSizeAndPoMustApplyToTheSameOrderRow() {
        var row = bom(1L);
        row.setPo("A");
        row.setStyleColor("R");
        row.setStyleSize("S");
        var doc = new SampleDocument();
        doc.styleId = 12L;
        doc.color = "红";
        doc.size = "小";
        var red = new OrderLineEntity();
        red.setColor("红");
        red.setPo("A");
        red.setSizeName("小");
        red.setQuantity(BigDecimal.ONE);
        var blue = new OrderLineEntity();
        blue.setColor("蓝");
        blue.setSizeName("小");
        blue.setPo("B");
        blue.setQuantity(BigDecimal.TEN);
        var variants = new Variants(List.of(red, blue),
                Map.of("R", Set.of("R"), "红", Set.of("R"), "蓝", Set.of("B")), Map.of("小", Set.of("S"), "S", Set.of("S")));
        assertTrue(applies(doc, row, variants));
        row.setPo("B");
        assertFalse(applies(doc, row, variants));
        row.setPo(null);
        assertFalse(applies(doc, row, new Variants(List.of(red), Map.of("R", Set.of("R"), "红", Set.of("R", "R2")), variants.sizes())));
        row.setChildItemId(22L);
        assertFalse(applies(doc, row, variants));
        row.setChildItemId(null);
        doc.color = null;
        assertFalse(applies(doc, row, variants));
        row.setStyleColor(null);
        assertTrue(applies(doc, row, variants));
        doc.styleId = 91L;
        assertFalse(applies(doc, row, variants));
    }

    @Test
    void updateKeepsOrderKeysAndDynamicRowsAndOnlyAppendsMissingSpecifications() {
        var old = line(31L);
        var other = line(32L);
        other.materialId = 95L;
        var update = compareLine(bom(11L), fabric(), List.of(old));
        var source = bom(12L);
        source.setSpecName("130g");
        var add = compareLine(source, fabric(), List.of());
        var request = request(new SampleQuoteDTO.ProductionRow(12L, 4, null, null, false), replace(11L, 31L));
        var input = updates(request, List.of(other, old), List.of(update, add));
        assertEquals(2L, input.getId());
        assertEquals(1, input.getVersion());
        assertNull(input.getProductionOrderId());
        assertNull(input.getCrafts());
        assertNull(input.getExtensions());
        var lines = input.getLines();
        assertEquals(3, lines.size());
        assertEquals(32L, lines.getFirst().getId());
        assertTrue(lines.getFirst().getValues().isEmpty());
        assertEquals(31L, lines.get(1).getId());
        assertEquals(Map.of("quantity","1.25","price","12.8","lossRate","2"), lines.get(1).getValues());
        assertNull(lines.get(1).getRowExtensions());
        assertNull(lines.getLast().getId());
        assertEquals("130g", lines.getLast().getValues().get("spec"));
        assertEquals("21", lines.getLast().getValues().get("materialId"));
        assertEquals(Map.of("tag", List.of("手工内容")), old.rowExtensions);
        assertEquals("手工行备注", old.lineRemark);
    }

    @Test
    void rejectsStaleRepeatedUnconfirmedOrAmbiguousRowsBeforeSave() {
        var old = line(31L);
        var update = compareLine(bom(11L), fabric(), List.of(old));
        var other = compareLine(bom(12L), fabric(), List.of(old));
        var ambiguous = compareLine(bom(11L), fabric(), List.of(old, line(32L)));
        assertEquals("CONFLICT", ambiguous.action());
        assertNull(ambiguous.lineId());
        for (var bad : List.of(new SampleQuoteDTO.ProductionRow(11L, 3, 31L, 2, true),
                new SampleQuoteDTO.ProductionRow(11L, 4, 31L, 2, false),
                new SampleQuoteDTO.ProductionRow(11L, 4, 31L, 1, true), replace(11L, 30L), replace(12L, 31L))) {
            assertThrows(BusinessException.class, () -> updates(request(bad), List.of(old), List.of(update)));
        }
        var row = replace(11L, 31L);
        assertThrows(BusinessException.class, () -> updates(request(row), List.of(old), List.of(ambiguous)));
        assertThrows(BusinessException.class, () -> updates(request(row, row), List.of(old), List.of(update)));
        assertThrows(BusinessException.class, () -> updates(request(row, replace(12L, 31L)), List.of(old), List.of(update, other)));
        var add = compareLine(bom(11L), fabric(), List.of());
        assertThrows(BusinessException.class, () -> updates(request(row), List.of(), List.of(add)));
        old.quantity = new BigDecimal("1.25");
        old.lossRate = new BigDecimal("2");
        old.price = new BigDecimal("12.8");
        var same = compareLine(bom(11L), fabric(), List.of(old));
        assertEquals("SAME", same.action());
        assertThrows(BusinessException.class, () -> updates(request(row), List.of(old), List.of(same)));
    }

    @Test
    void partialSourceIdentityIsRejectedAndMissingPermissionsDoNotReadTheDraft() {
        var samples = mock(SampleService.class);
        var service = new QuoteProductionService(samples, mock(FieldAccess.class), null, null, null, null, null, null, null);
        var query = new SampleQuoteDTO.ProductionQuery();
        query.setVersion(1);
        query.setProductionOrderId(7L);
        assertThrows(BusinessException.class, () -> service.preview(2L, query));
        query.setProductionOrderVersion(8);
        try (var permissions = mockStatic(SampleService.class, CALLS_REAL_METHODS)) {
            permissions.when(() -> SampleService.granted(anyString())).thenReturn(true);
            permissions.when(() -> SampleService.granted("sample:quote:refreshProduction")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.preview(2L, query));
        }
        verifyNoInteractions(samples);
    }

    @Test
    void authorizedRefreshRechecksSourceAndOrderThenSavesOnceOrNotAtAll() {
        for (var type : List.of(OrderLineEntity.class, ProductionBomEntity.class, ProductItemColorEntity.class,
                ProductItemSizeEntity.class, MaterialItemEntity.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
        }
        var samples = mock(SampleService.class);
        var access = mock(FieldAccess.class);
        var scopes = mock(DataScopeOperations.class, AdditionalAnswers.returnsFirstArg());
        var boms = mock(ProductionBomDao.class);
        var orders = mock(OrderLineDao.class);
        var materials = mock(MaterialItemDao.class);
        var units = mock(DictDataDao.class);
        var service = new QuoteProductionService(samples, access, scopes, boms, orders, materials,
                mock(ProductItemColorDao.class), mock(ProductItemSizeDao.class), units);
        var doc = new SampleDocument();
        doc.id = 2L;
        doc.styleId = 12L;
        doc.version = 1;
        var order = new TradeOrderEntity();
        order.setId(7L);
        order.setVersion(8);
        order.setOrderNo("DEMO");
        var original = List.of(line(31L));
        var source = bom(11L);
        var orderLine = new OrderLineEntity();
        orderLine.setQuantity(BigDecimal.ONE);
        when(samples.productionQuote(2L, 1, true)).thenReturn(doc);
        when(samples.quoteProductionOrder(doc, 7L, 8)).thenReturn(order);
        when(samples.productionQuoteLines(doc)).thenReturn(original);
        when(samples.authorized(eq(SampleKind.quote), anyString())).thenReturn(true);
        when(samples.saveProductionQuote(any())).thenReturn("2");
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.canEdit(anyString(), anyString())).thenReturn(true);
        when(boms.selectList(any())).thenReturn(List.of(source));
        when(orders.selectList(any())).thenReturn(List.of(orderLine));
        when(materials.selectList(any())).thenReturn(List.of(fabric()));
        when(units.lockActiveLabel("product_unit", 3L)).thenReturn("米");
        var request = request(replace(11L, 31L));
        try (var session = mockStatic(RequestUtil.class);
             var permissions = mockStatic(SampleService.class, CALLS_REAL_METHODS)) {
            permissions.when(() -> SampleService.granted(anyString())).thenReturn(true);
            // 无附加查询权不读取辅料数据。
            permissions.when(() -> SampleService.granted("material:accessory:query")).thenReturn(false);
            assertEquals("2", service.refresh(request));
            session.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/sample/quote/{id}/production-materials"));
            session.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/material/item/{id}"));
            verify(access).canView("productionOrder", "productionBom");
            verify(access, never()).canView("fabricPurchase", "productionBom");
            verify(samples).lockQuoteMaterials(doc, original, Set.of(21L));
            verify(samples).quoteProductionOrder(doc, 7L, 8);
            var saved = ArgumentCaptor.forClass(SampleUpdateDTO.class);
            verify(samples).saveProductionQuote(saved.capture());
            assertEquals("12.8", saved.getValue().getLines().getFirst().getValues().get("price"));
            source.setVersion(5);
            assertThrows(BusinessException.class, () -> service.refresh(request));
            source.setVersion(4);
            when(access.canView("productionOrderBom", "price")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.refresh(request));
            when(access.canView("productionOrderBom", "price")).thenReturn(true);
            when(materials.selectList(any())).thenReturn(List.of());
            assertThrows(BusinessException.class, () -> service.refresh(request));
            verify(samples, times(1)).saveProductionQuote(any());
        }
    }
}
