package com.diluxue.diplus.boot.module.business.quality.physical.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity;
import org.apache.ibatis.annotations.Mapper;

/** 理化报告聚合。送检来源的占用和结果共用唯一行，避免另外维护一套送货状态。 */
@Mapper
public interface PhysicalDao extends BaseMapper<PhysicalEntity> {
}
