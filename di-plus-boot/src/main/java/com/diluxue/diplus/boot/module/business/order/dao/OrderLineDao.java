package com.diluxue.diplus.boot.module.business.order.dao;

import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 采购单明细数据访问。 */
@Mapper
public interface OrderLineDao extends BaseMapper<OrderLineEntity> {
}
