package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 物料档案反查计划按实际可展开的需求计单。 */
class MaterialPlanUsageTest {
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final ProductionBomDao bom = mock(ProductionBomDao.class);
    private final OrderReferences references = mock(OrderReferences.class);
    private final ProductionSourceBinding bindings = mock(ProductionSourceBinding.class);
    private final DemandLedger ledger = mock(DemandLedger.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final MaterialPlanService service = new MaterialPlanService(orders, bom, bindings, ledger,
            mock(DataScopeOperations.class, call -> call.getArgument(0)), references, fields,
            mock(ProductItemColorDao.class), mock(ProductItemSizeDao.class));

    /** 注册来源数据表元数据，单测只构造条件，不连接数据库。 */
    @BeforeAll
    static void tables() {
        var helper = new MapperBuilderAssistant(new MybatisConfiguration(), "usage-plan");
        TableInfoHelper.initTableInfo(helper, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(helper, ProductionBomEntity.class);
    }

    /** 缺少来源字段权时不能通过结果数量推断隐藏的计划。 */
    @Test
    void hiddenSourceDoesNotRunQueries() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(references.productionSourceKeys(true)).thenReturn(Set.of("productionNo", "productionBom"));
        assertTrue(service.usageOrderIds(MaterialArchive.FABRIC, 7L).isEmpty());
        verifyNoInteractions(bom, orders, ledger, bindings);
    }

    /** 两个面辅类别字段分别撤权时，反查不能通过固定类别绕过手动筛选授权。 */
    @Test
    void hiddenMaterialTypeStopsPlanBeforeReadingHeaders() {
        when(references.productionSourceKeys(true)).thenReturn(Set.of("productionNo", "sourceStyle", "productionBom",
                "bom.itemId", "bom.materialId", "bom.po", "bom.styleColor", "bom.styleSize"));
        for (var resource : List.of("productionOrderBom", "materialPlanLine")) {
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView(resource, "accessoryFlag")).thenReturn(false);
            assertTrue(service.usageOrderIds(MaterialArchive.FABRIC, 7L).isEmpty());
        }
        verifyNoInteractions(bom, orders, ledger, bindings);
    }

    /** 同物料的四张生产单，只有第一张的 PO、颜色和尺码全部匹配。重复明细不能重复计数。 */
    @Test
    void countsOnlyApplicableMaterialPlansInOneBatch() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(references.productionSourceKeys(true)).thenReturn(Set.of("productionNo", "sourceStyle", "productionBom",
                "bom.itemId", "bom.materialId", "bom.po", "bom.styleColor", "bom.styleSize", "po",
                "styleColors", "styleSizes", "orderColor", "orderSize"));
        var ids = List.of(1L, 2L, 3L, 4L);
        when(orders.selectList(any())).thenReturn(ids.stream().map(id -> {
            var row = new TradeOrderEntity();
            row.setId(id);
            return row;
        }).toList());
        when(bom.selectList(any())).thenReturn(ids.stream().map(id -> {
            var row = new ProductionBomEntity();
            row.setOrderId(id);
            row.setItemId(5L);
            row.setMaterialId(7L);
            row.setAccessoryFlag(false);
            row.setPo("PO-A");
            row.setStyleColor("红");
            row.setStyleSize("M");
            return row;
        }).toList());
        when(references.sourceStyles(Set.of(5L), false)).thenReturn(Map.of(5L, "款号"));
        when(references.items(Set.of(7L), false, OrderKind.FABRIC_PURCHASE))
                .thenReturn(Map.of(7L, new OrderLineEntity()));
        when(bindings.productionLines(Set.copyOf(ids), false)).thenReturn(Map.of(
                "11", line(11L, 1L, "PO-A", "红", "M"), "12", line(12L, 1L, "PO-A", "红", "M"),
                "21", line(21L, 2L, "PO-B", "红", "M"), "31", line(31L, 3L, "PO-A", "蓝", "M"),
                "41", line(41L, 4L, "PO-A", "红", "S")));
        assertEquals(Set.of(1L), service.usageOrderIds(MaterialArchive.FABRIC, 7L));
        verify(bindings).productionLines(Set.copyOf(ids), false);
        verifyNoInteractions(ledger);
    }

    /** 一条 PO 款色尺码行。 */
    private OrderLineEntity line(Long id, Long orderId, String po, String color, String size) {
        var value = new OrderLineEntity();
        value.setId(id);
        value.setOrderId(orderId);
        value.setItemId(5L);
        value.setPo(po);
        value.setColor(color);
        value.setSizeName(size);
        return value;
    }
}
