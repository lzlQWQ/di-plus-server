package com.diluxue.diplus.boot.module.business.srm.bid.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.entity.SrmBidQuoteEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 内部询价 · 不可覆盖的供方报价访问。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface SrmBidQuoteDao extends BaseMapper<SrmBidQuoteEntity> {
}
