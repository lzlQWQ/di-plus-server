package com.diluxue.diplus.boot.module.business.sales.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesCost;
import org.apache.ibatis.annotations.Mapper;

/** 销售物料与费用。调用前必须完成销售订单授权。 */
@Mapper
public interface SalesCostDao extends BaseMapper<SalesCost> {}
