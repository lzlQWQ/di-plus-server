package com.diluxue.diplus.boot.module.business.basic.contract.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicCapacityEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 工厂产能计划锁定与持久化。 */
@Mapper
public interface BasicCapacityDao extends BaseMapper<BasicCapacityEntity> {
    /** 按主键和当前账号记录范围锁定版本，越界返回空。 */
    Integer lockVersion(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
}
