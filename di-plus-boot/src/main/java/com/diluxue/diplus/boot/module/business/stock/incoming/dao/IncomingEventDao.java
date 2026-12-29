package com.diluxue.diplus.boot.module.business.stock.incoming.dao;

import org.apache.ibatis.annotations.Mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingEventEntity;

/**
 * 客供来料保管及结算流水持久化。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface IncomingEventDao extends BaseMapper<IncomingEventEntity> {}
