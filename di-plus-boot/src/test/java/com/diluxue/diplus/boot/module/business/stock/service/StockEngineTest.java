package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 使用仓库锁、批次和流水替身验证库存状态切换，避免将测试单写到共享开发库。
 * @author DiPlus
 * @since 2026/12/28
 */
class StockEngineTest {
    private final StockLots lots = mock(StockLots.class);
    private final StockDocumentDao documents = mock(StockDocumentDao.class);
    private final StockLineDao lines = mock(StockLineDao.class);
    private final SupplyDao supply = mock(SupplyDao.class);
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);
    private final BizNoUtil numbers = mock(BizNoUtil.class);
    private final StockEngine engine = new StockEngine(lots, documents, lines, supply, ids, numbers);
    private final StockDocument doc = new StockDocument();
    private final StockLots.Lot source = new StockLots.Lot();

    /** 为条件更新初始化实体元数据，不使用外部数据库。 */
    @BeforeAll
    static void tables() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "stock-engine");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, SupplyRecord.class);
    }

    /** 同一批次实存十米、可用六米。 */
    @BeforeEach
    void prepare() {
        doc.id = 7L;
        doc.warehouseId = 12L;
        doc.number = "ST-002";
        doc.version = 3;
        source.id = 81L;
        source.materialId = 90L;
        source.warehouseId = doc.warehouseId;
        source.binId = 28L;
        source.unit = "米";
        source.color = "海蓝";
        source.balance = BigDecimal.TEN;
        source.available = BigDecimal.valueOf(6);
        source.eventMark = 120L;
        when(lots.lock(source.id, doc.id)).thenReturn(source);
        when(supply.cooperationUnit(90L)).thenReturn("米");
        when(supply.event(anyLong(), any(), anyString(), any(), any(), any())).thenReturn(1);
        when(ids.nextLongId()).thenReturn(130L, 131L, 132L, 133L);
    }

    /** 固定原单版本和批号，数量保持原精度。 */
    private StockLine line(long id, String quantity) {
        var row = new StockLine();
        row.id = id;
        row.documentId = doc.id;
        row.sequence = 1;
        row.lotId = source.id;
        row.version = 1;
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    /** 自制成品只在过账时按明细主键记增 -> 冲销记减 -> 有占用时整单拒绝。 */
    @Test
    void productionReceiptPostsOncePerLineAndReversesWithoutMaterialBatch() {
        var row = line(81, "5");
        row.progressId = 21L;
        row.styleId = 100L;
        row.lotId = null;
        engine.verify(StockKind.selfin, doc, List.of(row), "save");
        assertEquals("PC-81", row.batch);
        assertEquals("件", row.unit);
        engine.verify(StockKind.selfin, doc, List.of(row), "approve");
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
        engine.verify(StockKind.selfin, doc, List.of(row), "post");
        verify(supply).event(eq(130L), argThat(r -> r.lotId.equals(81L)), eq("stock-in"),
                eq(BigDecimal.valueOf(5)), any(), any());
        source.materialId = null;
        source.styleId = row.styleId;
        source.balance = BigDecimal.valueOf(5);
        source.available = BigDecimal.valueOf(4);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.selfin, doc, List.of(row), "reverse"));
        source.available = source.balance;
        doc.version++;
        engine.verify(StockKind.selfin, doc, List.of(row), "reverse");
        verify(supply).event(eq(131L), argThat(r -> r.lotId.equals(81L)), eq("stock-revin"),
                eq(BigDecimal.valueOf(-5)), any(), any());
        verify(supply, never()).insert(any(SupplyRecord.class));
    }

    /** 多行合并预占，不能绕过小数尾差或伪造商品、仓位。 */
    @Test
    void draftReservesAcrossRows() {
        var first = line(41, "4");
        first.styleId = 600L;
        first.binId = 1L;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.otherout, doc,
                List.of(first, line(42, "2.0000000001")), "save"));
        engine.verify(StockKind.otherout, doc, List.of(first, line(42, "2")), "save");
        assertEquals(source.materialId, first.materialId);
        assertNull(first.styleId);
        assertEquals(source.binId, first.binId);
        assertEquals("海蓝", first.color);
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 多来源行按主键排序加锁，任一来源超用时整个单不记账。 */
    @Test
    void validateWholeDocumentBeforePosting() {
        var missing = line(43, "1");
        missing.lotId = 93L;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.otherout, doc,
                List.of(missing, line(44, "1")), "post"));
        var order = inOrder(lots);
        order.verify(lots).lock(81L, 7L);
        order.verify(lots).lock(93L, 7L);
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 负向调整只能用现有可用量，不能提前用同单正向调整充抵。冲销正向也须扣除预占。 */
    @Test
    void adjustmentsRespectPriorClaims() {
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.adjust, doc, List.of(line(1, "0")), "save"));
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.adjust, doc,
                List.of(line(1, "8"), line(2, "-7")), "approve"));
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.adjust, doc, List.of(line(1, "8")), "reverse"));
        engine.verify(StockKind.adjust, doc, List.of(line(1, "-6")), "post");
        verify(supply).event(eq(130L), any(), eq("stock-out"), eq(BigDecimal.valueOf(-6)), any(), any());
    }

    /** 盘点不能重复登记、不能覆盖期间变化，实盘零也要校验占用。 */
    @Test
    void countChecksBookAndEventMark() {
        var item = line(50, "0");
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.count, doc, List.of(item), "save"));
        item.eventMark = source.eventMark;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.count, doc, List.of(item), "save"));
        source.available = BigDecimal.TEN;
        engine.verify(StockKind.count, doc, List.of(item), "save");
        assertEquals(BigDecimal.TEN, item.bookQuantity);
        assertEquals(BigDecimal.TEN.negate(), item.difference);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.count, doc, List.of(item, item), "approve"));
        source.eventMark++;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.count, doc, List.of(item), "post"));
        source.eventMark--;
        source.balance = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.count, doc, List.of(item), "approve"));
    }

    /** 盘亏只记差额，冲销后恢复原余额，更新自身流水界标。 */
    @Test
    void countPostsOnlyDelta() {
        var item = line(50, "7");
        item.eventMark = source.eventMark;
        when(lines.update(isNull(), any())).thenReturn(1);
        engine.verify(StockKind.count, doc, List.of(item), "save");
        engine.verify(StockKind.count, doc, List.of(item), "post");
        verify(supply).event(eq(130L), any(), eq("stock-out"), eq(BigDecimal.valueOf(-3)), any(), any());
        item.eventMark = ++source.eventMark;
        source.balance = item.quantity;
        doc.version++;
        engine.verify(StockKind.count, doc, List.of(item), "reverse");
        verify(supply).event(eq(131L), any(), eq("stock-revout"), eq(BigDecimal.valueOf(3)), any(), any());
        verify(lines, times(2)).update(isNull(), any());
    }

    /** 物料调拨先验证异仓，再按目标库位建批，同一行同版本写一出一入。 */
    @Test
    void transferCreatesPairedEvents() {
        var item = line(51, "6");
        item.targetBinId = 24L;
        doc.targetWarehouseId = doc.warehouseId;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.transfer, doc, List.of(item), "save"));
        doc.targetWarehouseId = 14L;
        when(numbers.generateOrderNo(BizOrderTypeEnum.SUPPLY_INBOUND)).thenReturn("IN-01");
        when(supply.insert(any(SupplyRecord.class))).thenReturn(1);
        engine.verify(StockKind.transfer, doc, List.of(item), "post");
        var lot = ArgumentCaptor.forClass(SupplyRecord.class);
        verify(supply).insert(lot.capture());
        assertEquals("PC-51", lot.getValue().batch);
        assertEquals("IN-01", lot.getValue().number);
        assertEquals(51L, lot.getValue().sourceId);
        assertEquals(51L, lot.getValue().lotId);
        assertEquals(14L, lot.getValue().warehouseId);
        assertEquals(24L, lot.getValue().binId);
        verify(supply).event(eq(130L), argThat(r -> r.lotId == 81L && r.id == 51L && r.version == 4),
                eq("stock-out"), eq(BigDecimal.valueOf(-6)), any(), any());
        verify(supply).event(eq(131L), argThat(r -> r.lotId == 51L && r.id == 51L && r.version == 4),
                eq("stock-in"), eq(BigDecimal.valueOf(6)), any(), any());
    }

    /** 一行一卷，拦截同单重复、历史卷号、同批超额及成品拆卷。 */
    @Test
    void rollChecksIdentityAndCombinedQuantity() {
        var first = line(52, "3");
        var second = line(53, "4");
        first.barcode = "R100";
        second.barcode = "R100";
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.roll, doc, List.of(first, second), "save"));
        second.barcode = "R101";
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.roll, doc, List.of(first, second), "save"));
        second.quantity = BigDecimal.ONE;
        engine.verify(StockKind.roll, doc, List.of(first, second), "save");
        assertEquals("R101", second.batch);
        when(lines.hasBarcode(first.id, first.barcode)).thenReturn(true);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.roll, doc, List.of(first), "approve"));
        source.materialId = null;
        source.styleId = 1L;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.roll, doc, List.of(second), "post"));
    }

    /** 其他入库成品直接按行成批，不产生伪造的物料单；销售只能用成品。 */
    @Test
    void finishedGoodsHaveOwnLotsAndCannotSellMaterials() {
        var inbound = line(55, "8");
        inbound.lotId = null;
        inbound.styleId = 33L;
        engine.verify(StockKind.otherin, doc, List.of(inbound), "save");
        engine.verify(StockKind.otherin, doc, List.of(inbound), "post");
        assertEquals("件", inbound.unit);
        verify(supply, never()).insert(any(SupplyRecord.class));
        verify(supply).event(eq(130L), argThat(r -> r.lotId == 55L), eq("stock-in"), eq(BigDecimal.valueOf(8)), any(), any());
        var sale = line(56, "2");
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.sale, doc, List.of(sale), "post"));
        source.materialId = null;
        source.styleId = 33L;
        engine.verify(StockKind.sale, doc, List.of(sale), "post");
        verify(supply).event(eq(131L), any(), eq("stock-out"), eq(BigDecimal.valueOf(-2)), any(), any());
    }

    /** 即使收支已抵平，只要下游仍在占用，冲销必须整单拒绝。撤销下游后原批次冲销再启用。 */
    @Test
    void materialReversalProtectsClaimsAndReusesLot() {
        var inbound = line(57, "10");
        inbound.lotId = null;
        inbound.materialId = source.materialId;
        engine.verify(StockKind.otherin, doc, List.of(inbound), "save");
        when(lots.lock(inbound.id, doc.id)).thenReturn(source);
        source.id = inbound.id;
        source.available = BigDecimal.TEN;
        when(supply.stockUsed(inbound.id)).thenReturn(true, false);
        when(supply.cooperationUsed(inbound.id)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.otherin, doc, List.of(inbound), "reverse"));
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.otherin, doc, List.of(inbound), "reverse"));
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
        var stored = new SupplyRecord();
        stored.id = stored.lotId = stored.sourceId = inbound.id;
        stored.kind = SupplyRecord.STOCK_LOT;
        stored.status = "POSTED";
        stored.materialId = source.materialId;
        when(supply.lock(inbound.id)).thenReturn(inbound.id);
        when(supply.selectById(inbound.id)).thenReturn(stored);
        when(supply.update(eq(stored), any())).thenReturn(1);
        engine.verify(StockKind.otherin, doc, List.of(inbound), "reverse");
        assertEquals("REVERSED", stored.status);
        verify(supply).event(eq(130L), argThat(r -> r.lotId == 57L), eq("stock-revin"), eq(BigDecimal.TEN.negate()), any(), any());
        doc.version++;
        engine.verify(StockKind.otherin, doc, List.of(inbound), "post");
        assertEquals("POSTED", stored.status);
        verify(supply).event(eq(131L), argThat(r -> r.lotId == 57L), eq("stock-in"), eq(BigDecimal.TEN), any(), any());
        verify(supply, never()).insert(any(SupplyRecord.class));
    }

    /** 已冲销单不得删除历史，不能替换原批次的货位或款号。无效档案仍可通过作废释放。 */
    @Test
    void reversedReceiptKeepsHistory() {
        var prior = line(58, "1");
        prior.styleId = 110L;
        prior.unit = "件";
        prior.batch = "AA";
        prior.lotId = null;
        when(lines.hasHistory(doc.id)).thenReturn(true);
        when(lines.hasLineHistory(prior.id)).thenReturn(true);
        when(lines.selectList(any())).thenReturn(List.of(prior));
        when(documents.selectById(doc.id)).thenReturn(doc);
        var change = line(58, "2");
        change.lotId = null;
        change.batch = "AA";
        change.styleId = 111L;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.otherin, doc, List.of(change), "save"));
        change.styleId = prior.styleId;
        engine.verify(StockKind.otherin, doc, List.of(change), "save");
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.otherin, doc, List.of(change), "delete"));
        engine.verify(StockKind.otherin, doc, List.of(change), "void");
    }

    /** 安全库存审核在仓库锁内判重，跨单下限上限及重复审核均不计流水。 */
    @Test
    void safetySerializesEffectiveThresholds() {
        var threshold = line(59, "5");
        threshold.lotId = null;
        threshold.materialId = 90L;
        threshold.upperQuantity = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.safety, doc, List.of(threshold), "save"));
        threshold.upperQuantity = null;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.safety, doc, List.of(threshold, threshold), "save"));
        engine.verify(StockKind.safety, doc, List.of(threshold), "save");
        when(documents.lockWarehouse(doc.warehouseId)).thenReturn(doc.warehouseId);
        when(documents.hasSafety(doc.id, doc.warehouseId, 90L, null)).thenReturn(true);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.safety, doc, List.of(threshold), "approve"));
        var order = inOrder(documents);
        order.verify(documents).lockWarehouse(doc.warehouseId);
        order.verify(documents).hasSafety(doc.id, doc.warehouseId, 90L, null);
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 成品调拨冲销先核验目标，即使可用量足够也不能绕过未撤销的下游调整。 */
    @Test
    void finishedTransferUndoChecksAllMovements() {
        var item = line(91, "1");
        source.materialId = null;
        source.styleId = 57L;
        source.unit = "件";
        doc.targetWarehouseId = 16L;
        var destination = new StockLots.Lot();
        destination.id = item.id;
        destination.warehouseId = doc.targetWarehouseId;
        destination.styleId = source.styleId;
        destination.balance = destination.available = BigDecimal.ONE;
        when(lots.lock(item.id, doc.id)).thenReturn(destination);
        when(lines.hasMovement(item.id)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.transfer, doc, List.of(item), "reverse"));
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
        engine.verify(StockKind.transfer, doc, List.of(item), "reverse");
        verify(supply).event(eq(130L), argThat(r -> r.lotId == 81L), eq("stock-revout"), eq(BigDecimal.ONE), any(), any());
        verify(supply).event(eq(131L), argThat(r -> r.lotId == 91L), eq("stock-revin"), eq(BigDecimal.ONE.negate()), any(), any());
    }

    /** 销售出库冲销后不能将历史销售流水转给另一客户。 */
    @Test
    void saleHistoryKeepsCustomer() {
        StockDocument previous = new StockDocument();
        previous.id = doc.id;
        previous.warehouseId = doc.warehouseId;
        previous.customerId = 41L;
        doc.customerId = 42L;
        source.materialId = null;
        source.styleId = 11L;
        when(lines.hasHistory(doc.id)).thenReturn(true);
        when(documents.selectById(doc.id)).thenReturn(previous);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.sale, doc, List.of(line(18, "3")), "save"));
    }

    /** 盘平不增加无意义流水，盘亏行更新条件失败须让主事务整体回滚。 */
    @Test
    void countWithNoVarianceProducesNoEventAndConflictThrows() {
        var item = line(44, "10");
        item.eventMark = source.eventMark;
        engine.verify(StockKind.count, doc, List.of(item), "post");
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
        verify(lines, never()).update(isNull(), any());
        item.quantity = BigDecimal.valueOf(8);
        when(lines.update(isNull(), any())).thenReturn(0);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.count, doc, List.of(item), "post"));
    }
}
