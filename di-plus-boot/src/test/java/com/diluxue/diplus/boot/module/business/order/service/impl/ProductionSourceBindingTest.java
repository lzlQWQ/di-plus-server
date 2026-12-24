package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 生产来源的并发、权限、汇总与历史兼容边界。 */
class ProductionSourceBindingTest {
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final OrderLineDao lines = mock(OrderLineDao.class);
    private final ProductionBomDao bom = mock(ProductionBomDao.class);
    private final OrderReferences refs = mock(OrderReferences.class);
    private final ProductionSourceBinding service = new ProductionSourceBinding(orders, lines, bom, null,
            mock(DataScopeOperations.class, call -> {
                var wrapper = (com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<?>) call.getArgument(0);
                assertFalse(wrapper.getSqlSegment().contains("FOR SHARE"), "先完成数据范围过滤再锁定");
                return wrapper;
            }), refs, null, null);
    private static final Set<String> KEYS = Set.of("productionNo", "productionBom", "po", "orderQty", "sourceStyle",
            "bom.itemId", "bom.materialId", "bom.po", "bom.quantity", "bom.styleColor", "bom.styleSize", "bom.unitName", "bom.lossRate");

    @Test
    void matchesOnlyUnambiguousStyleVariants() {
        var codes = Map.of("红", Set.of("R"), "R", Set.of("R"), "蓝", Set.of("B"), "同名", Set.of("B", "R"));
        assertTrue(ProductionSourceBinding.variant("R", "红", codes));
        assertFalse(ProductionSourceBinding.variant("R", "蓝", codes));
        assertThrows(BusinessException.class, () -> ProductionSourceBinding.variant("同名", "红", codes));
        assertFalse(ProductionSourceBinding.variant("S", "L", null));
    }

    @Test
    void hiddenStyleAlsoHidesBoundUsage() {
        var line = new com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO();
        line.setSourceOrderVersion(1);
        line.setSourceLineIds(List.of("1"));
        line.setSourceBomId(8L);
        line.setSingleQty(BigDecimal.ONE);
        line.setUsageUnit("米");
        line.setPart("袖口");
        TradeOrderServiceImpl.protectSource(line, KEYS, false);
        assertNull(line.getSourceLineIds());
        assertNull(line.getSourceBomId());
        assertNull(line.getSingleQty());
        assertNull(line.getUsageUnit());
        assertNull(line.getPart());
    }

    /** 单元测试未启动 Spring，需要注册 lambda 投影使用的字段元数据。 */
    @BeforeAll
    static void initTables() {
        var helper = new MapperBuilderAssistant(new MybatisConfiguration(), "production-sources");
        TableInfoHelper.initTableInfo(helper, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(helper, OrderLineEntity.class);
        TableInfoHelper.initTableInfo(helper, ProductionBomEntity.class);
    }

    /** 清理提交字段的请求上下文。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 选择同款两个不同 PO 的 70+35 件。 */
    private static OrderLineEntity purchase() {
        var value = new OrderLineEntity();
        value.setSourceOrderId(3L);
        value.setSourceOrderVersion(5);
        value.setProductionNo("SC-1");
        value.setSourceBomId(22L);
        value.setSourceLineIds(List.of("12", "13"));
        value.setItemId(6L);
        value.setOrderQty(new BigDecimal("105.00000000"));
        value.setStyleCode("KM1");
        value.setPo("海外,海外加单");
        return value;
    }

    /** 生产需求行，主键不能由 PO 文字反推。 */
    private static OrderLineEntity source(long id, String po, int count) {
        var line = new OrderLineEntity();
        line.setOrderId(3L);
        line.setItemId(44L);
        line.setItemCode("KM1");
        line.setId(id);
        line.setPo(po);
        line.setQuantity(BigDecimal.valueOf(count));
        return line;
    }

    /** 整单版本变化、跨单和跨款来源、汇总伪造和重复取用必须被拦截。 */
    @Test
    void rechecksVersionDemandAndBom() {
        var order = new TradeOrderEntity();
        order.setId(3L);
        order.setVersion(5);
        order.setOrderNo("SC-1");
        var selected = purchase();
        var material = new ProductionBomEntity();
        material.setId(22L);
        material.setItemId(44L);
        material.setMaterialId(6L);
        material.setOrderId(3L);
        var a = source(12L, "海外", 70);
        var b = source(13L, "海外加单", 35);
        when(orders.selectList(any())).thenReturn(List.of(order));
        when(lines.selectList(any())).thenReturn(List.of(a, b));
        when(bom.selectList(any())).thenReturn(List.of(material));
        when(refs.sourceStyles(Set.of(44L), true)).thenReturn(Map.of(44L, "KM1"));
        var rows = List.of(selected);
        Map<Long, OrderLineEntity> originals = new HashMap<>();
        service.validate(rows, originals, KEYS);
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, Set.of("productionNo")));
        assertThrows(BusinessException.class, () -> service.validate(List.of(selected, purchase()), originals, KEYS));
        order.setVersion(6);
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        order.setVersion(5);
        selected.setPo("海外");
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        selected.setPo("海外,海外加单");
        selected.setOrderQty(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        selected.setOrderQty(BigDecimal.valueOf(105));
        material.setMaterialId(9L);
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        material.setMaterialId(6L);
        material.setPo("海外");
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        material.setPo(null);
        material.setStyleColor("红色");
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        material.setStyleColor(null);
        b.setItemId(45L);
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        b.setItemId(44L);
        b.setOrderId(4L);
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
        selected.setSourceLineIds(List.of("12", "12"));
        assertThrows(BusinessException.class, () -> service.validate(rows, originals, KEYS));
    }

