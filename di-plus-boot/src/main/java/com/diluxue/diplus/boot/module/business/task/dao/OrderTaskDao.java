package com.diluxue.diplus.boot.module.business.task.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.annotations.Mapper;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderTaskEntity;

/**
 * 任务主记录读写和源订单反向保护。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface OrderTaskDao extends BaseMapper<OrderTaskEntity> {
    /** 已持有生产订单锁，删除时保护历史，反审时只拦在办任务。 */
    default boolean references(Long productionId, boolean deleting) {
        return !selectList(Wrappers.lambdaQuery(OrderTaskEntity.class).select(OrderTaskEntity::getId)
                .eq(OrderTaskEntity::getProductionId, productionId)
                .in(!deleting, OrderTaskEntity::getStatus, "PENDING", "ACCEPTED")
                .last("LIMIT 1 FOR UPDATE")).isEmpty();
    }

    /** 持有生产订单锁 -> 仅撤审或变更来源时检查是否仍有节点绩效占用，正常结案不受影响。 */
    default boolean performanceOccupied(Long productionId) {
        // 生成列在删除核算单或恢复关单时自动释放，锁内只检查存在性。
        return !selectList(Wrappers.lambdaQuery(OrderTaskEntity.class).select(OrderTaskEntity::getId)
                .eq(OrderTaskEntity::getProductionId, productionId)
                .exists("SELECT 1 FROM performance_account pa WHERE pa.occupied_task=trade_order_task.id")
                .last("LIMIT 1 FOR UPDATE")).isEmpty();
    }
}
