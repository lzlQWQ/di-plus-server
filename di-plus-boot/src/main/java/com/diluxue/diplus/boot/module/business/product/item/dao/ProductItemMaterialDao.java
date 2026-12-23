package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import org.apache.ibatis.annotations.Mapper;

/** 款号面辅料快照，仅通过已授权主档读写。 */
@Mapper
public interface ProductItemMaterialDao extends BaseMapper<ProductItemMaterialEntity> {
}
