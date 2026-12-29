package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialSupplierHistoryEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 转供流水随物料变更写入，按历史供方查询时由主表限制范围。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface MaterialSupplierHistoryDao extends BaseMapper<MaterialSupplierHistoryEntity> {
}
