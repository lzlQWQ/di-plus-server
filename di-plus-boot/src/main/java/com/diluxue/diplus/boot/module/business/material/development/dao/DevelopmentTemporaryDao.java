package com.diluxue.diplus.boot.module.business.material.development.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentTemporaryEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 按开发单范围和业务版本处理原料资料。
 * @author Codex
 * @since 2026/12/30
 */
@Mapper
public interface DevelopmentTemporaryDao extends BaseMapper<DevelopmentTemporaryEntity>, DataChangeLogSnapshotProvider {
    /** 核对审计类型 -> 只接收临时建档事件。 */
    @Override
    default boolean supports(int businessType) {
        // 防止正式面料或同单下的行误走临时审计。
        return businessType == DataChangeLogBusinessTypeEnum.MATERIAL_TEMPORARY_VALUE;
    }

    /** 按本次新建主键取版本 -> 无记录不生成快照，存在时仅保留版本。 */
    @Override
    default Map<String, Object> snapshot(Long targetDataId) {
        // 原始价格、色号等业务资料不能进入支撑日志。
        var row = selectOne(Wrappers.lambdaQuery(DevelopmentTemporaryEntity.class)
                .select(DevelopmentTemporaryEntity::getVersion).eq(DevelopmentTemporaryEntity::getId, targetDataId));
        return row == null ? null : Map.of("version", row.getVersion());
    }
}
