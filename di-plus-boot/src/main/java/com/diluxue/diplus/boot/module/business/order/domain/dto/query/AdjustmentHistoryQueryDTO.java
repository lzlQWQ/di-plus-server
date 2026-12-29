package com.diluxue.diplus.boot.module.business.order.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.order.domain.entity.AdjustmentHistoryEntity;
import java.util.Map;

/**
 * 生产订单逐行调整历史的分页与表头条件。单头与明细的复合权限由服务端合并。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@PageParam.Headers({"time", "operation", "operatorName", "positionNo", "oldPo", "newPo",
        "oldQuantity", "newQuantity", "oldPrice", "newPrice", "adjustmentReason", "reply"})
public class AdjustmentHistoryQueryDTO extends PageParam {

    /**
     * 构造限定生产订单和可见变更类型的查询。
     * 执行流程：校验可见列 -> 限定原单和变更类型 -> 应用表头 -> 追加稳定次序。
     * @param orderId 已通过数据范围检查的生产订单主键
     * @param columns 当前可见列与实体属性的映射
     * @return 分页前的查询条件
     * @throws BusinessException 指定不可见列、重复筛选或无效排序时抛出
     */
    public LambdaQueryWrapper<AdjustmentHistoryEntity> toWrapper(
            Long orderId, Map<String, SFunction<AdjustmentHistoryEntity, ?>> columns) {
        // 禁止通过筛选总数或排序推断不可见列，空结果也需校验。
        if ((getHeaderFilters() != null && getHeaderFilters().stream()
                .anyMatch(filter -> filter == null || !columns.containsKey(filter.getField())))
                || (getHeaderSort() != null && !columns.containsKey(getHeaderSort().getField()))) {
            throw new BusinessException("表头字段不可用，请重置筛选条件");
        }
        // 只读一类变更时，排除仅调整另一类字段的轨迹。
        var wrapper = Wrappers.lambdaQuery(AdjustmentHistoryEntity.class)
                .eq(AdjustmentHistoryEntity::getOrderId, orderId)
                .isNotNull(columns.containsKey("newPrice"), AdjustmentHistoryEntity::getNewPrice)
                .isNotNull(!columns.containsKey("newPrice") && !columns.containsKey("newPo"), AdjustmentHistoryEntity::getNewQuantity)
                .isNotNull(!columns.containsKey("newPrice") && !columns.containsKey("newQuantity"), AdjustmentHistoryEntity::getNewPo);
        // 同值时沿用版本倒序和行号正序，主键保证跨页次序稳定。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(AdjustmentHistoryEntity::getOrderVersion)
                .orderByAsc(AdjustmentHistoryEntity::getPositionNo)
                .orderByAsc(AdjustmentHistoryEntity::getId);
    }
}
