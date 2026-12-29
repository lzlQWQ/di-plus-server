package com.diluxue.diplus.boot.module.business.basic.pallet.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 托盘档案的装卸数量、仓位与属性快照。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface PalletDao extends BaseMapper<PalletEntity>, DataChangeLogSnapshotProvider {
    /** 比对类型 -> 仅处理托盘。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE;
    }

    /** 根据已授权的目标主键 -> 读取真实变更前后值。 */
    @Override
    default PalletEntity snapshot(Long targetDataId) {
        return selectById(targetDataId);
    }
}
