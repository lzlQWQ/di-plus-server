package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeAllocationDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeLineDao;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeAllocation;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 独立领料按原始来源、可用库存及其他出库权限逐步复核。仅使用模拟仓库和物料。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class NoticeIndependentTest {
    private final StockService inventory = mock(StockService.class);
    private final StockLotDao ancestry = mock(StockLotDao.class);
    private final SupplyDao lots = mock(SupplyDao.class);
    private final OrderLineDao orders = mock(OrderLineDao.class);
    private final ProductItemDao products = mock(ProductItemDao.class);
    private final ProductItemMaterialDao materials = mock(ProductItemMaterialDao.class);
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final NoticeLineDao details = mock(NoticeLineDao.class);
    private final NoticeAllocationDao claims = mock(NoticeAllocationDao.class);
    private final NoticeIndependent source = new NoticeIndependent(inventory, ancestry, lots, orders,
            products, materials, warehouses, mock(DataScopeOperations.class, AdditionalAnswers.returnsFirstArg()),
            resolver, details, claims);
    private final NoticeDocument doc = new NoticeDocument();
    private final SupplyRecord lot = new SupplyRecord();
    private final NoticeLine line = new NoticeLine();
    private final NoticeAllocation allocation = new NoticeAllocation();
    private final Map<Long, String> names = Map.of(4L, "物料甲");

    /** 初始化映射元数据，无数据库连接。 */
    @BeforeAll static void metadata() {
        for (var type : List.of(BasicWarehouseEntity.class, ProductItemEntity.class, ProductItemMaterialEntity.class,
                SupplyRecord.class, NoticeLine.class, NoticeAllocation.class, OrderLineEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    /** 选批有效且仓库范围允许。物料批次主键故意超过前端安全整数。 */
    @BeforeEach void prepare() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
        var warehouse = new BasicWarehouseEntity();
        warehouse.setId(9L);
        warehouse.setCode("WH1");
        warehouse.setName("本仓");
        when(warehouses.selectList(any())).thenReturn(List.of(warehouse));
        doc.id = 31L;
        doc.date = LocalDate.of(2026, 12, 31);
        doc.kind = "fabric";
        doc.status = "DRAFT";
        doc.sourceId = doc.warehouseId = 9L;
        doc.sourceType = "stock";
        lot.id = lot.lotId = 9007199254740993L;
        lot.materialId = 4L;
        lot.version = 0;
        lot.warehouseId = 9L;
        lot.batch = "库存甲";
        lot.kind = "Inbound";
        lot.color = "蓝";
        lot.unit = "米";
        when(lots.selectList(any())).thenReturn(List.of(lot));
        when(lots.lock(lot.id)).thenReturn(lot.id);
        var option = Map.<String, Object>of("value", lot.id.toString(), "lotName", lot.batch,
                "materialId", "4", "materialType", "fabric", "color", "蓝", "unit", "米", "available", "3.1234567891");
        when(inventory.noticeLots(eq(9L), any())).thenReturn(List.of(option));
        line.id = 6L;
        line.quantity = new BigDecimal("3.12345678");
        line.sortOrder = 1;
        NoticeService.bind(doc, line, "stock/9007199254740993/0");
        doc.lines = List.of(line);
        allocation.lineId = line.id;
        allocation.lotId = lot.id;
        allocation.quantity = line.quantity;
    }

    /** 清理本次模拟身份，避免污染其他模块测试。 */
    @AfterEach void cleanup() {
        RequestUtil.remove();
    }

    /** 仅复核锁住的本单时加回自身预占，候选传入文档键不能调高库存。 */
    @Test void availableQuantityIsBoundToRealLotAndCurrentReservation() {
        var current = source.read(NoticeKind.fabric, doc, true, true, ignored -> names);
        var demand = current.rows().get("stock/9007199254740993/0");
        assertEquals(line.quantity, demand.remaining());
        NoticeService.validateLines(doc, current);
        assertEquals(lot.batch, line.sourceBatch);
        assertEquals(lot.color, line.sourceColor);
        assertEquals(lot.unit, line.sourceUnit);
        doc.status = "ALLOCATED";
        when(claims.selectList(any())).thenReturn(List.of(allocation));
        var read = source.read(NoticeKind.fabric, doc, false, true, ignored -> names);
        assertEquals(line.quantity, read.rows().get(demand.key()).remaining());
        var locking = source.read(NoticeKind.fabric, doc, true, true, ignored -> names);
        assertEquals(line.quantity.multiply(BigDecimal.valueOf(2L)), locking.rows().get(demand.key()).remaining());
        verify(claims).selectList(any());
        lot.version = 1;
        assertFalse(NoticeIndependent.matches(demand, lot));
        assertThrows(BusinessException.class, () -> NoticeService.validateLines(doc,
                source.read(NoticeKind.fabric, doc, true, true, ignored -> names)));
    }

    /** 换仓、夹带制单、跨物料类别与越权批次都须在加锁前失败。 */
    @Test void rejectsCrossWarehouseAndUnauthorizedLotBeforeLocking() {
        doc.warehouseId = 7L;
        assertThrows(BusinessException.class, () -> NoticeIndependent.checkHeader(doc));
        doc.warehouseId = 9L;
        doc.mpsId = 12L;
        assertThrows(BusinessException.class, () -> NoticeIndependent.checkHeader(doc));
        doc.mpsId = null;
        assertThrows(BusinessException.class, () -> source.read(NoticeKind.accessory, doc, true, true, ignored -> names));
        when(inventory.noticeLots(eq(9L), any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> source.read(NoticeKind.fabric, doc, true, true, ignored -> names));
        verify(lots, never()).lock(any());
    }

    /** 普通采购可领，关联工单、专供加工或采购归属不完整的批次均不可借道。 */
    @Test void excludesTrackedAndDedicatedPurchasesIncludingDerivedBatches() {
        assertTrue(NoticeIndependent.general(lot, null, Map.of()));
        assertFalse(NoticeIndependent.general(lot, 81L, Map.of()));
        var purchase = new OrderLineEntity();
        purchase.setId(81L);
        var roots = Map.of(81L, purchase);
        assertTrue(NoticeIndependent.general(lot, 81L, roots));
        purchase.setSourceOrderId(91L);
        assertFalse(NoticeIndependent.general(lot, 81L, roots));
        purchase.setSourceOrderId(null);
        purchase.setProcessingLineId(53L);
        lot.kind = SupplyRecord.STOCK_LOT;
        var root = new SupplyRecord();
        root.id = lot.id;
        root.purchaseId = 81L;
        when(ancestry.processingPurchases(List.of(lot.id))).thenReturn(List.of(root));
        when(orders.selectList(any())).thenReturn(List.of(purchase));
        assertTrue(source.read(NoticeKind.fabric, doc, true, true, ignored -> names).rows().isEmpty());
        lot.mpsId = 2L;
        assertFalse(NoticeIndependent.general(lot, null, Map.of()));
    }

    /** 款号用料只能按有权原款和库存单位领用，原行改版后不能用现行标签重建历史。 */
    @Test void styleRequiresExactRevisionAndKeepsOriginalDimensions() {
        var product = new ProductItemEntity();
        product.setId(81L);
        product.setCode("STYLE");
        doc.sourceType = "style";
        doc.sourceId = product.getId();
        when(products.selectList(any())).thenReturn(List.of(product));
        var copy = new ProductMaterialVO.Snapshot();
        copy.setAccessory(false);
        copy.setPurchaseUnit("米");
        var material = new ProductItemMaterialEntity();
        material.setId(82L);
        material.setItemId(product.getId());
        material.setSortOrder(2);
        material.setMaterialId(4L);
        material.setVersion(7);
        material.setColorNumber("蓝");
        material.setSnapshot(copy);
        when(materials.selectList(any())).thenReturn(List.of(material));
        NoticeService.bind(doc, line, "style/82/7");
        var current = source.read(NoticeKind.fabric, doc, true, true, ignored -> names);
        NoticeService.validateLines(doc, current);
        assertEquals("蓝", line.sourceColor);
        assertNull(line.stockLotId);
        material.setColorNumber("红");
        material.setVersion(8);
        var changed = source.read(NoticeKind.fabric, doc, true, true, ignored -> names);
        assertEquals(0, changed.rows().get("style/82/8").remaining().signum());
        assertThrows(BusinessException.class, () -> NoticeService.validateLines(doc, changed));
        when(details.selectList(any())).thenReturn(List.of(line));
        var old = source.read(NoticeKind.fabric, doc, false, false, ignored -> names);
        assertEquals("蓝", old.rows().get("style/82/7").color());
        assertNull(old.rows().get("style/82/7").remaining());
        assertTrue(source.read(NoticeKind.fabric, doc, false, false, ignored -> Map.of()).rows().isEmpty());
        when(products.selectList(any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> source.read(NoticeKind.fabric, doc, true, true, ignored -> names));
    }

    /** 目标草稿仅含领用所需的真实日期、仓库、批次和数量，价格与订单归属不得由通知代填。 */
    @Test void createsOnlyOtherOutboundDraftAndReadsBackOriginalTarget() {
        when(inventory.save(eq(StockKind.otherout), any(), eq(true))).thenReturn("501");
        assertEquals(501L, source.transfer(doc, allocation));
        var command = ArgumentCaptor.forClass(StockUpdateDTO.class);
        verify(inventory).save(eq(StockKind.otherout), command.capture(), eq(true));
        assertEquals(Set.of("date", "warehouseId"), command.getValue().getValues().keySet());
        assertEquals(Map.of("lotId", lot.id.toString(), "quantity", line.quantity.toPlainString()),
                command.getValue().getLines().getFirst().getValues());
        when(inventory.detail(StockKind.otherout, 501L)).thenReturn(Map.of("number", "OUT", "status", "POSTED"));
        assertEquals("OUT", source.target(501L).get("number"));
        verify(inventory, never()).transition(any(), any(), any());
    }

    /** 目标不存在、未作废或仅冲销成已审时，不能回收通知。 */
    @Test void reverseNeedsRealVoidForOtherOutbound() throws Exception {
        var config = new MybatisConfiguration();
        String path = "mapper/business/notice/NoticeDao.xml";
        try (var input = org.apache.ibatis.io.Resources.getResourceAsStream(path)) {
            new org.apache.ibatis.builder.xml.XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
        }
        var query = config.getMappedStatement(NoticeDao.class.getName() + ".activeTargets").getBoundSql(Map.of("id", 7L));
        assertTrue(query.getSql().contains("a.target_kind='otherout' AND d.id=a.target_id AND d.kind='otherout' AND d.deleted=0"));
        assertTrue(query.getSql().contains("d.id IS NULL OR d.status!='VOID'"));
        assertEquals(1, query.getParameterMappings().size());
    }
}
