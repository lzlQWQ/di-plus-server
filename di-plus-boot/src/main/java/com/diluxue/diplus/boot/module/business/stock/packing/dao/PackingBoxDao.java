package com.diluxue.diplus.boot.module.business.stock.packing.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingBoxEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 成品箱贴持久化，业务验证由装箱服务统一执行。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PackingBoxDao extends BaseMapper<PackingBoxEntity> {
}
