package com.diluxue.diplus.boot.module.business.mps.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import org.apache.ibatis.annotations.Mapper;

/** 制单工序数据访问。 */
@Mapper
public interface MpsStepDao extends BaseMapper<MpsStep> {
    /** 工序已按主键排序锁定，当前读复核等待期间新增的制单工序。 */
    default boolean referenced(java.util.List<Long> ids) {
        return !selectList(com.baomidou.mybatisplus.core.toolkit.Wrappers.lambdaQuery(MpsStep.class)
                .select(MpsStep::getId).in(MpsStep::getOperationId, ids).last("LIMIT 1 FOR UPDATE")).isEmpty();
    }
}
