package com.diluxue.diplus.boot.module.business.stock.packing.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 成品装箱计划持久化，业务验证由装箱服务统一执行。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PackingDao extends BaseMapper<PackingEntity> {
}
