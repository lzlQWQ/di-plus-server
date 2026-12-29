package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 来源行上的占用与转单不能重复计算。 */
class DeliveryClaimsTest {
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
