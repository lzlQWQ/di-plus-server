package com.diluxue.diplus.boot.module.business.srm.migration.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.entity.SrmMigrationLineEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 批次所属原值与映射持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmMigrationLineDao extends BaseMapper<SrmMigrationLineEntity> {
}
