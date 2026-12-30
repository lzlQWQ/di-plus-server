package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMaterialMonthController.MaterialQuery;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.Change;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthVO;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.finance.monthcost.service.MonthCostService;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockDeliveryMonthController;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.Query;
import com.diluxue.diplus.boot.module.business.stock.dao.StockMonthDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockMonthDao.Batch;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockMonth;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.beans.MutablePropertyValues;
import org.springframework.web.bind.WebDataBinder;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.finished;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证仓库期间、整仓锁、来源过滤、流水窗口、连续补结、反结与提交后审计。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class StockMonthServiceTest {
    /** 历史期间固定在两个相邻年度，检查跨年窗口。 */
    private static final LocalDate FIRST = LocalDate.of(2024, 12, 1);
    /** 查询月份为首次过账的下个月。 */
    private static final Query QUERY = new Query(1L, "2025-01", 1, 1, null, null, null, null, false, null, null, null);
    /** 操作人只拥有显式列出的权限。 */
    private final UserPermission permissions = new UserPermission();
    /** 模拟状态版本、仓月唯一约束以及成品流水来源。 */
    private final StockMonthDao months = mock(StockMonthDao.class);
    private final MonthCostService cost = mock(MonthCostService.class);
    private final AutomationService automation = mock(AutomationService.class);
    private final SupplyService delivery = mock(SupplyService.class);
    /** 按月重算复用已有收发存。 */
    private final StockReportDao reports = mock(StockReportDao.class);
    /** 台账与款号来源范围。 */
    private final StockReportSources sources = mock(StockReportSources.class);
    /** 记录共享锁与独占锁。 */
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    /** 独立仓库操作范围。 */
    private final DataScopeResolver scopes = mock(DataScopeResolver.class);
    /** 模拟字段撤权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 检测提交前不发布审计。 */
    private final AuditEventPublisher publisher = mock(AuditEventPublisher.class);
    private final com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes notes =
            mock(com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes.class);
    /** 真实编排，替换持久化及鉴权依赖。 */
    private final StockMonthService service = new StockMonthService(months, reports, sources, warehouses, scopes,
            fields, mock(UserDao.class), publisher, mock(DataChangeLogDao.class), notes);

    /** 授权一个仓库和一个款号 -> 初始无结账记录 -> 注册事务回调容器。 */
    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "monthCost", cost);
        ReflectionTestUtils.setField(service, "automation", automation);
        ReflectionTestUtils.setField(service, "supply", delivery);
        // 普通身份，实际校验每一个独立操作。
        permissions.setPermissionList(List.of("stock:month:query", "stock:month:export", "stock:month:close",
                "stock:month:reopen", "product:item:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
        TransactionSynchronizationManager.initSynchronization();
        // 允许所有明细字段，可在单个测试内撤销。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var columns = new HashSet<>(finished.columns);
        columns.addAll(finished.eventFields);
        when(sources.access(finished, false)).thenReturn(columns);
        when(sources.warehouses(1L)).thenReturn(Map.of(1L, "一号仓"));
        when(sources.items(eq(finished), anySet(), anySet())).thenAnswer(call ->
                Map.of(new Product(null, 7L), new Item("成品", "S-1", "样衣", call.getArgument(1))));
        // 主仓具备操作范围与实际仓库锁。
        when(scopes.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(warehouses.lockByIds(List.of(1L))).thenReturn(List.of(new BasicWarehouseEntity()));
        when(months.batches(1L)).thenReturn(List.of(batch(101L, 7L)));
        when(months.insert(any(StockMonth.class))).thenReturn(1);
    }

    /** 结束每个模拟事务 -> 清理会话，防止权限污染其他用例。 */
    @AfterEach
    void clear() {
        TransactionSynchronizationManager.clearSynchronization();
        RequestUtil.remove();
    }

    /** 构造成品历史批次 -> 使用指定款号核验分范围过滤。 */
    private static Batch batch(long id, long style) {
        // 只设置期间归属及查询使用的字段。
        var row = new Batch();
        row.id = id;
        row.warehouseId = 1L;
        row.styleId = style;
        row.batch = "LOT-" + id;
        row.color = "红";
        row.firstEvent = FIRST.atStartOfDay();
        return row;
    }

    /** 按月份建立模拟已封账行 -> 版本默认一。 */
    private static StockMonth closed(LocalDate month) {
        // 与仓月唯一键一致。
        var state = new StockMonth();
        state.id = month.toEpochDay();
        state.warehouseId = 1L;
        state.periodStart = month;
        state.closed = true;
        state.version = 1;
        return state;
    }

    /** 生成期间聚合结果 -> 保留小数精度，入库包含冲销方向的增量。 */
    private static StockReportVO amounts(String id) {
        var row = new StockReportVO();
        row.id = id;
        row.opening = new BigDecimal("7.11111111");
        row.inbound = new BigDecimal("2.5");
        row.outbound = new BigDecimal("3");
        row.closing = new BigDecimal("6.61111111");
        return row;
    }

    /** 构造与管理端一致的单列表头条件。 */
    private static PageParam.HeaderFilter filter(String key, String value) {
        var filter = new PageParam.HeaderFilter();
        filter.setField(key);
        filter.setValue(value);
        return filter;
    }

    /** 使用页面字段名而非数据库列名。 */
    private static PageParam.HeaderSort sort(String key, boolean asc) {
        var sort = new PageParam.HeaderSort();
        sort.setField(key);
        sort.setAsc(asc);
        return sort;
    }

    /** 执行流程：复核同仓库位 -> 撤销库位权 -> 校验开放平台入口及跨仓批次均无附加关联。 */
    @Test
    void monthlyReferencesRequireAuthorizedWarehouseAndVisibleBin() {
        // 批次和库位分开定位。
        var current = batch(101L, 7L);
        current.binId = 901L;
        when(months.batches(1L)).thenReturn(List.of(current));
        when(reports.periods(eq(List.of(101L)), any(), any())).thenReturn(List.of(amounts("101")));
        when(sources.bins(anyList())).thenReturn(Map.of(101L, "库位甲"));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        // 管理端只取得已核准的同仓库位。
        var row = service.page(QUERY).list.getFirst();
        assertEquals("1", row.warehouseId);
        assertEquals("901", row.binId);
        // 财务整仓读取复用同一授权款号，内部键不进入月报序列化或仓库、库位导出列。
        var costRow = service.finishedForCost(1L, "2025-01").list.getFirst();
        assertEquals(7L, costRow.styleId);
        assertNull(costRow.warehouseId);
        assertNull(costRow.binId);
        assertFalse(new ObjectMapper().valueToTree(row).has("styleId"));
        // 缺权或外部入口均不能利用原始批次恢复隐藏键。
        when(fields.canView("stockMonth", "binName")).thenReturn(false);
        assertNull(service.page(QUERY).list.getFirst().binId);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertNull(service.page(QUERY).list.getFirst().warehouseId);
        assertNull(service.page(QUERY).list.getFirst().styleId);
        // 批次与授权仓不符时拒绝关联，不能以查询入参直接替代批次键。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        current.warehouseId = 2L;
        assertNull(service.page(QUERY).list.getFirst().warehouseId);
    }

    /** 月结后的期间、未来批次和没有仓库操作权的期间不能保存。 */
    @Test
    void monthlyNoteBindsActualWarehouseMonthAndBatch() {
        var data = Map.of("ext_88", List.of("复核中"));
        var body = new com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.Note(
                1L, "2025-01", 101L, 0, data);
        when(warehouses.shareByIds(List.of(1L))).thenReturn(List.of(new BasicWarehouseEntity()));
        when(months.latest(List.of(1L))).thenReturn(FIRST.plusMonths(1));
        assertThrows(BusinessException.class, () -> service.saveNote(body, false));
        when(months.latest(List.of(1L))).thenReturn(FIRST);
        var future = batch(101L, 7L);
        future.firstEvent = FIRST.plusMonths(2).atStartOfDay();
        when(months.batches(1L)).thenReturn(List.of(future));
        assertThrows(BusinessException.class, () -> service.saveNote(body, false));
        when(months.batches(1L)).thenReturn(List.of(batch(101L, 7L)));
        verifyNoInteractions(notes);
        service.saveNote(body, false);
        verify(notes).save("stockMonthNote", "1:2025-01:101", 0, data);
        when(scopes.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(2L)));
        assertThrows(BusinessException.class, () -> service.saveNote(body, false));
        verifyNoMoreInteractions(notes);
    }

    @Test
    void lockRequiresPermissionAndClosedStateAndPreventsReopening() {
        var row = closed(FIRST);
        row.locked = false;
        var change = new Change(1L, "2024-12", 1, false);
        when(months.selectList(any())).thenReturn(List.of(row));
        when(months.revise(row, true)).thenReturn(1);
        assertThrows(BusinessException.class, () -> service.revise(change, false, StockMonthService.Revision.LOCK));
        permissions.setPermissionList(List.of("stock:month:query", "stock:month:lock", "stock:month:reopen", "product:item:query"));
        service.revise(change, false, StockMonthService.Revision.LOCK);
        verify(months).revise(row, true);
        row.locked = true;
        assertThrows(BusinessException.class, () -> service.change(change, false));
        assertThrows(BusinessException.class, () -> service.revise(change, false, StockMonthService.Revision.LOCK));
    }

    @Test
    void recalculateChecksEveryLaterMonthAndReconcilesQuantities() {
        permissions.setPermissionList(List.of("stock:month:query", "stock:month:recalculate", "product:item:query"));
        var first = closed(FIRST);
        var second = closed(FIRST.plusMonths(1));
        var change = new Change(1L, "2024-12", 2, false);
        when(months.selectList(any())).thenReturn(List.of(first, second));
        when(months.revise(any(), eq(false))).thenReturn(1);
        when(reports.periods(anyList(), any(), any())).thenReturn(List.of(amounts("101")));
        service.revise(change, false, StockMonthService.Revision.RECALCULATE);
        verify(months).revise(same(first), eq(false));
        verify(months).revise(same(second), eq(false));
        verify(cost).requireOpen("finished", 1L, "2025-01");
        var bad = amounts("101");
        bad.closing = BigDecimal.ZERO;
        when(reports.periods(anyList(), any(), any())).thenReturn(List.of(bad));
        assertThrows(BusinessException.class, () -> service.revise(change, false, StockMonthService.Revision.RECALCULATE));
    }

    @Test
    void batchAndAutoLockNeedSeparatePermissionsAndDeficitBlocksFinishedClosing() {
        var row = new Change(1L, "2024-12", 0, false);
        assertThrows(BusinessException.class, () -> service.batchClose(List.of(row), false));
        permissions.setPermissionList(List.of("stock:month:query", "stock:month:batchClose", "stock:month:close", "product:item:query"));
        assertThrows(BusinessException.class, () -> service.batchClose(List.of(row, row), false));
        when(months.hasDeficit(anyList(), any())).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> service.batchClose(List.of(row), false));
        when(automation.get(StockMonthPolicies.AUTO_LOCK)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.batchClose(List.of(row), false));
        verify(months, never()).insert(any(StockMonth.class));
    }

    @Test
    void financialHoldAndAutomaticLockCannotBeBypassed() {
        var row = closed(FIRST);
        row.locked = false;
        when(months.selectList(any())).thenReturn(List.of(row));
        doThrow(new BusinessException(com.diluxue.diplus.base.common.code.UserErrorCode.PARAM_ERROR, "成本已审核"))
                .when(cost).requireOpen("finished", 1L, "2024-12");
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2024-12", 1, false), false));
        verify(months, never()).update(any(StockMonth.class), any());
        permissions.setPermissionList(List.of("stock:month:query", "stock:month:lock", "stock:month:close", "product:item:query"));
        when(automation.get(StockMonthPolicies.AUTO_LOCK)).thenReturn(true);
        service.change(new Change(1L, "2025-01", 1, false), true);
        verify(months).insert(argThat((StockMonth state) -> state.closed && state.locked));
    }

    @Test
    void deliveryStatusHidesUnauthorizedCountsAndCannotCloseFromEmptyState() {
        var registry = new FieldAccess(com.diluxue.diplus.boot.module.business.stock.domain.vo.StockDeliveryMonthVO.class);
        assertFalse(registry.definition("stockDeliveryMonth", "closed").editable());
        permissions.setPermissionList(List.of("stock:deliveryMonth:query", "stock:deliveryMonth:close"));
        var state = new StockMonthDao.Delivery();
        state.version = 0;
        when(months.delivery(nullable(Boolean.class))).thenReturn(state);
        when(fields.canView("stockDeliveryMonth", "count")).thenReturn(false);
        when(fields.canView("stockDeliveryMonth", "history")).thenReturn(false);
        assertNull(service.deliveryStatus("2024-12").count);
        var change = new StockDeliveryMonthController.Change("2024-12", 0);
        assertThrows(BusinessException.class, () -> service.changeDelivery(change, true));
        when(delivery.deliveryMonth(FIRST, true, true)).thenReturn(1);
        when(months.changeDelivery(eq(state), isNull(), any())).thenReturn(1);
        service.changeDelivery(change, true);
        assertEquals(FIRST, state.latest);
        assertEquals(FIRST, state.firstPeriod);
    }

    @Test
    void deliveryUsesSeparateSharedLockAndRejectsStaleOrOutOfOrderClosures() {
        permissions.setPermissionList(List.of("stock:deliveryMonth:query", "stock:deliveryMonth:close", "stock:deliveryMonth:reopen"));
        var state = new StockMonthDao.Delivery();
        state.version = 1;
        state.latest = state.firstPeriod = FIRST;
        when(months.delivery(anyBoolean())).thenReturn(state);
        var guard = new StockPeriodGuard(warehouses, months);
        assertThrows(BusinessException.class, () -> guard.requireDeliveryOpen(FIRST.plusDays(30)));
        guard.requireDeliveryOpen(FIRST.plusMonths(1));
        assertThrows(BusinessException.class, () -> service.changeDelivery(new StockDeliveryMonthController.Change("2025-01", 0), true));
        assertThrows(BusinessException.class, () -> service.changeDelivery(new StockDeliveryMonthController.Change("2025-02", 1), true));
        when(months.changeDelivery(eq(state), eq(FIRST), any())).thenReturn(1);
        service.changeDelivery(new StockDeliveryMonthController.Change("2024-12", 1), false);
        verify(delivery).deliveryMonth(FIRST, false, false);
        assertNull(state.latest);
        assertNull(state.firstPeriod);
    }

    @Test
    void bothMonthQueriesBindIndexedGetHeadersAndKeepLongWarehouseIds() {
        for (var query : List.of(new Query(), new MaterialQuery())) {
            // 与统一 axios 参数序列化保持一致，避免整仓参数成功而表头条件被绑定器静默忽略。
            var binder = new WebDataBinder(query);
            binder.bind(new MutablePropertyValues(Map.of("warehouseId", "9007199254740993701",
                    "month", "2025-01", "pageNum", "2", "pageSize", "20",
                    "headerFilters[0].field", "batch", "headerFilters[0].value", "004",
                    "headerFilters[1].field", "itemName", "headerFilters[1].value", "样品",
                    "headerSort.field", "closing", "headerSort.asc", "false")));
            assertFalse(binder.getBindingResult().hasErrors());
            assertEquals(9007199254740993701L, query.getWarehouseId());
            assertEquals(2L, query.getPageNum());
            assertEquals(20L, query.getPageSize());
            assertEquals("004", query.getHeaderFilters().getFirst().getValue());
            assertEquals("样品", query.getHeaderFilters().getLast().getValue());
            assertEquals("closing", query.getHeaderSort().getField());
            assertEquals(false, query.getHeaderSort().getAsc());
        }
    }

    @Test
    void finishedHeadersUsePeriodValuesAndBinLabelsBeforePagingAndExport() {
        var query = new Query(1L, "2025-01", 1, 1, null, null, null, null, false, null, null, null);
        when(months.batches(1L)).thenReturn(List.of(batch(101L, 7L), batch(102L, 7L), batch(103L, 7L)));
        var small = amounts("101");
        small.closing = new BigDecimal("2.00000001");
        var large = amounts("102");
        large.closing = new BigDecimal("10.10000000");
        when(reports.periods(anyCollection(), any(), any())).thenReturn(List.of(small, large, amounts("103")));
        when(sources.bins(anyList())).thenReturn(Map.of(101L, "东 A", 102L, "东 B", 103L, "西 A"));
        query.setHeaderFilters(List.of(filter("binName", "东"), filter("batch", "lot-10")));
        query.setHeaderSort(sort("closing", false));
        var page = service.page(query);
        assertEquals(2, page.total);
        assertEquals("102", page.list.getFirst().id);
        query.setPageNum(2L);
        assertEquals("101", service.page(query).list.getFirst().id);
        assertEquals(List.of("10.1", "2.00000001"), service.export(query).columns().stream()
                .filter(column -> column.title().equals("期末数量")).findFirst().orElseThrow().values());
        query.setHeaderFilters(List.of(filter("closing", "10.1")));
        query.setPageNum(1L);
        assertEquals(1, service.page(query).total);
    }

    @Test
    void materialHeadersCannotReadAnotherArchiveColorOrHiddenAmounts() {
        materialSetup();
        var query = new MaterialQuery(1L, "2025-01", 1, 1, null, null, null, null, false, false);
        when(reports.periods(anyCollection(), any(), any())).thenReturn(List.of(amounts("101"), amounts("102")));
        query.setHeaderSort(sort("color", false));
        assertEquals("101", service.materialPage(query).list.getFirst().id);
        query.setHeaderFilters(List.of(filter("color", "红")));
        var page = service.materialPage(query);
        assertEquals(1, page.total);
        assertEquals("面料", page.list.getFirst().category);
        assertEquals(1, service.materialExport(query).rows().size());
        for (var key : List.of("inbound", "skuId", "id", "brandName")) {
            query.setHeaderSort(sort(key, true));
            assertThrows(BusinessException.class, () -> service.materialPage(query));
            assertThrows(BusinessException.class, () -> service.materialExport(query));
        }
    }

    /** 分别填充面辅料同名列 -> 跨页核对各自来源 -> 按零值筛选及导出 -> 交叉条件不串档。 */
    @Test
    void materialMonthArchivesPreserveSourceAndFilterBeforePagination() {
        materialSetup();
        var field = "materialItem_ext_88";
        var other = "materialAccessory_ext_88";
        when(sources.archiveFields(eq(StockReportKind.report), isNull(), anySet(), eq(true)))
                .thenReturn(Map.of(field, StockReportServiceTest.archiveNumber(), other, StockReportServiceTest.archiveNumber()));
        doAnswer(call -> {
            Map<Product, Item> items = call.getArgument(0);
            items.get(new Product(17L, null)).extensions().put(field, "0");
            items.get(new Product(18L, null)).extensions().put(other, "8");
            return null;
        }).when(sources).fillArchives(anyMap(), anyMap());
        when(reports.periods(anyCollection(), any(), any())).thenReturn(List.of(amounts("101"), amounts("102")));
        var query = new MaterialQuery(1L, "2025-01", 1, 1, null, null, null, null, false, false);
        query.setHeaderSort(sort(field, false));
        var page = service.materialPage(query);
        assertEquals(2, page.total);
        assertEquals(Map.of(field, "0"), page.list.getFirst().extensions);
        // 另一页只显示归属辅料的同名列，不能混入首页面料的零值。
        query.setPageNum(2L);
        assertEquals(Map.of(other, "8"), service.materialPage(query).list.getFirst().extensions);
        // 回到第一页核对按全部可见批次筛选和导出。
        query.setPageNum(1L);
        query.setHeaderFilters(List.of(filter(field, "0")));
        assertEquals(1, service.materialPage(query).total);
        var sheet = service.materialExport(query);
        assertEquals(List.of("0"), sheet.columns().stream().filter(c -> "面料 · 等级".equals(c.title())).findFirst().orElseThrow().values());
        query.setHeaderFilters(List.of(filter(other, "8"), filter(field, "0")));
        assertEquals(0, service.materialPage(query).total);
    }

    @Test
    void headersRejectRevokedSourceAndDuplicateFieldsEvenForEmptyWarehouse() {
        when(months.batches(1L)).thenReturn(List.of());
        when(fields.canView("productItem", "colors")).thenReturn(false);
        var query = new Query(1L, "2025-01", 1, 1, null, null, null, null, false, null, null, null);
        query.setHeaderFilters(List.of(filter("color", "红")));
        assertThrows(BusinessException.class, () -> service.page(query));
        assertThrows(BusinessException.class, () -> service.export(query));
        query.setHeaderFilters(List.of(filter("batch", "LOT"), filter("batch", "1")));
        assertThrows(BusinessException.class, () -> service.page(query));
        query.setHeaderFilters(null);
        query.setHeaderSort(sort("skuId", true));
        assertThrows(BusinessException.class, () -> service.export(query));
    }

    /** 真实注册所有输出及导出字段 -> 检测遗漏和越权映射。 */
    @Test
    void registersReadOnlyFields() {
        // 当前页面、明细、导出需要能同时登记。
        var registry = new FieldAccess(StockMonthVO.class, StockMonthVO.Page.class, StockMonthExcelVO.class);
        assertTrue(registry.isRegistered(StockMonthExcelVO.class));
        for (var key : StockReportSources.SKU_KEYS) {
            assertFalse(registry.definition("stockMonth", key).editable());
        }
    }

    /** 延迟加载公用批次来源 -> 验证历史模式及仓库参数绑定 -> 检查两仓期间为当前读。 */
    @Test
    void mapperReusesHistoryAndBindsBothWarehouses() throws Exception {
        // 先装载月结，验证启动时不依赖 XML 的扫描顺序。
        var config = new Configuration();
        for (String name : List.of("stock/StockMonthDao.xml", "stock/StockLotDao.xml", "supply/SupplyDao.xml",
                "notice/NoticeClaimDao.xml")) {
            // 与服务启动使用同一份映射资源，不连接数据库。
            var path = "mapper/business/" + name;
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        // 反向流水批次不会因单据状态已回退而丢失。
        var lots = config.getMappedStatement(StockMonthDao.class.getName() + ".batches")
                .getBoundSql(Map.of("warehouseId", 1L));
        assertEquals(1, lots.getParameterMappings().size());
        assertTrue(lots.getSql().contains("src.style_id IS NOT NULL"));
        assertTrue(lots.getSql().contains("src.sku_id"));
        assertTrue(lots.getSql().contains("f.sku_id"));
        assertTrue(lots.getSql().contains("MIN(e.event_time)"));
        assertFalse(lots.getSql().contains("AND d.status='POSTED' AND d.deleted=0 AND l.deleted=0"));
        // 两侧仓库都进入锁定读。
        var lock = config.getMappedStatement(StockMonthDao.class.getName() + ".latest")
                .getBoundSql(Map.of("ids", List.of(2L, 3L)));
        assertEquals(2, lock.getParameterMappings().size());
        assertTrue(lock.getSql().contains("FOR SHARE"));
        assertTrue(lock.getSql().contains("stock_type = 'finished'"));
        var material = config.getMappedStatement(StockMonthDao.class.getName() + ".materialBatches")
                .getBoundSql(Map.of("warehouseId", 1L));
        assertTrue(material.getSql().contains("src.material_id IS NOT NULL AND src.style_id IS NULL"));
        assertTrue(material.getSql().contains("MIN(e.event_time)"));
        assertFalse(material.getSql().contains("AND d.status='POSTED' AND d.deleted=0 AND l.deleted=0"));
        var materialLock = config.getMappedStatement(StockMonthDao.class.getName() + ".latestMaterial")
                .getBoundSql(Map.of("ids", List.of(2L, 3L)));
        assertEquals(2, materialLock.getParameterMappings().size());
        assertTrue(materialLock.getSql().contains("stock_type = 'material'"));
        assertTrue(materialLock.getSql().contains("FOR SHARE"));
        var deficit = config.getMappedStatement(StockMonthDao.class.getName() + ".hasDeficit")
                .getBoundSql(Map.of("ids", List.of(), "end", FIRST.atStartOfDay()));
        assertTrue(deficit.getSql().contains("1 = 0"));
        var delivery = config.getMappedStatement(StockMonthDao.class.getName() + ".delivery");
        assertTrue(delivery.getBoundSql(Map.of("exclusive", true)).getSql().contains("FOR UPDATE"));
        assertTrue(delivery.getBoundSql(Map.of("exclusive", false)).getSql().contains("FOR SHARE"));
        assertFalse(delivery.getBoundSql(Collections.singletonMap("exclusive", null)).getSql().contains("FOR "));
        var revision = config.getMappedStatement(StockMonthDao.class.getName() + ".revise").getBoundSql(Map.of()).getSql();
        assertTrue(revision.contains("closed = 1 AND locked = ? AND version = ?"));
        assertTrue(revision.contains("version = version + 1"));
    }

    /** 按主键顺序共享锁两仓 -> 任一仓已结阻断边界内业务 -> 边界后允许。 */
    @Test
    void locksBothWarehousesBeforeCheckingPeriod() {
        var guard = new StockPeriodGuard(warehouses, months);
        // 故意以反序传入调出、调入仓。
        var ids = List.of(1L, 9L);
        when(warehouses.shareByIds(ids)).thenReturn(List.of(new BasicWarehouseEntity(), new BasicWarehouseEntity()));
        when(months.latest(ids)).thenReturn(FIRST);
        assertThrows(BusinessException.class, () -> guard.requireOpen(9L, 1L, FIRST.plusDays(30)));
        guard.requireOpen(9L, 1L, FIRST.plusMonths(1));
        // 锁后方可读取最新边界。
        var order = inOrder(warehouses, months);
        order.verify(warehouses).shareByIds(ids);
        order.verify(months).latest(ids);
    }

    /** 无状态试算 -> 按来源排除隐含款号 -> 仅授权批次按自然月重算并排除未来。 */
    @Test
    void trialExcludesMissingSourcesAndFutureBatches() {
        // 隐藏款号、尚未入库的批次不得参加当期聚合。
        var later = batch(102L, 7L);
        later.firstEvent = FIRST.plusMonths(2).atStartOfDay();
        when(months.batches(1L)).thenReturn(List.of(batch(101L, 7L), batch(103L, 8L), later));
        when(fields.canView("stockMonth", "outbound")).thenReturn(false);
        when(reports.periods(List.of(101L), FIRST.plusMonths(1).atStartOfDay(), FIRST.plusMonths(2).atStartOfDay()))
                .thenReturn(List.of(amounts("101")));
        var result = service.page(QUERY);
        assertEquals(1, result.total);
        assertFalse(result.closed);
        assertFalse(result.canOperate);
        assertEquals("2024-12", result.nextMonth);
        assertEquals(new BigDecimal("6.61111111"), result.list.getFirst().closing);
        assertNull(result.list.getFirst().outbound);
        // 可查部分款号不得整仓封账。
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2024-12", 0, false), true));
    }

    /** 库位标识与批次标识不同 -> 试算和导出都须按批次匹配核准库位。 */
    @Test
    void trialAndExportReadLocationByBatchKey() {
        // 模拟库位 300 的批次 101，来源校验完成后按批次返回名称。
        var located = batch(101L, 7L);
        located.binId = 300L;
        when(months.batches(1L)).thenReturn(List.of(located));
        when(sources.bins(anyList())).thenReturn(Map.of(101L, "A · 货架"));
        when(reports.periods(anyCollection(), any(), any())).thenReturn(List.of(amounts("101")));
        // 两个入口都应输出匹配的可读库位。
        assertEquals("A · 货架", service.page(QUERY).list.getFirst().binName);
        assertEquals(List.of("A · 货架"), service.export(QUERY).columns().stream()
                .filter(c -> c.title().equals("库位")).findFirst().orElseThrow().values());
    }

    /** 整页无库位 -> 不进入空键查找 -> 字段撤权后列表与导出一并移除库位。 */
    @Test
    void emptyLocationMapIsSafeWithAndWithoutPermission() {
        // 生产来源在没有任何库位时返回不接受空键的不可变空表。
        when(sources.bins(anyList())).thenReturn(Map.of());
        when(reports.periods(anyCollection(), any(), any())).thenReturn(List.of(amounts("101")));
        assertNull(service.page(QUERY).list.getFirst().binName);
        assertNull(service.export(QUERY).columns().stream().filter(c -> c.title().equals("库位"))
                .findFirst().orElseThrow().values().getFirst());
        // 缺少库位查看权限时，不能再加载来源也不能输出表头。
        when(fields.canView("stockMonth", "binName")).thenReturn(false);
        assertNull(service.page(QUERY).list.getFirst().binName);
        assertTrue(service.export(QUERY).columns().stream().noneMatch(c -> c.title().equals("库位")));
        verify(sources, times(2)).bins(anyList());
    }

    /** 同一查询只显示一行 -> 导出完整筛选范围 -> 过滤无权字段和导出动作。 */
    @Test
    void exportRespectsSourcesAndIgnoresPagination() {
        // 台账来源隐藏颜色，月结不得导出颜色表头。
        when(fields.canView("productItem", "colors")).thenReturn(false);
        when(months.batches(1L)).thenReturn(List.of(batch(101L, 7L), batch(100L, 7L)));
        when(reports.periods(anyCollection(), any(), any())).thenReturn(List.of(amounts("101"), amounts("100")));
        assertEquals(1, service.page(QUERY).list.size());
        var sheet = service.export(QUERY);
        assertEquals(2, sheet.rows().size());
        assertTrue(sheet.columns().stream().noneMatch(c -> c.title().equals("颜色")));
        assertThrows(BusinessException.class, () -> service.page(new Query(1L, "2025-01", 1, 10, null, "红", null, null, false, null, null, null)));
        // 仅有查询权时拒绝导出。
        permissions.setPermissionList(List.of("stock:month:query", "product:item:query"));
        assertThrows(BusinessException.class, () -> service.export(QUERY));
    }

    /** 仅授权批次计入试算。不可见品牌不可以通过整仓封账、关键字或直接导出旁路。 */
    @Test
    void trialAndClosingShareSkuScopeAndFilters() {
        var visible = batch(101L, 7L);
        visible.skuId = 9007199254740993L;
        var hidden = batch(102L, 7L);
        hidden.skuId = 302L;
        when(months.batches(1L)).thenReturn(List.of(visible, hidden, batch(103L, 7L)));
        when(sources.skus(anyList(), anyMap())).thenReturn(Map.of(visible.skuId,
                new StockSkuCatalog.Entry(visible.skuId, 7L, "春山", "A01", "短款", "红", "L")));
        when(reports.periods(eq(List.of(101L)), any(), any())).thenReturn(List.of(amounts("101")));
        var query = new Query(1L, "2025-01", 1, 20, "a01", null, null, null, false, "春山", "A0", "短");
        var page = service.page(query);
        assertEquals(1, page.total);
        assertFalse(page.canOperate);
        assertEquals("9007199254740993", page.list.getFirst().skuId);
        assertEquals("春山", page.list.getFirst().brandName);
        var sheet = service.export(query);
        assertEquals(1, sheet.rows().size());
        assertTrue(sheet.columns().stream().noneMatch(c -> c.title().equals("货品规格")));
        assertEquals(List.of("A01"), sheet.columns().stream().filter(c -> c.title().equals("子款号"))
                .findFirst().orElseThrow().values());
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2024-12", 0, false), true));
        verify(months, never()).insert(any(StockMonth.class));
    }

    /** 月结自身字段无权和台账字段无权均必须裁剪，独立筛选拒绝，关键字不命中。 */
    @Test
    void monthlySkuFieldsRespectOriginAndOwnPermissionSeparately() {
        var batch = batch(101L, 7L);
        batch.skuId = 301L;
        when(months.batches(1L)).thenReturn(List.of(batch));
        when(sources.skus(anyList(), anyMap())).thenReturn(Map.of(batch.skuId,
                new StockSkuCatalog.Entry(batch.skuId, 7L, "春山", "A01", "短款", "红", "L")));
        when(fields.canView("stockMonth", "subItemName")).thenReturn(false);
        var allowed = new HashSet<>(finished.columns);
        allowed.addAll(finished.eventFields);
        allowed.remove("brandName");
        when(sources.access(finished, false)).thenReturn(allowed);
        when(reports.periods(eq(List.of(101L)), any(), any())).thenReturn(List.of(amounts("101")));
        var row = service.page(QUERY).list.getFirst();
        assertNull(row.brandName);
        assertNull(row.subItemName);
        assertEquals("A01", row.subItemCode);
        assertTrue(service.export(QUERY).columns().stream().noneMatch(c -> Set.of("品牌", "子款名").contains(c.title())));
        var query = new Query(1L, "2025-01", 1, 20, "春山", null, null, null, false, null, null, null);
        assertEquals(0, service.page(query).total);
        var denied = new Query(1L, "2025-01", 1, 20, null, null, null, null, false, "春山", null, null);
        assertThrows(BusinessException.class, () -> service.export(denied));
    }

    /** 普通月结不得跳月 -> 显式补结顺序覆盖空月 -> 仅提交后逐月发布。 */
    @Test
    void catchUpIsExplicitAndAuditedOnlyAfterCommit() {
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2025-02", 0, false), true));
        service.change(new Change(1L, "2025-02", 0, true), true);
        var records = ArgumentCaptor.forClass(StockMonth.class);
        verify(months, times(3)).insert(records.capture());
        assertEquals(List.of(FIRST, FIRST.plusMonths(1), FIRST.plusMonths(2)),
                records.getAllValues().stream().map(StockMonth::getPeriodStart).toList());
        verifyNoInteractions(publisher);
        // 模拟最外层提交才出现三条业务变更。
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(publisher, times(3)).publish(any(DataChangeAuditEventCommand.class));
    }

    /** 过期版本、非最后月份和批量反结全部拒绝 -> 仅最后月份可单独反结。 */
    @Test
    void reopenMustBeLatestAndVersioned() {
        when(months.selectList(any())).thenReturn(List.of(closed(FIRST), closed(FIRST.plusMonths(1))));
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2025-01", 1, false), false));
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2024-12", 2, false), false));
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2025-01", 2, true), false));
        when(months.update(any(StockMonth.class), any())).thenReturn(1);
        service.change(new Change(1L, "2025-01", 2, false), false);
        verify(months).update(argThat((StockMonth state) -> !state.closed && state.version == 1), any());
    }

    /** 不可提前封账 -> 空仓无待结期间 -> 操作范围与查询权限独立。 */
    @Test
    void refusesCurrentMonthEmptyWarehouseAndMissingWarehouseGrant() {
        var today = YearMonth.from(DateUtil.today()).toString();
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, today, 0, false), true));
        when(months.batches(1L)).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2024-12", 0, false), true));
        when(scopes.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
        assertThrows(BusinessException.class, () -> service.change(new Change(1L, "2024-12", 0, false), true));
        verify(months, never()).insert(any(StockMonth.class));
    }

    /** 授予物料月结操作 -> 按次创建可填充的面辅料档案并限制辅料颜色 -> 返回两条同仓批次。 */
    private void materialSetup() {
        permissions.setPermissionList(List.of("stock:materialMonth:query", "stock:materialMonth:export",
                "stock:materialMonth:close", "stock:materialMonth:reopen", "material:item:query"));
        var visible = Set.of("warehouseName", "category", "itemCode", "itemName", "batch", "spec", "unit",
                "color", "opening", "closing");
        when(sources.materialMonthKeys(anyList())).thenReturn(visible);
        var restricted = new HashSet<>(visible);
        restricted.remove("color");
        // 与 StockReportSources.items 一致，每次查询为每个档案分配独立的可写映射供 fillArchives 填充。
        when(sources.items(eq(StockReportKind.report), anySet(), anySet())).thenAnswer(call -> Map.of(
                new Product(17L, null), new Item("面料", "M-1", "棉布", visible, new LinkedHashMap<>(), false),
                new Product(18L, null), new Item("辅料", "F-1", "纽扣", restricted, new LinkedHashMap<>(), true)));
        var fabric = batch(101L, 0L);
        fabric.styleId = null;
        fabric.materialId = 17L;
        fabric.spec = "150cm";
        var accessory = batch(102L, 0L);
        accessory.styleId = null;
        accessory.materialId = 18L;
        when(months.materialBatches(1L)).thenReturn(List.of(accessory, fabric));
    }

    /** 同仓物料和成品期间独立；调入仓已封账时不可继续。 */
    @Test
    void materialAndFinishedPeriodsAreIndependent() {
        var guard = new StockPeriodGuard(warehouses, months);
        var ids = List.of(1L, 9L);
        when(warehouses.shareByIds(ids)).thenReturn(List.of(new BasicWarehouseEntity(), new BasicWarehouseEntity()));
        when(months.latestMaterial(ids)).thenReturn(FIRST);
        assertThrows(BusinessException.class, () -> guard.requireMaterialOpen(9L, 1L, FIRST.plusDays(30)));
        guard.requireOpen(9L, 1L, FIRST);
        guard.requireMaterialOpen(9L, 1L, FIRST.plusMonths(1));
        var order = inOrder(warehouses, months);
        order.verify(warehouses).shareByIds(ids);
        order.verify(months).latestMaterial(ids);
    }

    /** 面料颜色和规格权限不能用于辅料，未授权维度不可由筛选及导出间接读取。 */
    @Test
    void materialRowsRespectPerArchiveVisibilityAndExport() {
        var q = new MaterialQuery(1L, "2025-01", 1, 20, null, null, "红", null, false, false);
        assertThrows(BusinessException.class, () -> service.materialPage(q));
        materialSetup();
        assertThrows(BusinessException.class, () -> service.page(QUERY));
        when(reports.periods(eq(List.of(101L)), any(), any())).thenReturn(List.of(amounts("101")));
        // 物料月结仓库权与库位权独立。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        var page = service.materialPage(q);
        assertEquals("1", page.list.getFirst().warehouseId);
        assertNull(page.list.getFirst().binId);
        assertEquals(1, page.total);
        assertEquals("棉布", page.list.getFirst().itemName);
        // 物料键来自真实批次和上游类型，不与当前批次编号 101 或分类名称混用。
        assertEquals(17L, page.list.getFirst().materialId);
        assertEquals(Boolean.FALSE, page.list.getFirst().accessoryFlag);
        var json = new ObjectMapper().valueToTree(page.list.getFirst());
        assertFalse(json.has("materialId"));
        assertFalse(json.has("accessoryFlag"));
        assertNull(page.list.getFirst().inbound);
        assertTrue(page.canOperate);
        assertEquals("2024-12", page.nextMonth);
        var sheet = service.materialExport(q);
        assertTrue(sheet.columns().stream().noneMatch(c -> c.title().equals("入库数量")));
        assertEquals(List.of("6.61111111"), sheet.columns().stream().filter(c -> c.title().equals("期末数量"))
                .findFirst().orElseThrow().values());
        permissions.setPermissionList(List.of("stock:materialMonth:query"));
        assertThrows(BusinessException.class, () -> service.materialExport(q));
        assertThrows(BusinessException.class, () -> service.changeMaterial(new Change(1L, "2024-12", 0, false), true));
    }

    /** 任一档案超出范围时只返回可见批次，但不能按部分商品办理整仓月结。 */
    @Test
    void partialMaterialAccessCannotCloseOrReadHiddenAmounts() {
        materialSetup();
        var fabric = batch(101L, 0L);
        fabric.styleId = null;
        fabric.materialId = 17L;
        var hidden = batch(105L, 0L);
        hidden.styleId = null;
        hidden.materialId = 23L;
        when(months.materialBatches(1L)).thenReturn(List.of(fabric, hidden));
        var negative = amounts("101");
        negative.opening = BigDecimal.ONE.negate();
        negative.closing = BigDecimal.ZERO;
        when(reports.periods(eq(List.of(101L)), any(), any())).thenReturn(List.of(negative));
        var abnormal = new MaterialQuery(1L, "2025-01", 1, 10, null, "面料", null, null, true, true);
        var result = service.materialPage(abnormal);
        assertFalse(result.canOperate);
        assertEquals(1, result.total);
        assertEquals(BigDecimal.ZERO, result.list.getFirst().closing);
        assertThrows(BusinessException.class, () -> service.changeMaterial(new Change(1L, "2024-12", 0, false), true));
        when(sources.materialMonthKeys(anyList())).thenReturn(Set.of("category", "closing"));
        assertThrows(BusinessException.class, () -> service.materialPage(abnormal));
        verify(months, never()).insert(any(StockMonth.class));
    }

    /** 中间月份负数拒绝补结，正常后按月创建独立状态；反结不得跨月或使用旧版本。 */
    @Test
    void materialCloseChecksIntermediateMonthsAndOnlyReopensLatest() {
        materialSetup();
        var ids = List.of(102L, 101L);
        var catchUp = new Change(1L, "2025-01", 0, true);
        when(months.hasDeficit(ids, FIRST.plusMonths(2).atStartOfDay())).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> service.changeMaterial(catchUp, true));
        verify(months, never()).insert(any(StockMonth.class));
        service.changeMaterial(catchUp, true);
        var records = ArgumentCaptor.forClass(StockMonth.class);
        verify(months, times(2)).insert(records.capture());
        assertTrue(records.getAllValues().stream().allMatch(row -> "material".equals(row.stockType)));
        verify(months, never()).batches(anyLong());
        when(months.selectList(any())).thenReturn(List.of(closed(FIRST), closed(FIRST.plusMonths(1))));
        assertThrows(BusinessException.class, () -> service.changeMaterial(new Change(1L, "2024-12", 2, false), false));
        assertThrows(BusinessException.class, () -> service.changeMaterial(new Change(1L, "2025-01", 1, false), false));
        when(months.update(any(StockMonth.class), any())).thenReturn(1);
        service.changeMaterial(new Change(1L, "2025-01", 2, false), false);
        verify(months).update(argThat((StockMonth state) -> !state.closed && "material".equals(state.stockType)), any());
        verifyNoInteractions(publisher);
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(publisher, times(3)).publish(any(DataChangeAuditEventCommand.class));
    }

    /** 真实注册字段，复核仓库、物料档案、入库数量和来源字段撤权。 */
    @Test
    void materialFieldsRequireSourceAndReadonlyRegistry() {
        var registry = new FieldAccess(StockMaterialMonthVO.class, StockMaterialMonthVO.Page.class, StockMaterialMonthExcelVO.class);
        assertTrue(registry.isRegistered(StockMaterialMonthExcelVO.class));
        assertFalse(registry.definition("stockMaterialMonth", "closing").editable());
        materialSetup();
        var supply = mock(SupplyService.class);
        var real = new StockReportSources(fields, scopes, null, warehouses, null, null, null, null, reports, supply, null);
        var keys = List.of("warehouseName", "category", "closing", "spec", "binName");
        assertThrows(BusinessException.class, () -> real.materialMonthKeys(keys));
        when(supply.canReadLots()).thenReturn(true);
        when(fields.canView("materialItem", "specifications")).thenReturn(false);
        assertEquals(Set.of("warehouseName", "category", "closing"), real.materialMonthKeys(keys));
        when(fields.canView("supplyInbound", "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> real.materialMonthKeys(keys));
    }
}
