package com.diluxue.diplus.boot.module.business.cutting.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 裁剪计划持久化。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface CuttingDao extends BaseMapper<CuttingEntity>, DataChangeLogSnapshotProvider {
    /** 比对审计分类 -> 仅接收裁剪计划事件。 */
    @Override
    default boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE;
    }

    /** 按主单读取版本 -> 工票扫码或拆扎时同一事务内同步推进主单版本。 */
    @Override
    default CuttingEntity snapshot(Long id) {
        // 审计不读取人员和无关关联数据。
        return selectById(id);
    }
}
