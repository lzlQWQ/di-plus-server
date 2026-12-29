package com.diluxue.diplus.boot.module.business.performance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceRuleEntity;
import org.apache.ibatis.annotations.Mapper;

/** 岗位绩效与工龄奖读写，范围和来源由业务层构造。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PerformanceRuleDao extends BaseMapper<PerformanceRuleEntity> {
}
