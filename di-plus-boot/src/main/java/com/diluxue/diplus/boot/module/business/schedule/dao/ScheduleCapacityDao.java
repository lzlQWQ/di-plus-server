package com.diluxue.diplus.boot.module.business.schedule.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.schedule.domain.entity.ScheduleCapacityEntity;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 日产能与单张生产排产共用生产线锁。 */
@Mapper
public interface ScheduleCapacityDao extends BaseMapper<ScheduleCapacityEntity>, DataChangeLogSnapshotProvider {
    /** 核对业务类型 -> 仅接管产线日配置快照。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.SCHEDULE_CAPACITY_VALUE;
    }

    /** 以配置主键查询 -> 返回当前配置，无记录时返回空。 */
    @Override
    default ScheduleCapacityEntity snapshot(Long targetDataId) {
        // 日配置具有唯一主键，不关联排产单明细。
        return selectById(targetDataId);
    }

    /**
     * 删除前检查整批已锁定的生产线是否存在日容量设置，停产日也保留引用。
     *
     * @param lineIds 已校验归属并锁定的非空生产线主键集合
     * @return 任一产线已配日容量时返回 true，不返回日期及数量。读失败会中止删除事务。
     */
    boolean referencesLines(@Param("lineIds") Set<Long> lineIds);
}
