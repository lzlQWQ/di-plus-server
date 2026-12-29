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
    /** 已结期间拦截与记账使用同一事务。 */
    private final StockPeriodGuard months = mock(StockPeriodGuard.class);
    private final StockEngine engine = new StockEngine(lots, documents, lines, supply, ids, numbers, months);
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
        when(lots.lock(source.id, doc.id, StockReportKind.tool)).thenReturn(source);
        when(lots.lock(source.id, doc.id, StockReportKind.consume)).thenReturn(source);
        when(supply.cooperationUnit(90L)).thenReturn("米");
        when(supply.event(anyLong(), any(), anyString(), any(), any(), any())).thenReturn(1);
        when(ids.nextLongId()).thenReturn(130L, 131L, 132L, 133L);
    }

    /** 同仓预留只改变订单归属，不能因抵扣已占完原料再拒绝过账，也不能产生新批次。 */
    @Test
    void reservationTransferKeepsSameLotAndBinWithoutMovement() {
        doc.targetWarehouseId = doc.warehouseId;
        doc.reservationHoldId = doc.id;
        source.batch = "A-100";
        source.available = BigDecimal.ZERO;
        var row = line(5L, "3");
        row.targetBinId = source.binId;
        engine.verify(StockKind.transfer, doc, List.of(row), "post");
        assertEquals(source.batch, row.batch);
        assertEquals(source.binId, row.binId);
        assertEquals(source.materialId, row.materialId);
        engine.verify(StockKind.transfer, doc, List.of(row), "reverse");
        verify(months, times(2)).requireMaterialOpen(doc.warehouseId, null, doc.date);
        verifyNoInteractions(supply, ids, numbers);
        row.targetBinId = 55L;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.transfer, doc, List.of(row), "post"));
        row.targetBinId = source.binId;
        doc.targetWarehouseId = 87L;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.transfer, doc, List.of(row), "post"));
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

    /** 两类专用库存共用同批次争量校验，超可用禁止过账 -> 可用足额记账 -> 冲销按原方向恢复。 */
    @Test
    void dedicatedIssuesProtectClaimsAndReverse() {
        // 两种单据均不能透支预占，按原出库流水冲销。
        for (var kind : List.of(StockKind.toolout, StockKind.consumeout)) {
            assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(line(50, "7")), "post"));
            // 每种单据使用独立的版本号，按批次的可用量上限出库。
            var row = line(50, "6");
            engine.verify(kind, doc, List.of(row), "post");
            doc.version++;
            engine.verify(kind, doc, List.of(row), "reverse");
        }
        // 同方向各两笔，失败分支不写流水。
        verify(supply, times(2)).event(anyLong(), any(), eq("stock-out"), eq(BigDecimal.valueOf(-6)), any(), any());
        verify(supply, times(2)).event(anyLong(), any(), eq("stock-revout"), eq(BigDecimal.valueOf(6)), any(), any());
        verify(supply, times(4)).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 工具和易耗品均校验零实盘 -> 账面数量不变而流水变化仍须阻断。 */
    @Test
    void dedicatedCountsProtectEventMark() {
        // 实存十件且无其他预占，允许全盘亏。
        source.available = source.balance;
        for (var kind : List.of(StockKind.toolcount, StockKind.consumecount)) {
            // 各单分别绑定选批时的流水上界。
            var row = line(50, "0");
            row.eventMark = source.eventMark;
            engine.verify(kind, doc, List.of(row), "save");
            assertEquals(BigDecimal.TEN.negate(), row.difference);
            // 等额变动后实存相同，旧流水上界已失效。
            source.eventMark++;
            assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(row), "post"));
        }
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 单据类型控制双仓入账 -> 同仓拒绝 -> 两个专用类别各生成对应双向流水。 */
    @Test
    void dedicatedTransferPostsPairedEvents() {
        // 原批已有其他草稿占用，调拨限剩余六件。
        when(numbers.generateOrderNo(BizOrderTypeEnum.SUPPLY_INBOUND)).thenReturn("IN-01", "IN-02");
        when(supply.insert(any(SupplyRecord.class))).thenReturn(1);
        for (var kind : List.of(StockKind.tooltransfer, StockKind.consumetransfer)) {
            // 目标库位和新批次键必须与原批次分开。
            var row = line(51, "6");
            row.targetBinId = 24L;
            doc.targetWarehouseId = doc.warehouseId;
            assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(row), "save"));
            doc.targetWarehouseId = 14L;
            engine.verify(kind, doc, List.of(row), "post");
        }
        // 按行核对源、目标两侧，不能只检查总数量。
        verify(supply, times(2)).insert(argThat((SupplyRecord lot) -> "DedicatedLot".equals(lot.kind)
                && !SupplyRecord.internalLot(lot.kind) && lot.warehouseId.equals(14L) && lot.binId.equals(24L)));
        verify(supply, times(2)).event(anyLong(), argThat(event -> source.id.equals(event.lotId)), eq("stock-out"), eq(BigDecimal.valueOf(-6)), any(), any());
        verify(supply, times(2)).event(anyLong(), argThat(event -> Long.valueOf(51L).equals(event.lotId)), eq("stock-in"), eq(BigDecimal.valueOf(6)), any(), any());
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

    /** 同仓改色规 -> 保留调出资料 -> 核验新批与成对流水。 */
    @Test
    void sameWarehouseReclassificationPostsTargetOnly() {
        // 源批与调入批共用库位，批号明确变更。
        var item = line(51, "6");
        doc.targetWarehouseId = doc.warehouseId;
        source.batch = "0008";
        source.spec = "120";
        source.tracked = true;
        source.orderId = 43L;
        source.mpsId = 44L;
        item.releaseTrack = false;
        item.targetColor = "靛蓝";
        item.targetSpec = "130";
        item.batch = "0009";
        // 首次过账分配内部批次编号。
        when(numbers.generateOrderNo(BizOrderTypeEnum.SUPPLY_INBOUND)).thenReturn("IN-02");
        when(supply.insert(any(SupplyRecord.class))).thenReturn(1);
        engine.verify(StockKind.transfer, doc, List.of(item), "post");
        // 原单读到原色规，新批持有目标色规且不改变总实存。
        assertEquals("海蓝", item.color);
        assertEquals("120", item.spec);
        assertTrue(item.rebatch);
        verify(supply).insert(argThat((SupplyRecord lot) -> "靛蓝".equals(lot.color) && "130".equals(lot.spec)
                && source.orderId.equals(lot.orderId) && source.mpsId.equals(lot.mpsId)
                && lot.purchaseId == null && lot.purchaseOrderId == null
                && "0009".equals(lot.batch) && source.binId.equals(lot.binId) && doc.warehouseId.equals(lot.warehouseId)));
        verify(supply).event(eq(130L), argThat(event -> source.id.equals(event.lotId)), eq("stock-out"), eq(BigDecimal.valueOf(-6)), any(), any());
        verify(supply).event(eq(131L), argThat(event -> item.id.equals(event.lotId)), eq("stock-in"), eq(BigDecimal.valueOf(6)), any(), any());
    }

    /** 跨仓、装框及拆卷只改变批次身份，不能从其他入口绕开释放。 */
    @Test
    void derivedMaterialLotsKeepOwnershipOutsidePurchasePool() {
        source.orderId = 43L;
        source.mpsId = 44L;
        source.tracked = true;
        when(supply.insert(any(SupplyRecord.class))).thenReturn(1);
        for (var kind : List.of(StockKind.transfer, StockKind.roll, StockKind.frame)) {
            var item = line(52 + kind.ordinal(), "1");
            doc.targetWarehouseId = kind == StockKind.transfer ? 14L : null;
            if (kind != StockKind.transfer) item.barcode = "000" + item.id;
            item.releaseTrack = true;
            assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(item), "post"));
            item.releaseTrack = null;
            engine.verify(kind, doc, List.of(item), "post");
        }
        verify(supply, times(3)).insert(argThat((SupplyRecord lot) -> source.orderId.equals(lot.orderId)
                && source.mpsId.equals(lot.mpsId) && lot.purchaseId == null && lot.purchaseOrderId == null));
    }

    /** 仅明确办理同仓整批释放时清空新批次归属，不得修改原批及其回退依据。 */
    @Test
    void explicitReleaseLeavesOriginalOwnerIntact() {
        var item = line(51, "10");
        item.releaseTrack = true;
        doc.targetWarehouseId = doc.warehouseId;
        source.batch = "原批";
        source.available = source.balance;
        source.orderId = 43L;
        source.mpsId = 44L;
        source.tracked = true;
        when(supply.insert(any(SupplyRecord.class))).thenReturn(1);
        engine.verify(StockKind.transfer, doc, List.of(item), "post");
        verify(supply).insert(argThat((SupplyRecord lot) -> item.id.equals(lot.id)
                && lot.orderId == null && lot.mpsId == null && lot.purchaseId == null));
        assertEquals(43L, source.orderId);
        assertEquals(44L, source.mpsId);
        assertTrue(source.tracked);
    }

    /** 跟单仍有占用 -> 释放整批失败 -> 无任何库存流水。 */
    @Test
    void trackingReleaseCannotConsumeOtherReservations() {
        // 十米实存仅六米可用，不能借解锁挪走四米预留。
        var item = line(51, "10");
        doc.targetWarehouseId = doc.warehouseId;
        source.batch = "原批";
        source.tracked = true;
        item.releaseTrack = true;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.transfer, doc, List.of(item), "post"));
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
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

    /** 已封物料仓阻断调拨和拆卷的正反记账，不留下出库或入库单边流水。 */
    @Test
    void materialPeriodBlocksTransferAndRollBeforeEvents() {
        var item = line(52, "3");
        item.barcode = "R100";
        for (var kind : List.of(StockKind.transfer, StockKind.roll)) {
            doc.targetWarehouseId = kind == StockKind.transfer ? 14L : null;
            doThrow(BusinessException.class).when(months).requireMaterialOpen(doc.warehouseId, doc.targetWarehouseId, doc.date);
            for (String action : List.of("post", "reverse")) {
                assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(item), action));
            }
            verify(months, times(2)).requireMaterialOpen(doc.warehouseId, doc.targetWarehouseId, doc.date);
        }
        verify(supply, never()).event(anyLong(), any(), anyString(), any(), any(), any());
        verify(supply, never()).insert(any(SupplyRecord.class));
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

    /** 执行流程：配货确认只占可用量 -> 混合直销与承接时按原预留抵扣 -> 校验全单实际扣库量。 */
    @Test
    void allocationAndMixedShipmentNeverDoubleChargeStock() {
        // 十件实存，其中四件已经预留给本次选择的配货行。
        source.materialId = null;
        source.styleId = 33L;
        var picked = line(61, "4");
        // 配货草稿、过账及冲销都不能写库存增减记录。
        for (var action : List.of("save", "post", "reverse")) {
            engine.verify(StockKind.allocate, doc, List.of(picked), action);
        }
        verify(supply, never()).event(anyLong(), any(), any(), any(), any(), any());
        // 承接四件后，直销七件仍然超过本批六件可用额度。
        var linked = line(62, "4");
        linked.sourceLineId = picked.id;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.sale, doc,
                List.of(linked, line(63, "7")), "post"));
        // 预留转出和直销分别记一笔实存扣减，不能重复扣除配货量。
        engine.verify(StockKind.sale, doc, List.of(linked, line(63, "6")), "post");
        verify(supply).event(eq(130L), any(), eq("stock-out"), eq(BigDecimal.valueOf(-4)), any(), any());
        verify(supply).event(eq(131L), any(), eq("stock-out"), eq(BigDecimal.valueOf(-6)), any(), any());
        // 全部已被配货预留时，承接仍不得突破实存。
        source.balance = BigDecimal.ONE;
        source.available = BigDecimal.ZERO;
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.sale, doc, List.of(linked), "post"));
    }

    /** 执行流程：销售冲销作废后配货可释放 -> 禁止移除来源、换仓换客换批或删除 -> 保留原行可重记。 */
    @Test
    void reversedAndVoidedSaleStillProtectsOriginalAllocation() {
        // 本单从未生成入库或出库流水，只有销售行曾使用过该配货来源。
        source.materialId = null;
        source.styleId = 33L;
        doc.customerId = 41L;
        var kind = StockKind.allocate;
        var prior = line(64, "4");
        engine.verify(kind, doc, List.of(prior), "save");
        // 只保留历史销售流水，当前没有活动下游，故允许冲销、撤审与作废。
        when(lines.shippedLines(doc.id)).thenReturn(List.of(prior.id));
        when(lines.selectList(any())).thenReturn(List.of(prior));
        var old = new StockDocument();
        old.customerId = doc.customerId;
        old.warehouseId = doc.warehouseId;
        when(documents.selectById(doc.id)).thenReturn(old);
        for (var action : List.of("reverse", "unapprove", "void")) {
            engine.verify(kind, doc, List.of(prior), action);
        }
        // 不能通过删除单头、替换已使用行或者重排行序破坏销售单上的原始来源。
        assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(prior), "delete"));
        assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(line(99, "4")), "save"));
        var replacement = line(64, "3");
        replacement.sequence = 2;
        assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(replacement), "save"));
        replacement.sequence = prior.sequence;
        // 换仓、换客、换批分别拒绝，原批原客户的正常修改保留。
        old.warehouseId = 99L;
        assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(replacement), "save"));
        old.warehouseId = doc.warehouseId;
        doc.customerId = 42L;
        assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(replacement), "save"));
        doc.customerId = old.customerId;
        replacement.lotId = 100L;
        when(lots.lock(100L, doc.id)).thenReturn(source);
        assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(replacement), "save"));
        replacement.lotId = prior.lotId;
        engine.verify(kind, doc, List.of(replacement), "save");
        verify(supply, never()).event(anyLong(), any(), any(), any(), any(), any());
    }

    /** 关闭只释放余量，恢复按同批多行剩余量重验；两个动作都不应记实存。 */
    @Test
    void closeAndReopenOnlyReserveUnshippedQuantities() {
        // 同批配货两行共九件，已发三件，当前可用六件，恰好可恢复。
        source.materialId = null;
        source.styleId = 31L;
        var rows = List.of(line(11, "5"), line(12, "4"));
        var shipment = line(20, "3");
        shipment.sourceLineId = 11L;
        when(lines.sourceUsed(List.of(11L, 12L), null)).thenReturn(List.of(shipment));
        engine.verify(StockKind.allocate, doc, rows, "reopen");
        // 余量不足时仍能关闭，不允许部分恢复。
        source.available = new BigDecimal("5.9999999999");
        engine.verify(StockKind.allocate, doc, rows, "close");
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.allocate, doc, rows, "reopen"));
        // 未过账销售不能随着关闭而失去占用，全已发也没有可释放数量。
        when(lines.pendingSale(doc.id)).thenReturn(true);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.allocate, doc, rows, "close"));
        when(lines.pendingSale(doc.id)).thenReturn(false);
        var last = line(21, "4");
        last.sourceLineId = 12L;
        shipment.quantity = new BigDecimal("5");
        when(lines.sourceUsed(List.of(11L, 12L), null)).thenReturn(List.of(shipment, last));
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.allocate, doc, rows, "close"));
        verify(supply, never()).event(anyLong(), any(), any(), any(), any(), any());
    }

    /** 执行流程：原单有下游占量 -> 拒绝冲销 -> 释放后恢复原方向的反向流水。 */
    @Test
    void saleAndAllocationWithDownstreamCannotReverse() {
        // 有效占用查询覆盖已审及草稿；不可因来源和下游属于不同部门而遗漏。
        source.materialId = null;
        source.styleId = 33L;
        var original = line(65, "2");
        when(lines.sourceUsed(List.of(original.id), null)).thenReturn(List.of(original));
        for (var kind : List.of(StockKind.sale, StockKind.allocate)) {
            assertThrows(BusinessException.class, () -> engine.verify(kind, doc, List.of(original), "reverse"));
        }
        // 下游作废后才允许恢复销售实存。
        when(lines.sourceUsed(List.of(original.id), null)).thenReturn(List.of());
        engine.verify(StockKind.sale, doc, List.of(original), "reverse");
        verify(supply).event(anyLong(), any(), eq("stock-revout"), eq(BigDecimal.valueOf(2)), any(), any());
    }

    /** 执行流程：原批退回 -> 已被其他业务占用时拒绝冲销 -> 验证退厂与冲销方向。 */
    @Test
    void returnsUseOriginalLotAndCheckFreeStock() {
        // 客户退货增加原批余额，绝不另建批次。
        source.materialId = null;
        source.styleId = 33L;
        var returned = line(71, "7");
        returned.sourceLineId = 11L;
        engine.verify(StockKind.salereturn, doc, List.of(returned), "post");
        verify(supply).event(anyLong(), argThat(r -> source.id.equals(r.lotId)), eq("stock-in"),
                eq(BigDecimal.valueOf(7)), any(), any());
        // 七件不能从仅有六件可用的批次撤回，也不能直接退厂。
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.salereturn, doc, List.of(returned), "reverse"));
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.factoryreject, doc, List.of(line(72, "7")), "save"));
        source.available = BigDecimal.TEN;
        // 释放其他占用后撤回退货，次品退厂按照负方向记账。
        engine.verify(StockKind.salereturn, doc, List.of(returned), "reverse");
        verify(supply).event(anyLong(), any(), eq("stock-revin"), eq(BigDecimal.valueOf(-7)), any(), any());
        engine.verify(StockKind.factoryreject, doc, List.of(line(72, "7")), "post");
        verify(supply).event(anyLong(), any(), eq("stock-out"), eq(BigDecimal.valueOf(-7)), any(), any());
        engine.verify(StockKind.factoryreject, doc, List.of(line(72, "7")), "reverse");
        verify(supply).event(anyLong(), any(), eq("stock-revout"), eq(BigDecimal.valueOf(7)), any(), any());
        // 月结必须先于每次实际记账，不对核量失败的单据重复触发。
        verify(months, times(4)).requireOpen(doc.warehouseId, null, doc.date);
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

    /** 同仓同物料允许颜色或规格相异，但空值代表整组并且不能交叉覆盖。 */
    @Test
    void safetyDoesNotDoubleCountPartiallySpecifiedRules() {
        var blue = new StockLine();
        blue.materialId = 90L;
        blue.color = "蓝";
        var other = new StockLine();
        other.materialId = 90L;
        other.spec = "60";
        assertTrue(StockEngine.overlaps(blue, other));
        other.color = "红";
        assertFalse(StockEngine.overlaps(blue, other));
        other.color = "蓝";
        assertTrue(StockEngine.overlaps(blue, other));
        blue.spec = "70";
        assertFalse(StockEngine.overlaps(blue, other));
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
        when(documents.hasSafety(doc.id, doc.warehouseId, 90L, null, null, null)).thenReturn(true);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.safety, doc, List.of(threshold), "approve"));
        var order = inOrder(documents);
        order.verify(documents).lockWarehouse(doc.warehouseId);
        order.verify(documents).hasSafety(doc.id, doc.warehouseId, 90L, null, null, null);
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
