package com.diluxue.diplus.boot.module.business.track.service;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.verify;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.business.track.domain.dto.query.OrderTrackQueryDTO;
import com.diluxue.diplus.boot.module.business.track.domain.dto.OrderTrackNoteDTO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackExcelVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackMaterialVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
    private final OrderTrackService service = new OrderTrackService(null, null, null, null, fields, null, null, null, null, null, null, null);

    /** 移除授权来源 -> 避免线程复用干扰其他测试。 */
    @AfterEach
    void clear() {
        RequestUtil.setPermissionSource(null);
    }

    /** 复核原行顺序和日期 -> 模拟外协撤权及原行缺失 -> 必须拒绝返回部分信息。 */
    @Test
    void selfReceiptsRequireTheWholeAuthorizedOrderAndSortByBusinessDate() {
        // 同款配码按原键区分。历史空日期在有日期的入库单之后。
        var summary = new OrderTrackVO();
        summary.setId(10L);
        summary.setOrderId(10L);
        assertNull(summary.getSelfReceipts());
        // 分批原行均来自同一配码。
        var source = line(20, "8");
        source.setId(20L);
        source.setOrderId(10L);
        source.setCanOperate(true);
        source.setReportedQty("8");
        source.setStockInQty("8");
        source.setOutsourcedQty("0");
        summary.setLines(List.of(source));
        // 两次不同业务日入库与一张旧直接报工。
        var day = LocalDate.of(2026, 12, 31);
        var old = new OrderTrackVO.SelfReceipt("70", "20", null, "SELF-1", 1, "PG-1", null, null, "1");
        var second = new OrderTrackVO.SelfReceipt("72", "20", day, "SELF-2", 2, "PG-2", "MPS-2", 3, "2");
        var first = new OrderTrackVO.SelfReceipt("71", "20", day, "SELF-2", 1, "PG-2", "MPS-2", 3, "4");
        var prior = new OrderTrackVO.SelfReceipt("73", "20", day.minusDays(1), "SELF-3", 1, "PG-2", "MPS-2", 3, "1");
        var rows = new ArrayList<>(List.of(old, second, prior, first));
        OrderTrackService.attachReceipts(10L, summary, rows);
        assertEquals(List.of(first, second, prior, old), summary.getSelfReceipts());
        // 未授权的来源不通过空集合掩盖。
        summary.setSelfReceipts(null);
        source.setOutsourcedQty(null);
        assertThrows(BusinessException.class, () -> OrderTrackService.attachReceipts(10L, summary, new ArrayList<>()));
        source.setOutsourcedQty("0");
        source.setCanOperate(false);
        assertThrows(BusinessException.class, () -> OrderTrackService.attachReceipts(10L, summary, rows));
        source.setCanOperate(true);
        source.setId(21L);
        assertThrows(BusinessException.class, () -> OrderTrackService.attachReceipts(10L, summary, rows));
        source.setId(20L);
        assertThrows(BusinessException.class, () -> OrderTrackService.attachReceipts(11L, summary, rows));
        summary.setLines(List.of(source, source));
        assertThrows(BusinessException.class, () -> OrderTrackService.attachReceipts(10L, summary, rows));
        assertNull(summary.getSelfReceipts());
        // 真正无已过账整件入库时，完整的可见订单才返回空数组。
        summary.setLines(List.of(source));
        OrderTrackService.attachReceipts(10L, summary, new ArrayList<>());
        assertEquals(List.of(), summary.getSelfReceipts());
    }

    /** 只在明确的原行视图开放规格相关列，切页、撤权和关键词必须同步收口。 */
    @Test
    void skuModeRequiresRealLineAndSourceRightsAtEachRequest() {
        grant();
        var source = mock(OrderReferences.class);
        var tracking = new OrderTrackService(null, null, source, null, fields, null, null, null, null, null, null, null);
        var query = new OrderTrackQueryDTO();
        query.setSkuDetail(true);
        assertThrows(BusinessException.class, () -> tracking.visible(query));
        query.setSplit(true);
        assertThrows(BusinessException.class, () -> tracking.visible(query));
        when(source.canReadOrderSku()).thenReturn(true);
        query.setByFactory(true);
        assertThrows(BusinessException.class, () -> tracking.visible(query));
        query.setByFactory(false);
        var access = tracking.visible(query);
        assertTrue(access.containsAll(List.of("skuBarcode", "colorCode", "lineDueDate", "price", "cycleDays")));
        var row = line(2, "1");
        String barcode = "0".repeat(148) + "15";
        row.setSkuBarcode(barcode);
        query.setKeyword(barcode);
        assertTrue(tracking.visible(query).contains("skuBarcode"));
        assertTrue(OrderTrackService.keyword(query, row, access));
        assertTrue(OrderTrackService.matches(query, row, access));
        assertFalse(OrderTrackService.matches(query, line(3, "0"), access));
        assertFalse(access.contains("salesSkuBarcode"));
        row.setSalesSkuBarcode("SALE-001");
        query.setKeyword("SALE-001");
        assertFalse(OrderTrackService.keyword(query, row, access));
        when(source.canReadSalesSku()).thenReturn(true);
        assertTrue(OrderTrackService.keyword(query, row, tracking.visible(query)));
        when(source.canReadSalesSku()).thenReturn(false);
        assertFalse(OrderTrackService.keyword(query, row, tracking.visible(query)));
        query.setKeyword(barcode);
        when(fields.canView("productionOrderLine", "price")).thenReturn(false);
        assertFalse(tracking.visible(query).contains("price"));
        when(source.canReadOrderSku()).thenReturn(false);
        assertThrows(BusinessException.class, () -> tracking.visible(query));
        query.setSkuDetail(false);
        assertThrows(BusinessException.class, () -> tracking.visible(query));
        query.setKeyword("000015");
        var normal = tracking.visible(query);
        assertFalse(normal.contains("skuBarcode"));
        assertFalse(OrderTrackService.keyword(query, row, normal));
        assertFalse(OrderTrackService.matches(query, row, normal));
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

    /** 备注新增 -> 锁定写入范围内的原生产单 -> 查不到时拒绝写入。 */
    @Test
    void saveNoteLocksProductionWithinOwnerScope() {
        // 本人可操作跟踪备注，但不应因该权限看到其他人的生产单。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "track-note"), TradeOrderEntity.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(OrderKind.PRODUCTION_ORDER.scope))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of()));
        var orders = mock(TradeOrderDao.class);
        var tracking = new OrderTrackService(orders, null, null, new DataScopeOperations(resolver), fields,
                null, null, null, null, null, null, null);
        var grants = new UserPermission();
        grants.setPermissionList(List.of("order:track:noteAdd", "order:track:query", "order:productionorder:query"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 原单不可见，必须在真实的受控查锁之后拒绝。
        var request = new OrderTrackNoteDTO();
        request.setVersion(0);
        request.setOrderId(9L);
        assertThrows(BusinessException.class, () -> tracking.saveNote(request));
        verify(orders).selectOne(argThat(q -> q.getCustomSqlSegment().contains("create_by")
                && q.getCustomSqlSegment().endsWith("FOR UPDATE")));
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

    /** 不能仅凭生产进度权限探测派工、裁剪工票或生产订单是否存在。 */
    @Test
    void dispatchRequiresTicketAndCuttingPermissions() {
        grant();
        assertThrows(BusinessException.class, () -> service.ticketIds(9L));
        var grants = new UserPermission();
        grants.setPermissionList(List.of("order:track:query", "order:productionorder:query", "dispatch:job:query", "cutting:plan:query"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView("cuttingPlan", "ticketStatus")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.ticketIds(9L));
        when(fields.canView("cuttingPlan", "ticketStatus")).thenReturn(true);
        when(fields.canView("dispatchJob", "ticketId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.ticketIds(9L));
    }

    /** 汇总没有稳定配码，禁止查询独立备注；动态列与备注只接受一种排序。 */
    @Test
    void noteRequiresSplitAndOwnOperation() {
        grant();
        var query = new OrderTrackQueryDTO();
        query.setNoteFilter("{\"ext_sample\":[\"红\"]}");
        assertThrows(BusinessException.class, () -> service.visible(query));
        query.setSplit(true);
        assertTrue(service.visible(query).contains("lines"));
        query.setNoteSort("ext_sample");
        query.setNoteAsc(true);
        query.setSourceSort("ext_sample");
        query.setSourceAsc(true);
        assertThrows(BusinessException.class, () -> service.visible(query));
        var input = new OrderTrackNoteDTO();
        input.setVersion(0);
        assertThrows(BusinessException.class, () -> service.saveNote(input));
        input.setVersion(2);
        assertThrows(BusinessException.class, () -> service.saveNote(input));
    }

    /** 逐单欠量先封底，其他订单超产不能抵扣；无权的量不以零代替。 */
    @Test
    void factoryKeepsShortageAndHidesPartialValues() {
        var excess = line(10, "8");
        var shortfall = line(11, "1");
        excess.setFactoryName("甲厂");
        excess.setIssuedQty("9");
        service.project(excess, ACCESS, TODAY);
        service.project(shortfall, ACCESS, TODAY);
        var row = OrderTrackService.factory(51L, List.of(excess, shortfall), Set.of("K01"));
        assertEquals(51L, row.getId());
        assertNull(row.getOrderId());
        assertEquals(2, row.getOrderCount());
        assertEquals(1, row.getItemCount());
        assertEquals("4", row.getPendingQty());
        assertEquals("60", row.getCompletionRate());
        assertNull(row.getIssuedQty());
        assertEquals("甲厂", OrderTrackExcelVO.from(row).getFactoryName());
    }

    /** 选定节点 -> 对照实际完成日和节点计划日 -> 来源权限撤销后不得继续试探。 */
    @Test
    void milestoneFilterUsesTheRequestedNodeAndItsOwnDeadline() {
        // 仅用已有的报表和来源查询权限。
        grant();
        // 故意与节点交期相反，防止复用订单的逾期标识。
        var row = line(3, "0");
        row.setOverdue(false);
        // 快照日期判定与查询使用同一业务日。
        var node = new ProductionMilestoneEntity();
        node.setNodeName("裁剪");
        node.setPlannedDate(TODAY.minusDays(1));
        // 选定的节点与其他节点不可相互替代，无节点也不能命中。
        var query = new OrderTrackQueryDTO();
        query.setMilestoneName(" 缝制 ");
        query.setMilestoneLate(true);
        assertFalse(OrderTrackService.matches(query, row));
        // 裁剪未完成，但不是缝制，需同时命中名称与状态。
        OrderTrackService.milestone(row, node, service.visible(query), TODAY);
        assertFalse(OrderTrackService.matches(query, row));
        query.setMilestoneName(" 裁剪 ");
        assertTrue(OrderTrackService.matches(query, row));
        // 昨日应完成而今天才完成，不再列入逾期未完。
        node.setActualDate(TODAY);
        OrderTrackService.milestone(row, node, service.visible(query), TODAY);
        assertFalse(OrderTrackService.matches(query, row));
        query.setMilestoneLate(false);
        assertTrue(OrderTrackService.matches(query, row));
        // 删除计划日后仍在办理的节点不认定为按期。
        node.setActualDate(null);
        node.setPlannedDate(null);
        OrderTrackService.milestone(row, node, service.visible(query), TODAY);
        assertFalse(OrderTrackService.matches(query, row));
        // 有权查看名称不代表可以依靠筛选推断计划日期。
        when(fields.canView("productionOrderMilestone", "plannedDate")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.visible(query));
        query.setMilestoneLate(null);
        assertTrue(service.visible(query).contains("nodeName"));
        // 名称查找还会暴露节点完成情况，因此完成日期不可见时拒绝。
        when(fields.canView("productionOrderMilestone", "actualDate")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.visible(query));
    }

    /** 核验节点日期边界、备注裁剪和外部档案权限。 */
    @Test
    void nodeDatesAndFactoryPermissionsAreIndependent() {
        grant();
        var query = new OrderTrackQueryDTO();
        var node = new ProductionMilestoneEntity();
        node.setNodeName("裁剪");
        node.setRemark("核对配码");
        node.setPlannedDate(TODAY);
        var row = line(2, "0");
        when(fields.canView("productionOrderMilestone", "remark")).thenReturn(false);
        OrderTrackService.milestone(row, node, service.visible(query), TODAY);
        assertEquals("待完成", row.getNodeState());
        assertNull(row.getNodeRemark());
        node.setActualDate(TODAY.plusDays(1));
        OrderTrackService.milestone(row, node, service.visible(query), TODAY.plusDays(2));
        assertEquals("逾期完成", row.getNodeState());
        assertEquals("2026-12-29", OrderTrackExcelVO.from(row).getActualDate());
        when(fields.canView("productionOrderMilestone", "actualDate")).thenReturn(false);
        assertFalse(service.visible(query).contains("nodeName"));
        query.setByFactory(true);
        assertThrows(BusinessException.class, () -> service.visible(query));
        query.setByFactory(false);
        query.setFactoryId(51L);
        assertThrows(BusinessException.class, () -> service.visible(query));
        // 工厂与订单授权不能替代派工或裁剪查看权。
        assertThrows(BusinessException.class, () -> service.ticketIds(1L));
    }

    /** 动态来源数字用精确十进制，空值置后，伪造列及未选方向不能回退到默认排序。 */
    @Test
    void sourceSortRequiresPublishedColumnAndPreservesPrecision() {
        var amount = new PageDesignService.Field("sample", "倍数", PageDesignService.Kind.NUMBER, null, "",
                true, true, true, false, true);
        var visible = new PageDesignService.Visible(amount, false, false, List.of());
        var schema = new PageDesignService.Schema(1, List.of(visible), List.of(), null);
        var tiny = line(2, null);
        var large = line(3, null);
        var missing = line(4, null);
        tiny.setExtensions(Map.of("sample", List.of("9007199254740992.0000001")));
        large.setExtensions(Map.of("sample", List.of("9007199254740992.0000002")));
        var rows = new ArrayList<>(List.of(missing, large, tiny));
        PageWorkbook.sortRows(rows, schema, "sample", true, OrderTrackVO::getExtensions);
        assertEquals(List.of(tiny, large, missing), rows);
        PageWorkbook.sortRows(rows, schema, "sample", false, OrderTrackVO::getExtensions);
        assertEquals(List.of(large, tiny, missing), rows);
        assertThrows(BusinessException.class, () -> PageWorkbook.sortRows(rows, schema, "sample", null, OrderTrackVO::getExtensions));
        assertThrows(BusinessException.class, () -> PageWorkbook.sortRows(rows, schema, "sample.id", true, OrderTrackVO::getExtensions));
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
