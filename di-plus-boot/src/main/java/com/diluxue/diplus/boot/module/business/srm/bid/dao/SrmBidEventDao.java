package com.diluxue.diplus.boot.module.business.srm.bid.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.entity.SrmBidEventEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 内部询价 · 审批及变更记录访问。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface SrmBidEventDao extends BaseMapper<SrmBidEventEntity> {
}
