package com.diluxue.diplus.boot.module.business.product.label.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.label.domain.entity.ProductLabelEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 打印单持久化。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface ProductLabelDao extends BaseMapper<ProductLabelEntity> {
}
