package com.diluxue.diplus.boot.module.business.basic.location.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationCustomerEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库位与客户关系，沿用单表条件读写。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface BasicLocationCustomerDao extends BaseMapper<BasicLocationCustomerEntity> {
}
