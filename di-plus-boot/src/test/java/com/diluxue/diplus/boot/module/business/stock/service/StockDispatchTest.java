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
