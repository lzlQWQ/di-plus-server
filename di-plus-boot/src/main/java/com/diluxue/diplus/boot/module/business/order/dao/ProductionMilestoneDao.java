package com.diluxue.diplus.boot.module.business.order.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import org.apache.ibatis.annotations.Mapper;

/** 生产订单周期节点存取。 */
@Mapper
public interface ProductionMilestoneDao extends BaseMapper<ProductionMilestoneEntity> {
}
