package com.diluxue.diplus.boot.module.business.product.application.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.application.domain.entity.ProductApplicationEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 独立申请表的受控读写。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface ProductApplicationDao extends BaseMapper<ProductApplicationEntity> {
}
