package com.diluxue.diplus.boot.module.business.material.development.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentLineEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 按开发单范围和业务版本处理开发明细。
 * @author Codex
 * @since 2026/12/30
 */
@Mapper
public interface DevelopmentLineDao extends BaseMapper<DevelopmentLineEntity> {
}
