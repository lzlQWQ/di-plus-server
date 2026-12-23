package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 由已授权的款号聚合读写。 */
@Mapper
public interface ProductItemTechDao extends BaseMapper<ProductItemTechEntity> {}
