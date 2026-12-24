package com.diluxue.diplus.boot.module.business.order.dao;

import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderInstallmentEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 采购单分期付款数据访问。 */
@Mapper
public interface OrderInstallmentDao extends BaseMapper<OrderInstallmentEntity> {
}
