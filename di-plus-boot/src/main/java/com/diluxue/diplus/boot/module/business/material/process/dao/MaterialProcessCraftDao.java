package com.diluxue.diplus.boot.module.business.material.process.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessCraftEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工艺明细按行主键及所属档案共同读写。
 * @author Codex
 * @since 2026/12/31
 */
@Mapper
public interface MaterialProcessCraftDao extends BaseMapper<MaterialProcessCraftEntity> {
}
