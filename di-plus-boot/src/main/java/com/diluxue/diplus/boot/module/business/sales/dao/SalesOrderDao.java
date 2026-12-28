package com.diluxue.diplus.boot.module.business.sales.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import org.apache.ibatis.annotations.Mapper;

/** 销售订单，查询与写入统一由服务层附加建档范围。 */
@Mapper
public interface SalesOrderDao extends BaseMapper<SalesOrder> {}
