package com.diluxue.diplus.boot.module.business.srm.rules.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.entity.SrmSettingsEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 公司配置版本持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmSettingsDao extends BaseMapper<SrmSettingsEntity> {
}
