package com.diluxue.diplus.boot.module.business.basic.purpose.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.entity.BasicPurposeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 结算用途单表持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface BasicPurposeDao extends BaseMapper<BasicPurposeEntity> {
}
