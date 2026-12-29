package com.diluxue.diplus.boot.module.business.quality.workshop.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.quality.workshop.constant.WorkshopStatus;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.entity.Workshop;
import org.apache.ibatis.annotations.Mapper;

/**
 * 车间质检及结果共用同一版本。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface WorkshopDao extends BaseMapper<Workshop> {
    /**
     * 项目持锁后查询占用 -> 只返回是否存在未作废的任务。
     * @param id 已授权项目主键
     * @return 存在占用时拒绝反向，读取失败由外层回滚
     */
    default boolean occupiedProject(Long id) {
        // 不暴露其他部门的任务详情。
        return exists(Wrappers.lambdaQuery(Workshop.class).eq(Workshop::getProjectId, id)
                .ne(Workshop::getStatus, WorkshopStatus.VOID.name()));
    }
}
