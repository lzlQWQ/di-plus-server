package com.diluxue.diplus.boot.module.business.finance.tradefee.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 来源单持锁检查所有部门的占用，不向调用方暴露财务信息。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface TradeFeeDao extends BaseMapper<TradeFeeEntity> {
    /**
     * 核对来源类型与主键 -> 判断是否仍有活跃占用。
     * @param kind 来源对应的财务类别
     * @param sourceId 已加锁原单主键
     * @return 有未作废关联时返回真，查询失败由外层回滚
     */
    default boolean occupied(String kind, Long sourceId) {
        // 冲销不能因操作人无权查看账目而跳过保护。
        return exists(Wrappers.lambdaQuery(TradeFeeEntity.class).eq(TradeFeeEntity::getKind, kind)
                .eq(TradeFeeEntity::getSourceId, sourceId).isNotNull(TradeFeeEntity::getClaimKey));
    }
}
