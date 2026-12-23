package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemUnitEntity;
import org.apache.ibatis.annotations.Mapper;

/** 面辅料多单位，仅通过已授权主档读写。 */
@Mapper
public interface MaterialItemUnitDao extends BaseMapper<MaterialItemUnitEntity> {
}
