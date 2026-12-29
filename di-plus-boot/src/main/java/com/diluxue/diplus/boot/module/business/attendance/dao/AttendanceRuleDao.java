package com.diluxue.diplus.boot.module.business.attendance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.AttendanceRuleEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 考勤规则及审计快照。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface AttendanceRuleDao extends BaseMapper<AttendanceRuleEntity>, DataChangeLogSnapshotProvider {
    /** 检查业务类型 -> 仅接管考勤所属快照。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.ATTENDANCE_RULE_VALUE;
    }

    /** 按内部主键读取 -> 审计只登记版本与变更，不暴露人员资料。 */
    @Override
    default AttendanceRuleEntity snapshot(Long targetDataId) {
        // 版本变化标识主字段或动态值已发生修改。
        return selectOne(Wrappers.lambdaQuery(AttendanceRuleEntity.class)
                .select(AttendanceRuleEntity::getId, AttendanceRuleEntity::getVersion)
                .eq(AttendanceRuleEntity::getId, targetDataId));
    }

    /** 独占规则后修改或检查引用，未命中返回空。 */
    AttendanceRuleEntity lockRule(@Param("id") Long id);
}
