package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemSeasonEntity;
import org.apache.ibatis.annotations.Mapper;

/** 面辅料适用年份季节，仅通过已授权主档读写。 */
@Mapper
public interface MaterialItemSeasonDao extends BaseMapper<MaterialItemSeasonEntity> {
}
