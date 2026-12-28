package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import org.apache.ibatis.annotations.Mapper;

/** 仅供通过款号权限校验的技术资料服务读写。 */
@Mapper
public interface ProductItemTechVersionDao extends BaseMapper<ProductItemTechVersionEntity> {
}
