package com.diluxue.diplus.boot.module.business.order.dao;

import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderExpenseEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 采购单其他费用数据访问。 */
@Mapper
public interface OrderExpenseDao extends BaseMapper<OrderExpenseEntity> {
}
