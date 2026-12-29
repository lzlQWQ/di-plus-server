package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Query;
import com.diluxue.diplus.boot.module.business.stock.dao.FinishedLotDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.FinishedLotChange;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.FinishedLotUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.FinishedLotUpdateDTO.Snapshot;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import java.math.BigDecimal;
import java.util.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.finished;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 成品合并、并发、占用及看板，全部使用内存模型或只解析 SQL。
 * @author DiPlus
 * @since 2026/12/29
 */
class FinishedLotServiceTest {
    /** 两个测试批次同仓同款色。 */
    private static Lot lot(long id, String qty) {
        var lot = new Lot();
        lot.id = id;
        lot.warehouseId = 1L;
        lot.styleId = 11L;
        lot.skuId = 22L;
        lot.color = "天蓝";
        lot.batch = "B-" + id;
        lot.unit = "件";
        lot.balance = new BigDecimal(qty);
        lot.available = lot.balance;
        lot.eventMark = 3L;
        lot.revision = 2L;
        return lot;
    }

    /** 稳定目标与精确数量 -> 来源全额扣减 -> 总量不变。 */
    @Test
    void balancedMergeAndForbiddenDimensions() {
        var one = lot(1, "2.1000000001");
        var target = lot(2, "3");
        var other = lot(3, "1.009");
        var rows = List.of(one, target, other);
        var draft = FinishedLotService.adjustment(rows, 2L);
        assertEquals("1", draft.getValues().get("warehouseId"));
        assertEquals(List.of("1", "3", "2"), draft.getLines().stream().map(r -> r.getValues().get("lotId")).toList());
        assertEquals(List.of("-2.1000000001", "-1.009", "3.1090000001"),
                draft.getLines().stream().map(r -> r.getValues().get("quantity")).toList());
        assertThrows(BusinessException.class, () -> FinishedLotService.adjustment(rows, 99L));
        other.binId = 1L;
        assertThrows(BusinessException.class, () -> FinishedLotService.adjustment(rows, 2L));
        other.binId = null;
        other.mpsLineId = 4L;
        assertThrows(BusinessException.class, () -> FinishedLotService.adjustment(rows, 2L));
        other.mpsLineId = null;
        other.skuId = null;
        assertThrows(BusinessException.class, () -> FinishedLotService.adjustment(rows, 2L));
    }

