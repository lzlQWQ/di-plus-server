package com.diluxue.diplus.boot.module.business.workpay.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayEventEntity;
import org.apache.ibatis.annotations.Mapper;


/** 调价与月结冲销流水，明细继承工资单范围。 */
@Mapper
public interface WorkpayEventDao extends BaseMapper<WorkpayEventEntity> {

}
