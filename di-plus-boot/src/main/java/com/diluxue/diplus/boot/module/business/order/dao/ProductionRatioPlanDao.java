package com.diluxue.diplus.boot.module.business.order.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionRatioPlanEntity;
import org.apache.ibatis.annotations.Mapper;

/** 生产订单配比方案存取。 */
@Mapper
public interface ProductionRatioPlanDao extends BaseMapper<ProductionRatioPlanEntity> {
}
