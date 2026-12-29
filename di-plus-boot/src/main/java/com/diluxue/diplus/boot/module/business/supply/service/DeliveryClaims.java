package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.supply.domain.entity.DeliverySignatureEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.check;

/** 锁定采购单后复算。采购量由送货单与直收共用，转收货只消费原送货行。 */
final class DeliveryClaims {
    private DeliveryClaims() {}

    /** 核对送货有效引用 -> 拒绝重复实物 -> 累计各批数量，不得超过送货实物量。 */
    static void checkSignature(SupplyRecord row, SupplyRecord lot, List<DeliverySignatureEntity> active) {
        // 原单已有签收时必须具备完整迁移关系，避免覆盖尚未核实的原目标。
        check(row.signedLotId == null ? active.isEmpty() : active.stream().anyMatch(link ->
                row.signedLotId.equals(link.getId()) && Objects.equals(row.signedIssueId, link.getIssueId())
                        && Objects.equals(row.signedTransferId, link.getTransferId())), "请核对原送货签收关联");
        // 同批次号可以分次入库，唯一判断依据为实际入库主键。
        check(active.stream().noneMatch(link -> lot.id.equals(link.getId())), "该入库批次已经签收");
        // 赠量已包含在实物总量内，不能二次放大上限。
        var total = active.stream().map(DeliverySignatureEntity::getQuantity).reduce(lot.quantity, BigDecimal::add);
        check(lot.quantity.signum() > 0 && total.compareTo(row.quantity) <= 0, "累计签收数量超过送货实物量");
    }

    /** 优先核对指定批次 -> 旧请求只允许撤销唯一一批，不能误撤同单其他签收。 */
    static DeliverySignatureEntity cancellation(List<DeliverySignatureEntity> active, Long inboundId) {
        // 不能从同批号、同采购或其他送货单上取关联。
        check(!active.isEmpty(), "该送货单尚未签收");
        if (inboundId == null) {
            // 仅兼容无歧义的历史请求。
            check(active.size() == 1, "该送货单有多批签收，请指定要撤销的入库单");
            return active.get(0);
        }
        // 只接受当前送货单仍然有效的签收。
        var selected = active.stream().filter(link -> inboundId.equals(link.getId())).findFirst();
        check(selected.isPresent(), "所选入库单没有本次送货的有效签收");
        return selected.orElseThrow();
    }

    /** 选择一组完整引用 -> 同步更新互斥目标，避免沿用另一批次的去向。 */
    static void restoreSignature(SupplyRecord row, DeliverySignatureEntity link) {
        // 三个标识始终来自同一条有效签收，禁止跨批拼接。
        row.signedLotId = link.getId();
        row.signedTransferId = link.getTransferId();
        row.signedIssueId = link.getIssueId();
    }

    /** 送货分配与转收货使用同一订单、用料和配码复合键。 */
    static String demandKey(SupplyRecord row) {
        // 采购直接送货未分配订单时保留空值。
        return row.bomId == null ? null : row.orderId + "/" + row.bomId + "/" + row.styleLineId;
    }

    /** 汇总正权重 -> 按累计比例取十位小数 -> 末行吸收尾差，不能生成零数量草稿。 */
    static List<BigDecimal> distribute(BigDecimal total, List<BigDecimal> weights) {
        // 整批校验后才允许占用原单号。
        check(total.signum() > 0 && !weights.isEmpty() && weights.stream().allMatch(w -> w.signum() > 0),
                "分配总量与比例都必须为正数");
        // 累计目标量减去已分出的数量，合计严格等于用户输入。
        var denominator = weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        var result = new ArrayList<BigDecimal>();
        var weight = BigDecimal.ZERO;
        var allocated = BigDecimal.ZERO;
        for (var part : weights) {
            // 使用累计目标值，不允许分别舍入后丢弃尾差。
            weight = weight.add(part);
            var target = total.multiply(weight).divide(denominator, 10, RoundingMode.HALF_UP);
            check(target.compareTo(allocated) > 0, "分配数量过小，请减少行数或调整比例");
            result.add(target.subtract(allocated));
            allocated = target;
        }
        return result;
    }

    /** 先消耗普通数量 -> 本次超出的部分属于赠量，释放任意一行不改变其他有效行。 */
    static BigDecimal gift(BigDecimal total, BigDecimal gift, BigDecimal amount, List<SupplyRecord> others) {
        // 旧送货未记录赠量时继续保留空值。
        if (gift == null) return null;
        // 赠量和有价量各自守恒。
        var used = others.stream().map(SupplyRecord::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        var gifted = others.stream().map(SupplyRecord::getGiftQuantity).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        check(gift.signum() >= 0 && gift.compareTo(total) <= 0 && gifted.compareTo(gift) <= 0
                && used.add(amount).compareTo(total) <= 0, "请核对本批总量与赠量");
        // 本行只能分到本批剩余份额。
        return used.subtract(gifted).add(amount).subtract(total.subtract(gift)).max(BigDecimal.ZERO).min(amount);
    }

    /** 仅首级送货和直接收货占采购数 -> 计算本批是否超出正常采购量。 */
    static boolean exceeds(SupplyRecord row, BigDecimal purchased, List<SupplyRecord> active) {
        // 转收货重复引用同一送货行，不能二次占用采购量。
        return active.stream().filter(other -> SupplyKind.FabricDelivery.name().equals(other.kind)
                || SupplyKind.AccessoryDelivery.name().equals(other.kind)
                || SupplyKind.Receipt.name().equals(other.kind) && other.sourceId == null)
                .map(SupplyRecord::getQuantity).reduce(row.quantity, BigDecimal::add).compareTo(purchased) > 0;
    }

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
