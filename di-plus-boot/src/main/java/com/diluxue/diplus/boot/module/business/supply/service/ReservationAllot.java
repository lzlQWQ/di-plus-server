package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 同仓转拨始终使用既有库存单据的版本、过账、权限和变更审计，预留随抵扣单转移。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
public class ReservationAllot {
    private final StockService stock;
    private final StockDocumentDao documents;
    private final AutomationService automation;

    /** 保存目标抵扣单后才生成调拨单。自动审核和过账仅对本次入库联动有效。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void create(SupplyRecord hold, boolean automatic) {
        RequestUtil.requireOpenRoute("POST /openapi/stock/transfer");
        var input = new StockUpdateDTO();
        input.put("date", hold.bizDate.toString());
        input.put("warehouseId", hold.warehouseId.toString());
        input.put("targetWarehouseId", hold.warehouseId.toString());
        var line = new StockUpdateDTO.Item();
        line.put("lotId", hold.sourceId.toString());
        line.put("quantity", hold.quantity.toPlainString());
        if (hold.binId != null) line.put("targetBinId", hold.binId.toString());
        input.setLines(List.of(line));
        stock.createReservationTransfer(input, hold.id);
        if (automatic && automation.get(ReservationPolicies.APPROVE)) {
            transition(hold.id, "approve");
            if (automation.get(ReservationPolicies.POST)) transition(hold.id, "post");
        }
    }

    /** 已建立的调拨单按实际版本操作，禁止假定初始版本。 */
    private void transition(Long id, String action) {
        var doc = documents.selectById(id);
        SupplyService.require(doc != null && id.equals(doc.reservationHoldId));
        transition(id, action, doc.version);
    }

    /** 正反向联动均按下游实际动作校验应用授权，不能继承入库单的接口许可。 */
    private void transition(Long id, String action, Integer version) {
        RequestUtil.requireOpenRoute("POST /openapi/stock/transfer/transitions/" + action);
        stock.transition(StockKind.transfer, action, new StockUpdateDTO.Transition(id, version));
    }

    /** 入库冲销按生成时的关联回退。调拨已过账时反拨，仍在草稿或已审时作废。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void release(Long id) {
        var doc = documents.selectById(id);
        SupplyService.require(doc != null && id.equals(doc.reservationHoldId));
        // 操作和期望版本必须取自同一次读取，并发变化由库存服务在单据锁内拒绝。
        transition(id, "POSTED".equals(doc.status) ? "reverse" : "void", doc.version);
    }

    /** 委托库存服务按调拨查询授权及原仓范围裁剪单号。 */
    Map<Long, String> numbers(List<Long> ids) {
        return stock.reservationNumbers(ids);
    }
}
