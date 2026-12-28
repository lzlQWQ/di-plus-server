package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemCustomerEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 按已锁定物料维护适用客户关系，范围继承主档。
 * @author lzl
 */
@Mapper
public interface MaterialItemCustomerDao extends BaseMapper<MaterialItemCustomerEntity> {
}
