package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeClaimDao;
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
        for (var file : List.of("stock/StockLotDao.xml", "supply/SupplyDao.xml", "stock/StockLineDao.xml",
                "notice/NoticeClaimDao.xml", "cooperation/CooperationAllocationDao.xml")) {
            String path = "mapper/business/" + file;
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        return config.getMappedStatement(StockLotDao.class.getName() + ".snapshots");
    }

    /** 空集合不得返回任何制单，正常候选仅含已审制单，结案后仍可追溯原配码。 */
    @Test
    void progressMpsSeparatesSelectionFromHistory() throws Exception {
        var statement = snapshotsQuery().getConfiguration().getMappedStatement(StockLineDao.class.getName() + ".progressMps");
        var current = statement.getBoundSql(Map.of("ids", List.of(1L, 2L), "active", true));
        assertEquals(2, current.getParameterMappings().size());
        assertTrue(current.getSql().contains("h.status='APPROVED'"));
        assertTrue(current.getSql().contains("h.split_item_id=l.item_id"));
        var history = statement.getBoundSql(Map.of("ids", List.of(1L), "active", false)).getSql();
        assertFalse(history.contains("h.status"));
        assertTrue(history.contains("l.child_sku_id"));
        assertTrue(statement.getBoundSql(Map.of("ids", List.of(), "active", true)).getSql().contains("1=0"));
    }

    /** 解析正式映射 -> 复核不同来源额度 -> 校验库存和冲销保护只计已配未转的通知。 */
    @Test
    void noticeStockAndDemandOccupyAtDifferentStages() throws Exception {
        // 使用真正的 XML 片段展开，避免单批查询、前序批次和库存报表出现口径偏差。
        var snapshots = snapshotsQuery();
        // 用同一配置解析供应、外协及领料通知的所有引用。
        var config = snapshots.getConfiguration();
        // 采购行和物料内部批次各有独立入口，冲销也必须检查对应批次。
        var supply = SupplyDao.class.getName();
        // 只注入业务层已核验的批次、采购和外协单号。
        for (var query : List.of(
                snapshots.getBoundSql(Map.of("history", false, "pending", true, "ids", List.of(43L))),
                config.getMappedStatement(supply + ".stockPending").getBoundSql(Map.of("lot", 43L)),
                config.getMappedStatement(supply + ".purchasePool").getBoundSql(Map.of("purchase", 44L)),
                config.getMappedStatement(supply + ".stockUsed").getBoundSql(Map.of("lot", 43L)))) {
            // 分配表的批次必须和当前库存批次关联，通知转出后仅计算下游。
            var sql = query.getSql();
            assertTrue(sql.contains("notice_allocation na"));
            assertTrue(sql.contains("n.deleted=0 AND n.status='ALLOCATED'"));
            assertTrue(sql.contains("na.target_id IS NULL") && sql.contains("na.lot_id"));
        }
        // 两类来源一律从草稿起占用，转单后让实际领料接管。
        var plan = config.getMappedStatement(NoticeClaimDao.class.getName() + ".planned")
                .getBoundSql(Map.of("source", 1L, "bom", 2L, "style", 3L));
        // 外协的编辑单标识只能排除下游占用，不能排除其他通知。
        var process = config.getMappedStatement(CooperationAllocationDao.class.getName() + ".reserved")
                .getBoundSql(Map.of("source", 5L, "exclude", 6L));
        for (var sql : List.of(plan.getSql(), process.getSql())) {
            // 作废、删除、已转状态均不再占用通知额度。
            assertTrue(sql.contains("n.deleted=0 AND n.status IN ('DRAFT','APPROVED','ALLOCATED')"));
        }
        // 同一生产订单的各制单合并核对，同一加工单不同用料行各自占用。
        assertTrue(plan.getSql().contains("n.source_type='plan' AND nl.bom_id=? AND nl.style_line_id=?"));
        assertTrue(process.getSql().contains("n.source_type IN ('process','material')"));
    }

    /** 执行流程：绑定单批核量和跨仓报表 -> 核对预留抵扣和销售承接 -> 核对按原行批量排除本单。 */
    @Test
    void shipmentAndReservationQueriesShareSameClaims() throws Exception {
        // 两条查询分别用于持锁过账及报表，不能用不同条件处理已发配货量。
        var snapshots = snapshotsQuery();
        var config = snapshots.getConfiguration();
        var pending = config.getMappedStatement(SupplyDao.class.getName() + ".stockPending")
                .getBoundSql(Map.of("lot", 101L, "except", 102L));
        var report = snapshots.getBoundSql(Map.of("history", false, "pending", true, "ids", List.of(101L)));
        for (var sql : List.of(pending.getSql(), report.getSql())) {
            // 只有已发货才能解除配货占用，关联出库草稿不再重复占用。
            assertTrue(sql.contains("d.status='POSTED' AND d.kind='allocate'"));
            assertTrue(sql.contains("h.kind='sale' AND h.status='POSTED'"));
            assertTrue(sql.contains("d.kind='sale' AND l.source_line_id IS NOT NULL THEN 0"));
            assertTrue(sql.contains("'factoryreject'"));
            // 生产订单直接预留的成品批次须同时进入报表和实际出库前的可用量。
            assertTrue(sql.contains("trade_finished_hold h"));
            assertTrue(sql.contains("h.released=0"));
        }
        // 单批排除文档键，跨部门累计只排除已授权的编辑单。
        assertEquals(List.of("lot", "except", "lot", "lot"), pending.getParameterMappings().stream()
                .map(mapping -> mapping.getProperty()).toList());
        var used = config.getMappedStatement(StockLineDao.class.getName() + ".sourceUsed")
                .getBoundSql(Map.of("ids", List.of(11L, 12L), "exclude", 102L));
        assertEquals(3, used.getParameterMappings().size());
        assertTrue(used.getSql().contains("GROUP BY l.source_line_id"));
        assertTrue(used.getSql().contains("d.status IN ('DRAFT','APPROVED','POSTED')"));
        // 历史保护不能按当前销售状态过滤，已作废或完全冲销的销售仍可反查原配货行。
        var history = config.getMappedStatement(StockLineDao.class.getName() + ".shippedLines")
                .getBoundSql(Map.of("document", 109L));
        assertEquals(1, history.getParameterMappings().size());
        assertTrue(history.getSql().contains("e.action_name='stock-out'"));
        assertFalse(history.getSql().contains("d.status"));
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
