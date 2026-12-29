package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 同仓操作和条码权限的纯业务边界，不访问共享数据库。
 * @author DiPlus
 * @since 2026/12/29
 */
class StockTransferTraceTest {
    /** 检查实际映射绑定主键、回溯方向和释放边界，不连接数据库。 */
    @Test
    void traceMapperStopsOnlyAtExplicitRelease() throws Exception {
        var config = new Configuration();
        var path = "mapper/business/stock/StockLotDao.xml";
        try (var input = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
        }
        var mapped = config.getMappedStatement(StockLotDao.class.getName() + ".trackSource", false);
        var bound = mapped.getBoundSql(Map.of("id", 8L));
        var sql = bound.getSql();
        assertEquals("id", bound.getParameterMappings().getFirst().getProperty());
        assertTrue(sql.contains("p.id=l.lot_id") && sql.contains("p.material_id=a.material_id"));
        assertTrue(sql.contains("'roll','frame'") && sql.contains("COALESCE(l.release_track,0)=0"));
        assertTrue(sql.contains("d.warehouse_id=d.target_warehouse_id") && sql.contains("l.release_track=1"));
        assertTrue(sql.contains("r.order_id,r.mps_id,r.purchase_id,r.purchase_order_id"));
    }

    /** 自动抵扣须复核原采购行和生产单，只有明确释放后才可跨订单分配。 */
    @Test
    void reservationUsesOriginalDemandWithoutChangingLot() {
        var dao = mock(StockLotDao.class);
        var child = new SupplyRecord();
        child.id = 19L;
        child.kind = SupplyRecord.STOCK_LOT;
        child.materialId = 6L;
        var parent = new SupplyRecord();
        parent.materialId = child.materialId;
        parent.purchaseId = 80L;
        parent.purchaseOrderId = 79L;
        when(dao.trackSource(child.id)).thenReturn(parent);
        assertSame(parent, StockLots.planSource(dao, child, 17L));
        assertNull(child.purchaseId);
        parent.mpsId = 77L;
        assertNull(StockLots.planSource(dao, child, 17L));
        parent.orderId = 18L;
        assertNull(StockLots.planSource(dao, child, 17L));
        assertSame(parent, StockLots.planSource(dao, child, 18L));
        when(dao.trackSource(child.id)).thenReturn(child);
        assertSame(child, StockLots.planSource(dao, child, 17L));
        when(dao.trackSource(child.id)).thenReturn(null);
        assertNull(StockLots.planSource(dao, child, 17L));
    }

    /** 派生批不回填采购行，但沿出库链识别仅有采购行的原始跟单。断链拒绝继续使用。 */
    @Test
    void purchaseOnlyOwnershipSurvivesInternalLots() {
        var dao = mock(StockLotDao.class);
        var supply = mock(SupplyService.class);
        var service = new StockLots(dao, mock(SupplyDao.class), supply);
        var lot = new StockLots.Lot();
        var child = new SupplyRecord();
        var parent = new SupplyRecord();
        child.id = 60L;
        child.kind = SupplyRecord.STOCK_LOT;
        child.warehouseId = lot.warehouseId = 12L;
        child.materialId = parent.materialId = lot.materialId = 7L;
        parent.purchaseId = 200L;
        when(dao.lockMaterial(child.id)).thenReturn(child);
        when(dao.snapshots(null, List.of(child.id), false, false)).thenReturn(List.of(lot));
        when(dao.trackSource(child.id)).thenReturn(parent);
        assertTrue(service.lock(child.id, 8L).tracked);
        verify(supply).availableForStock(child, 8L);
        assertNull(child.purchaseId);
        parent.purchaseId = null;
        assertFalse(service.lock(child.id, 8L).tracked);
        parent.orderId = 13L;
        parent.mpsId = 14L;
        var inherited = service.lock(child.id, 8L);
        assertTrue(inherited.tracked);
        assertEquals(parent.orderId, inherited.orderId);
        assertEquals(parent.mpsId, inherited.mpsId);
        when(dao.trackSource(child.id)).thenReturn(null);
        assertNull(service.lock(child.id, 8L));
    }

