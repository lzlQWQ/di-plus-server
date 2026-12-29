package com.diluxue.diplus.boot.module.business.material.pricing.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingPartEntity;
import org.apache.ibatis.annotations.Mapper;

/** 报价分项只允许从已校验范围与版本的父行访问。 */
@Mapper
public interface MaterialPricingPartDao extends BaseMapper<MaterialPricingPartEntity> {}
