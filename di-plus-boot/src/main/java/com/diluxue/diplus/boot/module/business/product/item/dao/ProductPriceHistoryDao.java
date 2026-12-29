package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductPriceHistoryEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 价格历史随原记录在同一事务写入，读取前必须复核对应定价的可见范围。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface ProductPriceHistoryDao extends BaseMapper<ProductPriceHistoryEntity> {
}
