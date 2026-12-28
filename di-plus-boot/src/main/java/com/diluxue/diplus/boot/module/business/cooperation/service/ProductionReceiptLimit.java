package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 外协加工可分多道工序，成品入库与自制入库却共用同一份生产数量。
 * 独立于单工序的转单上限，避免按工序重复收取成品。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
final class ProductionReceiptLimit {
    private ProductionReceiptLimit() {
    }

    /**
     * 追溯已授权的来源行，锁定生产单，按生产行汇总本次增量，再核对跨单据净占用。
     * 退货冲销相当于重新收回成品，不能覆盖已经被其他单据使用的额度。
     *
     * @param supply 共用生产单锁和入库占用查询
     * @param kind 外协入库或退货
     * @param doc 已校验来源的外协单
     * @param rows 整单明细
     * @param action 保存或流转动作
     */
    static void verify(SupplyDao supply, CooperationKind kind, CooperationDocument doc,
                       List<CooperationLine> rows, String action) {
        verify(supply, kind, doc, rows, action, Set.of());
    }

    /** 已锁定并核销制单配码的子件仍须校验生产来源，但不再消耗整套额度。 */
    static void verify(SupplyDao supply, CooperationKind kind, CooperationDocument doc,
                       List<CooperationLine> rows, String action, Set<Long> childSources) {
        boolean returning = kind == CooperationKind.processreturn;
        if (returning && !"reverse".equals(action)) return;
        // 一张外协加工单最多绑定一张生产单。未关联的独立加工仍按原始加工行限量。
        Map<Long, SupplyRecord> sources = new HashMap<>();
        for (SupplyRecord row : supply.receiptSources(doc.sourceId, returning)) {
            sources.put(row.sourceId, row);
        }
        Map<Long, BigDecimal> claims = new HashMap<>();
        Long orderId = null;
        for (var line : rows) {
            var source = sources.get(line.sourceLineId);
            if (source == null) throw invalidSource();
            if (source.orderId == null && source.productionId == null) continue;
            if (source.orderId == null || source.productionId == null || source.quantity == null
                    || orderId != null && !orderId.equals(source.orderId)) throw invalidSource();
            orderId = source.orderId;
            if (!childSources.contains(line.sourceLineId)) claims.merge(source.productionId, line.quantity, BigDecimal::add);
        }
        if (claims.isEmpty()) return;
        // 与自制入库使用同一把生产单锁。锁后重取生产数量，避免使用等待期间的旧值。
        if (supply.lockOrder(orderId) == null) throw invalidSource();
        Map<Long, BigDecimal> limits = new HashMap<>();
        for (var row : supply.receiptSources(doc.sourceId, returning)) {
            if (orderId.equals(row.orderId) && row.quantity != null) limits.put(row.productionId, row.quantity);
        }
        // 普通入库整单重算。冲销退货时已过账退货仍在净量中，故将本次退货加回一次。
        for (var occupied : supply.finishedUsedBatch(claims.keySet(), null, returning ? null : doc.id)) {
            claims.merge(occupied.productionId, occupied.quantity, BigDecimal::add);
        }
        for (var claim : claims.entrySet()) {
            BigDecimal limit = limits.get(claim.getKey());
            if (limit == null) throw invalidSource();
            if (claim.getValue().compareTo(limit) > 0) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "自制与外协成品入库合计超过生产行数量，请核对已占用数量");
            }
        }
    }

    /** 不回显无权查看的生产单或明细。 */
    private static BusinessException invalidSource() {
        return new BusinessException(UserErrorCode.PARAM_ERROR, "生产来源已变化，请重新选择");
    }
}
