package com.diluxue.diplus.boot.module.business.srm.bid.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.entity.SrmBidAssignmentEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 内部询价 · 分配记录访问。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface SrmBidAssignmentDao extends BaseMapper<SrmBidAssignmentEntity> {
}
