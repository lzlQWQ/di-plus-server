package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemLocationEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 按已锁定物料维护组合货位，不参与规格明细整组替换。
 * @author lzl
 */
@Mapper
public interface MaterialItemLocationDao extends BaseMapper<MaterialItemLocationEntity> {
}
