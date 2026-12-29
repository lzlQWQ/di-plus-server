package com.diluxue.diplus.boot.module.business.partner.accountchange.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity.PartnerAccountChangeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 收款账户变更单表持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface PartnerAccountChangeDao extends BaseMapper<PartnerAccountChangeEntity> {
}
