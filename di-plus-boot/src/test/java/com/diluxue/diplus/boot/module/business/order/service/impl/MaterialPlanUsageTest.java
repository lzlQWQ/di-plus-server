package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.MaterialPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import java.math.BigDecimal;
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
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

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

    /** 模拟加工选择器已有的计划和生产单字段授权。 */
    private MaterialPlanQueryDTO picker() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(references.productionSourceKeys(true)).thenReturn(Set.of("productionNo", "sourceStyle", "productionBom",
                "bom.itemId", "bom.materialId", "bom.po", "bom.styleColor", "bom.styleSize", "po", "orderColor",
                "orderSize", "orderQty", "bom.quantity", "bom.lossRate"));
        var query = new MaterialPlanQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(1L);
        query.setProcessingMode(MaterialPlanQueryDTO.ProcessingMode.LINES);
        return query;
    }

    /** 普通列表与加工选单须先核对来源字段，再校验主表动态条件，拒绝后不查询订单或需求。 */
    @Test
    void planAndPickerCheckProjectedFiltersBeforeLoadingOrders() {
        var query = picker();
        String raw = "{\"ext_001\":[\"行值\"]}";
        query.setExtensionFilter(raw);
        var pageFields = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "pageFields", pageFields);
        doThrow(new BusinessException("明细不能用于物料计划筛选")).when(pageFields)
                .restrictProjection(any(), eq(PageModule.materialPlan), eq(raw));

        assertThrows(BusinessException.class, () -> service.queryPage(query));
        query.setProcessingMode(null);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        when(fields.canView("productionOrder", "status")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        verify(pageFields, times(2)).restrictProjection(any(), eq(PageModule.materialPlan), eq(raw));
        verifyNoInteractions(orders, ledger, bom, bindings);
    }

    /** 用同一个款号和物料构造两张来源单，避免靠档案名称推断订单或误合并。 */
    private ProductionBomEntity material(long orderId, String qty) {
        var material = new ProductionBomEntity();
        material.setId(orderId + 500L);
        material.setOrderId(orderId);
        material.setItemId(5L);
        material.setMaterialId(7L);
        material.setMaterialName("全棉");
        material.setQuantity(new BigDecimal(qty));
        material.setAccessoryFlag(false);
        return material;
    }

    /** 第二批生产单的物料按数值排在第一批之前，筛选与总数均以全部可见明细为准。 */
    @Test
    void pickerRanksAcrossBatchesAndNeverLoadsBalances() {
        var query = picker();
        var sort = new PageParam.HeaderSort();
        sort.setField("plannedQty");
        sort.setAsc(false);
        query.setHeaderSort(sort);
        var filter = new PageParam.HeaderFilter();
        filter.setField("orderColor");
        filter.setValue("红");
        query.setHeaderFilters(List.of(filter));
        when(orders.selectPage(any(Page.class), any())).thenAnswer(call -> {
            Page<TradeOrderEntity> page = call.getArgument(0);
            long start = page.getCurrent() == 1 ? 1L : 101L;
            return page.setRecords(java.util.stream.LongStream.rangeClosed(start, start == 1L ? 100L : 101L)
                    .mapToObj(id -> {
                        var record = new TradeOrderEntity();
                        record.setId(id);
                        record.setOrderNo("PO-" + id);
                        return record;
                    }).toList());
        });
        when(bom.selectList(any())).thenReturn(List.of(material(1L, "2")), List.of(material(101L, "10")));
        when(references.sourceStyles(Set.of(5L), false)).thenReturn(Map.of(5L, "款号"));
        when(references.items(Set.of(7L), false, OrderKind.FABRIC_PURCHASE))
                .thenReturn(Map.of(7L, new OrderLineEntity()));
        var first = line(11L, 1L, "PO-A", "红", "M");
        var last = line(21L, 101L, "PO-B", "红", "S");
        var excluded = line(22L, 101L, "PO-C", "蓝", "M");
        for (var detail : List.of(first, last, excluded)) detail.setQuantity(BigDecimal.ONE);
        when(bindings.productionLines(anySet(), eq(false))).thenReturn(Map.of("11", first), Map.of("21", last, "22", excluded));
        var page = service.queryPage(query);
        assertEquals(2L, page.getTotal());
        assertEquals(2L, page.getPages());
        assertEquals("PO-101", page.getList().getFirst().getOrderNo());
        assertEquals(List.of("21"), page.getList().getFirst().getLines().getFirst().getSourceLineIds());
        verifyNoInteractions(ledger);
    }

    /** 按 BOM 先合并再查排，未授权字段不能借筛选或排序推断，普通计划入口仍禁用明细条件。 */
    @Test
    void pickerGroupsBeforeFilteringAndRejectsUnauthorizedColumns() {
        var query = picker();
        query.setProcessingMode(MaterialPlanQueryDTO.ProcessingMode.BOM);
        var filter = new PageParam.HeaderFilter();
        filter.setField("plannedQty");
        filter.setValue("0.00000003");
        query.setHeaderFilters(List.of(filter));
        var page = new ProcessingPlanPage(query, references.productionSourceKeys(true), fields);
        var header = new MaterialPlanVO();
        header.setId(1L);
        var first = line(11L, 1L, "PO-A", "红", "M");
        var second = line(12L, 1L, "PO-A", "红", "S");
        first.setQuantity(BigDecimal.ONE);
        second.setQuantity(BigDecimal.TWO);
        var material = material(1L, "0.00000001");
        page.accept(header, first, material);
        page.accept(header, second, material);
        var result = page.result();
        assertEquals(1L, result.getTotal());
        var row = result.getList().getFirst().getLines().getFirst();
        assertEquals(List.of("11", "12"), row.getSourceLineIds());
        assertEquals("M,S", row.getOrderSize());
        assertEquals("PO-A", row.getPo());
        filter.setField("orderColor");
        when(fields.canView("materialPlanLine", "orderColor")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        filter.setField("purchaseClosed");
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        query.setProcessingMode(null);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        verifyNoInteractions(orders, bom, ledger);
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
