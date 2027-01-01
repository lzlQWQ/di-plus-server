package com.diluxue.diplus.boot.module.business.mps.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import org.apache.ibatis.annotations.Mapper;

/** 生产制单数据访问。 */
@Mapper
public interface MpsOrderDao extends BaseMapper<MpsOrder> {
    /** 在制单锁内检查全范围工位方案，删除时保留历史。 */
    Long workstationUsage(@org.apache.ibatis.annotations.Param("id") Long id,
                          @org.apache.ibatis.annotations.Param("history") boolean history);
}
