package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemAttributeEntity;
import org.apache.ibatis.annotations.Mapper;

/** 面辅料扩展属性，仅通过已授权主档读写。 */
@Mapper
public interface MaterialItemAttributeDao extends BaseMapper<MaterialItemAttributeEntity> {
}
