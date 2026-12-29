package com.diluxue.diplus.boot.module.business.quality.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验项目与工艺不良参数及审计快照。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface QualityCriterionDao extends BaseMapper<QualityCriterionEntity>, DataChangeLogSnapshotProvider {
    /** 仅处理检验参数。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE;
    }

    /** 按参数主键读取审计快照。 */
    @Override
    default QualityCriterionEntity snapshot(Long targetDataId) {
        return selectById(targetDataId);
    }
}
