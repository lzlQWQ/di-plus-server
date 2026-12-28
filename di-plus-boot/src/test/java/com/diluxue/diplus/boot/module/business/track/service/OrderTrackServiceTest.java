package com.diluxue.diplus.boot.module.business.track.service;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.track.domain.dto.query.OrderTrackQueryDTO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackExcelVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackMaterialVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 进度汇总、授权、筛选及导出必须使用同一份可见数据。
 * @author DiPlus
 * @since 2026/12/28
 */
class OrderTrackServiceTest {
    /** 固定业务日期，避免跨时区导致逾期断言不稳定。 */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);
    /** 对数量计算开放完整报表字段。 */
    private static final Set<String> ACCESS = Set.of("lines", "quantity", "stockInQty", "issuedQty", "outsourcedQty",
            "reportedQty", "completed", "overdue", "pendingQty", "completionRate", "materials", "materialCount",
            "readyCount", "ready", "dueDate");
    /** 独立模拟来源和报表两层授权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 本组仅走纯计算与拒绝路径，不访问数据库。 */
    private final OrderTrackService service = new OrderTrackService(null, null, null, null, fields, null, null, null);

    /** 移除授权来源 -> 避免线程复用干扰其他测试。 */
    @AfterEach
    void clear() {
        RequestUtil.setPermissionSource(null);
    }

    /** 使用同一来源生产单 -> 初始化单行交期与订单量，模拟已裁剪的源数据。 */
    private static OrderTrackVO line(long id, String stock) {
        // 同单两种 PO 可复用同一款号，不能把数量去重。
        var row = new OrderTrackVO();
        row.setId(id);
        row.setOrderId(1L);
        row.setItemCode("KH-01");
        row.setQuantity("5");
        row.setStockInQty(stock);
        row.setDueDate(TODAY.minusDays(1));
        return row;
    }

    /** 创建仅报表与来源查询的普通用户 -> 针对各场景单独收紧字段。 */
    private void grant() {
        // 不赋予导出和写入权。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("order:track:query", "order:productionorder:query"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
    }

    @Test
    void tinyGapDoesNotRoundToFinishedAndDueTodayIsNotLate() {
        var row = line(2, "4.99999999");
        service.project(row, ACCESS, TODAY);
        assertEquals("0.00000001", row.getPendingQty());
        assertEquals("99.99", row.getCompletionRate());
        assertFalse(row.getCompleted());
        assertTrue(row.getOverdue());
        row.setDueDate(TODAY);
        service.project(row, ACCESS, TODAY);
        assertFalse(row.getOverdue());
    }

    @Test
    void missingSourceHidesRollupButKeepsAuthorizedIndependentMetrics() {
        var first = line(2, "3");
        var second = line(3, null);
        first.setReportedQty("2.00000001");
        second.setReportedQty("0.00000011");
        first.setPo("淘宝");
        second.setPo("海外");
        var header = new TradeOrderEntity();
        header.setId(1L);
        var total = OrderTrackService.summary(header, List.of(first, second), ACCESS);
        service.project(total, ACCESS, TODAY);
        assertEquals("2.00000012", total.getReportedQty());
        assertNull(total.getStockInQty());
        assertNull(total.getPendingQty());
        assertNull(total.getOverdue());
        assertEquals("淘宝、海外", total.getPo());
        assertEquals("KH-01", total.getItemCode());
        assertEquals("10", total.getQuantity());
    }

    @Test
    void hiddenMaterialQuantityCannotBeInferredFromReadinessOrShortage() {
        grant();
        when(fields.canView("orderTrackMaterial", "suppliedQty")).thenReturn(false);
        var demand = new OrderTrackMaterialVO();
        demand.setPlannedQty("4");
        demand.setSuppliedQty("3");
        demand.setShortageQty("1");
        demand.setReady(false);
        var row = line(2, "2");
        row.setMaterials(List.of(demand));
        var query = new OrderTrackQueryDTO();
        service.project(row, service.visible(query), TODAY);
        assertEquals(2L, demand.getProductionLineId());
        assertNull(demand.getSuppliedQty());
        assertNull(demand.getShortageQty());
        assertNull(demand.getReady());
        assertNull(row.getReadyCount());
        assertNull(row.getReady());
        query.setReady(false);
        assertThrows(BusinessException.class, () -> service.visible(query));
    }

    @Test
    void reportFieldGrantDoesNotOverrideSourceOrAllowExport() {
        grant();
        var query = new OrderTrackQueryDTO();
        when(fields.canView("productionOrderLine", "sizeName")).thenReturn(false);
        when(fields.canView("productionOrderLine", "quantity")).thenReturn(false);
        var access = service.visible(query);
        assertFalse(access.contains("size"));
        assertFalse(access.contains("quantity"));
        assertFalse(access.contains("completed"));
        assertFalse(access.contains("overdue"));
        assertThrows(BusinessException.class, () -> service.export(query));
        query.setCompleted(true);
        assertThrows(BusinessException.class, () -> service.visible(query));
    }

    @Test
    void splitAndDateRequireSourceFieldsAndGrantChangesApplyImmediately() {
        grant();
        var query = new OrderTrackQueryDTO();
        query.setSplit(true);
        when(fields.canView("orderTrack", "lines")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.visible(query));
        query.setSplit(false);
        when(fields.canView("productionOrder", "deliveryDate")).thenReturn(false);
        query.setDateStart(TODAY);
        assertThrows(BusinessException.class, () -> service.visible(query));
        RequestUtil.setPermissionSource(null);
        assertThrows(BusinessException.class, () -> service.visible(new OrderTrackQueryDTO()));
    }

    @Test
    void filterAndExcelDistinguishUnknownFromNotReadyAndNotComplete() {
        grant();
        var query = new OrderTrackQueryDTO();
        var row = line(2, null);
        row.setMaterials(List.of());
        row.setStatus("FINANCED");
        service.project(row, ACCESS, TODAY);
        assertEquals(0, row.getMaterialCount());
        assertNull(row.getReady());
        query.setReady(false);
        assertFalse(OrderTrackService.matches(query, row));
        query.setReady(null);
        query.setCompleted(false);
        assertFalse(OrderTrackService.matches(query, row));
        var export = OrderTrackExcelVO.from(row);
        assertEquals("已财审", export.getStatus());
        assertNull(export.getStockInQty());
        assertNull(export.getCompleted());
        assertNull(export.getReady());
    }

    @Test
    void keywordPrecheckOnlyUsesAuthorizedOrderFieldsBeforeLoadingMaterials() {
        var query = new OrderTrackQueryDTO();
        var row = line(2, "3");
        row.setPo("海外");
        query.setKeyword("海外");
        assertTrue(OrderTrackService.keyword(query, row, ACCESS));
        assertFalse(OrderTrackService.keyword(query, row, Set.of("hidePo")));
        query.setKeyword("KH-01");
        assertFalse(OrderTrackService.keyword(query, row, Set.of("hideItems")));
        query.setKeyword("未命中的订单");
        assertFalse(OrderTrackService.keyword(query, row, ACCESS));
    }

    @Test
    void reportExportDoesNotGrantAccessToExportProductionOrderColumns() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("order:track:query", "order:track:export", "order:productionorder:query"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.export(new OrderTrackQueryDTO()));
    }

    @Test
    void keywordUsesVisibleSnapshotAndNumericSortKeepsMissingValuesLast() {
        var query = new OrderTrackQueryDTO();
        var first = line(2, "10");
        var second = line(3, "2");
        var missing = line(4, null);
        first.setExternalNo("DEMO-T");
        query.setKeyword("demo-T");
        assertTrue(OrderTrackService.matches(query, first));
        assertFalse(OrderTrackService.matches(query, second));
        var sort = new PageParam.HeaderSort();
        sort.setField("stockInQty");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        var rows = new ArrayList<>(List.of(missing, first, second));
        OrderTrackService.sort(query, rows);
        assertEquals(List.of(second, first, missing), rows);
        sort.setAsc(false);
        OrderTrackService.sort(query, rows);
        assertEquals(List.of(first, second, missing), rows);
    }
}
