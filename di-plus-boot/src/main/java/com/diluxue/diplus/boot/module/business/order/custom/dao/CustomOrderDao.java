package com.diluxue.diplus.boot.module.business.order.custom.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrder;
import org.apache.ibatis.annotations.Mapper;

/** 定制单与生产通知。由所属单据负责范围和版本校验。 */
@Mapper
public interface CustomOrderDao extends BaseMapper<CustomOrder> {}
