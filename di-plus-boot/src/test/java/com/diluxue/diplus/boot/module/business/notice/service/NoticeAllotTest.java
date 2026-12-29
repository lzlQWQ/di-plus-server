package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseMaterialPolicies;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/** 验证跨仓调拨与领料配库共享的精度、需求与可用量约束。 */
class NoticeAllotTest {
    private static NoticeLine line(long id, String quantity) {
        var row = new NoticeLine();
        row.id = id;
        row.bomId = id;
        row.styleLineId = 1L;
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    private static NoticeDocument draft() {
        var doc = new NoticeDocument();
        doc.sourceType = "plan";
        doc.sourceId = 1L;
        doc.warehouseId = 10L;
        doc.lines = List.of(line(1, "3"), line(2, "4"));
        return doc;
    }

    private static NoticeSource.Source source() {
        var demand = new NoticeSource.Demand("1/1/1", "生产需求", 5L, "棉", "A", "蓝", "米", BigDecimal.TEN);
        return new NoticeSource.Source("订单", null, Map.of("1/1/1", demand, "1/2/1", demand));
    }

    private static SupplyRecord lot(long id, long warehouse, int day) {
        var lot = new SupplyRecord();
        lot.id = id;
        lot.warehouseId = warehouse;
        lot.materialId = 5L;
        lot.color = "蓝";
        lot.spec = "A";
        lot.unit = "米";
        lot.bizDate = LocalDate.of(2026, 12, day);
        return lot;
    }

    @Test
    void onlyDraftRemainsDraft() {
        assertEquals("DRAFT", NoticeService.next("DRAFT", "autoAllot"));
        for (var status : List.of("APPROVED", "ALLOCATED", "TRANSFERRED", "VOID")) {
            assertThrows(RuntimeException.class, () -> NoticeService.next(status, "autoAllot"));
        }
    }

    @Test
    void deductLocalThenLeftoversThenEarlierStockAndCombineSharedBatches() {
        var lots = Map.of(1L, lot(1, 10, 28), 2L, lot(2, 20, 27), 3L, lot(3, 30, 24), 4L, lot(4, 30, 23));
        var free = new HashMap<>(Map.of(1L, BigDecimal.ONE, 2L, BigDecimal.valueOf(4),
                3L, BigDecimal.TEN, 4L, BigDecimal.TEN));
        var plan = NoticeAllot.plan(draft(), source(), lots, free, Set.of(20L), NoticeStock::matches);
        assertEquals(Map.of(20L, Map.of(2L, BigDecimal.valueOf(4)), 30L, Map.of(4L, BigDecimal.valueOf(2))), plan);
        assertEquals(BigDecimal.ZERO, free.get(1L));
        assertEquals(BigDecimal.TEN, free.get(3L));
    }

    @Test
    void rejectShortageInsteadOfRoundingOrTakingWrongColor() {
        var wrong = lot(3, 30, 20);
        wrong.color = "红";
        var lots = Map.of(1L, lot(1, 10, 28), 2L, lot(2, 20, 27), 3L, wrong);
        var free = new HashMap<>(Map.of(1L, BigDecimal.ONE, 2L, new BigDecimal("5.9999999999"), 3L, BigDecimal.TEN));
        assertThrows(RuntimeException.class, () -> NoticeAllot.plan(draft(), source(), lots, free, Set.of(), NoticeStock::matches));
    }

    @Test
    void legacyColorFallbackRemainsLocalBecauseInternalReceiptsLosePurchaseReference() {
        var legacy = lot(2, 20, 27);
        legacy.color = "蓝色旧名";
        var local = lot(1, 10, 28);
        local.color = "蓝色旧名";
        var lots = Map.of(1L, local, 2L, legacy, 3L, lot(3, 30, 25));
        var free = new HashMap<>(Map.of(1L, BigDecimal.ONE, 2L, BigDecimal.TEN, 3L, BigDecimal.TEN));
        var plan = NoticeAllot.plan(draft(), source(), lots, free, Set.of(20L), (demand, row) -> true);
        assertEquals(Map.of(30L, Map.of(3L, BigDecimal.valueOf(6))), plan);
        assertEquals(BigDecimal.TEN, free.get(2L));
    }

    @Test
    void localStockEnoughDoesNotCreateEmptyTransfer() {
        var lots = Map.of(1L, lot(1, 10, 28), 2L, lot(2, 20, 27));
        var free = new HashMap<>(Map.of(1L, BigDecimal.TEN, 2L, BigDecimal.TEN));
        assertThrows(RuntimeException.class, () -> NoticeAllot.plan(draft(), source(), lots, free, Set.of(20L), NoticeStock::matches));
        assertEquals(BigDecimal.TEN, free.get(2L));
    }

    /** 首行限蓝色、次行限 A 规格 -> 换用本仓其他规格的蓝料 -> 只对剩余缺口调拨。 */
    @Test
    void exchangeLocalStockBeforeTakingFromOtherWarehouses() {
        // 蓝 A 可供两行，蓝 B 仅可供首行，红 A 仅可供次行。
        var blueB = lot(2, 10, 22);
        blueB.spec = "B";
        var redA = lot(3, 10, 23);
        redA.color = "红";
        var donor = lot(4, 20, 24);
        donor.color = "红";
        var lots = Map.of(1L, lot(1, 10, 21), 2L, blueB, 3L, redA, 4L, donor);
        var demand = new NoticeSource.Source("订单", null, Map.of(
                "1/1/1", new NoticeSource.Demand("1/1/1", "蓝", 5L, "棉", null, "蓝", "米", BigDecimal.TEN),
                "1/2/1", new NoticeSource.Demand("1/2/1", "A", 5L, "棉", "A", null, "米", BigDecimal.TEN)));
        var free = new HashMap<>(Map.of(1L, BigDecimal.valueOf(3), 2L, BigDecimal.TWO,
                3L, BigDecimal.TWO, 4L, BigDecimal.TEN));
        // 7 米本仓足量，不能因蓝 A 先被首行取走而额外调拨 2 米。
        var enough = new HashMap<>(free);
        var rejected = assertThrows(RuntimeException.class,
                () -> NoticeAllot.plan(draft(), demand, lots, enough, Set.of(20L), NoticeStock::matches));
        assertTrue(rejected.getMessage().contains("库存充足"));
        assertEquals(BigDecimal.TEN, enough.get(4L));
        // 蓝 B 少 1 米时仅调 1 米，其他可行组合仍先用本仓。
        free.put(2L, BigDecimal.ONE);
        assertEquals(Map.of(20L, Map.of(4L, BigDecimal.ONE)),
                NoticeAllot.plan(draft(), demand, lots, free, Set.of(20L), NoticeStock::matches));
    }

    /** 无库存授权或公司停用 -> 不读取参与仓和历史调拨 -> 不进入库存写入。 */
    @Test
    void deniedOrDisabledOperationNeverLooksUpDonors() {
        var settings = mock(AutomationService.class);
        var fields = mock(FieldAccess.class);
        var stock = mock(StockService.class);
        var transfers = mock(StockDocumentDao.class);
        var service = new NoticeAllot(settings, null, fields, null, null, mock(NoticeStock.class), transfers, stock);
        when(fields.canView("basicWarehouse", "isAutoAllot")).thenReturn(true);
        // 调拨可用量字段无权时不探测是否启用。
        assertThrows(BusinessException.class, () -> service.execute(NoticeKind.fabric, draft(), source(),
                () -> { throw new AssertionError("不应读取调出仓"); }));
        verifyNoInteractions(settings, transfers);
        when(stock.authorized(eq(StockKind.transfer), anyString())).thenReturn(true);
        when(settings.get(NoticeAllotPolicies.ENABLED)).thenReturn(false);
        // 未参与仓和关闭开关同时存在时，引导先确认公司设置。
        var error = assertThrows(BusinessException.class, () -> service.execute(NoticeKind.fabric, draft(), source(),
                () -> { throw new AssertionError("不应读取调出仓"); }));
        assertTrue(error.getMessage().contains("尚未启用"));
        verifyNoInteractions(transfers);
        verify(stock, never()).createNoticeTransfer(any(), any());
    }

    /** 校验锁后可用量 -> 按缺口生成调拨 -> 依次按应用路由和最新版本审核、过账。 */
    @Test
    void generatedTransferUsesLockedBalancesAndCurrentVersions() {
        // 实际运行批次选择条件，使用内存映射，不访问数据库。
        if (TableInfoHelper.getTableInfo(SupplyRecord.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "lots"), SupplyRecord.class);
        }
        var settings = mock(AutomationService.class);
        var fields = mock(FieldAccess.class);
        var stock = mock(StockService.class);
        var transfers = mock(StockDocumentDao.class);
        var lots = mock(SupplyDao.class);
        var supply = mock(SupplyService.class);
        var warehouse = mock(WarehouseMaterialPolicies.class);
        when(fields.canView("basicWarehouse", "isAutoAllot")).thenReturn(true);
        when(stock.authorized(eq(StockKind.transfer), anyString())).thenReturn(true);
        when(settings.get(NoticeAllotPolicies.ENABLED)).thenReturn(true);
        when(settings.get(NoticeAllotPolicies.APPROVE)).thenReturn(true);
        when(settings.get(NoticeAllotPolicies.POST)).thenReturn(true);
        // 7 米需求，目标仓可用 2 米，余下从授权的调出仓选 5 米。未授权仓即使命中初筛也不能使用。
        var doc = draft();
        doc.id = 11L;
        doc.date = LocalDate.of(2026, 12, 28);
        doc.lines.forEach(row -> row.materialId = 5L);
        var donor = new BasicWarehouseEntity();
        donor.setId(20L);
        donor.setIsAutoAllot(true);
        var local = lot(1, 10, 25);
        var candidate = lot(2, 20, 25);
        var denied = lot(3, 30, 20);
        when(lots.selectList(any())).thenReturn(List.of(local, candidate, denied));
        for (var batch : List.of(local, candidate, denied)) {
            when(lots.lock(batch.id)).thenReturn(batch.id);
            when(lots.selectById(batch.id)).thenReturn(batch);
        }
        when(supply.canUseLot(any(), any(), eq(true))).thenReturn(true);
        when(supply.availableForStock(local, null)).thenReturn(BigDecimal.TWO);
        when(supply.availableForStock(candidate, null)).thenReturn(BigDecimal.TEN);
        // 本仓匹配复用实际规则，跨仓仍由调拨内部校验。
        var matcher = mock(NoticeStock.class);
        when(matcher.compatible(any(), eq(local))).thenReturn(true);
        // 生产计划不使用外协加工批次追溯，按通知原始维度匹配。
        when(matcher.eligible(any(), any(), any())).thenReturn(matcher::compatible);
        var service = new NoticeAllot(settings, warehouse, fields, lots, supply, matcher, transfers, stock);
        var draft = new StockDocument();
        draft.version = 3;
        var approved = new StockDocument();
        approved.version = 4;
        when(stock.createNoticeTransfer(any(), eq(doc.id))).thenReturn("55");
        when(transfers.selectById(55L)).thenReturn(draft, approved);
        var routes = new java.util.ArrayList<String>();
        RequestUtil.setOpenAccount(1L);
        RequestUtil.setOpenRouteVerifier(routes::add);
        try {
            service.execute(NoticeKind.fabric, doc, source(), () -> List.of(donor));
        } finally {
            RequestUtil.remove();
        }
        // 目标单仅保存必要键，确认所有目标路由各执行一次。
        verify(warehouse).guardTransfer(doc.warehouseId, doc.sourceId);
        verify(supply, never()).availableForStock(denied, null);
        var input = ArgumentCaptor.forClass(StockUpdateDTO.class);
        verify(stock).createNoticeTransfer(input.capture(), eq(doc.id));
        assertEquals(Map.of("date", "2026-12-28", "warehouseId", "20", "targetWarehouseId", "10"), input.getValue().getValues());
        assertEquals(1, input.getValue().getLines().size());
        assertEquals(Map.of("lotId", "2", "quantity", "5"), input.getValue().getLines().getFirst().getValues());
        verify(stock).transition(StockKind.transfer, "approve", new StockUpdateDTO.Transition(55L, 3));
        verify(stock).transition(StockKind.transfer, "post", new StockUpdateDTO.Transition(55L, 4));
        assertEquals(List.of("POST /openapi/stock/transfer", "POST /openapi/stock/transfer/transitions/approve",
                "POST /openapi/stock/transfer/transitions/post"), routes);
    }
}
