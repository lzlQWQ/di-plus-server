package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.DeliverySignatureEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 来源行上的占用与转单不能重复计算。 */
class DeliveryClaimsTest {
    /** 先签收同批号首笔 -> 第二笔恰好足量 -> 重复签收、超量和丢失旧签收均失败。 */
    @Test
    void separateLotsUseTheRealInboundKeyAndConserveDeliveredQuantity() {
        // 两批共十件，实际赠量已经包含在实物里。
        var shipment = row(1, SupplyKind.FabricDelivery, null, "10");
        shipment.giftQuantity = BigDecimal.ONE;
        // 同一批号分成两次入库，入库主键彼此独立。
        var first = row(2, SupplyKind.Inbound, 4L, "7.5");
        var second = row(3, SupplyKind.Inbound, 5L, "2.5");
        // 首批可签，随后按入库单唯一登记。
        DeliveryClaims.checkSignature(shipment, first, List.of());
        var link = new DeliverySignatureEntity();
        link.setId(first.id);
        link.setTransferId(91L);
        link.setQuantity(first.quantity);
        DeliveryClaims.restoreSignature(shipment, link);
        // 首批引用缺失时禁止继续签收。
        assertThrows(BusinessException.class, () -> DeliveryClaims.checkSignature(shipment, second, List.of()));
        assertThrows(BusinessException.class, () -> DeliveryClaims.checkSignature(shipment, first, List.of(link)));
        // 允许同批号第二笔入库，十位小数超量也必须拒绝。
        DeliveryClaims.checkSignature(shipment, second, List.of(link));
        second.quantity = new BigDecimal("2.5000000001");
        assertThrows(BusinessException.class, () -> DeliveryClaims.checkSignature(shipment, second, List.of(link)));
    }

    /** 旧请求单批可撤 -> 多批必须指明目标 -> 调拨和代工引用不能混用。 */
    @Test
    void cancellationRequiresAnUnambiguousAndBoundLot() {
        // 两批分别转向调拨和加工领料。
        var shipment = row(1, SupplyKind.AccessoryDelivery, null, "10");
        var transfer = new DeliverySignatureEntity();
        transfer.setId(2L);
        transfer.setTransferId(20L);
        var issue = new DeliverySignatureEntity();
        issue.setId(3L);
        issue.setIssueId(30L);
        // 无签收、跨单和多批不明确都不能撤签。
        var both = List.of(transfer, issue);
        assertThrows(BusinessException.class, () -> DeliveryClaims.cancellation(List.of(), null));
        assertThrows(BusinessException.class, () -> DeliveryClaims.cancellation(both, null));
        assertThrows(BusinessException.class, () -> DeliveryClaims.cancellation(both, 9L));
        assertSame(transfer, DeliveryClaims.cancellation(List.of(transfer), null));
        // 批次撤签时必须重取其真实目标，防止复用主表最后一笔。
        DeliveryClaims.restoreSignature(shipment, DeliveryClaims.cancellation(both, 3L));
        assertNull(shipment.signedTransferId);
        assertEquals(30L, shipment.signedIssueId);
        DeliveryClaims.restoreSignature(shipment, DeliveryClaims.cancellation(both, 2L));
        assertNull(shipment.signedIssueId);
        assertEquals(20L, shipment.signedTransferId);
        assertEquals(2L, shipment.signedLotId);
    }

    /** 拆分总量 -> 保留长尾精度 -> 不得分配零批次或负权重。 */
    @Test
    void proportionalAllocationConservesTheSmallestUnit() {
        // 三等份不能独立舍入后丢失尾差。
        var allocated = DeliveryClaims.distribute(BigDecimal.ONE, List.of(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));
        assertEquals(0, BigDecimal.ONE.compareTo(allocated.stream().reduce(BigDecimal.ZERO, BigDecimal::add)));
        assertEquals(List.of(new BigDecimal("0.3333333333"), new BigDecimal("0.3333333334"),
                new BigDecimal("0.3333333333")), allocated);
        assertThrows(BusinessException.class, () -> DeliveryClaims.distribute(new BigDecimal("0.0000000001"),
                List.of(BigDecimal.ONE, BigDecimal.ONE)));
        assertThrows(BusinessException.class, () -> DeliveryClaims.distribute(BigDecimal.ONE, List.of(BigDecimal.ZERO)));
    }

