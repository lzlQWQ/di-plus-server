package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.check;

/**
 * 签收与撤签锁定原送货和入库批次，联动目标只由同一事务新增。反向操作持有目标锁后检查签收引用。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class DeliverySignatureGuard {
    private final SupplyDao dao;

    /**
     * 入库行加锁后、释放预留前阻断冲销。无调拨、无领料的普通签收也须解除。
     * @param id 已核实版本和范围的入库主键
     */
    public void beforeInboundRelease(Long id) {
        // 入库主键跨采购单唯一，不依赖可变的明细和批次文本。
        unbound(SupplyRecord::getSignedLotId, id, "该批次已签收，请先撤销送货签收");
    }

    /**
     * 调拨单加锁后复核原送货。允许先作废，作废后的明细仍须保留至撤签。
     * @param id 已锁定调拨主键
     */
    public void beforeTransferDelete(Long id) {
        // 草稿即使被改过仓库、批次也以签收时记录的目标主键为准。
        unbound(SupplyRecord::getSignedTransferId, id, "调拨单关联有效送货签收，请先撤销签收");
    }

    /**
     * 加工领料单加锁后复核原送货，不能通过删除草稿破坏撤签依据。
     * @param id 已锁定加工领料主键
     */
    public void beforeIssueDelete(Long id) {
        // 同时涵盖加工领面料和加工领辅料。
        unbound(SupplyRecord::getSignedIssueId, id, "加工领料单关联有效送货签收，请先撤销签收");
    }

    /** 全公司只查是否存在引用，不返回其他部门的单号、人员或数量。 */
    private void unbound(SFunction<SupplyRecord, Long> column, Long id, String message) {
        // 不能反序加锁送货单。目标持锁期间不能新增引用，撤签提交前保守拒绝删除。
        check(id != null && id > 0 && !dao.exists(Wrappers.lambdaQuery(SupplyRecord.class)
                .in(SupplyRecord::getKind, SupplyKind.FabricDelivery.name(), SupplyKind.AccessoryDelivery.name())
                .eq(column, id)), message);
    }
}
