package com.diluxue.diplus.boot.module.business.workday.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.boot.module.business.workday.domain.entity.WorkdayEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工作日历与变化记录。按日期唯一索引锁定，所有日期全公司共用。
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface WorkdayDao extends BaseMapper<WorkdayEntity>, DataChangeLogSnapshotProvider {
    /** 确认日志类型，其他业务不匹配。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.WORKDAY_VALUE;
    }

    /** 按主键读取原始值，日期尚未生成时返回空。 */
    @Override
    default WorkdayEntity snapshot(Long targetDataId) {
        return selectById(targetDataId);
    }
}
