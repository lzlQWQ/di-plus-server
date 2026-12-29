package com.diluxue.diplus.boot.module.business.basic.paymethod.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.entity.BasicPayMethodEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 付款方式单表持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface BasicPayMethodDao extends BaseMapper<BasicPayMethodEntity> {
}
