package com.diluxue.diplus.boot.module.business.order.dao;

import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 面料采购单数据访问。 */
@Mapper
public interface TradeOrderDao extends BaseMapper<TradeOrderEntity> {
}
