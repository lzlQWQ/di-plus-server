package com.diluxue.diplus.boot.module.business.srm.review.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewResultEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 独立完成记录，评分批准或保持时只写一次。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmReviewResultDao extends BaseMapper<SrmReviewResultEntity> {
}
