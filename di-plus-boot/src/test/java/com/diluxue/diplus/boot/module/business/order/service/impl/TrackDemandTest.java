package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 进度报表的内部读取批次不能共用一张订单的展开额度。
 * @author DiPlus
 * @since 2026/12/28
 */
class TrackDemandTest {
    /** 构造一百单各三十条配码和七种通用料 -> 逐单检验二万一千项需求，无需写入真实库。 */
    @Test
    void unrelatedOrdersCannotExhaustAnotherOrdersExpansionLimit() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "order-track"), TradeOrderEntity.class);
        var orders = mock(TradeOrderDao.class);
        var bom = mock(ProductionBomDao.class);
        var bindings = mock(ProductionSourceBinding.class);
        var refs = mock(OrderReferences.class);
        // 独立复核原单字段和档案读取，不读取任何预占。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(refs.productionSourceKeys(true)).thenReturn(Set.of("productionNo", "productionBom", "sourceStyle",
                "bom.itemId", "bom.materialId", "bom.po", "bom.styleColor", "bom.styleSize", "po", "orderQty",
                "bom.quantity", "bom.lossRate", "styleColors", "styleSizes", "orderColor", "orderColorCode", "orderSize"));
        when(refs.sourceStyles(anySet(), eq(false))).thenReturn(Map.of(1L, "款号"));
        when(refs.items(anySet(), eq(false), any())).thenReturn(Map.of(2L, new OrderLineEntity()));
        var heads = new ArrayList<TradeOrderEntity>();
        var materials = new ArrayList<ProductionBomEntity>();
        var rows = new HashMap<String, OrderLineEntity>();
        for (long order = 1; order <= 100; order++) {
            var head = new TradeOrderEntity();
            head.setId(order);
            heads.add(head);
            for (int i = 0; i < 30; i++) {
                var line = new OrderLineEntity();
                line.setId(order * 100 + i);
                line.setOrderId(order);
                line.setItemId(1L);
                line.setQuantity(BigDecimal.ONE);
                rows.put(line.getId().toString(), line);
            }
            for (int i = 0; i < 7; i++) {
                var material = new ProductionBomEntity();
                material.setOrderId(order);
                material.setId(order * 100 + i);
                material.setAccessoryFlag(false);
                material.setItemId(1L);
                material.setMaterialId(2L);
                material.setQuantity(BigDecimal.ONE);
                material.setLossRate(BigDecimal.ZERO);
                materials.add(material);
            }
        }
        when(orders.selectList(any())).thenReturn(heads);
        when(bom.selectList(any())).thenReturn(materials);
        when(bindings.productionLines(anySet(), eq(false))).thenReturn(rows);
        // 生产单原范围仍由原计划接口施加。
        var service = new MaterialPlanService(orders, bom, bindings, null, mock(DataScopeOperations.class, call -> call.getArgument(0)),
                refs, fields, mock(ProductItemColorDao.class), mock(ProductItemSizeDao.class));
        var expanded = service.completeDemand(heads.stream().map(TradeOrderEntity::getId).collect(Collectors.toSet()));
        assertEquals(100, expanded.size());
        expanded.values().forEach(header -> assertEquals(210, header.getLines().size()));
    }
}
