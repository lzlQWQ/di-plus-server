package com.diluxue.diplus.boot.module.business.order.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMeasurementEntity;
import org.apache.ibatis.annotations.Mapper;

/** 生产订单尺寸表存取。 */
@Mapper
public interface ProductionMeasurementDao extends BaseMapper<ProductionMeasurementEntity> {
}
