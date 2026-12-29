package com.diluxue.diplus.boot.module.business.srm.migration.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.entity.SrmMigrationEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 按登记部门和创建人授权的迁移批次持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmMigrationDao extends BaseMapper<SrmMigrationEntity> {
}
