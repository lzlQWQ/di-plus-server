package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 复核仓库空范围、不同库存来源的锁、跨业务可用量与批量查询映射。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class StockLotsTest {
    private final StockLotDao lots = mock(StockLotDao.class);
    private final SupplyDao dao = mock(SupplyDao.class);
    private final SupplyService supply = mock(SupplyService.class);
    private final StockLots service = new StockLots(lots, dao, supply);

    /** 空范围或空批次不允许退化到无条件查询。 */
    @Test
    void emptyScopeIsNotAllWarehouses() {
        assertTrue(service.list(List.of(), true).isEmpty());
        assertTrue(service.byIds(null, false).isEmpty());
        assertTrue(service.byIds(List.of(), true).isEmpty());
        assertNull(service.get(null));
        assertNull(service.lock(null, 12L));
        verifyNoInteractions(lots, dao, supply);
    }

    /** 原入库单锁 -> 读取锁后快照 -> 同时扣退货和其他库存草稿，编辑时仅排除本单。 */
    @Test
    void finishedReturnsAndSalesReserveTheSameBalance() {
        var lot = new StockLots.Lot();
        lot.styleId = 12L;
        lot.originId = 24L;
        lot.balance = BigDecimal.TEN;
        when(lots.lockCooperation(20L)).thenReturn(24L);
        when(lots.snapshots(null, List.of(20L), false, false)).thenReturn(List.of(lot));
        when(dao.stockPending(20L, 40L)).thenReturn(BigDecimal.valueOf(3));
        when(dao.finishedReturnPending(20L, null)).thenReturn(BigDecimal.valueOf(6));
        assertEquals(BigDecimal.ONE, service.lock(20L, 40L).available);
        var order = inOrder(lots, dao);
        order.verify(lots).lockCooperation(20L);
        order.verify(lots).snapshots(null, List.of(20L), false, false);
        order.verify(dao).stockPending(20L, 40L);
        order.verify(dao).finishedReturnPending(20L, null);
        verifyNoInteractions(supply);
    }

    /** 锁定后发生来源不一致，不能从客户端指定的批次冒用其他库存。 */
    @Test
    void mismatchFailsClosed() {
        var lot = new StockLots.Lot();
        lot.styleId = 12L;
        lot.originId = 24L;
        when(lots.lockMaterial(23L)).thenReturn(null);
        when(lots.lockCooperation(23L)).thenReturn(null);
        when(lots.lockStock(23L)).thenReturn(25L);
        when(lots.snapshots(null, List.of(23L), false, false)).thenReturn(List.of(lot));
        assertNull(service.lock(23L, 40L));
        verifyNoInteractions(dao, supply);
    }

    /** 库存单的物料沿用原供货池，避免新旧流程重复扣量。 */
    @Test
    void materialUsesSupplyPool() {
        var row = new SupplyRecord();
        row.materialId = 1L;
        row.warehouseId = 4L;
        var lot = new StockLots.Lot();
        lot.materialId = row.materialId;
        lot.warehouseId = row.warehouseId;
        when(lots.lockMaterial(15L)).thenReturn(row);
        when(lots.snapshots(null, List.of(15L), false, false)).thenReturn(List.of(lot));
        when(supply.availableForStock(row, 40L)).thenReturn(BigDecimal.TEN);
        assertEquals(BigDecimal.TEN, service.lock(15L, 40L).available);
        verifyNoInteractions(dao);
    }

    /** 按库存、供货的顺序加载正式 XML，供映射校验和隔离库只读验收共用。 */
    static MappedStatement snapshotsQuery() throws Exception {
        var config = new Configuration();
        for (var file : List.of("stock/StockLotDao.xml", "supply/SupplyDao.xml")) {
            String path = "mapper/business/" + file;
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        return config.getMappedStatement(StockLotDao.class.getName() + ".snapshots");
    }

    /** 检查跨模块共享的预占规则能延迟解析，且批量参数不遗漏。 */
    @Test
    void batchMapperSharesSupplyRules() throws Exception {
        var query = snapshotsQuery();
        var batch = query.getBoundSql(Map.of("history", true, "pending", true,
                "ids", List.of(1L, 2L), "warehouses", List.of(10L)));
        assertEquals(3, batch.getParameterMappings().size());
        assertTrue(batch.getSql().contains("l.difference"));
        var locked = query.getBoundSql(Map.of("history", false, "pending", false, "ids", List.of(1L)));
        assertEquals(1, locked.getParameterMappings().size());
        assertFalse(locked.getSql().contains("l.difference"));
        // 跨节点主键未必递增，盘点标记只按非零的不可变流水条数计算。
        for (var sql : List.of(batch.getSql(), locked.getSql())) {
            assertTrue(sql.contains("COUNT(*) AS event_mark"));
            assertTrue(sql.contains("e.delta!=0"));
        }
    }
}
