package com.diluxue.diplus.boot.module.business.order.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import org.apache.ibatis.annotations.Mapper;

/** 生产订单物料清单存取。 */
@Mapper
public interface ProductionBomDao extends BaseMapper<ProductionBomEntity> {
}
