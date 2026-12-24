package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 款号客户关系持久化访问，由所属款号锁统一控制范围与并发。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface ProductItemCustomerDao extends BaseMapper<ProductItemCustomerEntity> {
}
