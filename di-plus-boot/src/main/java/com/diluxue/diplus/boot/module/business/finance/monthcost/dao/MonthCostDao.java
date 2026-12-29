package com.diluxue.diplus.boot.module.business.finance.monthcost.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.entity.MonthCostEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 仓库金额月结，持久化走受范围控制的 Lambda 查询与更新。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface MonthCostDao extends BaseMapper<MonthCostEntity> {}
