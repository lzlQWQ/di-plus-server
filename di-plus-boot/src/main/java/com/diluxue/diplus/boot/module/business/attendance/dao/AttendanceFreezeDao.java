package com.diluxue.diplus.boot.module.business.attendance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.AttendanceFreezeEntity;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 员工日月冻结状态和审计。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface AttendanceFreezeDao extends BaseMapper<AttendanceFreezeEntity>, DataChangeLogSnapshotProvider {
    /**
     * 识别冻结审计 -> 与考勤单据和规则分开。
     * @param businessType 审计类型
     * @return 是否承接此类快照
     */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.ATTENDANCE_FREEZE_VALUE;
    }

    /**
     * 按内部主键定位 -> 仅快照冻结状态及版本。
     * @param targetDataId 冻结行主键
     * @return 状态和版本，不存在时返回空
     */
    @Override
    default AttendanceFreezeEntity snapshot(Long targetDataId) {
        // 不记录人员资料和工时。
        return selectOne(Wrappers.lambdaQuery(AttendanceFreezeEntity.class)
                .select(AttendanceFreezeEntity::getId, AttendanceFreezeEntity::getFrozen, AttendanceFreezeEntity::getVersion)
                .eq(AttendanceFreezeEntity::getId, targetDataId));
    }

    /**
     * 在员工锁内当前读，防止等待期间已冻结却按旧事务视图审核。
     * @param employeeId 已核实的来源员工
     * @param periods 原单实际影响的日和月，不能为空
     * @return 首个冻结行的内部主键，未冻结返回空
     */
    Long lockedPeriod(@Param("employeeId") Long employeeId, @Param("periods") Set<String> periods);
}
