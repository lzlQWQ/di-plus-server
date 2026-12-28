package com.diluxue.diplus.boot.module.business.track.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 生产订单按原明细行跟踪，覆盖混合制单、报工不良、分批收退及来源撤权。
 * @author DiPlus
 * @since 2026/12/29
 */
class TrackExecutionTest {

    /** 使用项目原实体元数据 -> 让受控查询实际构造投影和范围条件。 */
    @BeforeAll
    static void metadata() {
        for (var type : List.of(MpsOrder.class, MpsLine.class, SupplyRecord.class, StockLine.class,
                StockDocument.class, CooperationLine.class, CooperationDocument.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                // 不影响已初始化的其他单测。
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    /** 按真实生产行初始化 -> 中途隐藏一笔 -> 后续可见分录不能恢复不完整数量。 */
    @Test
    void hiddenMovementSuppressesOnlyItsOwnLine() {
        // 同一款号、尺码的两行有不同主键。
        var totals = TrackExecution.totals(List.of(1L, 2L), true);
        TrackExecution.add(totals, 1L, BigDecimal.TEN, true);
        TrackExecution.add(totals, 1L, BigDecimal.ONE, false);
        TrackExecution.add(totals, 1L, BigDecimal.ONE, true);
        assertNull(totals.get(1L));
        assertEquals(BigDecimal.ZERO, totals.get(2L));
        assertTrue(TrackExecution.totals(List.of(2L), false).isEmpty());
    }

    /** 旧排产报工 -> 重新关联制单 -> 验证主从归属，混单和失权均拒绝。 */
    @Test
    void reportsNeverBorrowOtherProductionLines() {
        // 旧记录不要求回填制单号。
        var plan = report(1L);
        var result = report(2L);
        assertTrue(TrackExecution.linked(result, plan, 10L, Map.of()));
        assertFalse(TrackExecution.linked(result, plan, 11L, Map.of()));
        // 仅当原业务和制单行都对应同一生产行时允许。
        plan.mpsLineId = 30L;
        result.mpsLineId = 30L;
        assertFalse(TrackExecution.linked(result, plan, 10L, Map.of()));
        var linked = new MpsLine();
        linked.productionLineId = 20L;
        assertTrue(TrackExecution.linked(result, plan, 10L, Map.of(30L, linked)));
        linked.productionLineId = 21L;
        assertFalse(TrackExecution.linked(result, plan, 10L, Map.of(30L, linked)));
    }

    /** 先看制单 -> 报工扣废 -> 自制与外协合并并扣原厂退货，报工本身不作为第二次入库。 */
    @Test
    void finishedUsesPostedSelfAndNetFactoryOnly() {
        // 两个仓库均获授权。
        var row = calculate(List.of(8L, 9L));
        assertEquals("24", row.getIssuedQty());
        assertEquals("20", row.getScheduledQty());
        assertEquals("2026-12-28", row.getLastScheduledDate().toString());
        assertEquals("10", row.getReportedQty());
        assertEquals("6", row.getOutsourcedQty());
        assertEquals("14", row.getStockInQty());
    }

    /** 分别撤销自制仓、外协仓 -> 入库合计为空，互不泄露仍有权的其他指标。 */
    @Test
    void missingWarehouseNeverLooksLikeZeroOrPartialReceipt() {
        // 外协仓失权则无法获取净入，仍可看报工。
        var self = calculate(List.of(8L));
        assertEquals("10", self.getReportedQty());
        assertNull(self.getOutsourcedQty());
        assertNull(self.getStockInQty());
        // 自制仓失权时，外协净入可以独立展示。
        var outside = calculate(List.of(9L));
        assertEquals("6", outside.getOutsourcedQty());
        assertNull(outside.getStockInQty());
    }

    /** 固定订单 10、明细 20 -> 模拟相同款号的报工或排产。 */
    private static SupplyRecord report(long id) {
        // 两次记录必须来自同款。
        var row = new SupplyRecord();
        row.id = id;
        row.orderId = 10L;
        row.productionId = 20L;
        row.styleId = 15L;
        return row;
    }

    /** 加工头 -> 分批入库头 -> 退货头均使用真实来源主键。 */
    private static CooperationDocument document(long id, Long source) {
        // 仅外协收退使用仓库 9。
        var doc = new CooperationDocument();
        doc.id = id;
        doc.sourceId = source;
        doc.productionId = 10L;
        doc.warehouseId = source == null ? null : 9L;
        return doc;
    }

    /** 每张外协单产生同款产出行 -> 通过上游行键关联，不按款色码匹配。 */
    private static CooperationLine line(long document, long id, Long source, int qty) {
        // 分批收货行与退货按行一一对应。
        var row = new CooperationLine();
        row.documentId = document;
        row.id = id;
        row.styleId = 15L;
        row.sourceLineId = source;
        row.productionLineId = source == null ? 20L : null;
        row.quantity = BigDecimal.valueOf(qty);
        return row;
    }

    /** 模拟已审与过账来源 -> 让真实服务完成逐层复核、计算和格式转换。 */
    private static OrderTrackVO calculate(List<Long> warehouses) {
        // 各单部门范围均有权，仅控制仓库的交集。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(Kind.ALL, 1L, List.of(), null));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(Kind.WAREHOUSES, 1L, List.of(), null, warehouses));
        // 来源字段全开，便于单独核对仓库。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 制单为生产单明细 20 下达 24 件。
        var mps = mock(MpsService.class);
        var mpsLines = mock(MpsLineDao.class);
        var mpsOrders = mock(MpsOrderDao.class);
        var order = new MpsOrder();
        order.id = 19L;
        var issued = new MpsLine();
        issued.id = 30L;
        issued.orderId = order.id;
        issued.productionLineId = 20L;
        issued.quantity = BigDecimal.valueOf(24);
        when(mps.authorized(anyString())).thenReturn(true);
        when(mpsOrders.selectList(any())).thenReturn(List.of(order));
        when(mpsLines.selectList(any())).thenReturn(List.of(issued));
        when(mps.historySources(Set.of(19L))).thenReturn(Map.of(19L, new MpsService.Source(19L, "MPS", 10L, List.of())));
        // 报工 12 件，2 件不良，应按 10 件合格。
        var supply = mock(SupplyDao.class);
        var schedule = report(1L);
        schedule.quantity = BigDecimal.valueOf(20);
        schedule.bizDate = LocalDate.of(2026, 12, 28);
        var progress = report(2L);
        progress.sourceId = 1L;
        schedule.mpsLineId = progress.mpsLineId = 30L;
        progress.quantity = BigDecimal.valueOf(12);
        progress.rejected = BigDecimal.valueOf(2);
        when(supply.selectList(any())).thenReturn(List.of(schedule)).thenReturn(List.of(schedule))
                .thenReturn(List.of(progress)).thenReturn(List.of(progress));
        // 自制入库只入 8 件，合格未入部分不计入库。
        var stock = mock(StockService.class);
        var stockLines = mock(StockLineDao.class);
        var stockDocuments = mock(StockDocumentDao.class);
        var receipt = new StockDocument();
        receipt.id = 4L;
        receipt.warehouseId = 8L;
        var item = new StockLine();
        item.documentId = 4L;
        item.styleId = 15L;
        item.progressId = progress.id;
        item.mpsLineId = 30L;
        item.quantity = BigDecimal.valueOf(8);
        when(stock.authorized(any(), anyString())).thenReturn(true);
        when(stockLines.selectList(any())).thenReturn(List.of(item));
        when(stockDocuments.selectList(any())).thenReturn(List.of(receipt));
        // 加工分两批入 5、3 件，第二批退 2 件。
        var cooperation = mock(CooperationService.class);
        var lines = mock(CooperationLineDao.class);
        var docs = mock(CooperationDocumentDao.class);
        var root = document(5L, null);
        root.mpsId = 19L;
        var output = line(5L, 51L, null, 8);
        output.mpsLineId = 30L;
        var receipts = List.of(document(6L, 5L), document(7L, 5L));
        var returns = List.of(document(8L, 7L));
        when(cooperation.authorized(any(), anyString())).thenReturn(true);
        when(docs.selectList(any())).thenReturn(List.of(root)).thenReturn(List.of(root)).thenReturn(receipts)
                .thenReturn(receipts).thenReturn(returns).thenReturn(returns);
        when(lines.selectList(any())).thenReturn(List.of(output))
                .thenReturn(List.of(line(6L, 61L, 51L, 5), line(7L, 71L, 51L, 3)))
                .thenReturn(List.of(line(8L, 81L, 71L, 2)));
        // 真实查询范围包装器与服务归集，不模拟业务计算结果。
        var execution = new TrackExecution(fields, new DataScopeOperations(resolver), resolver, mps, mpsLines,
                mpsOrders, supply, stock, stockLines, stockDocuments, cooperation, lines, docs);
        // 保证本次测试结束后不污染其他用户的授权。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        try (var auth = mockStatic(RequestUtil.class)) {
            auth.when(RequestUtil::getRequestUser).thenReturn(actor);
            // 同一行最终入 8+5+3−2 件。
            var row = new OrderTrackVO();
            row.setOrderId(10L);
            execution.fill(Map.of(20L, row));
            return row;
        }
    }
}
