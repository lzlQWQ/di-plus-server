package com.diluxue.diplus.boot.module.business.workstation.plan.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 工位明细，仅用真实的制单工序主键和对应类别资源。
 * @author DiPlus
 * @since 2026/12/31
 */
@Mapper
public interface WorkstationLineDao extends BaseMapper<WorkstationLineEntity> {
    /** 仅按已获准的真实派工关联读历史分配，不能用于按员工或机台反查其他方案。 */
    WorkstationLineEntity history(@Param("dispatchId") Long dispatchId, @Param("planId") Long planId, @Param("lineId") Long lineId);
}
