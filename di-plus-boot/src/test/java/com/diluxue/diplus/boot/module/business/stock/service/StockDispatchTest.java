package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.service.StockService.DispatchMode;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockService.Review;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

/**
 * 配货按箱及复核状态的边界。只覆盖纯计算和请求绑定，不代替真实过账。
 * @author DiPlus
 * @since 2026/12/29
 */
class StockDispatchTest {
    /** 模拟多张调拨混选 -> 按请求顺序回显 -> 拒绝同一单据多个版本和重复记账。 */
    @Test
    void multiTransferKeepsSelectionOrderAndRejectsDuplicateKeys() {
        // 大主键与零版本均不得损失精度。
        var first = new StockUpdateDTO.Transition(9007199254740993111L, 0);
        var second = new StockUpdateDTO.Transition(7L, 3);
        // 锁按主键升序，回显按勾选顺序。
        var versions = StockService.dispatchVersions(List.of(first, second));
        assertEquals(List.of(first.id(), second.id()), new ArrayList<>(versions.keySet()));
        assertEquals(0, versions.get(first.id()));
        // 替换版本也不能重复提交同一原单。
        assertThrows(BusinessException.class, () -> StockService.dispatchVersions(List.of(first, second,
                new StockUpdateDTO.Transition(first.id(), 1))));
        // 同一动作同时出现不可办理单据时拒绝。
        assertEquals("POSTED", StockService.next(StockKind.transfer, "APPROVED", "post"));
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.transfer, "POSTED", "post"));
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.transfer, "DRAFT", "post"));
    }

    /** 仅授批量路径 -> 逐个拒绝未授单笔操作 -> 禁止借用强审、删除或反审核。 */
    @Test
    void transferBatchRequiresSpecificSingleRoutesAndRejectsOtherActions() {
        // 测试在进入任何库存取数前的开放平台授权。
        var service = mock(StockService.class, CALLS_REAL_METHODS);
        var batch = new StockUpdateDTO.TransferBatch(List.of(new StockUpdateDTO.Transition(21L, 0)));
        var visited = new ArrayList<String>();
        RequestUtil.setOpenAccount(61L);
        try {
            // 批量授权不替代对应单笔路径权限。
            RequestUtil.setOpenRouteVerifier(key -> {
                visited.add(key);
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            for (var action : List.of("approve", "post", "reverse", "void", "forceapprove", "delete", "unapprove")) {
                assertThrows(BusinessException.class, () -> service.transitionTransfers(action, batch));
            }
            // 不支持的动作应在查询单笔授权前拦截。
            assertEquals(List.of("POST /openapi/stock/transfer/transitions/approve", "POST /openapi/stock/transfer/transitions/post",
                    "POST /openapi/stock/transfer/transitions/reverse", "POST /openapi/stock/transfer/transitions/void"), visited);
        } finally {
            // 清除测试线程身份和路径校验回调。
            RequestUtil.setOpenRouteVerifier(null);
            RequestUtil.setOpenAccount(null);
        }
    }

    /** 只授权发货入口 -> 分别拒绝销售新增、关闭和调拨新增 -> 核对实际调用的完整权限路径。 */
    @Test
    void dispatchRequiresEveryDownstreamRouteBeforeWriting() {
        // 使用真实业务方法与请求级回调，未经授权的路径必须在访问库存前中止。
        var service = mock(StockService.class, CALLS_REAL_METHODS);
        var selected = List.of(new StockUpdateDTO.Transition(71L, 0));
        var visited = new ArrayList<String>();
        RequestUtil.setOpenAccount(61L);
        try {
            // 未设置网关验证器的应用不得发起任何下游操作。
            var shipment = new StockUpdateDTO.Dispatch(selected, null, null, null);
            RequestUtil.setOpenRouteVerifier(null);
            assertThrows(BusinessException.class, () -> service.dispatch(DispatchMode.ship, shipment));
            // 下游操作全部未授权，三种入口均须立即失败。
            RequestUtil.setOpenRouteVerifier(key -> {
                visited.add(key);
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            var packages = new StockUpdateDTO.Dispatch(selected, 10, null, null);
            var transfer = new StockUpdateDTO.Dispatch(selected, null, 92L, null);
            assertThrows(BusinessException.class, () -> service.dispatch(DispatchMode.ship, shipment));
            assertThrows(BusinessException.class, () -> service.dispatch(DispatchMode.pack, packages));
            assertThrows(BusinessException.class, () -> service.dispatch(DispatchMode.relocate, transfer));
            assertEquals(List.of("POST /openapi/stock/sale", "POST /openapi/stock/sale",
                    "POST /openapi/stock/allocate/transitions/close"), visited);
            // 已授权关闭配货但无新建调拨权时，不能先关闭再失败。
            visited.clear();
            RequestUtil.setOpenRouteVerifier(key -> {
                visited.add(key);
                if (!"POST /openapi/stock/allocate/transitions/close".equals(key)) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION);
                }
            });
            assertThrows(BusinessException.class, () -> service.dispatch(DispatchMode.relocate, transfer));
            assertEquals(List.of("POST /openapi/stock/allocate/transitions/close", "POST /openapi/stock/transfer"), visited);
        } finally {
            // 不影响同一测试线程的后续管理端请求。
            RequestUtil.setOpenRouteVerifier(null);
            RequestUtil.setOpenAccount(null);
        }
    }

    /** 构造同款不同色、不同明细主键的测试来源。 */
    private StockLine line(Long id, String color, String quantity) {
        // 同款同色跨尺码或跨批次时，原行主键也要完整保留。
        var row = new StockLine();
        row.id = id;
        row.styleId = 1L;
        row.color = color;
        row.unit = "件";
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    /** 扣除草稿占用 -> 同色跨批装箱 -> 各色剩余合并尾包，原单不被修改。 */
    @Test
    void splitByColorPreservesEveryLineAndUsesExactRemainders() {
        // 红色剩余 7+6，蓝色 18，应分两满箱、一个混色满箱和一个单件尾包。
        var rows = List.of(line(1L, "红", "9"), line(2L, "蓝", "18"), line(3L, "红", "6"));
        var packages = StockService.dispatchBatches(rows, Map.of(1L, BigDecimal.valueOf(2)), 10);
        assertEquals(List.of(Map.of(1L, BigDecimal.valueOf(7), 3L, BigDecimal.valueOf(3)),
                Map.of(2L, BigDecimal.TEN), Map.of(3L, BigDecimal.valueOf(3), 2L, BigDecimal.valueOf(7)),
                Map.of(2L, BigDecimal.ONE)), packages);
        assertEquals(new BigDecimal("9"), rows.getFirst().quantity);
    }

    /** 结案按真实配货行核量 -> 全发跳过 -> 超发、混单和无销售来源的行禁止转调拨。 */
    @Test
    void closingAllocationsOnlyMovesCompleteSourceGroups() {
        // 两行颜色和数量相同，销售行键不同。
        var first = line(1L, "蓝", "3.05");
        first.salesLineId = 91L;
        var last = line(2L, "蓝", "3.05");
        last.salesLineId = 92L;
        var rows = List.of(first, last);
        var selected = Set.of(91L, 92L);
        // 部分已发且全部来源已选择时转剩余量，两个来源必须一起恢复。
        assertEquals(selected, StockService.closingSources(rows, selected, Map.of(1L, first.quantity)));
        assertTrue(StockService.closingSources(rows, selected, Map.of(1L, first.quantity, 2L, last.quantity)).isEmpty());
        // 首行有余量也不能掩盖第二行超发和未选来源。
        assertThrows(BusinessException.class, () -> StockService.closingSources(rows, selected, Map.of(2L, BigDecimal.TEN)));
        assertThrows(BusinessException.class, () -> StockService.closingSources(rows, Set.of(91L), Map.of()));
        last.salesLineId = null;
        assertThrows(BusinessException.class, () -> StockService.closingSources(rows, selected, Map.of()));
    }

    /** 已用完、个别行超发、分数件数和超量箱数必须拒绝，整单转出允许十进制。 */
    @Test
    void rejectsInvalidOrRepeatedShipments() {
        // 同一来源从未发到全发，增量不能重复生成。
        var rows = List.of(line(5L, "蓝", "1.1"));
        assertEquals(new BigDecimal("1.1"), StockService.dispatchBatches(rows, Map.of(), null).getFirst().get(5L));
        assertThrows(BusinessException.class, () -> StockService.dispatchBatches(rows, Map.of(), 1));
        assertThrows(BusinessException.class, () -> StockService.dispatchBatches(rows, Map.of(5L, new BigDecimal("1.1")), null));
        assertThrows(BusinessException.class, () -> StockService.dispatchBatches(rows, Map.of(5L, BigDecimal.TEN), null));
        assertThrows(BusinessException.class, () -> StockService.dispatchBatches(List.of(line(3L, "蓝", "101")), Map.of(), 1));
    }

    /** 读取旧请求 -> 检查默认逐单 -> 显式合箱保留两张单的原行 -> 拒绝跨仓、跨客户或单张合箱。 */
    @Test
    void combineRequiresMatchingWarehouseAndCustomer() throws Exception {
        // 旧客户端不传合箱选项。
        var original = new ObjectMapper().readValue("""
                {"documents":[{"id":"91","version":0},{"id":"92","version":1}],"capacity":10}
                """, StockUpdateDTO.Dispatch.class);
        // 使用两张归属相同、标识不同的配货单。
        var first = new StockDocument();
        first.id = 91L;
        first.customerId = 100L;
        first.warehouseId = 200L;
        // 第二张依次改变仓库和客户，复核混单风险。
        var second = new StockDocument();
        second.id = 92L;
        second.customerId = first.customerId;
        second.warehouseId = first.warehouseId;
        // 默认逐单处理，明确合箱后第一次可共用单头。
        var sources = List.of(first, second);
        assertEquals(List.of(List.of(first), List.of(second)), StockService.shipmentGroups(sources, original.combineAllocations()));
        assertEquals(List.of(sources), StockService.shipmentGroups(sources, true));
        // 同批次、同款色、两张来源单按原行分开计量，有效草稿已占第一行两件。
        var left = line(21L, "蓝", "8");
        left.documentId = first.id;
        left.lotId = 88L;
        // 第二行供第一箱四件，剩一件装入尾包。
        var right = line(22L, "蓝", "5");
        right.documentId = second.id;
        right.lotId = left.lotId;
        // 不合并原行键，剩余量不受已占额度的重复影响。
        assertEquals(List.of(Map.of(21L, BigDecimal.valueOf(6), 22L, BigDecimal.valueOf(4)), Map.of(22L, BigDecimal.ONE)),
                StockService.dispatchBatches(List.of(left, right), Map.of(21L, BigDecimal.valueOf(2)), original.capacity()));
        // 不因同一客户允许跨仓或同仓允许混客户。
        second.warehouseId = 201L;
        assertThrows(BusinessException.class, () -> StockService.shipmentGroups(sources, true));
        second.warehouseId = first.warehouseId;
        second.customerId = 101L;
        assertThrows(BusinessException.class, () -> StockService.shipmentGroups(sources, true));
        assertThrows(BusinessException.class, () -> StockService.shipmentGroups(List.of(first), true));
        assertEquals(2, StockService.shipmentGroups(sources, false).size());
    }

    /** 两张配货不同款的余件不能混装不同单位，已经转完的原行不参与箱容合计。 */
    @Test
    void packChecksOnlyRemainingUnitsAcrossAllocations() {
        // 两个不同款色各剩一个单位，合并尾包前必须核对计量口径。
        var left = line(71L, "白", "1");
        left.documentId = 1L;
        left.unit = "套";
        // 第二张按件计。
        var right = line(72L, "红", "1");
        right.documentId = 2L;
        right.styleId = 2L;
        var rows = List.of(left, right);
        assertThrows(BusinessException.class, () -> StockService.dispatchBatches(rows, Map.of(), 2));
        left.unit = null;
        assertThrows(BusinessException.class, () -> StockService.dispatchBatches(rows, Map.of(), 2));
        assertEquals(List.of(Map.of(72L, BigDecimal.ONE)), StockService.dispatchBatches(rows, Map.of(71L, BigDecimal.ONE), 2));
    }

    /** 跨单合箱构造超长箱 -> 超出单据上限拒绝 -> 调小箱容允许原行分散到多箱。 */
    @Test
    void combinedBoxChecksLineLimitPerDraft() {
        // 每条来源只有一件，合箱容量超过单张出库明细上限。
        var rows = new ArrayList<StockLine>();
        for (long id = 1; id <= StockUpdateDTO.MAX_LINES + 1; id++) {
            // 不同原行键必须逐条保留。
            rows.add(line(id, "白", "1"));
        }
        // 单箱过长提前拒绝，拆成两箱则不丢行。
        assertThrows(BusinessException.class, () -> StockService.dispatchBatches(rows, Map.of(), rows.size()));
        assertEquals(2, StockService.dispatchBatches(rows, Map.of(), StockUpdateDTO.MAX_LINES).size());
    }

    /** 限销售出库草稿 -> 复核原因和联动状态 -> 只转到已审核，重复审核或无权场景拒绝。 */
    @Test
    void forceApprovalRequiresManualSaleAndReason() {
        // 既有草稿与真实明细由事务锁后读取，前端不能补传原因。
        var doc = new StockDocument();
        doc.reason = "  ";
        // 仅销售出库可使用该强审入口，客户退货仍走普通流程。
        var rows = List.of(line(1L, "白", "1"));
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.sale, doc, rows));
        doc.reason = "复核后加急出库";
        StockService.verifyForceApproval(StockKind.sale, doc, rows);
        assertEquals("APPROVED", StockService.next(StockKind.sale, "DRAFT", "forceapprove"));
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.sale, "APPROVED", "forceapprove"));
        assertThrows(BusinessException.class, () -> StockService.next(StockKind.salereturn, "DRAFT", "forceapprove"));
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.sale, doc, List.of()));
        // 自制入库生成的联动销售不接受强审。
        doc.receiptOriginId = 18L;
        assertThrows(BusinessException.class, () -> StockService.verifyForceApproval(StockKind.sale, doc, rows));
    }

    /** 缺价和未过账先拦截 -> 零价可审 -> 财审后阻止直接反审 -> 按原顺序撤销。 */
    @Test
    void reviewsAreIndependentAndReversible() {
        // 单价为零与空价格的处理必须不同。
        var row = line(1L, "蓝", "2");
        var rows = List.of(row);
        var doc = new StockDocument();
        doc.kind = "sale";
        doc.status = "APPROVED";
        assertThrows(BusinessException.class, () -> StockService.applyReview(doc, rows, Review.priceReview));
        assertThrows(BusinessException.class, () -> StockService.applyReview(doc, rows, Review.receive));
        doc.totalAmount = row.price = row.amount = BigDecimal.ZERO;
        StockService.applyReview(doc, rows, Review.priceReview);
        assertThrows(BusinessException.class, () -> StockService.applyReview(doc, rows, Review.priceReview));
        StockService.applyReview(doc, rows, Review.financeReview);
        assertThrows(BusinessException.class, () -> StockService.applyReview(doc, rows, Review.undoPriceReview));
        doc.status = "POSTED";
        StockService.applyReview(doc, rows, Review.receive);
        assertThrows(BusinessException.class, () -> StockService.applyReview(doc, rows, Review.receive));
        StockService.applyReview(doc, rows, Review.undoReceive);
        StockService.applyReview(doc, rows, Review.undoFinanceReview);
        StockService.applyReview(doc, rows, Review.undoPriceReview);
        assertFalse(doc.priceApproved || doc.financeApproved || doc.received);
        assertEquals("POSTED", doc.status);
    }

    /** 同批次两行分别扣除已发数量 -> 校验跨仓调拨 -> 拒绝重用、漏行及更换批次。 */
    @Test
    void transferUsesAllocationKeysNotPositionOrBatchAlone() {
        // 第一行已发一件，剩余两件与第二行数量相同。
        var source = List.of(line(7L, "红", "3"), line(8L, "红", "2"));
        var used = Map.of(7L, BigDecimal.ONE);
        var target = List.of(line(12L, "红", "2"), line(13L, "红", "2"));
        source.forEach(row -> row.lotId = 61L);
        target.forEach(row -> row.lotId = 61L);
        target.getFirst().allocationLineId = 8L;
        target.getLast().allocationLineId = 7L;
        StockService.verifyAllocationLines(source, target, used);
        assertThrows(BusinessException.class, () -> StockService.verifyAllocationLines(source, target.subList(0, 1), used));
        target.getLast().allocationLineId = 8L;
        assertThrows(BusinessException.class, () -> StockService.verifyAllocationLines(source, target, used));
        target.getLast().allocationLineId = 7L;
        target.getLast().lotId = 62L;
        assertThrows(BusinessException.class, () -> StockService.verifyAllocationLines(source, target, used));
    }

    /** 普通保存不能绑定内部调拨来源，防止伪造配货转调拨。 */
    @Test
    void internalOriginCannotBeBoundFromJson() throws Exception {
        // 原单关联只能由内部事务赋值。
        var request = new ObjectMapper().readValue("{\"allocationOriginId\":\"7345\"}", StockUpdateDTO.class);
        assertNull(request.getAllocationOriginId());
        var item = new ObjectMapper().readValue("{\"allocationLineId\":\"7234\"}", StockUpdateDTO.Item.class);
        assertNull(item.getAllocationLineId());
    }
}