    /** 构造同仓单 -> 禁止空变更和移库 -> 改色后保留原批号、库位和原颜色。 */
    @Test
    void sameWarehouseRequiresRealChanges() {
        // 调出与调入同一仓，允许核对原库位和新维度。
        var doc = new StockDocument();
        doc.warehouseId = doc.targetWarehouseId = 12L;
        // 原料批次既有色规和库位。
        var lot = new StockLots.Lot();
        lot.materialId = 101L;
        lot.binId = 9L;
        lot.batch = "00045";
        lot.color = "黄";
        // 空变更、同色和不同库位均不得入账。
        var row = new StockLine();
        assertThrows(BusinessException.class, () -> StockEngine.verifyTransfer(doc, row, lot, false));
        row.targetColor = lot.color;
        assertThrows(BusinessException.class, () -> StockEngine.verifyTransfer(doc, row, lot, false));
        row.targetColor = "蓝";
        row.targetBinId = 10L;
        assertThrows(BusinessException.class, () -> StockEngine.verifyTransfer(doc, row, lot, false));
        row.targetBinId = null;
        // 同仓改色不会自动产生新批号。
        StockEngine.verifyTransfer(doc, row, lot, false);
        assertEquals(lot.binId, row.targetBinId);
        assertEquals("00045", row.batch);
        assertFalse(row.rebatch);
        assertEquals("黄", lot.color);
        // 明确填新批号触发独立权限。
        row.batch = "00046";
        StockEngine.verifyTransfer(doc, row, lot, false);
        assertTrue(row.rebatch);
        // 成品继承原调拨要求，禁止借物料操作同仓移动。
        lot.materialId = null;
        assertThrows(BusinessException.class, () -> StockEngine.verifyTransfer(doc, row, lot, false));
    }

    /** 验证订单追溯 -> 限整批释放 -> 冲销仍可回到已经耗尽的原批次。 */
    @Test
    void releaseRequiresWholeTrackedLot() {
        // 仅支持同仓释放。
        var doc = new StockDocument();
        doc.warehouseId = doc.targetWarehouseId = 2L;
        // 物料余额十米，无跟单时拒绝。
        var lot = new StockLots.Lot();
        lot.batch = "B";
        lot.balance = BigDecimal.TEN;
        lot.materialId = 8L;
        // 释放动作必须明确标记，不可顺带改批。
        var row = new StockLine();
        row.releaseTrack = true;
        row.quantity = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> StockEngine.verifyTransfer(doc, row, lot, false));
        lot.tracked = true;
        assertThrows(BusinessException.class, () -> StockEngine.verifyTransfer(doc, row, lot, false));
        row.quantity = BigDecimal.TEN;
        StockEngine.verifyTransfer(doc, row, lot, false);
        // 正向耗尽后，逆向核验目标批次，不能用原批次实存拒绝释放回退。
        lot.balance = BigDecimal.ZERO;
        StockEngine.verifyTransfer(doc, row, lot, true);
        row.batch = "C";
        assertThrows(BusinessException.class, () -> StockEngine.verifyTransfer(doc, row, lot, true));
    }

    /** 先拒绝无原因及空单 -> 核对逐行物料 -> 排除通知、抵扣及配货来源。 */
    @Test
    void forceApprovalOnlyForManualMaterialTransfer() {
        // 正常手工调拨需每一行都是物料，不能混入成品。
        var doc = new StockDocument();
        var material = new StockLine();
        material.materialId = 22L;
        var rows = List.of(material);
        doc.reason = "  ";
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.transfer, doc, rows));
        doc.reason = "生产线补料";
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.transfer, doc, List.of()));
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.transfer, doc, List.of(material, new StockLine())));
        // 来源由服务端锁定的单据决定，任何一种联动均必须走正常审核。
        doc.noticeAllotId = 11L;
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.transfer, doc, rows));
        doc.noticeAllotId = null;
        doc.reservationHoldId = 12L;
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.transfer, doc, rows));
        doc.reservationHoldId = null;
        doc.allocationOriginId = 13L;
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.transfer, doc, rows));
        // 独立手工物料调拨只允许审核，不直接进入已过账状态。
        doc.allocationOriginId = null;
        StockService.verifyForceApproval(StockKind.transfer, doc, rows);
        assertEquals("APPROVED", StockService.next(StockKind.transfer, "DRAFT", "forceapprove"));
    }

    /** 强审只改草稿 -> 启停要求过账 -> 非授权类别无该操作。 */
    @Test
    void transitionsAndInputAreStrict() {
        assertEquals("APPROVED", StockService.next(StockKind.transfer, "DRAFT", "forceapprove"));
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.roll, "DRAFT", "forceapprove"));
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.transfer, "APPROVED", "forceapprove"));
        assertEquals("POSTED", StockService.next(StockKind.otherin, "POSTED", "stopcode"));
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.roll, "APPROVED", "startcode"));
        assertEquals("00003", StockService.parse(String.class, "00003", "scanCode"));
        assertThrows(BusinessException.class, () -> StockService.parse(Boolean.class, "未知", "releaseTrack"));
        assertThrows(BusinessException.class, () -> StockService.parse(String.class, "色".repeat(201), "targetColor"));
    }
}
