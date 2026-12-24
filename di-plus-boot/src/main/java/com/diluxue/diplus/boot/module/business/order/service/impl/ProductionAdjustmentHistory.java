package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.AdjustmentHistoryDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.AdjustmentHistoryEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.AdjustmentHistoryVO;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 生产调整的业务轨迹，写入与审批同事务。单据范围由调用方校验，读取时再次执行字段裁剪。 */
@Component
@RequiredArgsConstructor
class ProductionAdjustmentHistory {
    private final AdjustmentHistoryDao history;
    private final FieldAccess fields;

    /** 仅保存本次有变更的列。驳回时新值仍为申请值，不代表已经生效。 */
    void append(TradeOrderEntity order, Integer version, OrderLineEntity before,
                OrderLineEntity proposed, String operation) {
        var entry = new AdjustmentHistoryEntity();
        entry.setOrderId(order.getId());
        entry.setOrderVersion(version);
        entry.setLineId(before.getId());
        entry.setPositionNo(before.getPositionNo());
        entry.setOperation(operation);
        entry.setOperatorName(RequestUtil.getRequestUser().getUserName());
        entry.setReason(order.getAdjustmentReason());
        entry.setReply(order.getAdjustmentReply());
        if (proposed.getRequestedPo() != null) {
            entry.setOldPo(before.getPo());
            entry.setNewPo(proposed.getRequestedPo());
        }
        if (proposed.getRequestedQuantity() != null) {
            entry.setOldQuantity(before.getQuantity());
            entry.setNewQuantity(proposed.getRequestedQuantity());
        }
        check(history.insert(entry) == 1, "写入审批轨迹失败");
    }

    /** 按授权范围先过滤再分页，避免总数或空白行暴露不可见的调整。 */
    PageResult<AdjustmentHistoryVO> page(Long orderId, long pageNum, long pageSize) {
        check(pageNum > 0 && pageNum <= Integer.MAX_VALUE && pageSize > 0 && pageSize <= 500, "分页范围无效");
        check(fields.canView("fabricPurchase", "lines") && fields.canView("fabricPurchase", "adjustmentStatus"),
                "缺少调整单据查看权");
        boolean po = fields.canView("fabricPurchaseLine", "po") && fields.canView("fabricPurchaseLine", "requestedPo");
        boolean qty = fields.canView("fabricPurchaseLine", "quantity") && fields.canView("fabricPurchaseLine", "requestedQuantity");
        var page = new Page<AdjustmentHistoryEntity>(pageNum, pageSize);
        if (!po && !qty) return PageUtil.convert2PageResult(page, List.of());
        var query = Wrappers.lambdaQuery(AdjustmentHistoryEntity.class)
                .eq(AdjustmentHistoryEntity::getOrderId, orderId)
                .isNotNull(!po, AdjustmentHistoryEntity::getNewQuantity)
                .isNotNull(!qty, AdjustmentHistoryEntity::getNewPo)
                .orderByDesc(AdjustmentHistoryEntity::getOrderVersion)
                .orderByAsc(AdjustmentHistoryEntity::getPositionNo);
        var result = history.selectPage(page, query);
        return PageUtil.convert2PageResult(result, result.getRecords().stream().map(v -> project(v, po, qty)).toList());
    }

    /** 只返回业务快照中的许可字段，不暴露用户 ID、单头版本或明细主键。 */
    private AdjustmentHistoryVO project(AdjustmentHistoryEntity entry, boolean po, boolean qty) {
        var row = new AdjustmentHistoryVO();
        row.setId(entry.getId());
        row.setPositionNo(entry.getPositionNo());
        row.setOperation(entry.getOperation());
        if (fields.canView("fabricPurchase", "updateBy")) row.setOperatorName(entry.getOperatorName());
        if (fields.canView("fabricPurchase", "updateTime")) row.setTime(entry.getCreateTime());
        if (fields.canView("fabricPurchase", "adjustmentReason")) row.setAdjustmentReason(entry.getReason());
        if (fields.canView("fabricPurchase", "adjustmentReply")) row.setReply(entry.getReply());
        if (po) {
            row.setOldPo(entry.getOldPo());
            row.setNewPo(entry.getNewPo());
        }
        if (qty) {
            row.setOldQuantity(entry.getOldQuantity());
            row.setNewQuantity(entry.getNewQuantity());
        }
        return row;
    }
}
