package com.diluxue.diplus.boot.module.business.workstation.plan.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationDispatchEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工位方案到派工单的只追加关联，生效性取实际派工状态。
 * @author DiPlus
 * @since 2026/12/31
 */
@Mapper
public interface WorkstationDispatchDao extends BaseMapper<WorkstationDispatchEntity> {
}
