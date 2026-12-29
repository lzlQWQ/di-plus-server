package com.diluxue.diplus.boot.module.business.srm.score.dao;

import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreApplicationEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 评分申请读写。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmScoreApplicationDao extends BaseMapper<SrmScoreApplicationEntity> {
}
