package com.diluxue.diplus.boot.module.business.workpay.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayItemEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 工票计件与工时，明细继承工资单范围。 */
@Mapper
public interface WorkpayItemDao extends BaseMapper<WorkpayItemEntity> {
    /** 持有来源锁后查询唯一占用，返回内部主键用于拒绝重复计件。 */
    @Select("SELECT id FROM workpay_item WHERE kind=#{kind} AND active_source_id=#{id} AND deleted=0 FOR UPDATE")
    Long occupied(@Param("kind") String kind,@Param("id") Long id);
}
