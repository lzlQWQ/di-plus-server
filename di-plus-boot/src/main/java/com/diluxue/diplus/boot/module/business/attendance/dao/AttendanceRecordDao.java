package com.diluxue.diplus.boot.module.business.attendance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.AttendanceRecordEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 考勤与人事及审计快照。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface AttendanceRecordDao extends BaseMapper<AttendanceRecordEntity>, DataChangeLogSnapshotProvider {
    /** 检查业务类型 -> 仅接管考勤所属快照。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.ATTENDANCE_RECORD_VALUE;
    }

    /** 按内部主键读取 -> 审计只登记版本与变更，不暴露人员资料。 */
    @Override
    default AttendanceRecordEntity snapshot(Long targetDataId) {
        // 版本变化标识主字段或动态值已发生修改。
        return selectOne(Wrappers.lambdaQuery(AttendanceRecordEntity.class)
                .select(AttendanceRecordEntity::getId, AttendanceRecordEntity::getVersion, AttendanceRecordEntity::getStatus)
                .eq(AttendanceRecordEntity::getId, targetDataId));
    }

    /** 查询同一员工的有效时间占用，仅在写入冲突检查使用，不向调用者返回单据。 */
    List<AttendanceRecordEntity> occupied(@Param("row") AttendanceRecordEntity row);

    /** 检查历史引用，已用规则不得改变计时口径。 */
    Long reference(@Param("ruleId") Long ruleId);
}
