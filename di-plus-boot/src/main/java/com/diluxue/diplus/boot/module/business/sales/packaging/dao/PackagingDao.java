package com.diluxue.diplus.boot.module.business.sales.packaging.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户包装方案数据访问。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PackagingDao extends BaseMapper<PackagingEntity> {
}
