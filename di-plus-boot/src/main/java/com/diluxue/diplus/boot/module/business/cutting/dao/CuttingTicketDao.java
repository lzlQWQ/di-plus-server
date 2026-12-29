package com.diluxue.diplus.boot.module.business.cutting.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingTicketEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 裁剪工票持久化。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface CuttingTicketDao extends BaseMapper<CuttingTicketEntity> {
}
