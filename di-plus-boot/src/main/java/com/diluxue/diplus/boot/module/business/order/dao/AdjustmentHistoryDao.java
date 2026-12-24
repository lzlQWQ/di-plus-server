package com.diluxue.diplus.boot.module.business.order.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.domain.entity.AdjustmentHistoryEntity;
import org.apache.ibatis.annotations.Mapper;

/** 生产订单审批轨迹，仅在已校验的单头范围内读取和追加。 */
@Mapper
public interface AdjustmentHistoryDao extends BaseMapper<AdjustmentHistoryEntity> {
}
