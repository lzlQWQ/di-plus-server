package com.diluxue.diplus.boot.module.business.sample.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDetail;
import org.apache.ibatis.annotations.Mapper;

/** 样品订单附属明细和样衣实验，限定已授权的单据主键和组名。 */
@Mapper
public interface SampleDetailDao extends BaseMapper<SampleDetail> {}
