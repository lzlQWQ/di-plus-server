package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSequenceEntity;
import org.apache.ibatis.annotations.Mapper;

/** 款名流水的持久化，主键沿用全局雪花策略。 */
@Mapper
public interface ProductItemSequenceDao extends BaseMapper<ProductItemSequenceEntity> {
}
