package com.diluxue.diplus.boot.module.business.stock.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockAllocationRatio;
import org.apache.ibatis.annotations.Mapper;

/**
 * 只在已核权的配货主单下按原单键读取、替换配比。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
@Mapper
public interface StockAllocationRatioDao extends BaseMapper<StockAllocationRatio> {}
