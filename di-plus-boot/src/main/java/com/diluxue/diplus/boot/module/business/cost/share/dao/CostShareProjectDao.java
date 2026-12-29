package com.diluxue.diplus.boot.module.business.cost.share.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareProjectEntity;
import org.apache.ibatis.annotations.Mapper;

/** 分摊制造项目持久化。 */
@Mapper
public interface CostShareProjectDao extends BaseMapper<CostShareProjectEntity> {

}
