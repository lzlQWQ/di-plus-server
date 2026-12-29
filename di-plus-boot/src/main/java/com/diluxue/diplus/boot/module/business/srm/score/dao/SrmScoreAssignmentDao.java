package com.diluxue.diplus.boot.module.business.srm.score.dao;


import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreAssignmentEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 评分负责人改派轨迹。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmScoreAssignmentDao extends BaseMapper<SrmScoreAssignmentEntity> {
}
