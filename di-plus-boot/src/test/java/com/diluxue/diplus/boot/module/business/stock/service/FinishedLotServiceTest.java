package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderFilter;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderSort;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.order.service.FinishedHoldService;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.FinishedLotController;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.FinishedLotController.SkcQuery;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Query;
import com.diluxue.diplus.boot.module.business.stock.dao.FinishedLotDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.FinishedLotChange;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.FinishedLotVO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.FinishedLotUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.FinishedLotUpdateDTO.Snapshot;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.finished;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
        // 旧客户端不传当前窗口条件，仍能按原台账查询。
        var all = new SkcQuery(null, null);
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
            var page = service.skc(query(null), false, all);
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
            assertNull(service.skc(sorted, false, all).list().getFirst().note);
            verify(notes).read(eq("stockFinishedNote"), argThat(ids -> ids.size() == 3 && !ids.contains("13")));
            verify(notes).restrict(eq("stockFinishedNote"), argThat(rows -> rows.size() == 3), any(), isNull(), eq("ext_101"), eq(true));
            assertEquals(2, service.skc(query(1L), true, all).total());
            assertEquals(0, service.skc(query(9L), true, all).total());
            assertThrows(BusinessException.class, () -> service.page(finished, query(1L)));
            grants.when(() -> StockService.granted("stock:finished:skc")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.skc(query(null), false, all));
        }
    }

    /** 每页一行，验证同色跨页重组。 */
    private static Query query(Long key) {
        return new Query(1, 1, null, null, null, null, null, null, null, false, null, null, null, key, null, null, null);
    }

    /** 按公共表头协议构造单列包含匹配，保留原始输入供两层独立校验。 */
    private static HeaderFilter filter(String field, String value) {
        // 测试中的台账和窗口都走相同的字段名、字符串值约定。
        var criterion = new HeaderFilter();
        criterion.setField(field);
        criterion.setValue(value);
        return criterion;
    }

    /** 模拟点击列头两次后的降序状态。 */
    private static HeaderSort descending(String field) {
        // 本层排序优先于台账排序，同值才沿用台账原次序。
        var sort = new HeaderSort();
        sort.setField(field);
        sort.setAsc(false);
        return sort;
    }

    /** 验证 Spring 对两个独立 GET 参数对象的索引绑定，并覆盖没有新参数的既有调用。 */
    @Test
    void bindsWindowAndLedgerHeadersSeparately() throws Exception {
        // 使用实际控制器和参数绑定，服务使用替身以免访问库存。
        var reports = mock(StockReportService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new FinishedLotController(reports, null)).build();
        mvc.perform(get("/admin/stock/finished/skc").param("pageNum", "1").param("pageSize", "20"))
                .andExpect(status().isOk());
        verify(reports).skc(any(Query.class), eq(false), eq(new SkcQuery(null, null)));
        // 台账先限制批号；下钻时同列可以进一步缩小范围，方向独立。
        mvc.perform(get("/admin/stock/finished/skc/lots").param("pageNum", "2").param("pageSize", "20")
                        .param("groupKey", "9007199254740993")
                        .param("headerFilters[0].field", "batch").param("headerFilters[0].value", "B-")
                        .param("headerSort.field", "itemCode").param("headerSort.asc", "true")
                        .param("viewFilters[0].field", "batch").param("viewFilters[0].value", "B-9")
                        .param("viewSort.field", "balance").param("viewSort.asc", "false"))
                .andExpect(status().isOk());
        // 不在浏览器丢失长整型分组键，不让窗口排序覆盖台账排序。
        var captured = ArgumentCaptor.forClass(Query.class);
        verify(reports).skc(captured.capture(), eq(true), eq(new SkcQuery(List.of(filter("batch", "B-9")), descending("balance"))));
        assertEquals(9007199254740993L, captured.getValue().groupKey());
        assertEquals(List.of(filter("batch", "B-")), captured.getValue().headerFilters());
        assertEquals("itemCode", captured.getValue().headerSort().getField());
        assertEquals(true, captured.getValue().headerSort().getAsc());
    }

    /** 聚合前台账筛选，聚合或下钻后窗口查排。每页一条，覆盖跨页、无权来源、失效分组及延迟库位。 */
    @Test
    void skcWindowQueriesAllVisibleGroupsAndAllMembersBeforePaging() {
        // 模拟可见仓库和款号，批次 13 不在来源授权内。
        var sources = mock(StockReportSources.class);
        var lots = mock(StockLots.class);
        var service = new StockReportService(sources, lots, mock(StockReportDao.class), mock(ReportNotes.class));
        var origins = mock(FinishedLotService.class);
        ReflectionTestUtils.setField(service, "finishedLots", origins);
        when(origins.origins(anyList(), eq(true))).thenReturn(Set.of(1L, 4L, 8L, 9L));
        // 只开放成品展示列中的一部分，且有库位查看权。
        var keys = Set.of("warehouseName", "itemCode", "color", "unit", "batch", "binName", "balance", "available", "reserved");
        when(sources.access(finished, false)).thenReturn(keys);
        when(sources.warehouses(null)).thenReturn(Map.of(1L, "一号仓"));
        when(sources.items(eq(finished), eq(keys), anySet())).thenReturn(Map.of(new Product(null, 11L), new Item("成品", "S", "测试款", keys)));
        // 两组可见的合计必须为 9.1 和 19。其余两批因台账筛选、来源权限分别被排除。
        var records = List.of(lot(1, "7"), lot(4, "19"), lot(8, "100"), lot(9, "2.1"), lot(13, "1000"));
        for (var row : records) {
            row.skuId = null;
            row.itemColorId = row.id == 4L ? 12L : 11L;
            if (row.id == 8L) row.batch = "C-8";
        }
        when(lots.list(Set.of(1L), false)).thenReturn(records);
        // 台账按批号筛选和排序。单组查询只传该组的最小可见批次键。
        var ledger = new Query(1, 1, null, null, null, null, null, null, null, false, null, null, null,
                null, null, null, null, List.of(filter("batch", "b-")), descending("batch"));
        var drill = new Query(1, 1, null, null, null, null, null, null, null, false, null, null, null,
                1L, null, null, null, ledger.headerFilters(), ledger.headerSort());
        // 按真实数量排序，19 在 9.1 之前，筛选合计值不能要求某一批次实存正好为 9.1。
        try (var grants = mockStatic(StockService.class, Answers.CALLS_REAL_METHODS)) {
            grants.when(() -> StockService.granted("stock:finished:skc")).thenReturn(true);
            var sorted = service.skc(ledger, false, new SkcQuery(null, descending("balance")));
            assertEquals(2, sorted.total());
            assertEquals("4", sorted.list().getFirst().id);
            var sum = service.skc(ledger, false, new SkcQuery(List.of(filter("balance", "9.1")), null));
            assertEquals(1, sum.total());
            assertEquals("1", sum.list().getFirst().id);
            assertEquals(new BigDecimal("9.1"), sum.list().getFirst().balance);
            // 单组排序必须在分页前执行，筛掉组键所属批次仍应返回该组其余成员。
            var detail = service.skc(drill, true, new SkcQuery(null, descending("balance")));
            assertEquals(2, detail.total());
            assertEquals("1", detail.list().getFirst().id);
            var byBatch = new SkcQuery(List.of(filter("batch", "B-9")), descending("balance"));
            assertEquals("9", service.skc(drill, true, byBatch).list().getFirst().id);
            assertEquals(0, service.skc(query(9L), true, byBatch).total());
            // 库位只批量读取命中组，禁止为了筛表头回查其他组或无权批次。
            when(sources.bins(anyList())).thenReturn(Map.of(1L, "北架", 9L, "南架"));
            var byBin = service.skc(drill, true, new SkcQuery(List.of(filter("binName", "北")), null));
            assertEquals(1, byBin.total());
            assertEquals("北架", byBin.list().getFirst().binName);
            verify(sources).bins(argThat(rows -> rows.size() == 2 && rows.stream().allMatch(row -> row.id == 1L || row.id == 9L)));
            // 复核来源权限时合并两层表头；无权字段、非本层列和同层重复筛选均须拦截。
            verify(sources).requireHeaderAccess(finished, null, keys, Set.of("batch", "binName"));
            assertThrows(BusinessException.class, () -> service.skc(ledger, false, byBatch));
            assertThrows(BusinessException.class, () -> service.skc(drill, true, new SkcQuery(null, descending("size"))));
            assertThrows(BusinessException.class, () -> service.skc(ledger, false,
                    new SkcQuery(List.of(filter("color", "天"), filter("color", "蓝")), null)));
        }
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

    /** 执行流程：批量读取同键异类原单 -> 核验单头与行身份 -> 检查失权、预留、越仓和开放入口的输出。 */
    @Test
    @SuppressWarnings("unchecked")
    void traceReferencesFollowAuthorizedHeadsAndNeverReuseClaimIds() {
        // 模拟来源权限与已授权批次，不访问真实库存。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var fields = mock(FieldAccess.class);
        var stock = mock(StockService.class);
        var dao = mock(FinishedLotDao.class);
        var cooperation = mock(CooperationService.class);
        var heads = mock(CooperationDocumentDao.class);
        var holds = mock(FinishedHoldService.class);
        ObjectProvider<FinishedHoldService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(holds);
        var service = spy(new FinishedLotService(null, null, null, stock, null, null, fields, dao,
                heads, cooperation, mock(DataScopeOperations.class), provider));
        // 只有追溯来源类型和编号可见，状态、数量和历史字段保持隐藏。
        doReturn(List.of(lot(9L, "6"))).when(service).selected(List.of(9L), true);
        when(fields.canView(finished.resource, "sourceKind")).thenReturn(true);
        when(fields.canView(finished.resource, "sourceNumber")).thenReturn(true);
        when(stock.authorized(eq(StockKind.adjust), anyString())).thenReturn(true);
        when(cooperation.authorized(eq(CooperationKind.buyreturn), anyString())).thenReturn(true);
        // 长整型原单键与占用行主键不同，库存和外协允许同键但必须指向各自模块。
        var adjustment = new StockDocument();
        adjustment.id = 9007199254740993L;
        adjustment.warehouseId = 1L;
        adjustment.number = "A1";
        var outside = new StockDocument();
        outside.id = 18L;
        outside.warehouseId = 2L;
        outside.number = "A2";
        var purchase = new CooperationDocument();
        purchase.id = adjustment.id;
        purchase.warehouseId = 1L;
        purchase.number = "B1";
        // 同类两条记录使用一次单头查询，另一仓记录排除，生产预留保留原行身份。
        when(dao.claims(9L)).thenReturn(List.of(
                new FinishedLotDao.Claim(11L, adjustment.id, StockKind.adjust.name(), BigDecimal.ONE, false, true),
                new FinishedLotDao.Claim(12L, outside.id, StockKind.adjust.name(), BigDecimal.ONE, false, false),
                new FinishedLotDao.Claim(13L, purchase.id, CooperationKind.buyreturn.name(), BigDecimal.ONE, true, false)));
        when(stock.finishedHeads(StockKind.adjust, List.of(adjustment.id, outside.id), true))
                .thenReturn(List.of(adjustment, outside));
        when(heads.selectList(any())).thenReturn(List.of(purchase));
        when(holds.finishedClaims(9L)).thenReturn(List.of(new FinishedLotVO("14", "生产订单成品预留", "P1",
                null, "1", null, null, null)));
        // 逐项验证真正序列化出的主键、资源名及缺失键。
        var json = new ObjectMapper();
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            // 占用记录与原单分别使用自己的主键，合并方向不得改写模块。
            var result = service.trace(9L);
            assertEquals(List.of("11", "13", "14"), result.stream().map(FinishedLotVO::id).toList());
            assertEquals("合并转入", result.getFirst().sourceKind());
            assertEquals("stockAdjust", result.getFirst().referenceModule());
            assertEquals("9007199254740993", result.getFirst().documentId());
            assertEquals("cooperationBuyreturn", result.get(1).referenceModule());
            assertEquals("9007199254740993", result.get(1).documentId());
            assertFalse(json.valueToTree(result.getLast()).has("documentId"));
            assertFalse(json.valueToTree(result.getLast()).has("referenceModule"));
            verify(stock).finishedHeads(StockKind.adjust, List.of(adjustment.id, outside.id), true);
            verify(heads).selectList(any());
            // 开放平台即使有管理员身份也保持原结构。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            assertNull(json.valueToTree(service.trace(9L)).findValue("documentId"));
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            RequestUtil.setOpenAccount(2L);
            assertNull(json.valueToTree(service.trace(9L)).findValue("referenceModule"));
            RequestUtil.setOpenAccount(null);
            // 撤回原单号查看权仅影响该来源，台账单号隐藏则全部省略。
            when(stock.authorized(StockKind.adjust, "number")).thenReturn(false);
            var restricted = service.trace(9L);
            assertNull(restricted.getFirst().sourceNumber());
            assertNull(restricted.getFirst().documentId());
            assertEquals("cooperationBuyreturn", restricted.get(1).referenceModule());
            when(fields.canView(finished.resource, "sourceNumber")).thenReturn(false);
            var hidden = json.valueToTree(service.trace(9L));
            assertNull(hidden.findValue("documentId"));
            assertNull(hidden.findValue("referenceModule"));
        } finally {
            // 其他测试不得继承模拟身份和接口入口。
            RequestUtil.remove();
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
