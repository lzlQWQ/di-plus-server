package com.diluxue.diplus.boot.module.business.order.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 生产订单周期节点存取。 */
@Mapper
public interface ProductionMilestoneDao extends BaseMapper<ProductionMilestoneEntity> {

    /**
     * 检查是否存在未删除的生产订单周期节点行引用指定生产节点，覆盖已完工历史记录且不受数据范围限制。
     * 须在生产节点删除或改为非大货适用并已持有来源行锁的事务内调用，联查有效生产订单单头执行当前读；
     * 仅按真实节点主键匹配，不按节点名称匹配，数据库异常直接向上抛出。
     *
     * @param nodeId 生产节点主键
     * @return 存在未删除生产订单及其节点行绑定时返回 {@code true}，否则返回 {@code false}
     */
    boolean referencesNode(@Param("nodeId") Long nodeId);

    /**
     * 检查是否存在未删除的生产订单周期节点行引用指定生产流程行，覆盖已完工历史记录且不受数据范围限制。
     * 须在生产流程或流程行删除并已持有来源行锁的事务内调用，联查有效生产订单单头执行当前读；
     * 仅按真实流程行主键匹配，不按节点名称匹配，数据库异常直接向上抛出。
     *
     * @param workflowRowId 生产流程行主键
     * @return 存在未删除生产订单及其节点行绑定时返回 {@code true}，否则返回 {@code false}
     */
    boolean referencesWorkflowRow(@Param("workflowRowId") Long workflowRowId);
}
