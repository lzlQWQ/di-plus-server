package com.diluxue.diplus.boot.module.business.workstation.plan.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 工位方案持久化与事务内变更快照。
 * @author Codex
 * @since 2026/12/31
 */
@Mapper
public interface WorkstationPlanDao extends BaseMapper<WorkstationPlanEntity>, DataChangeLogSnapshotProvider {

    /**
     * 核对类型值 -> 仅为工位方案提供审计。
     * @param businessType 审计框架分派的业务类型
     * @return 类型不符时返回 false，由框架选用其他业务提供者
     */
    @Override
    default boolean supports(int businessType) {
        // 不与设备组或派工单的记录混用。
        return businessType == DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE;
    }

    /**
     * 按真实主键读取当次记录 -> 保留版本，删除或缺失返回空，不记录名称、关联键和动态值。
     * @param id 当前事务处理的档案主键
     * @return 可见记录的当前版本，缺失时返回空，读取错误由审计事务处理
     */
    @Override
    default Map<String, Object> snapshot(Long id) {
        // 仅内部切面使用，禁止将投影作为业务查询结果。
        var row = selectById(id);
        return row == null ? null : Map.of("version", row.getVersion());
    }

    /** 设备锁内核对全范围占用，删除设备时连同已作废历史一起核对。 */
    Long equipmentConflict(@Param("id") Long id, @Param("history") boolean history);

    /** 不得以方案查看范围裁剪机台的反向使用检查。 */
    default boolean equipmentUsed(Long id, boolean history) {
        return equipmentConflict(id, history) != null;
    }

    /** 锁定关联的真实派工。取消后只保留追溯，不再占用。 */
    Long activeDispatch(@Param("id") Long id);
}
