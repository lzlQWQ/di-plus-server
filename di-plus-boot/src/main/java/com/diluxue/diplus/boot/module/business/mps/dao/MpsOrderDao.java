package com.diluxue.diplus.boot.module.business.mps.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import org.apache.ibatis.annotations.Mapper;

/** 生产制单数据访问。 */
@Mapper
public interface MpsOrderDao extends BaseMapper<MpsOrder> {
}