    /** 历史无行键或已过期快照不因为更改采购自有价格被覆盖。 */
    @Test
    void untouchedHistoryDoesNotRebindOnPriceChange() {
        var old = purchase();
        var next = purchase();
        old.setId(9L);
        next.setId(9L);
        next.setPrice(BigDecimal.TEN);
        next.setOrderQty(BigDecimal.valueOf(105));
        service.validate(List.of(next), Map.of(9L, old), Set.of());
        ProductionSourceBinding.clear(old);
        ProductionSourceBinding.clear(next);
        service.validate(List.of(next), Map.of(9L, old), Set.of());
        assertThrows(BusinessException.class, () -> service.validate(List.of(next), Map.of(), KEYS));
        verifyNoInteractions(orders, lines, bom, refs);
    }

    /** 关联键随来源权限裁剪，采购实际价格独立。 */
    @Test
    void protectsInternalIdsAndUsageButPreservesPurchasePrice() {
        var line = new OrderLineVO();
        line.setSourceOrderId(3L);
        line.setSourceOrderVersion(1);
        line.setSourceBomId(8L);
        line.setSourceLineIds(List.of("2"));
        line.setSingleQty(BigDecimal.TEN);
        line.setPlannedQty(BigDecimal.TEN);
        line.setPrice(BigDecimal.ONE);
        TradeOrderServiceImpl.protectSource(line, Set.of());
        assertNull(line.getSourceOrderVersion());
        assertNull(line.getSourceBomId());
        assertNull(line.getSourceLineIds());
        assertNull(line.getSingleQty());
        assertNull(line.getPlannedQty());
        assertEquals(BigDecimal.ONE, line.getPrice());
    }

    /** 大主键通过字符串传输且编辑时可明确清空。 */
    @Test
    void supportsExactKeysAndExplicitClearing() throws Exception {
        var input = new ObjectMapper().readValue("""
               {"sourceOrderId":"7","sourceOrderVersion":0,"sourceBomId":null,"sourceLineIds":["9007199254740993"]}
               """, OrderLineUpdateDTO.class);
        assertEquals(0, input.getSourceOrderVersion());
        assertEquals(List.of("9007199254740993"), input.getSourceLineIds());
        assertTrue(RequestUtil.getSubmittedProperties(input).containsAll(
                List.of("sourceOrderId", "sourceOrderVersion", "sourceBomId", "sourceLineIds")));
    }
}
