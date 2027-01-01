package com.diluxue.diplus.boot.module.business.progress.service;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.domain.entity.DemandShares;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.PurchaseProgressUpdateDTO.Row;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.query.PurchaseProgressQueryDTO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressExcelVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseTraceVO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.progress.service.PurchaseProgressService.*;
import static com.diluxue.diplus.boot.module.business.progress.service.PurchaseProgressService.Action.*;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 覆盖仓储执行、来源权限、进度与复核并发。
 * @author DiPlus
 * @since 2026/12/29
 */
class PurchaseProgressTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);
    private static final LocalDateTime NOW = TODAY.atStartOfDay();
    private static final Set<String> KEYS = Set.of("quantity", "receivedQty", "transitQty",
            "qualifiedQty", "stockInQty", "returnedQty", "rejectedReturnQty");

    /** 同一经办人只收一次站内提醒，接收者失效时整批拒绝，消息服务不实际投递。 */
    @Test
    void remindersKeepOwnerDeduplicationAndDoNotCarryAnOrder() {
        // 采购主单、人员和消息都用内存对象。
        var users = mock(UserDao.class);
        var messages = mock(BusinessMessageService.class);
        var service = new PurchaseProgressService(null, null, null, null, users, null, null,
                null, null, null, null, messages, null);
        var orders = List.of(new TradeOrderEntity(), new TradeOrderEntity(), new TradeOrderEntity());
        orders.get(0).setOwnerId(4L);
        orders.get(1).setOwnerId(4L);
        orders.get(2).setOwnerId(5L);
        // 两名经办人均有效才允许向模拟服务交付一批。
        when(users.selectCount(any())).thenReturn(2L, 1L);
        ReflectionTestUtils.invokeMethod(service, "notifyOwners", orders);
        ArgumentCaptor<List<BusinessMessageSendDTO>> batch = ArgumentCaptor.captor();
        verify(messages).sendMessage(batch.capture());
        // 同一批可包含多张采购单，消息不能携带其中一张的主键。
        var sent = batch.getValue();
        assertEquals(2, sent.size());
        assertEquals(Set.of(4L, 5L), sent.stream().map(BusinessMessageSendDTO::getReceiverUserId).collect(Collectors.toSet()));
        assertTrue(sent.stream().allMatch(item -> item.getDataId() == null
                && BusinessMessageChannelEnum.MAIL.getValue().equals(item.getMessageChannel())
                && BusinessMessageBusinessTypeEnum.PURCHASE_REMINDER.getValue().equals(item.getBusinessType())));
        // 一名经办人失效不能改发剩余人，不能产生第二批。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "notifyOwners", orders));
        verifyNoMoreInteractions(messages);
    }

    /** 筛选依据是当前快照中的可见时间。先查范围，再按最新催复排序，撤销的历史不匹配。 */
    @Test
    void reminderFilterAndHeaderSortMatchTheCurrentSnapshot() {
        // 不带条件仍可查无催复时间的采购行。
        var query = new PurchaseProgressQueryDTO();
        var first = new PurchaseProgressVO();
        var second = new PurchaseProgressVO();
        assertTrue(ProgressFilters.matches(query, first));
        query.setReminded(true);
        assertFalse(ProgressFilters.matches(query, first));
        first.setReplyRemindedAt(NOW);
        second.setReplyRemindedAt(NOW.plusHours(1));
        assertTrue(ProgressFilters.matches(query, first));
        // 表头按催复时间倒序，缺时间不会排到最新记录前。
        var sort = new PageParam.HeaderSort();
        sort.setField("replyRemindedAt");
        sort.setAsc(false);
        query.setHeaderSort(sort);
        var rows = new ArrayList<>(List.of(first, second));
        ProgressFilters.sort(query, rows);
        assertSame(second, rows.getFirst());
        // 撤销登记后最新时间清空，未催复筛选才命中。
        first.setReplyRemindedAt(null);
        assertFalse(ProgressFilters.matches(query, first));
        query.setReminded(false);
        assertTrue(ProgressFilters.matches(query, first));
        assertFalse(ProgressFilters.matches(query, second));
    }

    /** 八个既有表头须按字段逐一校验，撤权后不能借排序或布尔筛选推断被遮蔽的催复时间。 */
    @Test
    void reminderTimeFilteringNeverBypassesFieldAccess() {
        // 用当前授权上下文校验准入声明和服务层，调用链在查库前被拒。
        var rights = mock(FieldAccess.class);
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        var sources = mock(ProgressSources.class);
        var service = new PurchaseProgressService(null, null, null, null, null, rights, null,
                null, sources, null, null, null, null);
        var query = new PurchaseProgressQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        var sort = new PageParam.HeaderSort();
        sort.setAsc(false);
        query.setHeaderSort(sort);
        try (var current = mockStatic(FieldAccess.class); var request = mockStatic(RequestUtil.class)) {
            // 查询与导出均可进入字段校验，权限只在本测试线程生效。
            current.when(FieldAccess::current).thenReturn(rights);
            request.when(RequestUtil::getRequestUser).thenReturn(actor);
            for (String field : List.of("replyOverDays", "replyPoints", "replyReason", "replyRegisteredAt",
                    "replyRemindedAt", "lineClosedAt", "lineClosedBy", "lineCloseReason")) {
                // 只开启当前列，撤权后相同表头必须被拒。
                sort.setField(field);
                when(rights.canView("purchaseProgress", field)).thenReturn(true);
                assertDoesNotThrow(() -> PageUtil.validateHeaders(query));
                when(rights.canView("purchaseProgress", field)).thenReturn(false);
                assertThrows(BusinessException.class, () -> PageUtil.validateHeaders(query));
            }
            // 不提交表头也不能借查询总数看到有无催复，包含显式 false。
            query.setHeaderSort(null);
            for (boolean reminded : List.of(true, false)) {
                query.setReminded(reminded);
                assertThrows(BusinessException.class, () -> service.queryPage(query));
                assertThrows(BusinessException.class, () -> service.export(query));
            }
        }
    }

    /** 登记 -> 催复 -> 复核 -> 撤复核 -> 撤登记。每步均须使用当前进度版本。 */
    @Test
    void replySnapshotAndCancel() {
        var row = new Row();
        row.setId(4L);
        row.setRevision(0);
        row.setReplyPoints(BigDecimal.ZERO);
        row.setReplyReason(" 供应商未确认交期 ");
        var registered = next(REPLY, row, null, 3L, 1L, NOW);
        assertEquals(2, registered.getReplyOverDays());
        assertEquals(BigDecimal.ZERO, registered.getReplyPoints());
        assertEquals("供应商未确认交期", registered.getReplyReason());
        row.setRevision(1);
        assertThrows(BusinessException.class, () -> next(REPLY, row, registered, 3L, 1L, NOW));
        row.setReplyPoints(null);
        row.setReplyReason(null);
        var reminded = next(REMIND, row, registered, 3L, 1L, NOW.plusMinutes(1));
        assertNull(registered.getReplyRemindedAt());
        assertEquals(NOW.plusMinutes(1), reminded.getReplyRemindedAt());
        assertThrows(BusinessException.class, () -> next(REMIND, row, reminded, 3L, 1L, NOW));
        row.setRevision(2);
        var reviewed = next(REVIEW, row, reminded, 3L, 1L, NOW);
        row.setRevision(3);
        assertThrows(BusinessException.class, () -> next(CANCEL_REPLY, row, reviewed, 3L, 1L, NOW));
        var reset = next(UNREVIEW, row, reviewed, 3L, 1L, NOW);
        assertEquals(NOW, reset.getReplyRegisteredAt());
        row.setRevision(4);
        var revoked = next(CANCEL_REPLY, row, reset, 3L, 1L, NOW);
        assertNull(revoked.getReplyRegisteredAt());
        assertNull(revoked.getReplyRemindedAt());
        assertNull(revoked.getReplyPoints());
        row.setRevision(5);
        assertThrows(BusinessException.class, () -> next(REMIND, row, revoked, 3L, 1L, NOW));
    }

    /** 不能通过修改备注夹带扣分，也不能通过撤销覆盖不可编辑的扣分。 */
    @Test
    void replyRequiresFieldRights() {
        var input = new Row();
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        input.setReplyPoints(BigDecimal.ZERO);
        validateFields(REPLY, input, fields);
        assertThrows(BusinessException.class, () -> validateFields(NOTE, input, fields));
        assertThrows(BusinessException.class, () -> validateFields(REMIND, input, fields));
        input.setReplyPoints(null);
        when(fields.canEdit("purchaseProgress", "replyPoints")).thenReturn(false);
        assertThrows(BusinessException.class, () -> validateFields(REPLY, input, fields));
        assertThrows(BusinessException.class, () -> validateFields(CANCEL_REPLY, input, fields));
    }

    /** 行结案不允许重复操作和催复，撤销后保留上一事件的结案说明。 */
    @Test
    void closeAndReopenLine() {
        var input = new Row();
        input.setId(1L);
        input.setRevision(0);
        input.setLineCloseReason("  余量不再到货 ");
        var event = next(CLOSE_LINE, input, null, 2L, 3L, NOW);
        assertEquals(NOW, event.getLineClosedAt());
        input.setRevision(1);
        assertThrows(BusinessException.class, () -> next(CLOSE_LINE, input, event, 2L, 3L, NOW));
        input.setLineCloseReason(null);
        assertThrows(BusinessException.class, () -> next(REPLY, input, event, 2L, 3L, NOW));
        var reopened = next(REOPEN_LINE, input, event, 2L, 3L, NOW);
        assertNull(reopened.getLineClosedAt());
        assertNull(reopened.getLineCloseReason());
        assertEquals("余量不再到货", event.getLineCloseReason());
    }

    private static SupplyRecord doc(long id, SupplyKind kind, Long source, String quantity) {
        var row = new SupplyRecord();
        row.id = id;
        row.kind = kind.name();
        row.sourceId = source;
        row.purchaseId = 100L;
        row.purchaseOrderId = 10L;
        row.bizDate = TODAY.minusDays(3);
        row.status = kind.posting ? "POSTED" : "APPROVED";
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    private static List<SupplyRecord> examples() {
        var old = doc(3, Quality, 2L, "60");
        old.rejected = new BigDecimal("3");
        var current = doc(4, FabricQuality, 2L, "15");
        current.sourceType = "RECEIPT";
        current.rejected = new BigDecimal("2");
        var before = doc(20, FabricQuality, 1L, "50");
        before.sourceType = "DELIVERY";
        var after = doc(21, FabricQuality, 5L, "5");
        after.sourceType = "INBOUND";
        var draft = doc(22, Receipt, null, "1");
        draft.status = "DRAFT";
        var reverse = doc(23, Return, 5L, "5");
        reverse.status = "REVERSED";
        var waiting = doc(24, Inbound, 3L, "7");
        waiting.status = "APPROVED";
        return List.of(doc(1, FabricDelivery, null, "100"), doc(2, Receipt, 1L, "75"), old, current, old,
                doc(5, Inbound, 3L, "57"), doc(6, Inbound, 4L, "13"), doc(7, Return, 5L, "2"),
                doc(8, Reject, 3L, "3"), doc(9, Reject, 4L, "2"), doc(10, Transit, null, "5"),
                draft, reverse, waiting, before, after);
    }

    private static PurchaseProgressVO calculate(List<SupplyRecord> docs, Set<Long> hidden, Set<String> readable) {
        var visible = docs.stream().map(v -> v.id).filter(id -> !hidden.contains(id)).collect(Collectors.toSet());
        var access = new EnumMap<SupplyKind, ProgressExecution.Access>(SupplyKind.class);
        for (var kind : List.of(FabricDelivery, Receipt, Quality, FabricQuality, AccessoryQuality, Inbound, Reject, Return, Transit)) {
            access.put(kind, new ProgressExecution.Access(true, true, true));
        }
        var output = new PurchaseProgressVO();
        output.setId(100L);
        output.setOrderId(10L);
        output.setQuantity("100");
        output.setDueDate(TODAY.minusDays(2));
        ProgressExecution.calculate(output, docs, access, visible, readable, true, TODAY);
        return output;
    }

    @Test
    void countsOneEventOnceAndExcludesDraftReversePreAndRepeatInspections() {
        var row = calculate(examples(), Set.of(), KEYS);
        assertEquals("100", row.getDeliveredQty());
        assertEquals("75", row.getReceivedQty());
        assertEquals("75", row.getInspectedQty());
        assertEquals("70", row.getQualifiedQty());
        assertEquals("5", row.getRejectedQty());
        assertEquals("5", row.getRejectedReturnQty());
        assertEquals("70", row.getStockInQty());
        assertEquals("2", row.getReturnedQty());
        assertEquals("68", row.getNetQty());
        assertEquals("32", row.getPendingQty());
        assertEquals("25", row.getTransitQty());
        assertEquals("5", row.getReservedQty());
        assertEquals(2, row.getDelayDays());
        assertEquals(13, row.getTraces().size());
    }

    /** 两种物料共用未检入库规则。多轮分批退货、回引仅改变净入库，不能重算送收检或被深度截断。 */
    @Test
    void followsUntestedAndRepeatedReentryWithoutInventingInspectionOrReceipt() {
        var receipt = doc(1, Receipt, null, "90");
        var stock = doc(2, Inbound, 1L, "80");
        stock.inboundMode = "UNTESTED";
        var first = doc(3, Return, 2L, "12");
        first.lotId = 2L;
        var reentry = doc(4, Inbound, 3L, "10");
        reentry.inboundMode = "REENTRY";
        var second = doc(5, Return, 4L, "6");
        second.lotId = 4L;
        var again = doc(6, Inbound, 5L, "4");
        again.inboundMode = "REENTRY";
        var last = doc(7, Return, 6L, "1.00000001");
        last.lotId = 6L;
        var docs = List.of(receipt, stock, first, reentry, second, again, last, first);
        var row = calculate(docs, Set.of(), KEYS);
        assertEquals("90", row.getReceivedQty());
        assertEquals("0", row.getInspectedQty());
        assertEquals("94", row.getStockInQty());
        assertEquals("19.00000001", row.getReturnedQty());
        assertEquals("74.99999999", row.getNetQty());
        assertEquals("25.00000001", row.getPendingQty());
        assertEquals(7, row.getTraces().size());
        var revoked = calculate(docs, Set.of(3L), KEYS);
        assertNull(revoked.getStockInQty());
        assertNull(revoked.getReturnedQty());
        assertNull(revoked.getNetQty());
        assertNull(revoked.getPendingQty());
        assertEquals(List.of(1L, 2L), revoked.getTraces().stream().map(PurchaseTraceVO::getId).toList());
        last.status = "REVERSED";
        assertEquals("76", calculate(docs, Set.of(), KEYS).getNetQty());
        last.status = "POSTED";
        last.lotId = 2L;
        assertNull(calculate(docs, Set.of(), KEYS).getReturnedQty());
    }

    /** 只追踪真实采购行。错配方式、跨仓、跨物料及循环键不能用合法行的数量补齐。 */
    @Test
    void rejectsWrongModeWrongDimensionsAndReentryCycle() {
        var receipt = doc(1, Receipt, null, "20");
        var quality = doc(2, AccessoryQuality, 1L, "20");
        quality.sourceType = "RECEIPT";
        quality.rejected = BigDecimal.ZERO;
        var inbound = doc(3, Inbound, 2L, "20");
        inbound.inboundMode = "FRAME";
        var returned = doc(4, Return, 3L, "5");
        var docs = List.of(receipt, quality, inbound, returned);
        assertEquals("15", calculate(docs, Set.of(), KEYS).getNetQty());
        inbound.inboundMode = "UNKNOWN";
        assertNull(calculate(docs, Set.of(), KEYS).getStockInQty());
        inbound.inboundMode = "UNTESTED";
        assertNull(calculate(docs, Set.of(), KEYS).getStockInQty());
        inbound.inboundMode = "REENTRY";
        inbound.sourceId = 4L;
        var cycle = calculate(docs, Set.of(), KEYS);
        assertNull(cycle.getNetQty());
        assertEquals(2, cycle.getTraces().size());
        inbound.inboundMode = "DEVIATION";
        inbound.sourceId = 2L;
        quality.rejected = quality.quantity;
        assertEquals("15", calculate(docs, Set.of(), KEYS).getNetQty());
        returned.materialId = 9L;
        assertNull(calculate(docs, Set.of(), KEYS).getReturnedQty());
        returned.materialId = null;
        returned.warehouseId = 8L;
        assertNull(calculate(docs, Set.of(), KEYS).getReturnedQty());
    }

    @Test
    void missingInspectionHidesPartialTotalsAndItsChildren() {
        var row = calculate(examples(), Set.of(4L), KEYS);
        assertNull(row.getInspectedQty());
        assertNull(row.getQualifiedQty());
        assertNull(row.getStockInQty());
        assertNull(row.getPendingQty());
        assertNull(row.getDelayDays());
        assertEquals("75", row.getReceivedQty());
        assertTrue(row.getTraces().stream().noneMatch(t -> Set.of(4L, 6L, 9L).contains(t.getId())));
    }

    @Test
    void missingReceiptAndSourceGrantsCannotLeakThroughInTransitOrTrace() {
        var row = calculate(examples(), Set.of(1L), KEYS);
        assertNull(row.getReceivedQty());
        assertNull(row.getTransitQty());
        assertNull(row.getNetQty());
        var hidden = calculate(examples(), Set.of(), Set.of());
        assertNull(hidden.getTraces());
        assertNull(hidden.getReceivedQty());
    }

    @Test
    void completedLineUsesActualDateWithFullDecimalPrecision() {
        var rows = List.of(doc(1, Receipt, null, "100.00000011"), doc(2, Quality, 1L, "100.00000011"),
                doc(3, Inbound, 2L, "100.00000011"));
        var row = calculate(rows, Set.of(), KEYS);
        assertEquals("100.00000011", row.getNetQty());
        assertEquals("0", row.getPendingQty());
        assertEquals(-1, row.getDelayDays());
        assertEquals("100.00000011", PurchaseProgressExcelVO.from(row).getNetQty());
    }

    private static Row input(int version) {
        var input = new Row();
        input.setId(100L);
        input.setRevision(version);
        return input;
    }

    @Test
    void staleAndRepeatedReviewRejectedAndOriginalRemarkRemainsImmutable() {
        var note = input(0);
        note.setRemark1("迟到");
        var first = next(NOTE, note, null, 10L, 2L, NOW);
        assertThrows(BusinessException.class, () -> next(REVIEW, input(0), first, 10L, 3L, NOW));
        var second = next(REVIEW, input(1), first, 10L, 3L, NOW);
        assertTrue(second.getReviewed());
        assertEquals("迟到", second.getRemark1());
        assertEquals(3L, second.getReviewerId());
        assertThrows(BusinessException.class, () -> next(REVIEW, input(2), second, 10L, 3L, NOW));
        assertThrows(BusinessException.class, () -> next(NOTE, input(2), second, 10L, 3L, NOW));
        var third = next(UNREVIEW, input(2), second, 10L, 4L, NOW);
        assertFalse(third.getReviewed());
        assertNull(third.getReviewerId());
        assertThrows(BusinessException.class, () -> next(UNREVIEW, input(3), third, 10L, 4L, NOW));
        var clear = input(3);
        clear.setRemark1("");
        assertNull(next(NOTE, clear, third, 10L, 4L, NOW).getRemark1());
        assertEquals("迟到", first.getRemark1());
    }

    @Test
    void rejectsHiddenColumnsAndStatusSmuggling() {
        var fields = mock(FieldAccess.class);
        var input = input(0);
        input.setRemark4("核验");
        when(fields.canView("purchaseProgress", "remark4")).thenReturn(true);
        assertThrows(BusinessException.class, () -> validateFields(NOTE, input, fields));
        when(fields.canEdit("purchaseProgress", "remark4")).thenReturn(true);
        validateFields(NOTE, input, fields);
        assertThrows(BusinessException.class, () -> validateFields(REVIEW, input, fields));
        assertThrows(BusinessException.class, () -> validateFields(UNREVIEW, input, fields));
        input.setRemark1("");
        assertThrows(BusinessException.class, () -> validateFields(NOTE, input, fields));
    }

    @Test
    void unknownIsNotZeroForFiltersAndNumericSortIsExact() {
        var query = new PurchaseProgressQueryDTO();
        query.setPending(false);
        var hidden = calculate(examples(), Set.of(4L), KEYS);
        assertFalse(ProgressFilters.matches(query, hidden));
        var sort = new PageParam.HeaderSort();
        sort.setField("quantity");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        var other = new PurchaseProgressVO();
        other.setQuantity("9.00000001");
        var rows = new ArrayList<>(List.of(hidden, other));
        ProgressFilters.sort(query, rows);
        assertSame(other, rows.getFirst());
    }

    @Test
    void twoProductionSharesRetainPrecisionAndDoNotDiscloseHiddenPo() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("purchaseProgress", "po")).thenReturn(false);
        var service = new ProgressSources(null, null, null, null, null, fields, null);
        var line = new OrderLineEntity();
        line.setSourceOrderId(90L);
        line.setSourceBomId(100L);
        line.setSourceLineIds(List.of("201", "202", "201"));
        line.setPo("保密渠道");
        line.setDemandShares(new DemandShares(Map.of("201", "9.00000011", "202", "21.10000000")));
        var one = new OrderLineEntity();
        one.setOrderId(90L);
        one.setPo("保密渠道");
        one.setPositionNo(1);
        var two = new OrderLineEntity();
        two.setOrderId(90L);
        two.setPo("内部渠道");
        two.setPositionNo(2);
        var result = new PurchaseProgressVO();
        var keys = Set.of("productionBom", "sourceStyle", "orderQty", "po", "bom.materialId", "bom.quantity", "bom.lossRate");
        service.bindProduction(result, line, "fabricPurchaseLine", keys, Map.of("201", one, "202", two));
        assertNull(result.getPo());
        assertEquals("第1行 × 9.00000011；第2行 × 21.1", result.getShares());
        var hidden = new PurchaseProgressVO();
        service.bindProduction(hidden, line, "fabricPurchaseLine", keys, Map.of("201", one));
        assertNull(hidden.getShares());
    }

    @Test
    void headerStatusMatchesChineseButTextIsNotDateFormatted() {
        var query = new PurchaseProgressQueryDTO();
        var row = new PurchaseProgressVO();
        row.setStatus("FINANCED");
        row.setOrderNo("TEXT");
        var header = new PageParam.HeaderFilter();
        header.setField("status");
        header.setValue("已财审");
        query.setHeaderFilters(List.of(header));
        assertTrue(ProgressFilters.matches(query, row));
        header.setField("orderNo");
        header.setValue(" EX");
        assertFalse(ProgressFilters.matches(query, row));
    }

    @Test
    void excelAndTraceContractsAreRegisteredAndNoTechnicalKeysAreExported() {
        var fields = new FieldAccess(PurchaseProgressVO.class, PurchaseProgressExcelVO.class, PurchaseTraceVO.class);
        assertTrue(fields.isRegistered(PurchaseProgressExcelVO.class));
        assertFalse(Arrays.stream(PurchaseProgressExcelVO.class.getDeclaredFields())
                .anyMatch(field -> field.getName().toLowerCase(Locale.ROOT).endsWith("id")));
    }
}