    /** 开放应用缺少下游建单授权必须在选批前拒绝，后台仍走业务权限。 */
    @Test
    void mergeRequiresIndependentAdjustmentGrantBeforeReadingLots() {
        var stock = mock(StockService.class);
        var lots = mock(StockLots.class);
        var dao = mock(FinishedLotDao.class);
        var service = spy(new FinishedLotService(lots, null, null, stock, null, null, null, dao, null, null, null, null));
        var request = new FinishedLotUpdateDTO(List.of(
                new Snapshot("2", "B-2", "3", "2"), new Snapshot("1", "B-1", "3", "2")), null, 2L);
        var routes = new ArrayList<String>();
        var reachedSelection = new IllegalStateException("已到达选批");
        doThrow(reachedSelection).when(service).selected(List.of(1L, 2L), false);
        try (var grants = mockStatic(StockService.class, Answers.CALLS_REAL_METHODS)) {
            grants.when(() -> StockService.granted("stock:finished:merge")).thenReturn(true);
            RequestUtil.setOpenAccount(9L);
            assertThrows(BusinessException.class, () -> service.merge(request));
            RequestUtil.setOpenRouteVerifier(key -> {
                routes.add(key);
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            assertThrows(BusinessException.class, () -> service.merge(request));
            assertEquals(List.of("POST /openapi/stock/adjust"), routes);
            verify(service, never()).selected(anyList(), anyBoolean());
            verifyNoInteractions(lots, dao, stock);
            RequestUtil.setOpenRouteVerifier(routes::add);
            assertSame(reachedSelection, assertThrows(IllegalStateException.class, () -> service.merge(request)));
            RequestUtil.remove();
            assertSame(reachedSelection, assertThrows(IllegalStateException.class, () -> service.merge(request)));
            assertEquals(List.of("POST /openapi/stock/adjust", "POST /openapi/stock/adjust"), routes);
            verify(stock, times(2)).require(StockKind.adjust, "add");
        } finally {
            RequestUtil.remove();
        }
    }

    /** 防止不具备来源范围或伪造已选组的用户查看整色汇总。 */
    @Test
    void skcAggregatesBeforePaginationAndDoesNotCopyFirstSize() {
        var source = mock(StockReportSources.class);
        var lots = mock(StockLots.class);
        var notes = mock(ReportNotes.class);
        var service = new StockReportService(source, lots, mock(StockReportDao.class), notes);
        var origins = mock(FinishedLotService.class);
        ReflectionTestUtils.setField(service, "finishedLots", origins);
        when(origins.origins(anyList(), eq(true))).thenReturn(Set.of(9L, 1L, 4L));
        var keys = Set.of("warehouseName", "itemCode", "itemName", "color", "unit", "batch", "balance", "available", "reserved");
        when(source.access(finished, false)).thenReturn(keys);
        when(source.warehouses(null)).thenReturn(Map.of(1L, "一号仓"));
        when(source.items(eq(finished), eq(keys), anySet())).thenReturn(Map.of(new Product(null, 11L), new Item("成品", "S", "测试款", keys)));
        var blue = lot(9L, "2.1");
        var small = lot(1L, "7");
        var red = lot(4L, "19");
        blue.skuId = small.skuId = red.skuId = null;
        blue.size = "L";
        small.size = "S";
        // 同款同名的另一个款色键必须独立分组。
        blue.itemColorId = small.itemColorId = 11L;
        red.itemColorId = 12L;
        small.available = BigDecimal.ZERO;
        var hidden = lot(13L, "999");
        hidden.skuId = null;
        when(lots.list(Set.of(1L), false)).thenReturn(List.of(blue, small, red, hidden));
        try (var grants = mockStatic(StockService.class, Answers.CALLS_REAL_METHODS)) {
            grants.when(() -> StockService.granted("stock:finished:skc")).thenReturn(true);
            var page = service.skc(query(null), false);
            assertEquals(2, page.total());
            assertEquals(1, page.list().size());
            var first = page.list().getFirst();
            assertEquals("1", first.id);
            assertEquals(new BigDecimal("9.1"), first.balance);
            assertEquals(new BigDecimal("2.1"), first.available);
            assertNull(first.batch);
            assertNull(first.size);
            var sorted = new Query(1, 1, null, null, null, null, null, null, null, false, null, null, null,
                    null, null, null, null, null, null, null, "ext_101", true, null);
            when(notes.read(anyString(), anyCollection())).thenReturn(Map.of("1", new ReportNotes.Value(1, Map.of())));
            assertNull(service.skc(sorted, false).list().getFirst().note);
            verify(notes).read(eq("stockFinishedNote"), argThat(ids -> ids.size() == 3 && !ids.contains("13")));
            verify(notes).restrict(eq("stockFinishedNote"), argThat(rows -> rows.size() == 3), any(), isNull(), eq("ext_101"), eq(true));
            assertEquals(2, service.skc(query(1L), true).total());
            assertEquals(0, service.skc(query(9L), true).total());
            assertThrows(BusinessException.class, () -> service.page(finished, query(1L)));
            grants.when(() -> StockService.granted("stock:finished:skc")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.skc(query(null), false));
        }
    }

    /** 每页一行，验证同色跨页重组。 */
    private static Query query(Long key) {
        return new Query(1, 1, null, null, null, null, null, null, null, false, null, null, null, key, null, null, null);
    }

    /** 草稿变更后拒绝过账，作废和冲销仍能按原引擎释放占用。 */
    @Test
    void rejectsConcurrentChangesAndOtherReservations() {
        var dao = mock(FinishedLotDao.class);
        var lots = mock(StockLots.class);
        var service = spy(new FinishedLotService(lots, null, null, null, null, null, null, dao, null, null, null, null));
        var link = new FinishedLotChange();
        link.lotId = 1L;
        link.revision = 2L;
        link.eventMark = 3L;
        var source = lot(1, "3");
        doReturn(List.of(source)).when(service).selected(List.of(1L), false);
        when(dao.selectList(any())).thenReturn(List.of(link));
        when(lots.lock(1L, 9L)).thenReturn(source);
        assertDoesNotThrow(() -> service.guard(9L, "approve"));
        source.available = BigDecimal.ZERO;
        assertThrows(BusinessException.class, () -> service.guard(9L, "post"));
        source.available = source.balance;
        source.eventMark = 5L;
        assertThrows(BusinessException.class, () -> service.guard(9L, "post"));
        assertDoesNotThrow(() -> service.guard(9L, "reverse"));
        assertDoesNotThrow(() -> service.guard(9L, "void"));
    }

    /** 版本陈旧、占用变化、字段失权均须在整批第一行写入前拒绝。 */
    @Test
    void rejectsStaleOrReservedSelectionBeforeWritingAnyRow() {
        var dao = mock(FinishedLotDao.class);
        var lots = mock(StockLots.class);
        var audit = mock(StockAudit.class);
        var fields = mock(FieldAccess.class);
        var service = spy(new FinishedLotService(lots, null, mock(StockReferences.class), null,
                mock(StockPeriodGuard.class), audit, fields, dao, null, null, null, null));
        var first = lot(1, "3");
        var second = lot(2, "6.75");
        var request = new FinishedLotUpdateDTO(List.of(new Snapshot("2", "B-2", "3", "2"),
                new Snapshot("1", "B-1", "3", "2")), "B-3", null);
        doReturn(List.of(first, second)).when(service).selected(List.of(1L, 2L), false);
        when(lots.lock(1L, null)).thenReturn(first);
        when(lots.lock(2L, null)).thenReturn(second);
        try (var grants = mockStatic(StockService.class, Answers.CALLS_REAL_METHODS);
                var session = mockStatic(RequestUtil.class)) {
            grants.when(() -> StockService.granted("stock:finished:rebatch")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.rebatch(request));
            when(fields.canView("stockFinished", "newBatch")).thenReturn(true);
            second.revision = 4L;
            assertThrows(BusinessException.class, () -> service.rebatch(request));
            second.revision = 2L;
            second.available = BigDecimal.ZERO;
            assertThrows(BusinessException.class, () -> service.rebatch(request));
            verifyNoInteractions(dao, audit);
            second.available = second.balance;
            when(dao.insert(any(FinishedLotChange.class))).thenAnswer(invocation -> {
                FinishedLotChange change = invocation.getArgument(0);
                change.id = 100L + change.lotId;
                assertEquals("B-3", change.newBatch);
                assertEquals(3L, change.revision);
                assertNull(change.documentId);
                return 1;
            });
            assertEquals("101", service.rebatch(request));
            verify(audit).rebatch(1L, 3L);
            verify(audit).rebatch(2L, 3L);
            session.verify(RequestUtil::verifyCurrentSession);
        }
    }

    /** 直接解析正式映射，检查配货减已发、外协退货占用与合并去重。 */
    @Test
    void claimQueryUsesSharedQuantityAndStableBatch() throws Exception {
        var statement = StockLotsTest.snapshotsQuery();
        var config = statement.getConfiguration();
        var path = "mapper/business/stock/FinishedLotDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        var sql = config.getMappedStatement(FinishedLotDao.class.getName() + ".claims").getBoundSql(Map.of("id", 2L)).getSql();
        assertTrue(sql.contains("buyreturn"));
        assertTrue(sql.contains("processreturn"));
        assertTrue(sql.contains("h.kind='sale'"));
        assertTrue(sql.contains("m.document_id=d.id"));
        var base = statement.getBoundSql(Map.of("history", false, "pending", true, "ids", List.of(2L))).getSql();
        assertTrue(base.contains("COALESCE(fc.new_batch,s.batch)"));
        assertTrue(base.contains("MAX(v.revision)"));
        assertTrue(base.contains("s.item_color_id"));
    }
}
