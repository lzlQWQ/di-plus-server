package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.AdjustmentHistoryDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.AdjustmentHistoryQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.AdjustmentHistoryEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.AdjustmentHistoryVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 生产调整的业务轨迹，写入与审批同事务。单据范围由调用方校验，读取时再次执行字段裁剪。 */
@Component
@Slf4j
@RequiredArgsConstructor
class ProductionAdjustmentHistory {
    private final AdjustmentHistoryDao history;
    private final FieldAccess fields;

    /** 撤销审批也必须保留已生效调价的原单和审批轨迹。 */
    boolean hasPrices(Long orderId) {
        return history.exists(Wrappers.lambdaQuery(AdjustmentHistoryEntity.class)
                .eq(AdjustmentHistoryEntity::getOrderId, orderId).isNotNull(AdjustmentHistoryEntity::getNewPrice));
    }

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
        // 由持久化单据类型判定，采购只记发生调价的原币价格。
        if (OrderKind.FABRIC_PURCHASE.name().equals(order.getKind())
                || OrderKind.ACCESSORY_PURCHASE.name().equals(order.getKind())) {
            entry.setOldPrice(before.getPrice());
            entry.setNewPrice(proposed.getPrice());
            check(history.insert(entry) == 1, "写入调价轨迹失败");
            return;
        }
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

    /**
     * 按授权范围先过滤再分页，避免总数或空白行暴露不可见的调整。
     * 执行流程：核对分页和主表权限 -> 生成可见列 -> 查排分页 -> 按同一列集投影。
     * @param orderId 已授权的生产订单主键
     * @param input 表头与分页条件
     * @return 可见调整轨迹与筛选后总数
     */
    PageResult<AdjustmentHistoryVO> page(Long orderId, AdjustmentHistoryQueryDTO input) {
        // 筛选文本可能包含个人信息，仅记录业务主键。
        log.info("#生产订单 - #查询调整轨迹, #orderId: {}", orderId);
        // 限制页码与每页行数，沿用原轨迹查询上限。
        check(input.getPageNum() > 0 && input.getPageNum() <= Integer.MAX_VALUE
                && input.getPageSize() > 0 && input.getPageSize() <= 500, "分页范围无效");
        // 轨迹同时包含明细和审批信息，要求两项权限齐备。
        check(fields.canView("fabricPurchase", "lines") && fields.canView("fabricPurchase", "adjustmentStatus"),
                "缺少调整单据查看权");
        // 仅对本次请求求值，查询与返回共用同一可见范围。
        var columns = visibleColumns();
        // 表头校验先于空页判断。
        var query = input.toWrapper(orderId, columns);
        // 只采纳已校验的表头排序，不传递客户端旧排序列表。
        var page = new Page<AdjustmentHistoryEntity>(input.getPageNum(), input.getPageSize());
        if (!columns.containsKey("newPo") && !columns.containsKey("newQuantity") && !columns.containsKey("newPrice")) {
            return PageUtil.convert2PageResult(page, List.of());
        }
        // 在数据库内按相同条件统计总数并分页。
        var result = history.selectPage(page, query);
        // 逐行裁剪业务快照，禁止透出内部标识。
        return PageUtil.convert2PageResult(result, result.getRecords().stream().map(v -> project(v, columns.keySet())).toList());
    }

    /**
     * 将本次请求允许读取的表头映射到历史快照。
     * 执行流程：登记公共列 -> 核对单头权限 -> 分组核对原值和申请值权限。
     * @return 筛选、排序及返回共用的可见列
     */
    private Map<String, SFunction<AdjustmentHistoryEntity, ?>> visibleColumns() {
        // 动作与行号随已授权的变更明细显示。
        Map<String, SFunction<AdjustmentHistoryEntity, ?>> columns = new HashMap<>();
        columns.put("operation", AdjustmentHistoryEntity::getOperation);
        columns.put("positionNo", AdjustmentHistoryEntity::getPositionNo);
        // 历史中的操作信息和说明分别沿用生产订单单头字段权限。
        if (fields.canView("fabricPurchase", "updateBy")) columns.put("operatorName", AdjustmentHistoryEntity::getOperatorName);
        if (fields.canView("fabricPurchase", "updateTime")) columns.put("time", AdjustmentHistoryEntity::getCreateTime);
        if (fields.canView("fabricPurchase", "adjustmentReason")) columns.put("adjustmentReason", AdjustmentHistoryEntity::getReason);
        // 采购仅允许原价和新价，不因共用订单模型而开放 PO 及件数筛选。
        if (OrderKind.current() == OrderKind.FABRIC_PURCHASE || OrderKind.current() == OrderKind.ACCESSORY_PURCHASE) {
            if (fields.canView("fabricPurchaseLine", "price")) {
                columns.put("oldPrice", AdjustmentHistoryEntity::getOldPrice);
                columns.put("newPrice", AdjustmentHistoryEntity::getNewPrice);
            }
            return columns;
        }
        if (fields.canView("fabricPurchase", "adjustmentReply")) columns.put("reply", AdjustmentHistoryEntity::getReply);
        // 每组原值与申请值均可读时，才开放这一组的查询与展示。
        if (fields.canView("fabricPurchaseLine", "po") && fields.canView("fabricPurchaseLine", "requestedPo")) {
            columns.put("oldPo", AdjustmentHistoryEntity::getOldPo);
            columns.put("newPo", AdjustmentHistoryEntity::getNewPo);
        }
        if (fields.canView("fabricPurchaseLine", "quantity") && fields.canView("fabricPurchaseLine", "requestedQuantity")) {
            columns.put("oldQuantity", AdjustmentHistoryEntity::getOldQuantity);
            columns.put("newQuantity", AdjustmentHistoryEntity::getNewQuantity);
        }
        return columns;
    }

    /**
     * 只返回业务快照中的许可字段。
     * 执行流程：复制公共列 -> 按可见列填充单头和变更值。
     * @param entry 本页调整快照
     * @param columns 已授权的表头列
     * @return 不包含用户主键、单头版本或明细主键的调整历史
     */
    private AdjustmentHistoryVO project(AdjustmentHistoryEntity entry, Set<String> columns) {
        // 公开列仅用于标识已授权的业务记录。
        var row = new AdjustmentHistoryVO();
        row.setId(entry.getId());
        row.setPositionNo(entry.getPositionNo());
        row.setOperation(entry.getOperation());
        // 单头信息与变更值均沿用查询时的权限结果。
        if (columns.contains("operatorName")) row.setOperatorName(entry.getOperatorName());
        if (columns.contains("time")) row.setTime(entry.getCreateTime());
        if (columns.contains("adjustmentReason")) row.setAdjustmentReason(entry.getReason());
        if (columns.contains("reply")) row.setReply(entry.getReply());
        if (columns.contains("newPrice")) {
            row.setOldPrice(entry.getOldPrice());
            row.setNewPrice(entry.getNewPrice());
        }
        if (columns.contains("newPo")) {
            row.setOldPo(entry.getOldPo());
            row.setNewPo(entry.getNewPo());
        }
        if (columns.contains("newQuantity")) {
            row.setOldQuantity(entry.getOldQuantity());
            row.setNewQuantity(entry.getNewQuantity());
        }
        return row;
    }
}
