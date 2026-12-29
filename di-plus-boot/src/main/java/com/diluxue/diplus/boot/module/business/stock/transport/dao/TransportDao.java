package com.diluxue.diplus.boot.module.business.stock.transport.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.Transport;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存管理 · 预约与装运任务读写。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface TransportDao extends BaseMapper<Transport> {
}
