package com.diluxue.diplus.boot.module.business.stock.packing.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingPieceEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 成品单件码持久化，业务验证由装箱服务统一执行。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PackingPieceDao extends BaseMapper<PackingPieceEntity> {
}
