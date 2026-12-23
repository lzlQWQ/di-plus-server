package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemFactoryEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 款号加工厂持久化访问，由所属款号锁统一控制范围和并发。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Mapper
public interface ProductItemFactoryDao extends BaseMapper<ProductItemFactoryEntity> {
}