    /** 同一送货分两批收 -> 普通量耗尽后计赠量 -> 撤回前一行不重复释放赠量。 */
    @Test
    void partialGiftUsesOnlyTheOutstandingFreePart() {
        // 原单十件赠两件，首批九件仅含一件赠量。
        var first = row(2, SupplyKind.Receipt, 1L, "9");
        var gift = new BigDecimal("2");
        first.giftQuantity = DeliveryClaims.gift(BigDecimal.TEN, gift, first.quantity, List.of());
        assertEquals(BigDecimal.ONE, first.giftQuantity);
        var second = row(3, SupplyKind.Receipt, 1L, "1");
        second.giftQuantity = DeliveryClaims.gift(BigDecimal.TEN, gift, second.quantity, List.of(first));
        assertEquals(BigDecimal.ONE, second.giftQuantity);
        assertEquals(BigDecimal.ZERO, DeliveryClaims.gift(BigDecimal.TEN, gift, new BigDecimal("8"), List.of(second)));
        assertThrows(BusinessException.class, () -> DeliveryClaims.gift(BigDecimal.TEN, gift, gift, List.of(first)));
        assertNull(DeliveryClaims.gift(BigDecimal.TEN, null, gift, List.of()));
    }

    /** 送货、直收共用采购量 -> 已转收的行不重复计入超数审批。 */
    @Test
    void overageIsIndependentFromTheTransferredReceipt() {
        var delivery = row(1, SupplyKind.AccessoryDelivery, null, "8");
        var transferred = row(2, SupplyKind.Receipt, 1L, "8");
        var direct = row(3, SupplyKind.Receipt, null, "2");
        assertFalse(DeliveryClaims.exceeds(delivery, BigDecimal.TEN, List.of(transferred, direct)));
        delivery.quantity = new BigDecimal("8.0000000001");
        assertTrue(DeliveryClaims.exceeds(delivery, BigDecimal.TEN, List.of(transferred, direct)));
    }

    private static SupplyRecord row(long id, SupplyKind kind, Long source, String quantity) {
        var record = new SupplyRecord();
        record.id = id;
        record.kind = kind.name();
        record.sourceId = source;
        record.materialId = 11L;
        record.purchaseId = 12L;
        record.batch = "A";
        record.quantity = new BigDecimal(quantity);
        return record;
    }

    @Test
    void deliveryAndDirectReceiptSharePurchaseLimitWithoutCountingTransfersTwice() {
        var delivery = row(1, SupplyKind.FabricDelivery, null, "6");
        var direct = row(2, SupplyKind.Receipt, null, "3");
        var transfer = row(3, SupplyKind.Receipt, 1L, "2");
        var extra = row(4, SupplyKind.FabricDelivery, null, "1");
        var active = List.of(delivery, direct, transfer);
        DeliveryClaims.validate(extra, BigDecimal.TEN, active, null);
        extra.quantity = new BigDecimal("1.0000000001");
        assertThrows(BusinessException.class, () -> DeliveryClaims.validate(extra, BigDecimal.TEN, active, null));
        // 作废直收后有效占用释放。
        DeliveryClaims.validate(extra, BigDecimal.TEN, List.of(delivery, transfer), null);
    }

    @Test
    void transfersUseOwnBatchAndIgnorePreInspection() {
        var delivery = row(1, SupplyKind.AccessoryDelivery, null, "6");
        var transfer = row(2, SupplyKind.Receipt, 1L, "4");
        var unrelated = row(3, SupplyKind.Receipt, 4L, "5");
        var inspection = row(5, SupplyKind.AccessoryQuality, 1L, "6");
        var active = List.of(delivery, transfer, unrelated, inspection);
        var extra = row(6, SupplyKind.Receipt, 1L, "2");
        assertEquals(extra.quantity, DeliveryClaims.remaining(delivery, active));
        DeliveryClaims.validate(extra, BigDecimal.TEN, active, delivery);
        extra.quantity = new BigDecimal("2.0000000001");
        assertThrows(BusinessException.class, () -> DeliveryClaims.validate(extra, BigDecimal.TEN, active, delivery));
        extra.quantity = BigDecimal.ONE;
        extra.batch = "B";
        assertThrows(BusinessException.class, () -> DeliveryClaims.validate(extra, BigDecimal.TEN, active, delivery));
        extra.batch = "A";
        extra.purchaseId = 13L;
        assertThrows(BusinessException.class, () -> DeliveryClaims.validate(extra, BigDecimal.TEN, active, delivery));
    }

    @Test
    void deliveryRollIsUniquePerPurchaseLineAndNetCannotExceedGross() {
        var first = row(1, SupplyKind.FabricDelivery, null, "1");
        var second = row(2, SupplyKind.FabricDelivery, null, "1");
        first.rollNumber = "A-1";
        second.rollNumber = "a-1";
        assertThrows(BusinessException.class, () -> DeliveryClaims.validate(second, BigDecimal.TEN, List.of(first), null));
        second.rollNumber = "A-2";
        second.grossWeight = BigDecimal.ONE;
        second.netWeight = BigDecimal.TEN;
        assertThrows(BusinessException.class, () -> DeliveryClaims.validate(second, BigDecimal.TEN, List.of(first), null));
        second.netWeight = BigDecimal.ONE;
        DeliveryClaims.validate(second, BigDecimal.TEN, List.of(first), null);
    }
}
