package com.diluxue.diplus.boot.module.business.order.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.order.domain.entity.FinishedHoldEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 生产订单预留记录，授权由已校验的订单头继承。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface FinishedHoldDao extends BaseMapper<FinishedHoldEntity> {
}
