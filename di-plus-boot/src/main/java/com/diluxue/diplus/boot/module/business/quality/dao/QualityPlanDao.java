package com.diluxue.diplus.boot.module.business.quality.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityPlanEntity;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 方案版本、基础档位及操作留痕。
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface QualityPlanDao extends BaseMapper<QualityPlanEntity>, DataChangeLogSnapshotProvider {
    /** 锁定同水平下固定存在的第一批量段，串行复核并发发布。 */
    Long lockLevel(@Param("sampling") String sampling);

    /** 按样本量字码联查原始批量段的接收与拒收阈值。 */
    List<QualityPlanVO> baselines(@Param("sampling") String sampling, @Param("quality") String quality);

    /** 仅处理检验方案。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE;
    }

    /** 按版本主键读取审计快照。 */
    @Override
    default QualityPlanEntity snapshot(Long targetDataId) {
        return selectById(targetDataId);
    }
}
