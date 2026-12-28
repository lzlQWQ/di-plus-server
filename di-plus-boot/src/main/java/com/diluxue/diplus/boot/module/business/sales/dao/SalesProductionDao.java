package com.diluxue.diplus.boot.module.business.sales.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import org.apache.ibatis.annotations.Mapper;

/** 查询前必须已授权销售单或生产单，只作关系核验。 */
@Mapper
public interface SalesProductionDao extends BaseMapper<SalesProduction> {}
