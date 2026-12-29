package com.diluxue.diplus.boot.module.business.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.SettlementLine;
import org.apache.ibatis.annotations.Mapper;

/** 结算快照只在原单锁内写入。 */
@Mapper
public interface SettlementLineDao extends BaseMapper<SettlementLine> {}
