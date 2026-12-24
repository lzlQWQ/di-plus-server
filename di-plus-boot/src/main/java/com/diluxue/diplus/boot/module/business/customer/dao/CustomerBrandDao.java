package com.diluxue.diplus.boot.module.business.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerBrandEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户品牌有序关联数据访问接口。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface CustomerBrandDao extends BaseMapper<CustomerBrandEntity> {
}
