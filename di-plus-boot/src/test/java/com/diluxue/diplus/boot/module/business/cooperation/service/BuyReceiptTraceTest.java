package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.BuyReceiptTraceController;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;

import static com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState.APPROVED;
import static com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState.DRAFT;
import static com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState.POSTED;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buy;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buyin;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buyreturn;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 成品外购收退只读核对，使用同款多行、多批次和超过安全整数范围的合成键。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class BuyReceiptTraceTest {
    /** 有相同款号和分拆收货的审核订单。 */
    private final CooperationDocument order = head(1, buy, APPROVED, null);
    /** 财审后仍可申请退货的已过账批次。 */
    private final CooperationDocument reviewed = head(2, buyin, POSTED, 1L);
    /** 已过账但待财审批次。 */
    private final CooperationDocument waiting = head(3, buyin, POSTED, 1L);
    /** 已审核未过账批次。 */
    private final CooperationDocument pending = head(4, buyin, APPROVED, 1L);
    /** 已过账退货。 */
    private final CooperationDocument out = head(5, buyreturn, POSTED, 2L);
    /** 已保存且仍占用的退货。 */
    private final CooperationDocument hold = head(6, buyreturn, DRAFT, 2L);
    /** 不可依款号或首行合并。 */
    private final List<CooperationLine> original = List.of(row(11, 1, 1, null, "12"), row(12, 1, 2, null, "15"));
    /** 第一批同单存在两行同款，第二批继续收第一行。 */
    private final List<CooperationLine> stock = List.of(row(21, 2, 1, 11L, "5.00000001"), row(22, 2, 2, 12L, "8"),
            row(31, 3, 1, 11L, "3"), row(41, 4, 1, 11L, "1"));
    /** 同一批次的实际退货和跨行预占。 */
    private final List<CooperationLine> refunds = List.of(row(51, 5, 1, 21L, "2"),
            row(61, 6, 1, 21L, "0.5"), row(62, 6, 2, 22L, "1.2"));
    /** 原分批转单服务给出的独立合计。 */
    private final List<CooperationLine> used = List.of(row(11, 1, 1, null, "7.00000001"), row(12, 1, 2, null, "8"));

    /** 生成不含真实原单信息的合成单头。 */
    private static CooperationDocument head(long id, CooperationKind kind, BuyReceiptState status, Long source) {
        var doc = new CooperationDocument();
        doc.kind = kind.name();
        doc.id = id;
        doc.number = kind.name() + "-" + id;
        doc.sourceId = source;
        doc.status = status.name();
        doc.financeApproved = false;
        doc.warehouseId = kind == buy ? null : 7L;
        return doc;
    }

    /** 生成稳定的字符串业务来源以外的合成内部行键。 */
    private static CooperationLine row(long id, long doc, int seq, Long source, String quantity) {
        var line = new CooperationLine();
        line.id = id;
        line.documentId = doc;
        line.seq = seq;
        line.lineType = "OUTPUT";
        line.styleId = 9007199254740993L;
        line.sourceLineId = source;
        line.quantity = new BigDecimal(quantity);
        return line;
    }

    /** 仅使用测试请求上下文，拒绝分支使用生产权限异常类型。 */
    @BeforeEach
    void prepare() {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        reviewed.financeApproved = true;
    }

    /** 释放线程内授权信息。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 以当前测试对象生成只读投影。 */
    private BuyReceiptTraceVO trace() {
        return BuyReceiptQuantities.project(order, original, Map.of(11L, "同一款", 12L, "同一款"),
                Map.of(2L, reviewed, 3L, waiting, 4L, pending), stock, Map.of(5L, out, 6L, hold), refunds, used);
    }

    /** 同款分行、财审分批、保留八位小数，草稿仅预占，不扣实际入库。 */
    @Test
    void separatesLinesAndBatches() {
        var result = trace();
        assertEquals(2, result.lines().size());
        var one = result.lines().get(0);
        assertEquals("8.00000001", one.postedInbound());
        assertEquals("1", one.pendingInbound());
        assertEquals(new BuyReceiptTraceVO.Totals("2", "0.5", "6.00000001", "2.50000001", "3"), one.totals());
        var first = one.receipts().get(0);
        assertEquals(List.of("buyreturn-5", "buyreturn-6"), first.returns().stream().map(BuyReceiptTraceVO.Returned::number).toList());
        assertEquals("3.00000001", first.totals().netInbound());
        var two = result.lines().get(1);
        assertEquals(new BuyReceiptTraceVO.Totals("0", "1.2", "8", "6.8", "0"), two.totals());
        assertEquals(2, two.receipts().get(0).returns().get(0).seq().intValue());
        assertFalse(result.toString().contains("9007199254740993"));
    }

    /** 冲销转回已审核，预占仍在。撤销财审只切换核对列，不改变实际收退。 */
    @Test
    void reversingReturnRestoresNetAndRetainsHold() {
        out.status = APPROVED.name();
        used.get(0).quantity = new BigDecimal("9.00000001");
        assertEquals(new BuyReceiptTraceVO.Totals("0", "2.5", "8.00000001", "2.50000001", "3"), trace().lines().get(0).totals());
        reviewed.financeApproved = false;
        assertEquals(new BuyReceiptTraceVO.Totals("0", "2.5", "8.00000001", "0", "5.50000001"), trace().lines().get(0).totals());
    }

    /** 错仓、错入库行、错误款号、串单和未过账入库退货都必须拒绝。 */
    @Test
    void rejectsWrongWarehouseAndOrigin() {
        out.warehouseId = 8L;
        assertThrows(BusinessException.class, this::trace);
        out.warehouseId = 7L;
        refunds.get(0).sourceLineId = 31L;
        assertThrows(BusinessException.class, this::trace);
        refunds.get(0).sourceLineId = 21L;
        refunds.get(0).styleId = 9007199254740992L;
        assertThrows(BusinessException.class, this::trace);
        refunds.get(0).styleId = stock.get(0).styleId;
        out.sourceId = 3L;
        assertThrows(BusinessException.class, this::trace);
        out.sourceId = 2L;
        reviewed.status = APPROVED.name();
        reviewed.financeApproved = false;
        assertThrows(BusinessException.class, this::trace);
    }

    /** 短缺、超额、原下游已使用量不一致和重复来源组不得截为零。 */
    @Test
    void rejectsIncompleteOrExcessiveMovements() {
        used.get(0).quantity = new BigDecimal("7");
        assertThrows(BusinessException.class, this::trace);
        used.get(0).quantity = new BigDecimal("7.00000001");
        refunds.get(1).quantity = new BigDecimal("3.00000002");
        assertThrows(BusinessException.class, this::trace);
        refunds.get(1).quantity = new BigDecimal("3.00000001");
        assertEquals("0", trace().lines().get(0).totals().reviewed());
        used.get(1).id = 11L;
        assertThrows(BusinessException.class, this::trace);
        used.get(1).id = 12L;
        stock.get(1).seq = 1;
        assertThrows(BusinessException.class, this::trace);
    }

    /** 有效入库或退货缺失、出现无效状态或空财审标志时不返回局部金额或数量。 */
    @Test
    void invalidStatesFailClosed() {
        reviewed.financeApproved = null;
        assertThrows(BusinessException.class, this::trace);
        reviewed.financeApproved = true;
        out.status = BuyReceiptState.VOID.name();
        assertThrows(BusinessException.class, this::trace);
        out.status = "OTHER";
        assertThrows(BusinessException.class, this::trace);
        out.status = POSTED.name();
        out.kind = CooperationKind.processreturn.name();
        assertThrows(BusinessException.class, this::trace);
    }

    /** 没有有效下游时按原外购行返回零值，不生成虚拟收退或对账行。 */
    @Test
    void noReceiptsDoesNotInventTransactions() {
        var result = BuyReceiptQuantities.project(order, original, Map.of(11L, "甲", 12L, "乙"), Map.of(), List.of(),
                Map.of(), List.of(), List.of());
        assertTrue(result.lines().stream().allMatch(line -> line.receipts().isEmpty() && "0".equals(line.totals().netInbound())));
    }

    /** 记录范围必须精确覆盖全部有效键，重复、同数异键、隐藏单据和多余单据都不能通过。 */
    @Test
    void checksCompleteCoverageById() {
        var expected = List.of(2L, 3L);
        assertTrue(BuyReceiptTraceService.complete(expected, List.of(waiting, reviewed)));
        assertFalse(BuyReceiptTraceService.complete(expected, List.of(reviewed)));
        assertFalse(BuyReceiptTraceService.complete(expected, List.of(reviewed, reviewed)));
        assertFalse(BuyReceiptTraceService.complete(expected, List.of(reviewed, pending)));
        assertFalse(BuyReceiptTraceService.complete(expected, List.of(reviewed, waiting, pending)));
        assertFalse(BuyReceiptTraceService.complete(List.of(2L, 2L), List.of(reviewed, reviewed)));
    }

    /** 逐一撤回三类明细、来源、数量、仓库、财审与档案字段，拒绝发生在任何数据读取前。 */
    @Test
    void deniedFieldPreventsAllQueries() {
        for (var kind : List.of(buy, buyin, buyreturn)) {
            var fields = new ArrayList<>(List.of("number", "status", "lines", "lineType", "styleId", "quantity", "available"));
            if (kind == buy) fields.add("supplierId");
            else fields.addAll(List.of("sourceId", "sourceLineId", "warehouseId"));
            if (kind == buyin) fields.add("financeApproved");
            for (var key : fields) {
                var access = mock(CooperationService.class);
                when(access.authorized(any(), anyString())).thenReturn(true);
                when(access.authorized(kind, key)).thenReturn(false);
                var documents = mock(CooperationDocumentDao.class);
                var details = mock(CooperationLineDao.class);
                var quota = mock(CooperationAllocationDao.class);
                var references = mock(CooperationReferences.class);
                var service = new BuyReceiptTraceService(access, documents, details, quota, references);
                assertThrows(BusinessException.class, () -> service.query(buyin, 2L, 0));
                verifyNoInteractions(documents, details, quota, references);
            }
        }
    }

    /** 只有独立 GET 核对接口，读取使用单一只读快照。 */
    @Test
    void queryHasNoMutationRoute() throws ReflectiveOperationException {
        var args = new Class<?>[]{CooperationKind.class, Long.class, Integer.class};
        var controller = BuyReceiptTraceController.class.getMethod("queryTrace", args);
        assertEquals("/{id}/buy-receipt-trace", controller.getAnnotation(GetMapping.class).value()[0]);
        var service = BuyReceiptTraceService.class.getMethod("query", args).getAnnotation(Transactional.class);
        assertTrue(service.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, service.isolation());
    }
}
