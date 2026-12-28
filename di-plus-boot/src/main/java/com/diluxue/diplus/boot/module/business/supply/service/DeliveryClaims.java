package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.check;

/** 锁定采购单后复算。采购量由送货单与直收共用，转收货只消费原送货行。 */
final class DeliveryClaims {
    private DeliveryClaims() {}

    /** 剩余可收量。两类前检、收货检验均不直接占用送货量。 */
    static BigDecimal remaining(SupplyRecord delivery, List<SupplyRecord> active) {
        var used = active.stream()
                .filter(r -> SupplyKind.Receipt.name().equals(r.kind) && delivery.id.equals(r.sourceId))
                .map(r -> r.quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        return delivery.quantity.subtract(used).max(BigDecimal.ZERO);
    }

    /** active 来自同采购行的所有部门，仅含有效状态，且已排除当前单。 */
    static void validate(SupplyRecord row, BigDecimal purchased, List<SupplyRecord> active, SupplyRecord delivery) {
        if (delivery != null) {
            check(delivery.id.equals(row.sourceId) && delivery.purchaseId.equals(row.purchaseId)
                    && Objects.equals(delivery.materialId, row.materialId) && Objects.equals(delivery.batch, row.batch),
                    "收货的采购行、物料和批次必须与送货单一致");
            check(row.quantity.compareTo(remaining(delivery, active)) <= 0, "收货数量超过送货单剩余量");
            return;
        }
        var allocated = BigDecimal.ZERO;
        for (var other : active) {
            if (SupplyKind.FabricDelivery.name().equals(other.kind) || SupplyKind.AccessoryDelivery.name().equals(other.kind)) {
                check(row.rollNumber == null || row.rollNumber.isBlank() || !row.rollNumber.equalsIgnoreCase(other.rollNumber),
                        "该采购行已有同卷号的送货单");
            } else if (!SupplyKind.Receipt.name().equals(other.kind) || other.sourceId != null) {
                continue;
            }
            allocated = allocated.add(other.quantity);
        }
        check(allocated.add(row.quantity).compareTo(purchased) <= 0, "送货及直接收货总量超过采购剩余量");
        check(row.grossWeight == null || row.netWeight == null || row.grossWeight.compareTo(row.netWeight) >= 0,
                "净重不能大于毛重");
    }
}
