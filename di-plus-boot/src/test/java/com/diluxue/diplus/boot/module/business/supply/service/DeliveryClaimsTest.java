package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 来源行上的占用与转单不能重复计算。 */
class DeliveryClaimsTest {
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
